package dev.ars.egsfreebies.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dev.ars.egsfreebies.data.SettingsStore
import java.util.concurrent.TimeUnit

object NotificationScheduler {
    private const val PERIODIC_WORK_NAME = "egs-freebies-notifications"
    private const val NOW_WORK_NAME = "egs-freebies-notifications-now"
    const val PERIOD_HOURS = 3L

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
            return
        }
        val periodic = PeriodicWorkRequestBuilder<NotificationsWorker>(PERIOD_HOURS, TimeUnit.HOURS)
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
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(NOW_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }
}
