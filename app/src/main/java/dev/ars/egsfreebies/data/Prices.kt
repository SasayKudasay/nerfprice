package dev.ars.egsfreebies.data

import android.content.Context
import android.util.Log
import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Request
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Курсы валют с публичного open.er-api.com (база — USD). Курсы кешируются
 * в SharedPreferences; при ошибке сети используются последние сохранённые.
 */
object ExchangeRates {
    private const val API_URL = "https://open.er-api.com/v6/latest/USD"
    private const val PREFS_NAME = "nerfprice_exchange_rates"
    private const val KEY_RATES = "rates_json"
    private const val KEY_FETCHED_AT = "fetched_at"
    private const val TTL_MS = 12L * 60L * 60L * 1000L

    private val mutex = Mutex()
    private val client = Http.client.newBuilder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .callTimeout(11, TimeUnit.SECONDS)
        .build()

    private data class CachedRates(val rates: Map<String, Double>, val fetchedAt: Long)

    @Volatile
    private var memory: CachedRates? = null

    suspend fun load(context: Context, forceRefresh: Boolean = false): Map<String, Double>? {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()

        fun isFresh(cached: CachedRates?): Boolean =
            cached != null && cached.rates.isNotEmpty() && now - cached.fetchedAt in 0..TTL_MS

        val inMemory = memory
        if (!forceRefresh && isFresh(inMemory)) return inMemory?.rates

        val persisted = readCache(prefs)
        if (!forceRefresh && isFresh(persisted)) {
            memory = persisted
            return persisted?.rates
        }

        return mutex.withLock {
            val current = memory
            if (!forceRefresh && isFresh(current)) return@withLock current?.rates
            val fallback = current ?: persisted ?: readCache(prefs)
            try {
                val request = Request.Builder()
                    .url(API_URL)
                    .header("User-Agent", Http.USER_AGENT)
                    .header("Accept", "application/json")
                    .build()
                val payload = JSONObject(Http.execute(client, request))
                if (payload.stringOrNull("result") != "success") {
                    throw ApiException(Loc.s(R.string.prices_error_service))
                }
                val ratesObject = payload.optJSONObject("rates")
                    ?: throw ApiException(Loc.s(R.string.prices_error_format))
                val rates = LinkedHashMap<String, Double>()
                rates["USD"] = 1.0
                val keys = ratesObject.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = ratesObject.optDouble(key, Double.NaN)
                    if (!value.isNaN() && value > 0.0) {
                        rates[key.uppercase(Locale.ROOT)] = value
                    }
                }
                if (rates.size < 2) throw ApiException(Loc.s(R.string.prices_error_empty))
                val fetchedAt = System.currentTimeMillis()
                memory = CachedRates(rates, fetchedAt)
                val json = JSONObject().apply {
                    for ((code, value) in rates) put(code, value)
                }.toString()
                prefs.edit()
                    .putString(KEY_RATES, json)
                    .putLong(KEY_FETCHED_AT, fetchedAt)
                    .apply()
                rates
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("EgsFreebies", Loc.s(R.string.prices_log_load_failed), e)
                fallback?.rates?.takeIf { it.isNotEmpty() }
            }
        }
    }

    private fun readCache(prefs: android.content.SharedPreferences): CachedRates? {
        val raw = prefs.getString(KEY_RATES, null) ?: return null
        val fetchedAt = prefs.getLong(KEY_FETCHED_AT, 0L)
        return try {
            val json = JSONObject(raw)
            val rates = LinkedHashMap<String, Double>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = json.optDouble(key, Double.NaN)
                if (!value.isNaN() && value > 0.0) {
                    rates[key.uppercase(Locale.ROOT)] = value
                }
            }
            if (rates.isEmpty()) null else CachedRates(rates, fetchedAt)
        } catch (_: Exception) {
            null
        }
    }
}

