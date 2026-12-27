package dev.ars.egsfreebies.data

import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * Prime Gaming (Luna): публичная витрина FREE_GAMES / EXPIRING доступна без
 * входа в аккаунт. Для запроса нужны только сессионные cookie и CSRF-токен,
 * которые страница отдаёт анонимно. Если Amazon изменит схему, раздел просто
 * покажет ошибку и не затронет остальные магазины.
 */
internal object PrimeStore {
    private const val HOME_URL = "https://luna.amazon.com/claims/home?g=s"
    private const val GRAPHQL_URL = "https://luna.amazon.com/graphql"
    private val LOCALE: String get() = Loc.apiLocale
    private const val PAGE_SIZE = 30
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val CSRF_RE = Regex("name=['\"]csrf-key['\"]\\s+value=['\"]([^'\"]+)['\"]")
    private val CSRF_REVERSE_RE = Regex("value=['\"]([^'\"]+)['\"]\\s+name=['\"]csrf-key['\"]")

    private val LOOT_QUERY = """
        query OffersContext_Offers_And_Items(${'$'}dateOverride: Time, ${'$'}pageSize: Int) {
          games: items(collectionType: FREE_GAMES, dateOverride: ${'$'}dateOverride, pageSize: ${'$'}pageSize) {
            items { ...Item }
          }
          expiring: items(collectionType: EXPIRING, dateOverride: ${'$'}dateOverride) {
            items { ...Item }
          }
        }
        fragment Item on Item {
          id
          isFGWP
          isDirectEntitlement
          isRetailLinkItem
          grantsCode
          priority
          category
          ctaButtonText
          isTeaserCard
          showCountdownInHours
          assets {
            id
            title
            externalClaimLink
            shortformDescription
            cardMedia {
              defaultMedia {
                src1x
                src2x
                type
              }
            }
          }
          product { id }
          offers {
            id
            startTime
            endTime
            offerSelfConnection {
              eligibility {
                offerState
                isClaimed
                conflictingClaimAccount { obfuscatedEmail }
              }
            }
          }
          game {
            id
            isActiveAndVisible
            assets { title }
          }
        }
    """.trimIndent()

