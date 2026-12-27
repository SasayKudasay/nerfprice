package dev.ars.egsfreebies.data

import android.content.Context
import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark"),
    ;

    val label: String
        get() = when (this) {
            SYSTEM -> Loc.s(R.string.theme_system)
            LIGHT -> Loc.s(R.string.theme_light)
            DARK -> Loc.s(R.string.theme_dark)
        }

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class IconVariant(val key: String) {
    GRAPHITE("graphite"),
    ACCENT("accent"),
    ;

    val label: String
        get() = when (this) {
            GRAPHITE -> Loc.s(R.string.icon_variant_graphite)
            ACCENT -> Loc.s(R.string.icon_variant_accent)
        }

    companion object {
        fun fromKey(key: String?): IconVariant = entries.firstOrNull { it.key == key } ?: GRAPHITE
    }
}

enum class AppLanguage(val key: String) {
    SYSTEM(SettingsStore.LANGUAGE_SYSTEM),
    ENGLISH(SettingsStore.LANGUAGE_ENGLISH),
    RUSSIAN(SettingsStore.LANGUAGE_RUSSIAN),
    ;

    val label: String
        get() = when (this) {
            SYSTEM -> Loc.s(R.string.language_system)
            ENGLISH -> Loc.s(R.string.language_english)
            RUSSIAN -> Loc.s(R.string.language_russian)
        }

