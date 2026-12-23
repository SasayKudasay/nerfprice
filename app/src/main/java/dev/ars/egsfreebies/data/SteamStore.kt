package dev.ars.egsfreebies.data

import android.text.Html
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale

internal object SteamStore {
    private const val SEARCH_URL = "https://store.steampowered.com/search/results/"
    private const val LANGUAGE = "russian"
    private const val STEAM_FREE_LIMIT = 50
    private const val STEAM_DISCOUNT_LIMIT = 30

    private val ROW_RE = Regex(
        """<a[^>]+class="[^"]*search_result_row[^"]*"[^>]*>.*?</a>""",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val APPID_RE = Regex("data-ds-appid=\"(\\d+)\"")
    private val TITLE_RE = Regex("<span class=\"title\">(.*?)</span>", RegexOption.DOT_MATCHES_ALL)
    private val IMAGE_RE = Regex("<img src=\"([^\"]+)\"")
    private val DISCOUNT_RE = Regex("data-discount=\"(\\d+)\"")
    private val FINAL_CENTS_RE = Regex("data-price-final=\"(\\d+)\"")
    private val ORIGINAL_PRICE_RE = Regex("class=\"discount_original_price\">(.*?)</div>", RegexOption.DOT_MATCHES_ALL)
    private val FINAL_PRICE_RE = Regex("class=\"discount_final_price\">(.*?)</div>", RegexOption.DOT_MATCHES_ALL)

    private val TAGS = Regex("<[^>]+>")
    private val SPACES = Regex("\\s+")

    suspend fun fetchFree(country: String): List<Deal> = search(
        country = country,
        extra = mapOf("start" to "0", "count" to STEAM_FREE_LIMIT.toString(), "maxprice" to "free", "specials" to "1"),
        freeOnly = true,
    )

    suspend fun fetchDiscounts(country: String): List<Deal> = search(
        country = country,
        extra = mapOf("start" to "0", "count" to STEAM_DISCOUNT_LIMIT.toString(), "specials" to "1"),
        freeOnly = false,
    )

    private suspend fun search(
        country: String,
        extra: Map<String, String>,
        freeOnly: Boolean,
    ): List<Deal> = Http.withRetry {
        val cc = country.lowercase(Locale.ROOT)
        val request = Request.Builder()
            .url(buildUrl(extra, cc))
            .header("User-Agent", Http.USER_AGENT)
            .header("Accept", "application/json, text/javascript, */*; q=0.01")
            .header("Accept-Language", "ru-RU,ru;q=0.9,en;q=0.8")
            .build()
        val payload = JSONObject(Http.execute(request))
        val html = payload.stringOrNull("results_html")
            ?: throw ApiException("Неожиданный формат ответа Steam")
        val seen = HashSet<String>()
        val result = ArrayList<Deal>()
        for (item in parseRows(html, country = country)) {
            if (item.isFree != freeOnly || !seen.add(item.id)) continue
            result.add(item)
            if (!freeOnly && result.size >= STEAM_DISCOUNT_LIMIT) break
        }
        result
    }

    private fun buildUrl(extra: Map<String, String>, country: String): HttpUrl {
        val builder = SEARCH_URL.toHttpUrl().newBuilder()
            .addQueryParameter("query", "")
            .addQueryParameter("infinite", "1")
            .addQueryParameter("cc", country)
            .addQueryParameter("l", LANGUAGE)
            .addQueryParameter("category1", "998")
        for ((key, value) in extra) builder.addQueryParameter(key, value)
        return builder.build()
    }

    internal fun parseRows(
        resultsHtml: String,
        fallbackPrice: String = "",
        country: String = "",
    ): List<Deal> {
        val regionCurrency = Regions.steamCurrencyFor(country)
        val items = ArrayList<Deal>()
        for (match in ROW_RE.findAll(resultsHtml)) {
            val row = match.value
            val appId = APPID_RE.find(row)?.groupValues?.get(1) ?: continue
            val rawTitle = TITLE_RE.find(row)?.groupValues?.get(1) ?: continue
            val rawImage = IMAGE_RE.find(row)?.groupValues?.get(1) ?: continue
            val discount = DISCOUNT_RE.find(row)?.groupValues?.get(1)?.toIntOrNull() ?: continue
            val finalCents = FINAL_CENTS_RE.find(row)?.groupValues?.get(1)?.toLongOrNull() ?: continue
            val title = cleanHtmlText(rawTitle)
            if (title.isEmpty() || discount <= 0) continue
            val originalPrice = ORIGINAL_PRICE_RE.find(row)?.groupValues?.get(1)?.let(::cleanHtmlText).orEmpty()
            val finalPrice = FINAL_PRICE_RE.find(row)?.groupValues?.get(1)?.let(::cleanHtmlText)
                ?.takeIf { it.isNotEmpty() }
                ?: fallbackPrice
            val isFree = discount >= 100 && finalCents == 0L
            val currency = regionCurrency
                ?: Currencies.inferFromPriceText("$finalPrice $originalPrice")
            val originalAmount = currency?.let { parseAmount(originalPrice, it) }
            val headerImage = "https://shared.fastly.steamstatic.com/store_item_assets/steam/apps/$appId/header.jpg"
            items.add(
                Deal(
                    store = StoreId.STEAM,
                    id = appId,
                    title = title,
                    url = "https://store.steampowered.com/app/$appId/",
                    imageUrl = headerImage,
                    fallbackImageUrl = decodeEntities(rawImage),
                    imageAspectRatio = 460f / 215f,
                    discountPercent = minOf(discount, 100),
                    originalPrice = originalPrice,
                    finalPrice = if (isFree) "Бесплатно" else finalPrice,
                    originalAmount = originalAmount,
                    finalAmount = if (isFree) 0.0 else finalCents / 100.0,
                    priceCurrency = currency.orEmpty(),
                    isFree = isFree,
                ),
            )
        }
        return items
    }

    /** Разбирает локализованную строку цены Steam (пробелы, запятые/точки, символы валют). */
    internal fun parseAmount(text: String, currencyCode: String): Double? {
        if (text.isBlank()) return null
        val cleaned = text.replace('\u00A0', ' ').replace('\u202F', ' ')
        val numeric = buildString {
            for (ch in cleaned) {
                if (ch.isDigit() || ch == ',' || ch == '.' || ch == ' ') append(ch)
            }
        }.trim()
        if (numeric.none { it.isDigit() }) return null
        val normalized = numeric.replace(" ", "")
        if (Currencies.isZeroDecimalDisplay(currencyCode)) {
            return normalized.filter { it.isDigit() }.toDoubleOrNull()
        }
        val lastSeparator = maxOf(normalized.lastIndexOf(','), normalized.lastIndexOf('.'))
        val fractionalDigits = if (lastSeparator >= 0) normalized.length - lastSeparator - 1 else -1
        val hasDecimal = lastSeparator >= 0 &&
            fractionalDigits in 1..2 &&
            normalized.substring(lastSeparator + 1).all { it.isDigit() }
        val integerDigits: String
        val fractionDigits: String
        if (hasDecimal) {
            integerDigits = normalized.substring(0, lastSeparator).filter { it.isDigit() }
            fractionDigits = normalized.substring(lastSeparator + 1).filter { it.isDigit() }
        } else {
            integerDigits = normalized.filter { it.isDigit() }
            fractionDigits = ""
        }
        val combined = buildString {
            append(integerDigits.ifEmpty { "0" })
            if (fractionDigits.isNotEmpty()) {
                append('.')
                append(fractionDigits)
            }
        }
        return combined.toDoubleOrNull()
    }

    private fun cleanHtmlText(value: String): String {
        val withoutTags = TAGS.replace(value, " ")
        val decoded = decodeEntities(withoutTags)
        return SPACES.replace(decoded, " ").trim()
    }

    private fun decodeEntities(value: String): String {
        val decoded = Html.fromHtml(value, Html.FROM_HTML_MODE_LEGACY).toString()
        return decoded.replace('\u00A0', ' ').replace('\u202F', ' ').trim()
    }
}