    suspend fun fetchFreebies(): StoredFreebies = Http.withRetry {
        val jar = MemoryCookieJar()
        val client = Http.client.newBuilder().cookieJar(jar).build()
        val homeRequest = Request.Builder()
            .url(HOME_URL)
            .header("User-Agent", Http.BROWSER_USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", Loc.acceptLanguage)
            .build()
        val home = Http.execute(client, homeRequest)
        val csrf = CSRF_RE.find(home)?.groupValues?.get(1)
            ?: CSRF_REVERSE_RE.find(home)?.groupValues?.get(1)
            ?: throw ApiException(Loc.s(R.string.store_error_prime_token))

        val payload = JSONObject().apply {
            put("operationName", "OffersContext_Offers_And_Items")
            put(
                "variables",
                JSONObject().apply {
                    put("dateOverride", JSONObject.NULL)
                    put("pageSize", PAGE_SIZE)
                },
            )
            put("query", LOOT_QUERY)
        }
        val request = Request.Builder()
            .url(GRAPHQL_URL)
            .header("User-Agent", Http.BROWSER_USER_AGENT)
            .header("Accept", "*/*")
            .header("Content-Type", "application/json")
            .header("Client-Id", "CarboniteApp")
            .header("Origin", "https://luna.amazon.com")
            .header("Referer", "https://luna.amazon.com/")
            .header("csrf-token", csrf)
            .header("Accept-Language", Loc.acceptLanguage)
            .header("prime-gaming-language", LOCALE)
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()
        val response = JSONObject(Http.execute(client, request))
        val errors = response.optJSONArray("errors")
        if (errors != null && errors.length() > 0) {
            throw ApiException(Loc.s(R.string.store_error_prime_error))
        }
        val data = response.optJSONObject("data")
            ?: throw ApiException(Loc.s(R.string.store_error_prime_format))
        val rawItems = ArrayList<JSONObject>()
        rawItems += data.optJSONObject("games")?.optJSONArray("items").orEmptyObjects()
        rawItems += data.optJSONObject("expiring")?.optJSONArray("items").orEmptyObjects()
        parseItems(rawItems, Instant.now(), LOCALE)
    }

    internal fun parseItems(
        items: List<JSONObject>,
        now: Instant,
        locale: String,
        zone: ZoneId = ZoneId.systemDefault(),
    ): StoredFreebies {
        val current = ArrayList<Freebie>()
        val upcoming = ArrayList<Freebie>()
        val seen = HashSet<String>()

        for (item in items) {
            val itemId = item.string("id").trim()
            if (itemId.isEmpty() || !seen.add(itemId)) continue
            if (!item.optBoolean("isFGWP", false)) continue
            if (!item.string("category").equals("FULL_GAME", ignoreCase = true)) continue
            val assets = item.optJSONObject("assets")
            val gameAssets = item.optJSONObject("game")?.optJSONObject("assets")
            val title = assets?.stringOrNull("title")?.trim()?.takeIf { it.isNotEmpty() }
                ?: gameAssets?.stringOrNull("title")?.trim()?.takeIf { it.isNotEmpty() }
                ?: continue
            val offers = item.optJSONArray("offers").orEmptyObjects()
            var start: Instant? = null
            var end: Instant? = null
            for (offer in offers) {
                val offerEnd = Dates.parseIso(offer.stringOrNull("endTime")) ?: continue
                val offerStart = Dates.parseIso(offer.stringOrNull("startTime")) ?: now
                if (!offerEnd.isAfter(now)) continue
                if (end == null || offerEnd.isAfter(end)) {
                    end = offerEnd
                    start = offerStart
                }
            }
            if (start == null || end == null) continue
            val kind = if (start.isAfter(now)) "upcoming" else "current"
            if (kind == "current" && !now.isBefore(end)) continue
            val url = assets?.stringOrNull("externalClaimLink")
                ?.takeIf { it.startsWith("https://") }
                ?: "https://gaming.amazon.com/"
            val imageUrl = primeImage(assets)
            val freebie = Freebie(
                store = StoreId.PRIME,
                kind = kind,
                id = itemId,
                title = title,
                url = url,
                imageUrl = imageUrl,
                start = start,
                end = end,
                startText = Dates.format(start, now, zone),
                endText = Dates.format(end, now, zone),
            )
            if (kind == "current") current.add(freebie) else upcoming.add(freebie)
        }

        return StoredFreebies(
            current = current.sortedWith(
                compareBy<Freebie> { it.end }.thenBy { it.title.lowercase(Locale.ROOT) },
            ),
            upcoming = upcoming.sortedWith(
                compareBy<Freebie> { it.start }.thenBy { it.title.lowercase(Locale.ROOT) },
            ),
        )
    }

    private fun primeImage(assets: JSONObject?): String {
        val cardMedia = assets?.optJSONObject("cardMedia") ?: return ""
        val media = cardMedia.optJSONObject("defaultMedia")
            ?: cardMedia.optJSONArray("defaultMedia")?.optJSONObject(0)
            ?: return ""
        return listOf("src2x", "src1x")
            .mapNotNull { media.stringOrNull(it)?.trim() }
            .firstOrNull { it.startsWith("https://") }
            .orEmpty()
    }

    private fun JSONArray?.orEmptyObjects(): List<JSONObject> = this?.objects().orEmpty()

    private class MemoryCookieJar : CookieJar {
        private val cookies = ArrayList<Cookie>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(this.cookies) {
                for (cookie in cookies) {
                    this.cookies.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
                    this.cookies.add(cookie)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> =
            synchronized(cookies) { cookies.filter { it.matches(url) } }
    }
}
