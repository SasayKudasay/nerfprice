package dev.ars.egsfreebies.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dev.ars.egsfreebies.data.Deal
import dev.ars.egsfreebies.data.Freebie
import dev.ars.egsfreebies.data.SettingsStore
import java.util.concurrent.TimeUnit

object NotificationScheduler {
    private const val PERIODIC_WORK_NAME = "egs-freebies-notifications"
    private const val NOW_WORK_NAME = "egs-freebies-notifications-now"
    private const val REMINDER_PREFIX = "egs-freebies-reminder-"
    private const val QUIET_DEFER_PREFIX = "egs-freebies-quiet-"
    const val REMINDER_TAG = "egs-freebies-ending-reminder"
    private const val QUIET_TAG = "egs-freebies-quiet-defer"

    private fun networkConstraints(): Constraints =
        Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

    /**
     * Ставит или снимает периодическую фоновую проверку в зависимости от настроек.
     * [checkNow] сразу запускает разовую проверку (нужна при включении категории,
     * чтобы базовая линия зафиксировалась без ожидания первого периода).
     */
    fun sync(context: Context, checkNow: Boolean = false) {
        val store = SettingsStore(context)
        val workManager = WorkManager.getInstance(context)
        if (!store.freebieNotificationsEnabled && !store.discountNotificationsEnabled) {
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
            workManager.cancelUniqueWork(NOW_WORK_NAME)
            workManager.cancelAllWorkByTag(REMINDER_TAG)
            workManager.cancelAllWorkByTag(QUIET_TAG)
            store.scheduledReminderWorkName = null
            store.scheduledReminderAtMillis = 0L
            return
        }
        val intervalHours = store.checkIntervalHours.toLong()
        val periodic = PeriodicWorkRequestBuilder<NotificationsWorker>(intervalHours, TimeUnit.HOURS)
            .setConstraints(networkConstraints())
            .build()
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            periodic,
        )
        if (checkNow) checkNow(context)
    }

    /** Одноразовая проверка «Проверить сейчас»; не сбрасывает базу и шлёт уведомления о новом. */
    fun checkNow(context: Context) {
        val store = SettingsStore(context)
        if (!store.freebieNotificationsEnabled && !store.discountNotificationsEnabled) return
        val request = OneTimeWorkRequestBuilder<NotificationsWorker>()
            .setConstraints(networkConstraints())
            .setInputData(workDataOf(NotificationsWorker.KEY_IGNORE_QUIET to true))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(NOW_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    /**
     * Если фоновая проверка попала в тихие часы, не будим пользователя и не
     * теряем новые позиции: переносим проверку на момент окончания тихих часов.
     */
    fun scheduleAfterQuiet(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val store = SettingsStore(context)
        if (!store.freebieNotificationsEnabled && !store.discountNotificationsEnabled) return
        val target = store.nextAllowedMillis(nowMillis)
        if (target <= nowMillis) return
        val request = OneTimeWorkRequestBuilder<NotificationsWorker>()
            .setInitialDelay(target - nowMillis, TimeUnit.MILLISECONDS)
            .setConstraints(networkConstraints())
            .addTag(QUIET_TAG)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork("$QUIET_DEFER_PREFIX$target", ExistingWorkPolicy.KEEP, request)
    }

    /**
     * Планирует одну отложенную проверку к ближайшему моменту напоминания
     * (за 24 часа или за 2 часа до окончания раздачи или скидки). После
     * срабатывания воркер сам планирует следующую. В тихие часы напоминание
     * переносится на их окончание, если срок ещё не истёк.
     */
    fun scheduleEndingReminders(
        context: Context,
        freebies: List<Freebie>,
        discounts: List<Deal>,
        fromWorker: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val store = SettingsStore(context)
        val workManager = WorkManager.getInstance(context)
        val anyEnabled = store.freebieNotificationsEnabled || store.discountNotificationsEnabled
        if (!anyEnabled) {
            if (!fromWorker) {
                workManager.cancelAllWorkByTag(REMINDER_TAG)
                store.scheduledReminderWorkName = null
                store.scheduledReminderAtMillis = 0L
            }
            return
        }

        val deadlines = ArrayList<Deadline>()
        if (store.freebieNotificationsEnabled) {
            freebies.mapTo(deadlines, Deadlines::fromFreebie)
        }
        if (store.discountNotificationsEnabled) {
            for (deal in discounts) {
                Deadlines.fromDeal(deal)?.let(deadlines::add)
            }
        }

        val alreadyReminded = store.getSeen(SettingsStore.REMINDED_ENDINGS)
        var nextAt: Long? = null
        for (deadline in deadlines) {
            if (!store.isStoreNotificationsEnabled(deadline.store)) continue
            val endMs = deadline.end.toEpochMilli()
            if (endMs <= nowMillis) continue
            for (stage in Deadlines.STAGES) {
                if (Deadlines.isDone(deadline, stage, alreadyReminded)) continue
                val rawTarget = endMs - stage.leadMs
                val desired = if (rawTarget <= nowMillis) nowMillis else rawTarget
                val allowed = store.nextAllowedMillis(desired)
                if (allowed >= endMs) continue
                if (nextAt == null || allowed < nextAt) nextAt = allowed
            }
        }

        val prevName = store.scheduledReminderWorkName
        if (nextAt == null) {
            if (!fromWorker && prevName != null) workManager.cancelUniqueWork(prevName)
            store.scheduledReminderWorkName = null
            store.scheduledReminderAtMillis = 0L
            return
        }

        val newName = "$REMINDER_PREFIX$nextAt"
        if (prevName == newName) return
        if (!fromWorker && prevName != null) workManager.cancelUniqueWork(prevName)
        val delay = maxOf(0L, nextAt - nowMillis)
        val request = OneTimeWorkRequestBuilder<NotificationsWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setConstraints(networkConstraints())
            .addTag(REMINDER_TAG)
            .build()
        workManager.enqueueUniqueWork(newName, ExistingWorkPolicy.REPLACE, request)
        store.scheduledReminderWorkName = newName
        store.scheduledReminderAtMillis = nextAt
    }
}
