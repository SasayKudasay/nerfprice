package dev.ars.egsfreebies

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.ArrayRes
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import dev.ars.egsfreebies.data.SettingsStore
import java.util.Locale

object Loc {
    @Volatile
    private var cachedLanguage: String? = null

    @Volatile
    private var cachedResources: Resources? = null

    private fun appContext(): Context = NerfPriceApp.appContext

    private fun selectedLanguage(): String? {
        val raw = appContext()
            .getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(SettingsStore.KEY_LANGUAGE, SettingsStore.LANGUAGE_SYSTEM)
        return when (raw) {
            SettingsStore.LANGUAGE_RUSSIAN -> "ru"
            SettingsStore.LANGUAGE_ENGLISH -> "en"
            else -> null
        }
    }

    val language: String
        get() = selectedLanguage() ?: appContext().resources.configuration.locales[0].language

    val isRussian: Boolean
        get() = language == "ru"

    val apiLocale: String
        get() = if (isRussian) "ru-RU" else "en-US"

    val steamLanguage: String
        get() = if (isRussian) "russian" else "english"

    val acceptLanguage: String
        get() = if (isRussian) "ru-RU,ru;q=0.9,en;q=0.8" else "en-US,en;q=0.9"

    val priceLocale: Locale
        get() = if (isRussian) Locale.forLanguageTag("ru-RU") else Locale.US

    private fun resources(): Resources {
        val lang = selectedLanguage() ?: return appContext().resources
        cachedResources?.let { if (cachedLanguage == lang) return it }
        synchronized(this) {
            cachedResources?.let { if (cachedLanguage == lang) return it }
            val config = Configuration(appContext().resources.configuration)
            config.setLocale(Locale.forLanguageTag(lang))
            val res = appContext().createConfigurationContext(config).resources
            cachedLanguage = lang
            cachedResources = res
        }
        return cachedResources ?: appContext().resources
    }

    fun refresh() {
        synchronized(this) {
            cachedLanguage = null
            cachedResources = null
        }
    }

    /** Контекст для Activity: подменяет локаль, если в настройках выбран язык вручную. */
    fun wrapContext(base: Context): Context {
        val lang = selectedLanguage() ?: return base
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(lang))
        return base.createConfigurationContext(config)
    }

    fun s(@StringRes id: Int): String = resources().getString(id)

    fun s(@StringRes id: Int, vararg args: Any): String = resources().getString(id, *args)

    fun array(@ArrayRes id: Int): Array<String> = resources().getStringArray(id)

    fun qty(@PluralsRes id: Int, count: Int, vararg args: Any): String =
        resources().getQuantityString(id, count, count, *args)
}