    companion object {
        fun fromKey(key: String?): AppLanguage = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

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

    /** Ручной регион (ISO-код страны). null — определять по IP. */
    var regionOverride: String?
        get() = prefs.getString(KEY_REGION_OVERRIDE, null)?.takeIf { it.length == 2 }
        set(value) {
            prefs.edit().apply {
                if (value == null) remove(KEY_REGION_OVERRIDE) else putString(KEY_REGION_OVERRIDE, value)
            }.apply()
        }

    /** Выбранная валюта отображения цен. null — показывать в валюте каждого магазина. */
    var currencyOverride: String?
        get() = prefs.getString(KEY_CURRENCY_OVERRIDE, null)
            ?.uppercase(Locale.ROOT)
            ?.takeIf { it.length == 3 }
        set(value) {
            val code = value?.uppercase(Locale.ROOT)?.takeIf { it.length == 3 }
            prefs.edit().apply {
                if (code == null) remove(KEY_CURRENCY_OVERRIDE) else putString(KEY_CURRENCY_OVERRIDE, code)
            }.apply()
        }

    var language: AppLanguage
        get() = AppLanguage.fromKey(prefs.getString(KEY_LANGUAGE, null))
        set(value) {
            prefs.edit().putString(KEY_LANGUAGE, value.key).apply()
            Loc.refresh()
        }

    var themeMode: ThemeMode
        get() = ThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, null))
        set(value) = prefs.edit().putString(KEY_THEME_MODE, value.key).apply()

    var iconVariant: IconVariant
        get() = IconVariant.fromKey(prefs.getString(KEY_ICON_VARIANT, null))
        set(value) = prefs.edit().putString(KEY_ICON_VARIANT, value.key).apply()

    var compactMode: Boolean
        get() = prefs.getBoolean(KEY_COMPACT_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_COMPACT_MODE, value).apply()

    /** Интервал фоновой проверки в часах: 1, 3 или 6. */
    var checkIntervalHours: Int
        get() = prefs.getInt(KEY_INTERVAL_HOURS, DEFAULT_INTERVAL_HOURS)
            .coerceIn(1, 6)
            .let { if (it in ALLOWED_INTERVALS) it else DEFAULT_INTERVAL_HOURS }
        set(value) = prefs.edit().putInt(KEY_INTERVAL_HOURS, value.coerceIn(1, 6)).apply()

    var quietHoursEnabled: Boolean
        get() = prefs.getBoolean(KEY_QUIET_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_QUIET_ENABLED, value).apply()

    /** Минуты от начала суток (0..1439). */
    var quietStartMinutes: Int
        get() = prefs.getInt(KEY_QUIET_START, DEFAULT_QUIET_START).coerceIn(0, 1439)
        set(value) = prefs.edit().putInt(KEY_QUIET_START, value.coerceIn(0, 1439)).apply()

    var quietEndMinutes: Int
        get() = prefs.getInt(KEY_QUIET_END, DEFAULT_QUIET_END).coerceIn(0, 1439)
        set(value) = prefs.edit().putInt(KEY_QUIET_END, value.coerceIn(0, 1439)).apply()

    fun isStoreNotificationsEnabled(store: StoreId): Boolean =
        prefs.getBoolean(storeKey(store), true)

    fun setStoreNotificationsEnabled(store: StoreId, enabled: Boolean) {
        prefs.edit().putBoolean(storeKey(store), enabled).apply()
    }

    fun storeNotificationsSnapshot(): Map<StoreId, Boolean> =
        StoreId.entries.associateWith { isStoreNotificationsEnabled(it) }

    fun resetFreebieBaseline() {
        prefs.edit()
            .putBoolean(SEEDED_FREEBIES_EPIC, false)
            .putBoolean(SEEDED_FREEBIES_STEAM, false)
            .putBoolean(SEEDED_FREEBIES_GOG, false)
            .putBoolean(SEEDED_FREEBIES_PRIME, false)
            .remove(SEEN_FREEBIES_EPIC)
            .remove(SEEN_FREEBIES_STEAM)
            .remove(SEEN_FREEBIES_GOG)
            .remove(SEEN_FREEBIES_PRIME)
            .apply()
    }

    fun resetDiscountBaseline() {
        prefs.edit()
            .putBoolean(SEEDED_DISCOUNTS_EPIC, false)
            .putBoolean(SEEDED_DISCOUNTS_STEAM, false)
            .putBoolean(SEEDED_DISCOUNTS_GOG, false)
            .putBoolean(SEEDED_DISCOUNTS_HUMBLE, false)
            .remove(SEEN_DISCOUNTS_EPIC)
            .remove(SEEN_DISCOUNTS_STEAM)
            .remove(SEEN_DISCOUNTS_GOG)
            .remove(SEEN_DISCOUNTS_HUMBLE)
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

    fun isQuietNow(nowMillis: Long = System.currentTimeMillis()): Boolean =
        quietHoursEnabled && isInQuietRange(nowMillis)

    private fun isInQuietRange(nowMillis: Long): Boolean {
        val start = quietStartMinutes
        val end = quietEndMinutes
        if (start == end) return false
        val minute = minuteOfDay(nowMillis)
        return if (start < end) {
            minute in start until end
        } else {
            minute >= start || minute < end
        }
    }

    /** Ближайший момент после [fromMillis], когда тихие часы уже закончились. */
    fun nextAllowedMillis(fromMillis: Long): Long {
        if (!isQuietNow(fromMillis)) return fromMillis
        val zone = ZoneId.systemDefault()
        val from = Instant.ofEpochMilli(fromMillis).atZone(zone)
        val end = quietEndMinutes
        var candidate = from.toLocalDate().atStartOfDay(zone).withHour(end / 60).withMinute(end % 60)
        if (!candidate.isAfter(from)) candidate = candidate.plusDays(1)
        return candidate.toInstant().toEpochMilli()
    }

    private fun minuteOfDay(millis: Long): Int {
        val time = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime()
        return time.hour * 60 + time.minute
    }

    var scheduledReminderWorkName: String?
        get() = prefs.getString(KEY_REMINDER_WORK_NAME, null)
        set(value) {
            prefs.edit().apply {
                if (value == null) remove(KEY_REMINDER_WORK_NAME) else putString(KEY_REMINDER_WORK_NAME, value)
            }.apply()
        }

    var scheduledReminderAtMillis: Long
        get() = prefs.getLong(KEY_REMINDER_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_REMINDER_AT, value).apply()

    private fun storeKey(store: StoreId): String = "notify_store_${store.key}"

    companion object {
        val ALLOWED_INTERVALS = listOf(1, 3, 6)
        const val DEFAULT_INTERVAL_HOURS = 3
        const val DEFAULT_QUIET_START = 23 * 60
        const val DEFAULT_QUIET_END = 8 * 60

        const val SEEN_FREEBIES_EPIC = "seen_freebies_epic"
        const val SEEN_FREEBIES_STEAM = "seen_freebies_steam"
        const val SEEN_FREEBIES_GOG = "seen_freebies_gog"
        const val SEEN_FREEBIES_PRIME = "seen_freebies_prime"
        const val SEEN_DISCOUNTS_EPIC = "seen_discounts_epic"
        const val SEEN_DISCOUNTS_STEAM = "seen_discounts_steam"
        const val SEEN_DISCOUNTS_GOG = "seen_discounts_gog"
        const val SEEN_DISCOUNTS_HUMBLE = "seen_discounts_humble"
        const val SEEDED_FREEBIES_EPIC = "seeded_freebies_epic"
        const val SEEDED_FREEBIES_STEAM = "seeded_freebies_steam"
        const val SEEDED_FREEBIES_GOG = "seeded_freebies_gog"
        const val SEEDED_FREEBIES_PRIME = "seeded_freebies_prime"
        const val SEEDED_DISCOUNTS_EPIC = "seeded_discounts_epic"
        const val SEEDED_DISCOUNTS_STEAM = "seeded_discounts_steam"
        const val SEEDED_DISCOUNTS_GOG = "seeded_discounts_gog"
        const val SEEDED_DISCOUNTS_HUMBLE = "seeded_discounts_humble"

        const val REMINDED_ENDINGS = "reminded_endings"

        const val PREFS_NAME = "egs_settings"
        const val KEY_LANGUAGE = "language"
        const val LANGUAGE_SYSTEM = "system"
        const val LANGUAGE_ENGLISH = "en"
        const val LANGUAGE_RUSSIAN = "ru"
        private const val KEY_FREEBIES_ENABLED = "notify_freebies"
        private const val KEY_DISCOUNTS_ENABLED = "notify_discounts"
        private const val KEY_REGION_OVERRIDE = "region_override"
        private const val KEY_CURRENCY_OVERRIDE = "currency_override"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_ICON_VARIANT = "icon_variant"
        private const val KEY_COMPACT_MODE = "compact_mode"
        private const val KEY_INTERVAL_HOURS = "check_interval_hours"
        private const val KEY_QUIET_ENABLED = "quiet_hours_enabled"
        private const val KEY_QUIET_START = "quiet_hours_start"
        private const val KEY_QUIET_END = "quiet_hours_end"
        private const val KEY_REMINDER_WORK_NAME = "scheduled_reminder_work_name"
        private const val KEY_REMINDER_AT = "scheduled_reminder_at"
    }
}
