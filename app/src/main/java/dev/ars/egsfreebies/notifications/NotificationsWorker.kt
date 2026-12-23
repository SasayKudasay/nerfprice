package dev.ars.egsfreebies.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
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
import java.time.temporal.ChronoUnit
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
            processFreebies(settings, snapshot, now)
        }
        if (wantDiscounts) {
            processDiscounts(settings, snapshot)
        }
        if (wantFreebies) {
            NotificationScheduler.scheduleEndingReminders(
                context = applicationContext,
                current = snapshot.timedCurrent,
                fromWorker = true,
                nowMillis = System.currentTimeMillis(),
            )
        }
        Result.success()
    }

    private fun processFreebies(
        settings: SettingsStore,
        snapshot: StoreSnapshot,
        now: Instant,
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
                fresh.mapTo(currentLines) { "• ${it.title} (Steam) — бесплатно" }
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
                fresh.mapTo(currentLines) { "• ${it.title} (GOG) — бесплатно" }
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

        processEndingReminders(settings, snapshot, now)
    }

    private fun processEndingReminders(
        settings: SettingsStore,
        snapshot: StoreSnapshot,
        now: Instant,
    ) {
        val previouslyReminded = settings.getSeen(SettingsStore.REMINDED_ENDINGS)
        val windowEnd = now.plus(2, ChronoUnit.HOURS)
        val nextReminded = HashSet<String>()
        val lines = ArrayList<String>()

        for (item in snapshot.timedCurrent) {
            val key = endingKey(item)
            if (key in previouslyReminded) nextReminded.add(key)
            if (!settings.isStoreNotificationsEnabled(item.store)) continue
            if (!item.end.isAfter(now) || item.end.isAfter(windowEnd)) continue
            if (key in previouslyReminded) continue
            nextReminded.add(key)
            lines.add("• ${item.title} (${item.store.shortLabel}) — до ${item.endText}")
        }
        // Ключи уже отправленных напоминаний сохраняем, только пока раздача ещё актуальна.
        settings.putSeen(SettingsStore.REMINDED_ENDINGS, nextReminded)
        if (lines.isNotEmpty()) {
            Notifier.showEndingSoon(applicationContext, lines)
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
        "• ${deal.title} (${deal.store.shortLabel}) — −${deal.discountPercent}%, ${deal.finalPrice}"

    private fun endingKey(item: Freebie): String = NotificationScheduler.endingKey(item)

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
            "• ${item.title} (${item.store.shortLabel}) — до ${item.endText}"
        } else {
            "• ${item.title} (${item.store.shortLabel}) — с ${item.startText}"
        }
    }
}
