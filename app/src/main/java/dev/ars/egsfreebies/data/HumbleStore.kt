package dev.ars.egsfreebies.data

import android.text.Html
import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
import okhttp3.Request
import java.net.URLDecoder
import java.util.Locale

/**
 * Витрина Humble Bundle не имеет стабильного публичного API, поэтому читаем
 * HTML страницы скидок (Next.js). Цены на витрине магазина указаны в его
 * валюте (обычно USD) и не зависят от ручного выбора региона.
 */
internal object HumbleStore {
    private const val STORE_URL = "https://www.humblebundle.com/store/search?sort=discount&page=1&hmb_source=store"
    private const val DISCOUNT_LIMIT = 30

    private val LINK_RE = Regex("href=\"(/store/[^\"?#]+)\"")
    private val DISCOUNT_RE = Regex("aria-label=\"-(\\d+)%, Discount Details\"")
    private val PRICE_RE = Regex("data-testid=\"product-price\"[^>]*?aria-label=\"View ([^\"]+)\"")
    private val NEXT_IMAGE_RE = Regex("/_next/image\\?url=([^&\"\\s]+)")
    private val DIRECT_IMAGE_RE = Regex("https://hb-prd\\.imgix\\.net/product-media/[^\"\\s&]+")
    private val NUMBER_RE = Regex("[0-9]+(?:[.,][0-9]+)?")
    private val SPACES = Regex("\\s+")

    suspend fun fetchDiscounts(): List<Deal> = Http.withRetry {
        val request = Request.Builder()
            .url(STORE_URL)
            .header("User-Agent", Http.BROWSER_USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", Loc.acceptLanguage)
            .build()
        val html = Http.execute(request)
        parseDiscounts(html)
    }

    internal fun parseDiscounts(html: String): List<Deal> {
        val chunks = html.split("data-testid=\"product-card\"").drop(1)
        if (chunks.isEmpty()) throw ApiException(Loc.s(R.string.store_error_humble_format))
        val seen = HashSet<String>()
        val deals = ArrayList<Deal>()
        for (chunk in chunks) {
            val discount = DISCOUNT_RE.find(chunk)?.groupValues?.get(1)?.toIntOrNull() ?: continue
            if (discount <= 0) continue
            val slug = LINK_RE.find(chunk)?.groupValues?.get(1)?.removePrefix("/store/")?.trim('/')
                ?: continue
            if (slug.isEmpty() || !seen.add(slug)) continue
            val rawLabel = PRICE_RE.find(chunk)?.groupValues?.get(1) ?: continue
            val label = cleanText(decodeHtml(rawLabel)).removePrefix("View ").trim()
            val comma = label.lastIndexOf(',')
            if (comma <= 0) continue
            val title = label.substring(0, comma).trim()
            val priceText = label.substring(comma + 1).trim()
            if (title.isEmpty() || priceText.isEmpty()) continue
            val final = parseAmount(priceText)
            val currency = Currencies.inferFromPriceText(priceText) ?: "USD"
            val image = extractImage(chunk)
            deals.add(
                Deal(
                    store = StoreId.HUMBLE,
                    id = slug,
                    title = title,
                    url = "https://www.humblebundle.com/store/$slug",
                    imageUrl = image,
                    imageAspectRatio = 16f / 9f,
                    discountPercent = discount.coerceIn(1, 100),
                    originalPrice = "",
                    finalPrice = priceText,
                    finalAmount = final,
                    priceCurrency = currency,
                ),
            )
        }
        return deals.sortedWith(
            compareBy<Deal> { -it.discountPercent }.thenBy { it.title.lowercase(Locale.ROOT) },
        ).take(DISCOUNT_LIMIT)
    }

    private fun extractImage(chunk: String): String {
        NEXT_IMAGE_RE.find(chunk)?.groupValues?.get(1)?.let { encoded ->
            try {
                val decoded = URLDecoder.decode(encoded.replace("+", "%2B"), "UTF-8")
                if (decoded.startsWith("https://")) return decoded
            } catch (_: Exception) {
                // Попробуем найти прямой URL ниже.
            }
        }
        return DIRECT_IMAGE_RE.find(chunk)?.value.orEmpty()
    }

    private fun parseAmount(priceText: String): Double? {
        val match = NUMBER_RE.find(priceText)?.value ?: return null
        val normalized = if (match.count { it == ',' } == 1 && !match.contains('.')) {
            match.replace(',', '.')
        } else {
            match.replace(",", "")
        }
        return normalized.toDoubleOrNull()
    }

    private fun decodeHtml(value: String): String =
        Html.fromHtml(value, Html.FROM_HTML_MODE_LEGACY).toString()

    private fun cleanText(value: String): String =
        SPACES.replace(value.replace('\u00A0', ' ').replace('\u202F', ' '), " ").trim()
}
