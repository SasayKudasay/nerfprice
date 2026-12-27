package dev.ars.egsfreebies.data

import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

internal object EpicStore {
    private const val API_URL = "https://store-site-backend-static.ak.epicgames.com/freeGamesPromotions"
    private const val GRAPHQL_URL = "https://store.epicgames.com/graphql"
    private val LOCALE: String get() = Loc.apiLocale
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val DISCOUNTS_QUERY = """
        query searchStoreQuery(${'$'}country: String!, ${'$'}locale: String, ${'$'}count: Int, ${'$'}start: Int, ${'$'}sortBy: String, ${'$'}sortDir: String, ${'$'}category: String) {
          Catalog {
            searchStore(
              country: ${'$'}country
              locale: ${'$'}locale
              count: ${'$'}count
              start: ${'$'}start
              sortBy: ${'$'}sortBy
              sortDir: ${'$'}sortDir
              onSale: true
              category: ${'$'}category
            ) {
              elements {
                title
                id
                keyImages { type url }
                offerMappings { pageSlug pageType }
                catalogNs {
                  mappings(pageType: "productHome") { pageSlug pageType }
                }
                promotions {
                  promotionalOffers {
                    promotionalOffers {
                      startDate
                      endDate
                      discountSetting { discountType discountPercentage }
                    }
                  }
                }
                price(country: ${'$'}country) {
                  totalPrice {
                    originalPrice
                    discountPrice
                    currencyCode
                    fmtPrice(locale: ${'$'}locale) {
                      originalPrice
                      discountPrice
                    }
                  }
                }
              }
            }
          }
        }
    """.trimIndent()

    private val FREEBIE_IMAGE_PRIORITY = mapOf(
        "OfferImageTall" to 0,
        "OfferImageWide" to 1,
        "DieselStoreFrontWide" to 2,
        "Thumbnail" to 3,
    )

    private val DISCOUNT_IMAGE_PRIORITY = mapOf(
        "OfferImageWide" to 0,
        "DieselStoreFrontWide" to 1,
        "OfferImageTall" to 2,
        "Thumbnail" to 3,
    )

    private val SPACES = Regex("\\s+")
    private val TRAILING_ZEROS = Regex(",0+(?=\\s|$)")

    suspend fun fetchFreebies(country: String): StoredFreebies = Http.withRetry {
        val url = API_URL.toHttpUrl().newBuilder()
            .addQueryParameter("locale", LOCALE)
            .addQueryParameter("country", country)
            .addQueryParameter("allowCountries", country)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", Http.USER_AGENT)
            .header("Accept", "application/json")
            .build()
        val payload = JSONObject(Http.execute(request))
        val elements = payload.optJSONObject("data")
            ?.optJSONObject("Catalog")
            ?.optJSONObject("searchStore")
            ?.optJSONArray("elements")
            ?: throw ApiException(Loc.s(R.string.store_error_epic_format))
        parseFreebies(elements.objects(), Instant.now(), LOCALE)
    }

    suspend fun fetchDiscounts(country: String, offset: Int = 0): DealsPage = Http.withRetry {
        val variables = JSONObject().apply {
            put("country", country)
            put("locale", LOCALE)
            put("count", DISCOUNT_PAGE_SIZE)
            put("start", offset)
            put("sortBy", "lastModifiedDate")
            put("sortDir", "DESC")
            put("category", "games/edition/base")
        }
        val body = JSONObject().apply {
            put("query", DISCOUNTS_QUERY)
            put("variables", variables)
        }.toString()
        val request = Request.Builder()
            .url(GRAPHQL_URL)
            .header("User-Agent", Http.USER_AGENT)
            .header("Accept", "application/json")
            .post(body.toRequestBody(JSON_MEDIA))
            .build()
        val payload = JSONObject(Http.execute(request))
        val errors = payload.optJSONArray("errors")
        if (errors != null && errors.length() > 0) {
            val messages = errors.objects().mapNotNull { error ->
                error.stringOrNull("message")?.takeIf { it.isNotBlank() }
            }
            throw ApiException(messages.joinToString("; ").ifEmpty { Loc.s(R.string.store_error_epic_graphql) })
        }
        val elements = payload.optJSONObject("data")
            ?.optJSONObject("Catalog")
            ?.optJSONObject("searchStore")
            ?.optJSONArray("elements")
            ?: throw ApiException(Loc.s(R.string.store_error_epic_format))
        val items = elements.objects()
        DealsPage(parseDiscounts(items, LOCALE, Instant.now()), items.size)
    }

