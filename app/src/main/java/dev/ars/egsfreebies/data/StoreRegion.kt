package dev.ars.egsfreebies.data

import android.util.Log
import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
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
        get() = if (isAuto) Loc.s(R.string.region_auto_ip_name, name) else name
}

object Regions {
    /**
     * Регион задаёт страну для запросов цен. Валюта отображения выбирается
     * отдельно в настройках; ниже — фактические локальные валюты магазинов,
     * которые они возвращают для этой страны.
     */
    val options: List<RegionOption>
        get() = listOf(
            RegionOption("US", Loc.s(R.string.region_us), "USD", "USD", "USD"),
            RegionOption("UZ", Loc.s(R.string.region_uz), "USD", "USD", "USD"),
            RegionOption("KZ", Loc.s(R.string.region_kz), "KZT", "KZT", "USD"),
            RegionOption("RU", Loc.s(R.string.region_ru), "RUB", "RUB", "USD"),
            RegionOption("UA", Loc.s(R.string.region_ua), "UAH", "UAH", "USD"),
            RegionOption("TR", Loc.s(R.string.region_tr), "TRY", "USD", "USD"),
            RegionOption("IN", Loc.s(R.string.region_in), "INR", "INR", "USD"),
            RegionOption("DE", Loc.s(R.string.region_de), "EUR", "EUR", "EUR"),
            RegionOption("FR", Loc.s(R.string.region_fr), "EUR", "EUR", "EUR"),
            RegionOption("ES", Loc.s(R.string.region_es), "EUR", "EUR", "EUR"),
            RegionOption("IT", Loc.s(R.string.region_it), "EUR", "EUR", "EUR"),
            RegionOption("GB", Loc.s(R.string.region_gb), "GBP", "GBP", "GBP"),
            RegionOption("PL", Loc.s(R.string.region_pl), "PLN", "PLN", "PLN"),
            RegionOption("CZ", Loc.s(R.string.region_cz), "CZK", "EUR", "CZK"),
            RegionOption("CH", Loc.s(R.string.region_ch), "CHF", "CHF", "CHF"),
            RegionOption("NO", Loc.s(R.string.region_no), "NOK", "NOK", "NOK"),
            RegionOption("SE", Loc.s(R.string.region_se), "SEK", "EUR", "SEK"),
            RegionOption("DK", Loc.s(R.string.region_dk), "DKK", "EUR", "DKK"),
            RegionOption("HU", Loc.s(R.string.region_hu), "HUF", "EUR", "HUF"),
            RegionOption("RO", Loc.s(R.string.region_ro), "RON", "EUR", "RON"),
            RegionOption("BR", Loc.s(R.string.region_br), "BRL", "BRL", "BRL"),
            RegionOption("MX", Loc.s(R.string.region_mx), "MXN", "MXN", "MXN"),
            RegionOption("CA", Loc.s(R.string.region_ca), "CAD", "CAD", "CAD"),
            RegionOption("AU", Loc.s(R.string.region_au), "AUD", "AUD", "AUD"),
            RegionOption("NZ", Loc.s(R.string.region_nz), "NZD", "NZD", "NZD"),
            RegionOption("JP", Loc.s(R.string.region_jp), "JPY", "JPY", "JPY"),
            RegionOption("KR", Loc.s(R.string.region_kr), "KRW", "KRW", "KRW"),
            RegionOption("CN", Loc.s(R.string.region_cn), "CNY", "CNY", "CNY"),
            RegionOption("SG", Loc.s(R.string.region_sg), "SGD", "SGD", "SGD"),
            // Для Гонконга каталог GOG не отдаёт цены в HKD и возвращает USD.
            RegionOption("HK", Loc.s(R.string.region_hk), "HKD", "HKD", "USD"),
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
            Log.w("EgsFreebies", "Failed to detect store region", e)
            FALLBACK
        }
    }

    private const val FALLBACK = "US"
}