/** Пересчёт цен в выбранную пользователем валюту по курсам. */
object PriceConverter {
    fun convertSnapshot(
        snapshot: StoreSnapshot,
        targetCurrency: String?,
        rates: Map<String, Double>?,
    ): StoreSnapshot {
        val target = normalizeTarget(targetCurrency) ?: return snapshot
        if (rates == null || rates[target] == null) return snapshot
        return snapshot.copy(
            epicDiscounts = convertDeals(snapshot.epicDiscounts, target, rates),
            steamFree = convertDeals(snapshot.steamFree, target, rates),
            steamDiscounts = convertDeals(snapshot.steamDiscounts, target, rates),
            gogFree = convertDeals(snapshot.gogFree, target, rates),
            gogDiscounts = convertDeals(snapshot.gogDiscounts, target, rates),
            humbleDiscounts = convertDeals(snapshot.humbleDiscounts, target, rates),
        )
    }

    fun normalizeTarget(code: String?): String? =
        code?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.length == 3 && it.all { ch -> ch in 'A'..'Z' } }

    fun convertDeals(deals: List<Deal>, target: String, rates: Map<String, Double>): List<Deal> =
        deals.map { convertDeal(it, target, rates) }

    fun convertDeal(deal: Deal, target: String, rates: Map<String, Double>): Deal {
        val source = deal.priceCurrency.trim().uppercase(Locale.ROOT)
        if (source.isEmpty() || source == target) return deal
        val sourceRate = rates[source] ?: return deal
        val targetRate = rates[target] ?: return deal
        val factor = targetRate / sourceRate
        val finalAmount = deal.finalAmount
        val originalAmount = deal.originalAmount ?: run {
            if (finalAmount != null && deal.discountPercent in 1..99) {
                finalAmount / (1.0 - deal.discountPercent / 100.0)
            } else {
                null
            }
        }

        if (deal.isFree) {
            val originalPrice = if (originalAmount != null && originalAmount > 0.0) {
                approx(formatAmount(originalAmount * factor, target))
            } else {
                deal.originalPrice
            }
            return deal.copy(
                originalPrice = originalPrice,
                originalAmount = originalAmount?.let { it * factor },
                priceCurrency = target,
                isConverted = true,
            )
        }

        if (finalAmount == null) return deal
        val convertedFinal = approx(formatAmount(finalAmount * factor, target))
        val convertedOriginal = if (originalAmount != null && originalAmount > 0.0) {
            approx(formatAmount(originalAmount * factor, target))
        } else {
            deal.originalPrice
        }
        return deal.copy(
            originalPrice = convertedOriginal,
            finalPrice = convertedFinal,
            originalAmount = originalAmount?.let { it * factor },
            finalAmount = finalAmount * factor,
            priceCurrency = target,
            isConverted = true,
        )
    }

    fun formatAmount(amount: Double, currency: String): String {
        val code = currency.uppercase(Locale.ROOT)
        val decimals = if (Currencies.isZeroDecimalDisplay(code)) 0 else 2
        if (!Loc.isRussian) {
            return try {
                val format = NumberFormat.getCurrencyInstance(Locale.US).apply {
                    this.currency = Currency.getInstance(code)
                    minimumFractionDigits = decimals
                    maximumFractionDigits = decimals
                }
                format.format(amount)
            } catch (_: IllegalArgumentException) {
                val format = NumberFormat.getNumberInstance(Locale.US).apply {
                    minimumFractionDigits = decimals
                    maximumFractionDigits = decimals
                    isGroupingUsed = true
                }
                "${format.format(amount)} ${Currencies.symbolFor(code)}"
            }
        }
        val format = NumberFormat.getNumberInstance(Loc.priceLocale).apply {
            minimumFractionDigits = decimals
            maximumFractionDigits = decimals
            isGroupingUsed = true
        }
        return "${format.format(amount)} ${Currencies.symbolFor(code)}"
    }

    private fun approx(text: String): String =
        if (text.startsWith("≈")) text else "≈ $text"
}
