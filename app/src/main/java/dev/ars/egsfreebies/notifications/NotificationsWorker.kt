package dev.ars.egsfreebies.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
import dev.ars.egsfreebies.data.DataCache
import dev.ars.egsfreebies.data.Deal
import dev.ars.egsfreebies.data.ExchangeRates
import dev.ars.egsfreebies.data.Freebie
import dev.ars.egsfreebies.data.PriceConverter
import dev.ars.egsfreebies.data.SettingsStore
import dev.ars.egsfreebies.data.StoreId
import dev.ars.egsfreebies.data.StoreRegion
import dev.ars.egsfreebies.data.StoreSnapshot
import dev.ars.egsfreebies.data.StoresRepository
import java.time.Instant
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class NotificationsWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = workMutex.withLock {
        val settings = SettingsStore(applicationContext)
        val wantFreebies = settings.freebieNotificationsEnabled
        val wantDiscounts = settings.discountNotificationsEnabled
        if (!wantFreebies && !wantDiscounts) return Result.success()

        val startedAt = System.currentTimeMillis()
        val ignoreQuiet = inputData.getBoolean(KEY_IGNORE_QUIET, false)
        if (!ignoreQuiet && settings.isQuietNow(startedAt)) {
            NotificationScheduler.scheduleAfterQuiet(applicationContext, startedAt)
            return Result.success()
        }

        val region = StoreRegion.resolve(settings.regionOverride)
        val targetCurrency = PriceConverter.normalizeTarget(settings.currencyOverride)
        val rates = if (targetCurrency != null) ExchangeRates.load(applicationContext) else null
        val raw = StoresRepository().fetchAll(region)
        val snapshot = PriceConverter.convertSnapshot(raw, targetCurrency, rates)
        if (snapshot.hasAnySuccess) {
            DataCache.save(applicationContext, snapshot, region, targetCurrency)
        }
        val now = Instant.ofEpochMilli(startedAt)

        if (wantFreebies) {
            processFreebies(settings, snapshot)
        }
        if (wantDiscounts) {
            processDiscounts(settings, snapshot)
        }
        if (wantFreebies || wantDiscounts) {
            processEndingReminders(settings, snapshot, now, wantFreebies, wantDiscounts)
            NotificationScheduler.scheduleEndingReminders(
                context = applicationContext,
                freebies = snapshot.timedCurrent,
                discounts = snapshot.timedDeals,
                fromWorker = true,
                nowMillis = System.currentTimeMillis(),
            )
        }
        Result.success()
    }

    private fun processFreebies(
        settings: SettingsStore,
        snapshot: StoreSnapshot,
    ) {
        val currentLines = ArrayList<String>()
        val upcomingLines = ArrayList<String>()

        if (snapshot.epicFreebiesError == null) {
            val notices = snapshot.current.map { FreebieNotice(it, true) } +
                snapshot.upcoming.map { FreebieNotice(it, false) }
            val fresh = detectNew(
                settings,
                notices,
                seenKey = SettingsStore.SEEN_FREEBIES_EPIC,
                seededKey = SettingsStore.SEEDED_FREEBIES_EPIC,
            ) { "epic:${it.item.kind}:${it.item.id}" }
            if (settings.isStoreNotificationsEnabled(StoreId.EPIC)) {
                fresh.filter { it.current }.mapTo(currentLines) { it.line() }
                fresh.filterNot { it.current }.mapTo(upcomingLines) { it.line() }
            }
        }

        if (snapshot.steamFreeError == null) {
            val fresh = detectNew(
                settings,
                snapshot.steamFree,
                seenKey = SettingsStore.SEEN_FREEBIES_STEAM,
                seededKey = SettingsStore.SEEDED_FREEBIES_STEAM,
            ) { "steam:${it.id}" }
            if (settings.isStoreNotificationsEnabled(StoreId.STEAM)) {
                fresh.mapTo(currentLines) { Loc.s(R.string.notif_line_free, it.title, StoreId.STEAM.shortLabel) }
            }
        }

        if (snapshot.gogFreeError == null) {
            val fresh = detectNew(
                settings,
                snapshot.gogFree,
                seenKey = SettingsStore.SEEN_FREEBIES_GOG,
                seededKey = SettingsStore.SEEDED_FREEBIES_GOG,
            ) { "gog:${it.id}" }
            if (settings.isStoreNotificationsEnabled(StoreId.GOG)) {
                fresh.mapTo(currentLines) { Loc.s(R.string.notif_line_free, it.title, StoreId.GOG.shortLabel) }
            }
        }

        if (snapshot.primeFreebiesError == null) {
            val notices = snapshot.primeCurrent.map { FreebieNotice(it, true) } +
                snapshot.primeUpcoming.map { FreebieNotice(it, false) }
            val fresh = detectNew(
                settings,
                notices,
                seenKey = SettingsStore.SEEN_FREEBIES_PRIME,
                seededKey = SettingsStore.SEEDED_FREEBIES_PRIME,
            ) { "prime:${it.item.kind}:${it.item.id}" }
            if (settings.isStoreNotificationsEnabled(StoreId.PRIME)) {
                fresh.filter { it.current }.mapTo(currentLines) { it.line() }
                fresh.filterNot { it.current }.mapTo(upcomingLines) { it.line() }
            }
        }

        if (currentLines.isNotEmpty() || upcomingLines.isNotEmpty()) {
            Notifier.showFreebies(applicationContext, currentLines, upcomingLines)
        }
    }

    private fun processEndingReminders(
        settings: SettingsStore,
        snapshot: StoreSnapshot,
        now: Instant,
        wantFreebies: Boolean,
        wantDiscounts: Boolean,
    ) {
        val previouslyReminded = settings.getSeen(SettingsStore.REMINDED_ENDINGS)
        val allDeadlines = ArrayList<Deadline>()
        snapshot.timedCurrent.mapTo(allDeadlines, Deadlines::fromFreebie)
        snapshot.timedDeals.mapNotNullTo(allDeadlines, Deadlines::fromDeal)

        // Ключи уже отправленных напоминаний сохраняем, только пока срок ещё актуален.
        val nextReminded = HashSet<String>()
        for (deadline in allDeadlines) {
            if (!deadline.end.isAfter(now)) continue
            for (stage in Deadlines.STAGES) {
                val key = Deadlines.key(deadline, stage)
                if (Deadlines.isDone(deadline, stage, previouslyReminded)) nextReminded.add(key)
            }
        }

        val freebieLines = ArrayList<String>()
        val discountLines = ArrayList<String>()
        val twoHourStage = Deadlines.STAGES.firstOrNull { it.key == "2h" }
        val dayStage = Deadlines.STAGES.firstOrNull { it.key == "24h" }

        for (deadline in allDeadlines) {
            if (!deadline.end.isAfter(now)) continue
            val categoryEnabled = when (deadline.kind) {
                DeadlineKind.FREEBIE -> wantFreebies
                DeadlineKind.DISCOUNT -> wantDiscounts
            }
            if (!categoryEnabled) continue
            if (!settings.isStoreNotificationsEnabled(deadline.store)) continue

            val endMs = deadline.end.toEpochMilli()
            val nowMs = now.toEpochMilli()
            val dueStage = Deadlines.STAGES.firstOrNull { stage ->
                !Deadlines.isDone(deadline, stage, previouslyReminded) &&
                    nowMs >= endMs - stage.leadMs
            } ?: continue

            nextReminded.add(Deadlines.key(deadline, dueStage))
            // Если отправляем срочное напоминание, суточное уже не потребуется.
            if (dueStage == twoHourStage && dayStage != null) {
                nextReminded.add(Deadlines.key(deadline, dayStage))
            }
            val line = Deadlines.line(deadline, now)
            when (deadline.kind) {
                DeadlineKind.FREEBIE -> freebieLines.add(line)
                DeadlineKind.DISCOUNT -> discountLines.add(line)
            }
        }

        settings.putSeen(SettingsStore.REMINDED_ENDINGS, nextReminded)
        if (freebieLines.isNotEmpty()) {
            Notifier.showEndingSoon(applicationContext, freebieLines)
        }
        if (discountLines.isNotEmpty()) {
            Notifier.showDiscountEndingSoon(applicationContext, discountLines)
        }
    }

    private fun processDiscounts(
        settings: SettingsStore,
        snapshot: StoreSnapshot,
    ) {
        val lines = ArrayList<String>()
        if (snapshot.epicDiscountsError == null) {
            val fresh = detectNew(
                settings,
                snapshot.epicDiscounts,
                seenKey = SettingsStore.SEEN_DISCOUNTS_EPIC,
                seededKey = SettingsStore.SEEDED_DISCOUNTS_EPIC,
            ) { "epic:${it.id}" }
            if (settings.isStoreNotificationsEnabled(StoreId.EPIC)) {
                fresh.mapTo(lines, ::discountLine)
            }
        }
        if (snapshot.steamDiscountsError == null) {
            val fresh = detectNew(
                settings,
                snapshot.steamDiscounts,
                seenKey = SettingsStore.SEEN_DISCOUNTS_STEAM,
                seededKey = SettingsStore.SEEDED_DISCOUNTS_STEAM,
            ) { "steam:${it.id}" }
            if (settings.isStoreNotificationsEnabled(StoreId.STEAM)) {
                fresh.mapTo(lines, ::discountLine)
            }
        }
        if (snapshot.gogDiscountsError == null) {
            val fresh = detectNew(
                settings,
                snapshot.gogDiscounts,
                seenKey = SettingsStore.SEEN_DISCOUNTS_GOG,
                seededKey = SettingsStore.SEEDED_DISCOUNTS_GOG,
            ) { "gog:${it.id}" }
            if (settings.isStoreNotificationsEnabled(StoreId.GOG)) {
                fresh.mapTo(lines, ::discountLine)
            }
        }
        if (snapshot.humbleDiscountsError == null) {
            val fresh = detectNew(
                settings,
                snapshot.humbleDiscounts,
                seenKey = SettingsStore.SEEN_DISCOUNTS_HUMBLE,
                seededKey = SettingsStore.SEEDED_DISCOUNTS_HUMBLE,
            ) { "humble:${it.id}" }
            if (settings.isStoreNotificationsEnabled(StoreId.HUMBLE)) {
                fresh.mapTo(lines, ::discountLine)
            }
        }
        if (lines.isNotEmpty()) {
            Notifier.showDiscounts(applicationContext, lines)
        }
    }

    private fun discountLine(deal: Deal): String =
        Loc.s(R.string.notif_line_discount, deal.title, deal.store.shortLabel, deal.discountPercent, deal.finalPrice)

    companion object {
        const val KEY_IGNORE_QUIET = "ignore_quiet"

        /** Периодическая и разовая проверки не должны выполняться одновременно. */
        private val workMutex = Mutex()
    }

    /**
     * Сравнивает текущий срез раздела с сохранённым и запоминает его.
     * При самом первом запуске после включения категории только запоминает позиции.
     * Состояние хранится для всех магазинов, даже если их уведомления выключены,
     * чтобы после включения не присылать старые позиции.
     */
    private fun <T> detectNew(
        settings: SettingsStore,
        items: List<T>,
        seenKey: String,
        seededKey: String,
        keyOf: (T) -> String,
    ): List<T> {
        val keys = items.map(keyOf).toSet()
        val fresh = if (settings.isSeeded(seededKey)) {
            val previouslySeen = settings.getSeen(seenKey)
            items.filter { keyOf(it) !in previouslySeen }
        } else {
            emptyList()
        }
        settings.putSeen(seenKey, keys)
        settings.markSeeded(seededKey)
        return fresh
    }

    private data class FreebieNotice(
        val item: Freebie,
        val current: Boolean,
    ) {
        /** kind входит в ключ: переход «Скоро» → «Сейчас» считается новой доступной игрой. */
        val key: String
            get() = "${item.store.key}:${item.kind}:${item.id}"

        fun line(): String = if (current) {
            Loc.s(R.string.notif_line_freebie_current, item.title, item.store.shortLabel, item.endText)
        } else {
            Loc.s(R.string.notif_line_freebie_upcoming, item.title, item.store.shortLabel, item.startText)
        }
    }
}
