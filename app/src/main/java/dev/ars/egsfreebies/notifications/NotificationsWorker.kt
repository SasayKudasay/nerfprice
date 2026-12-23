package dev.ars.egsfreebies.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.ars.egsfreebies.data.Freebie
import dev.ars.egsfreebies.data.SettingsStore
import dev.ars.egsfreebies.data.SteamItem
import dev.ars.egsfreebies.data.StoresRepository
import java.util.Locale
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

        val snapshot = StoresRepository().fetchAll()

        if (wantFreebies && (snapshot.epicFreebiesError == null || snapshot.steamFreeError == null)) {
            val currentLines = ArrayList<String>()
            val upcomingLines = ArrayList<String>()

            if (snapshot.epicFreebiesError == null) {
                val notices = snapshot.current.map { FreebieNotice("Epic", it, true) } +
                    snapshot.upcoming.map { FreebieNotice("Epic", it, false) }
                val fresh = detectNew(
                    settings,
                    notices,
                    seenKey = SettingsStore.SEEN_FREEBIES_EPIC,
                    seededKey = SettingsStore.SEEDED_FREEBIES_EPIC,
                ) { it.key }
                fresh.filter { it.current }.mapTo(currentLines) { it.line() }
                fresh.filterNot { it.current }.mapTo(upcomingLines) { it.line() }
            }
            if (snapshot.steamFreeError == null) {
                val notices = snapshot.steamFree.map(::SteamFreeNotice)
                val fresh = detectNew(
                    settings,
                    notices,
                    seenKey = SettingsStore.SEEN_FREEBIES_STEAM,
                    seededKey = SettingsStore.SEEDED_FREEBIES_STEAM,
                ) { "steam:${it.item.appId}" }
                fresh.mapTo(currentLines) { "• ${it.item.title} (Steam) — бесплатно" }
            }
            if (currentLines.isNotEmpty() || upcomingLines.isNotEmpty()) {
                Notifier.showFreebies(applicationContext, currentLines, upcomingLines)
            }
        }

        if (wantDiscounts && (snapshot.epicDiscountsError == null || snapshot.steamDiscountsError == null)) {
            val lines = ArrayList<String>()
            if (snapshot.epicDiscountsError == null) {
                val fresh = detectNew(
                    settings,
                    snapshot.epicDiscounts,
                    seenKey = SettingsStore.SEEN_DISCOUNTS_EPIC,
                    seededKey = SettingsStore.SEEDED_DISCOUNTS_EPIC,
                ) { "epic:${it.id}" }
                fresh.mapTo(lines) { "• ${it.title} (Epic) — −${it.discountPercent}%, ${it.finalPrice}" }
            }
            if (snapshot.steamDiscountsError == null) {
                val fresh = detectNew(
                    settings,
                    snapshot.steamDiscounts,
                    seenKey = SettingsStore.SEEN_DISCOUNTS_STEAM,
                    seededKey = SettingsStore.SEEDED_DISCOUNTS_STEAM,
                ) { "steam:${it.appId}" }
                fresh.mapTo(lines) { "• ${it.title} (Steam) — −${it.discountPercent}%, ${it.finalPrice}" }
            }
            if (lines.isNotEmpty()) {
                Notifier.showDiscounts(applicationContext, lines)
            }
        }

        Result.success()
    }

    private companion object {
        /** Периодическая и разовая проверки не должны выполняться одновременно. */
        val workMutex = Mutex()
    }

    /**
     * Сравнивает текущий срез раздела с сохранённым и запоминает его.
     * При самом первом запуске после включения категории только запоминает позиции.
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
        val store: String,
        val item: Freebie,
        val current: Boolean,
    ) {
        /** kind входит в ключ: переход «Скоро» → «Сейчас» считается новой доступной игрой. */
        val key: String
            get() = "${store.lowercase(Locale.ROOT)}:${item.kind}:${item.id}"

        fun line(): String = if (current) {
            "• ${item.title} ($store) — до ${item.endText}"
        } else {
            "• ${item.title} ($store) — с ${item.startText}"
        }
    }

    private data class SteamFreeNotice(val item: SteamItem)
}
