package dev.ars.egsfreebies.data

import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Публичный каталог GOG (catalog.gog.com) — без ключей и авторизации.
 * Цены и валюта зависят от выбранного региона.
 */
internal object GogStore {
    private const val CATALOG_URL = "https://catalog.gog.com/v1/catalog"
    private val LOCALE: String get() = Loc.apiLocale
    private const val FREE_CANDIDATES_LIMIT = 60
    private const val FREE_RESULT_LIMIT = 20

    private val NON_GAME_RE = Regex(
        "(?i)\\b(demo|prologue|playtest|benchmark|soundtrack|artbook|starter pack|upgrade|dlc|test)\\b|demo$",
    )

    suspend fun fetchDiscounts(region: RegionSelection, offset: Int = 0): DealsPage = Http.withRetry {
        val products = fetchProducts(
            region = region,
            params = mapOf(
                "limit" to DISCOUNT_PAGE_SIZE.toString(),
                "page" to (offset / DISCOUNT_PAGE_SIZE + 1).toString(),
                "order" to "desc:discount",
                "productType" to "in:game",
            ),
        )
        val seen = HashSet<String>()
        val deals = ArrayList<Deal>()
        for (product in products) {
            val price = product.optJSONObject("price") ?: continue
            val baseMoney = price.optJSONObject("baseMoney")
            val finalMoney = price.optJSONObject("finalMoney")
            val base = amount(baseMoney) ?: continue
            val final = amount(finalMoney) ?: continue
            if (base <= 0.0 || final <= 0.0 || final >= base) continue
            val currency = (finalMoney?.stringOrNull("currency") ?: baseMoney?.stringOrNull("currency"))
                .orEmpty()
                .trim()
                .uppercase(Locale.ROOT)
            val percent = ((1.0 - final / base) * 100.0).roundToInt().coerceIn(1, 100)
            if (percent < 1) continue
            val slug = product.string("slug").ifBlank { product.string("id") }
            if (slug.isEmpty() || !seen.add(slug)) continue
            val title = product.string("title").trim()
            if (title.isEmpty()) continue
            val horizontal = product.stringOrNull("coverHorizontal").orEmpty()
            val vertical = product.stringOrNull("coverVertical").orEmpty()
            deals.add(
                Deal(
                    store = StoreId.GOG,
                    id = slug,
                    title = title,
                    url = storeUrl(product, slug),
                    imageUrl = horizontal.ifBlank { vertical },
                    fallbackImageUrl = vertical,
                    imageAspectRatio = if (horizontal.isNotBlank()) 16f / 9f else 3f / 4f,
                    discountPercent = percent,
                    originalPrice = price.string("base").trim(),
                    finalPrice = price.string("final").trim(),
                    originalAmount = base,
                    finalAmount = final,
                    priceCurrency = currency,
                ),
            )
        }
        DealsPage(
            deals.sortedWith(
                compareBy<Deal> { -it.discountPercent }.thenBy { it.title.lowercase(Locale.ROOT) },
            ),
            products.size,
        )
    }

    suspend fun fetchFree(region: RegionSelection): List<Deal> = Http.withRetry {
        val products = fetchProducts(
            region = region,
            params = mapOf(
                "limit" to FREE_CANDIDATES_LIMIT.toString(),
                "order" to "desc:popularity",
                "productType" to "in:game",
                "price" to "between:0,0",
            ),
        )
        val seen = HashSet<String>()
        val candidates = ArrayList<Pair<Deal, Long>>()
        for (product in products) {
            val title = product.string("title").trim()
            if (title.isEmpty() || NON_GAME_RE.containsMatchIn(title)) continue
            val price = product.optJSONObject("price") ?: continue
            val final = amount(price.optJSONObject("finalMoney"))
            val base = amount(price.optJSONObject("baseMoney"))
            if (final != null && final > 0.0) continue
            if (base != null && base > 0.0) continue
            val slug = product.string("slug").ifBlank { product.string("id") }
            if (slug.isEmpty() || !seen.add(slug)) continue
            val horizontal = product.stringOrNull("coverHorizontal").orEmpty()
            val vertical = product.stringOrNull("coverVertical").orEmpty()
            val reviews = product.longOrNull("reviewsCount") ?: 0L
            candidates.add(
                Deal(
                    store = StoreId.GOG,
                    id = slug,
                    title = title,
                    url = storeUrl(product, slug),
                    imageUrl = horizontal.ifBlank { vertical },
                    fallbackImageUrl = vertical,
                    imageAspectRatio = if (horizontal.isNotBlank()) 16f / 9f else 3f / 4f,
                    discountPercent = 100,
                    originalPrice = "",
                    finalPrice = Loc.s(R.string.label_free),
                    finalAmount = 0.0,
                    priceCurrency = price.optJSONObject("finalMoney")?.stringOrNull("currency")
                        .orEmpty()
                        .trim()
                        .uppercase(Locale.ROOT),
                    isFree = true,
                ) to reviews,
            )
        }
        candidates.sortedWith(
            compareByDescending<Pair<Deal, Long>> { it.second }
                .thenBy { it.first.title.lowercase(Locale.ROOT) },
        ).map { it.first }.take(FREE_RESULT_LIMIT)
    }

    private suspend fun fetchProducts(
        region: RegionSelection,
        params: Map<String, String>,
    ): List<JSONObject> {
        val builder = CATALOG_URL.toHttpUrl().newBuilder()
            .addQueryParameter("countryCode", region.countryCode)
            .addQueryParameter("locale", LOCALE)
        // GOG принимает только локальную валюту региона; для неизвестных
        // регионов не передаём валюту, чтобы каталог сам выбрал USD.
        region.gogCurrencyCode?.takeIf { it.isNotBlank() }?.let { currency ->
            builder.addQueryParameter("currencyCode", currency)
        }
        for ((key, value) in params) builder.addQueryParameter(key, value)
        val request = Request.Builder()
            .url(builder.build())
            .header("User-Agent", Http.BROWSER_USER_AGENT)
            .header("Accept", "application/json")
            .build()
        val payload = JSONObject(Http.execute(request))
        val products = payload.optJSONArray("products")
            ?: throw ApiException(Loc.s(R.string.store_error_gog_format))
        return products.objects()
    }

    private fun amount(money: JSONObject?): Double? {
        if (money == null) return null
        val raw = money.stringOrNull("amount") ?: return null
        return raw.replace(',', '.').trim().toDoubleOrNull()
    }

    private fun storeUrl(product: JSONObject, slug: String): String {
        val link = product.stringOrNull("storeLink").orEmpty()
        val lang = if (Loc.isRussian) "ru" else "en"
        return if (link.startsWith("https://")) link else "https://www.gog.com/$lang/game/$slug"
    }
}