    internal fun parseFreebies(
        elements: List<JSONObject>,
        now: Instant,
        locale: String,
        zone: ZoneId = ZoneId.systemDefault(),
    ): StoredFreebies {
        val current = LinkedHashMap<String, Freebie>()
        val upcoming = LinkedHashMap<String, Freebie>()

        for (element in elements) {
            val offerId = element.string("id")
            val title = element.string("title").trim()
            if (offerId.isEmpty() || title.isEmpty()) continue
            val url = storeUrl(element, locale)
            val imageUrl = pickImage(element, FREEBIE_IMAGE_PRIORITY)?.let { resizedImage(it, 720) }.orEmpty()

            val promotions = element.optJSONObject("promotions") ?: continue
            val groups = listOf(
                Triple("promotionalOffers", current, "current"),
                Triple("upcomingPromotionalOffers", upcoming, "upcoming"),
            )
            for ((groupKey, target, kind) in groups) {
                val groupArray = promotions.optJSONArray(groupKey) ?: continue
                for (group in groupArray.objects()) {
                    val offers = group.optJSONArray("promotionalOffers") ?: continue
                    for (offer in offers.objects()) {
                        val discount = offer.optJSONObject("discountSetting") ?: continue
                        if (discount.intOrNull("discountPercentage") != 0) continue
                        val start = Dates.parseIso(offer.stringOrNull("startDate")) ?: continue
                        val end = Dates.parseIso(offer.stringOrNull("endDate")) ?: continue
                        if (!end.isAfter(start)) continue
                        if (kind == "current") {
                            if (start.isAfter(now) || !now.isBefore(end)) continue
                        } else {
                            if (!start.isAfter(now)) continue
                        }
                        val key = "$offerId|$start"
                        if (target.containsKey(key)) continue
                        target[key] = Freebie(
                            kind = kind,
                            id = offerId,
                            title = title,
                            url = url,
                            imageUrl = imageUrl,
                            start = start,
                            end = end,
                            startText = Dates.format(start, now, zone),
                            endText = Dates.format(end, now, zone),
                        )
                    }
                }
            }
        }

        val currentList = current.values.sortedWith(
            compareBy<Freebie> { it.end }.thenBy { it.title.lowercase(Locale.ROOT) },
        )
        val upcomingList = upcoming.values.sortedWith(
            compareBy<Freebie> { it.start }.thenBy { it.title.lowercase(Locale.ROOT) },
        )
        return StoredFreebies(currentList, upcomingList)
    }

    internal fun parseDiscounts(
        elements: List<JSONObject>,
        locale: String,
        now: Instant = Instant.now(),
    ): List<Deal> {
        val lang = (locale.ifBlank { "en-US" }).substringBefore('-').lowercase(Locale.ROOT)
        val items = ArrayList<Deal>()
        val seen = HashSet<String>()

        for (element in elements) {
            val offerId = element.string("id")
            val title = element.string("title").trim()
            if (offerId.isEmpty() || title.isEmpty() || offerId in seen) continue
            val total = element.optJSONObject("price")?.optJSONObject("totalPrice") ?: continue
            val original = total.longOrNull("originalPrice") ?: continue
            val final = total.longOrNull("discountPrice") ?: continue
            if (original <= 0 || final <= 0 || final >= original) continue
            val percent = Math.round((1.0 - final.toDouble() / original.toDouble()) * 100.0).toInt()
            if (percent < 1) continue
            val currency = total.string("currencyCode").trim().uppercase(Locale.ROOT)
            val divisor = if (Currencies.hasNoMinorUnit(currency)) 1.0 else 100.0
            val slug = pageSlug(element)
            val url = if (slug != null) {
                "https://store.epicgames.com/$lang/p/$slug"
            } else {
                "https://store.epicgames.com/$lang/"
            }
            seen.add(offerId)
            items.add(
                Deal(
                    store = StoreId.EPIC,
                    id = offerId,
                    title = title,
                    url = url,
                    imageUrl = resizedImage(pickImage(element, DISCOUNT_IMAGE_PRIORITY), 512).orEmpty(),
                    discountPercent = minOf(percent, 100),
                    originalPrice = priceText(total, "originalPrice"),
                    finalPrice = priceText(total, "discountPrice"),
                    originalAmount = original / divisor,
                    finalAmount = final / divisor,
                    priceCurrency = currency,
                    end = discountEnd(element, percent, now),
                ),
            )
        }
        return items.sortedWith(
            compareBy<Deal> { -it.discountPercent }.thenBy { it.title.lowercase(Locale.ROOT) },
        )
    }

