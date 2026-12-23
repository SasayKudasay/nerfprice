package dev.ars.egsfreebies.data

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit

data class RegionOption(
    val countryCode: String,
    val name: String,
    val epicCurrencyCode: String,
    val steamCurrencyCode: String,
    val gogCurrencyCode: String?,
) {
    val currencySummary: String
        get() = buildString {
            append("Epic ").append(epicCurrencyCode)
            append(" · Steam ").append(steamCurrencyCode)
            append(" · GOG ").append(gogCurrencyCode ?: "USD")
        }
}

/** Итоговый регион, с которым запрашиваются цены магазинов. */
data class RegionSelection(
    val countryCode: String,
    val name: String,
    val isAuto: Boolean,
    /** Локальная валюта, которую принимает каталог GOG; null — не передавать валюту. */
    val gogCurrencyCode: String?,
) {
    val displayName: String
        get() = if (isAuto) "Авто (по IP): $name" else name
}

object Regions {
    /**
     * Регион задаёт страну для запросов цен. Валюта отображения выбирается
     * отдельно в настройках; ниже — фактические локальные валюты магазинов,
     * которые они возвращают для этой страны.
     */
    val options: List<RegionOption> = listOf(
        RegionOption("US", "США", "USD", "USD", "USD"),
        RegionOption("UZ", "Узбекистан", "USD", "USD", "USD"),
        RegionOption("KZ", "Казахстан", "KZT", "KZT", "USD"),
        RegionOption("RU", "Россия", "RUB", "RUB", "USD"),
        RegionOption("UA", "Украина", "UAH", "UAH", "USD"),
        RegionOption("TR", "Турция", "TRY", "USD", "USD"),
        RegionOption("IN", "Индия", "INR", "INR", "USD"),
        RegionOption("DE", "Германия", "EUR", "EUR", "EUR"),
        RegionOption("FR", "Франция", "EUR", "EUR", "EUR"),
        RegionOption("ES", "Испания", "EUR", "EUR", "EUR"),
        RegionOption("IT", "Италия", "EUR", "EUR", "EUR"),
        RegionOption("GB", "Великобритания", "GBP", "GBP", "GBP"),
        RegionOption("PL", "Польша", "PLN", "PLN", "PLN"),
        RegionOption("CZ", "Чехия", "CZK", "EUR", "CZK"),
        RegionOption("CH", "Швейцария", "CHF", "CHF", "CHF"),
        RegionOption("NO", "Норвегия", "NOK", "NOK", "NOK"),
        RegionOption("SE", "Швеция", "SEK", "EUR", "SEK"),
        RegionOption("DK", "Дания", "DKK", "EUR", "DKK"),
        RegionOption("HU", "Венгрия", "HUF", "EUR", "HUF"),
        RegionOption("RO", "Румыния", "RON", "EUR", "RON"),
        RegionOption("BR", "Бразилия", "BRL", "BRL", "BRL"),
        RegionOption("MX", "Мексика", "MXN", "MXN", "MXN"),
        RegionOption("CA", "Канада", "CAD", "CAD", "CAD"),
        RegionOption("AU", "Австралия", "AUD", "AUD", "AUD"),
        RegionOption("NZ", "Новая Зеландия", "NZD", "NZD", "NZD"),
        RegionOption("JP", "Япония", "JPY", "JPY", "JPY"),
        RegionOption("KR", "Южная Корея", "KRW", "KRW", "KRW"),
        RegionOption("CN", "Китай", "CNY", "CNY", "CNY"),
        RegionOption("SG", "Сингапур", "SGD", "SGD", "SGD"),
        // Для Гонконга каталог GOG не отдаёт цены в HKD и возвращает USD.
        RegionOption("HK", "Гонконг", "HKD", "HKD", "USD"),
    )

    fun find(countryCode: String): RegionOption? =
        options.firstOrNull { it.countryCode.equals(countryCode, ignoreCase = true) }

    fun nameFor(countryCode: String): String =
        find(countryCode)?.name ?: countryCode.uppercase(Locale.ROOT)

    fun epicCurrencyFor(countryCode: String): String =
        find(countryCode)?.epicCurrencyCode ?: "USD"

    fun steamCurrencyFor(countryCode: String): String? =
        find(countryCode)?.steamCurrencyCode

    fun gogCurrencyFor(countryCode: String): String? =
        find(countryCode)?.gogCurrencyCode

    fun currencySummaryFor(countryCode: String): String =
        find(countryCode)?.currencySummary ?: when (countryCode.uppercase(Locale.ROOT)) {
            "US" -> "Epic USD · Steam USD · GOG USD"
            else -> "Epic USD · Steam ? · GOG USD"
        }
}

/**
 * Регион магазинов определяется по IP, чтобы цены совпадали с локальными
 * версиями Epic Games Store, Steam и GOG. Пользователь может переопределить
 * регион в настройках — тогда сетевой запрос к Cloudflare не нужен.
 */
internal object StoreRegion {
    private val mutex = Mutex()

    @Volatile
    private var cached: String? = null

    private val client = Http.client.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.SECONDS)
        .build()

    suspend fun resolve(override: String?): RegionSelection {
        if (override != null) {
            val code = override.uppercase(Locale.ROOT)
            return selection(code, isAuto = false)
        }
        val code = autoCountryCode()
        return selection(code, isAuto = true)
    }

    private fun selection(code: String, isAuto: Boolean): RegionSelection =
        RegionSelection(
            countryCode = code,
            name = Regions.nameFor(code),
            isAuto = isAuto,
            gogCurrencyCode = Regions.gogCurrencyFor(code),
        )

    suspend fun autoCountryCode(): String {
        cached?.let { return it }
        return mutex.withLock {
            cached?.let { return@withLock it }
            val detected = detect()
            cached = detected
            detected
        }
    }

    private suspend fun detect(): String = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("https://www.cloudflare.com/cdn-cgi/trace")
                .header("User-Agent", Http.USER_AGENT)
                .header("Accept", "text/plain")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext FALLBACK
                val code = response.body?.string().orEmpty()
                    .lineSequence()
                    .firstOrNull { it.startsWith("loc=") }
                    ?.substringAfter("loc=")
                    ?.trim()
                    ?.uppercase(Locale.ROOT)
                if (
                    code != null &&
                    code.length == 2 &&
                    code.all { it in 'A'..'Z' } &&
                    code != "XX"
                ) {
                    code
                } else {
                    FALLBACK
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("EgsFreebies", "Не удалось определить регион магазинов", e)
            FALLBACK
        }
    }

    private const val FALLBACK = "US"
}
