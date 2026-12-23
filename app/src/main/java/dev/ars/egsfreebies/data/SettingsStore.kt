package dev.ars.egsfreebies.data

import android.content.Context

/**
 * Настройки приложения и состояние фоновых проверок.
 *
 * Раздачи и скидки отслеживаются отдельно. При включении категории её базовая
 * линия сбрасывается: первый успешный фоновый запрос просто запоминает текущие
 * позиции, чтобы не присылать уведомления обо всём подряд.
 */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var freebieNotificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_FREEBIES_ENABLED, false)
        set(value) {
            val wasEnabled = freebieNotificationsEnabled
            prefs.edit().putBoolean(KEY_FREEBIES_ENABLED, value).apply()
            if (value && !wasEnabled) resetFreebieBaseline()
        }

    var discountNotificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_DISCOUNTS_ENABLED, false)
        set(value) {
            val wasEnabled = discountNotificationsEnabled
            prefs.edit().putBoolean(KEY_DISCOUNTS_ENABLED, value).apply()
            if (value && !wasEnabled) resetDiscountBaseline()
        }

    fun resetFreebieBaseline() {
        prefs.edit()
            .putBoolean(SEEDED_FREEBIES_EPIC, false)
            .putBoolean(SEEDED_FREEBIES_STEAM, false)
            .remove(SEEN_FREEBIES_EPIC)
            .remove(SEEN_FREEBIES_STEAM)
            .apply()
    }

    fun resetDiscountBaseline() {
        prefs.edit()
            .putBoolean(SEEDED_DISCOUNTS_EPIC, false)
            .putBoolean(SEEDED_DISCOUNTS_STEAM, false)
            .remove(SEEN_DISCOUNTS_EPIC)
            .remove(SEEN_DISCOUNTS_STEAM)
            .apply()
    }

    fun getSeen(key: String): Set<String> =
        prefs.getStringSet(key, emptySet())?.toSet().orEmpty()

    fun putSeen(key: String, value: Set<String>) {
        prefs.edit().putStringSet(key, value).apply()
    }

    fun isSeeded(key: String): Boolean = prefs.getBoolean(key, false)

    fun markSeeded(key: String) {
        prefs.edit().putBoolean(key, true).apply()
    }

    companion object {
        const val SEEN_FREEBIES_EPIC = "seen_freebies_epic"
        const val SEEN_FREEBIES_STEAM = "seen_freebies_steam"
        const val SEEN_DISCOUNTS_EPIC = "seen_discounts_epic"
        const val SEEN_DISCOUNTS_STEAM = "seen_discounts_steam"
        const val SEEDED_FREEBIES_EPIC = "seeded_freebies_epic"
        const val SEEDED_FREEBIES_STEAM = "seeded_freebies_steam"
        const val SEEDED_DISCOUNTS_EPIC = "seeded_discounts_epic"
        const val SEEDED_DISCOUNTS_STEAM = "seeded_discounts_steam"

        private const val PREFS_NAME = "egs_settings"
        private const val KEY_FREEBIES_ENABLED = "notify_freebies"
        private const val KEY_DISCOUNTS_ENABLED = "notify_discounts"
    }
}