    /** Дата окончания текущей акции из promotions, если Epic её вернул. */
    private fun discountEnd(element: JSONObject, percent: Int, now: Instant): Instant? {
        val groups = element.optJSONObject("promotions")?.optJSONArray("promotionalOffers") ?: return null
        var matched: Instant? = null
        var fallback: Instant? = null
        for (group in groups.objects()) {
            val offers = group.optJSONArray("promotionalOffers") ?: continue
            for (offer in offers.objects()) {
                val discount = offer.optJSONObject("discountSetting") ?: continue
                val offerPercent = discount.intOrNull("discountPercentage") ?: 0
                if (offerPercent <= 0) continue
                val start = Dates.parseIso(offer.stringOrNull("startDate")) ?: continue
                val end = Dates.parseIso(offer.stringOrNull("endDate")) ?: continue
                if (start.isAfter(now) || !now.isBefore(end)) continue
                if (offerPercent == percent) {
                    if (matched == null || end.isAfter(matched)) matched = end
                } else if (fallback == null || end.isAfter(fallback)) {
                    fallback = end
                }
            }
        }
        return matched ?: fallback
    }

    private fun pickImage(element: JSONObject, priority: Map<String, Int>): String? {
        var bestRank = Int.MAX_VALUE
        var bestUrl: String? = null
        val images = element.optJSONArray("keyImages") ?: return null
        for (image in images.objects()) {
            val url = image.stringOrNull("url") ?: continue
            if (!url.startsWith("https://")) continue
            val rank = priority[image.string("type")] ?: 99
            if (rank < bestRank) {
                bestRank = rank
                bestUrl = url
            }
        }
        return bestUrl
    }

    private fun resizedImage(url: String?, width: Int): String? {
        if (url.isNullOrBlank()) return null
        if (!url.startsWith("https://cdn1.epicgames.com/") || url.contains("resize=")) return url
        val separator = if (url.contains("?")) "&" else "?"
        return "$url${separator}resize=1&w=$width"
    }

    private fun storeUrl(element: JSONObject, locale: String): String {
        var slug = element.string("productSlug")
        if (slug.isEmpty() || slug == "[]") slug = element.string("urlSlug")
        if (slug.isEmpty() || slug == "[]") {
            val mappings = element.optJSONArray("offerMappings")
            if (mappings != null) {
                for (mapping in mappings.objects()) {
                    val candidate = mapping.string("pageSlug")
                    if (candidate.isNotEmpty()) {
                        slug = candidate
                        break
                    }
                }
            }
        }
        if (slug.isEmpty() || slug == "[]") {
            val mappings = element.optJSONObject("catalogNs")?.optJSONArray("mappings")
            if (mappings != null) {
                for (mapping in mappings.objects()) {
                    val candidate = mapping.string("pageSlug")
                    if (candidate.isNotEmpty()) {
                        slug = candidate
                        break
                    }
                }
            }
        }
        val lang = (locale.ifBlank { "en-US" }).substringBefore('-').lowercase(Locale.ROOT)
        return if (slug.isNotEmpty() && slug != "[]") {
            "https://store.epicgames.com/$lang/p/$slug"
        } else {
            "https://store.epicgames.com/$lang/free-games"
        }
    }

    private fun pageSlug(element: JSONObject): String? {
        val offerMappings = element.optJSONArray("offerMappings")
        if (offerMappings != null) {
            for (mapping in offerMappings.objects()) {
                val slug = mapping.string("pageSlug")
                if (slug.isNotEmpty()) return slug
            }
        }
        val catalogMappings = element.optJSONObject("catalogNs")?.optJSONArray("mappings")
        if (catalogMappings != null) {
            for (mapping in catalogMappings.objects()) {
                val slug = mapping.string("pageSlug")
                if (slug.isNotEmpty()) return slug
            }
        }
        for (key in arrayOf("productSlug", "urlSlug")) {
            val slug = element.string(key)
            if (slug.isNotEmpty() && slug != "[]") return slug
        }
        return null
    }

    private fun priceText(total: JSONObject, key: String): String {
        val amount = total.longOrNull(key)
        val currency = total.string("currencyCode").trim().uppercase(Locale.ROOT)
        if (currency == "USD" && amount != null) {
            val dollars = amount / 100
            val cents = amount % 100
            return String.format(Locale.US, "$%,d.%02d", dollars, cents)
        }
        val formatted = total.optJSONObject("fmtPrice")?.stringOrNull(key)?.trim().orEmpty()
        if (formatted.isNotEmpty()) return cleanEpicPrice(formatted)
        if (amount != null) {
            val divisor = if (Currencies.hasNoMinorUnit(currency)) 1.0 else 100.0
            val value = if (Currencies.isZeroDecimalDisplay(currency)) {
                Math.round(amount / divisor).toString()
            } else {
                String.format(Locale.US, "%.2f", amount / divisor).trimEnd('0').trimEnd('.')
            }
            return "$value $currency".trim()
        }
        return ""
    }

    private fun cleanEpicPrice(value: String): String {
        val text = value.replace('\u00A0', ' ').replace('\u202F', ' ').trim()
        val collapsed = SPACES.replace(text, " ")
        return TRAILING_ZEROS.replace(collapsed, "")
    }
}
