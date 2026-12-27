package dev.ars.egsfreebies.data

import android.util.Log
import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

data class StoreSnapshot(
    val current: List<Freebie> = emptyList(),
    val upcoming: List<Freebie> = emptyList(),
    val primeCurrent: List<Freebie> = emptyList(),
    val primeUpcoming: List<Freebie> = emptyList(),
    val epicDiscounts: List<Deal> = emptyList(),
    val steamFree: List<Deal> = emptyList(),
    val steamDiscounts: List<Deal> = emptyList(),
    val gogFree: List<Deal> = emptyList(),
    val gogDiscounts: List<Deal> = emptyList(),
    val humbleDiscounts: List<Deal> = emptyList(),
    /** Сколько записей API вернул в первой странице скидок (для подгрузки следующих). */
    val discountScanned: Map<StoreId, Int> = emptyMap(),
    val epicFreebiesError: String? = null,
    val primeFreebiesError: String? = null,
    val epicDiscountsError: String? = null,
    val steamFreeError: String? = null,
    val steamDiscountsError: String? = null,
    val gogFreeError: String? = null,
    val gogDiscountsError: String? = null,
    val humbleDiscountsError: String? = null,
) {
    val hasAnySuccess: Boolean
        get() = epicFreebiesError == null ||
            primeFreebiesError == null ||
            epicDiscountsError == null ||
            steamFreeError == null ||
            steamDiscountsError == null ||
            gogFreeError == null ||
            gogDiscountsError == null ||
            humbleDiscountsError == null

    /** Все временные раздачи с датами окончания (для напоминаний). */
    val timedCurrent: List<Freebie>
        get() = current + primeCurrent

    /** Скидки и бесплатные позиции с известным сроком окончания (для напоминаний). */
    val timedDeals: List<Deal>
        get() = (epicDiscounts + steamFree + steamDiscounts + gogFree + gogDiscounts + humbleDiscounts)
            .filter { it.end != null }
}

class StoresRepository {
    suspend fun fetchAll(region: RegionSelection): StoreSnapshot = coroutineScope {
        val epicFreebies = async { capture(Loc.s(R.string.store_section_epic_freebies)) { EpicStore.fetchFreebies(region.countryCode) } }
        val epicDiscounts = async { capture(Loc.s(R.string.store_section_epic_discounts)) { EpicStore.fetchDiscounts(region.countryCode) } }
        val steamFree = async { capture(Loc.s(R.string.store_section_steam_freebies)) { SteamStore.fetchFree(region.countryCode) } }
        val steamDiscounts = async { capture(Loc.s(R.string.store_section_steam_discounts)) { SteamStore.fetchDiscounts(region.countryCode) } }
        val gogFree = async { capture(Loc.s(R.string.store_section_gog_freebies)) { GogStore.fetchFree(region) } }
        val gogDiscounts = async { capture(Loc.s(R.string.store_section_gog_discounts)) { GogStore.fetchDiscounts(region) } }
        val primeFreebies = async { capture(Loc.s(R.string.store_section_prime_freebies)) { PrimeStore.fetchFreebies() } }
        val humbleDiscounts = async { capture(Loc.s(R.string.store_section_humble_discounts)) { HumbleStore.fetchDiscounts() } }

        val freebiesResult = epicFreebies.await()
        val discountsResult = epicDiscounts.await()
        val steamFreeResult = steamFree.await()
        val steamDiscountsResult = steamDiscounts.await()
        val gogFreeResult = gogFree.await()
        val gogDiscountsResult = gogDiscounts.await()
        val primeResult = primeFreebies.await()
        val humbleResult = humbleDiscounts.await()
        val freebies = freebiesResult.getOrNull()
        val prime = primeResult.getOrNull()
        val epicPage = discountsResult.getOrNull()
        val steamPage = steamDiscountsResult.getOrNull()
        val gogPage = gogDiscountsResult.getOrNull()

        StoreSnapshot(
            current = freebies?.current.orEmpty(),
            upcoming = freebies?.upcoming.orEmpty(),
            primeCurrent = prime?.current.orEmpty(),
            primeUpcoming = prime?.upcoming.orEmpty(),
            epicDiscounts = epicPage?.deals.orEmpty(),
            steamFree = steamFreeResult.getOrNull().orEmpty(),
            steamDiscounts = steamPage?.deals.orEmpty(),
            gogFree = gogFreeResult.getOrNull().orEmpty(),
            gogDiscounts = gogPage?.deals.orEmpty(),
            humbleDiscounts = humbleResult.getOrNull().orEmpty(),
            discountScanned = listOfNotNull(
                epicPage?.let { StoreId.EPIC to it.scanned },
                steamPage?.let { StoreId.STEAM to it.scanned },
                gogPage?.let { StoreId.GOG to it.scanned },
            ).toMap(),
            epicFreebiesError = freebiesResult.exceptionOrNull()?.let(::friendlyError),
            primeFreebiesError = primeResult.exceptionOrNull()?.let(::friendlyError),
            epicDiscountsError = discountsResult.exceptionOrNull()?.let(::friendlyError),
            steamFreeError = steamFreeResult.exceptionOrNull()?.let(::friendlyError),
            steamDiscountsError = steamDiscountsResult.exceptionOrNull()?.let(::friendlyError),
            gogFreeError = gogFreeResult.exceptionOrNull()?.let(::friendlyError),
            gogDiscountsError = gogDiscountsResult.exceptionOrNull()?.let(::friendlyError),
            humbleDiscountsError = humbleResult.exceptionOrNull()?.let(::friendlyError),
        )
    }

    suspend fun fetchDiscountsPage(store: StoreId, region: RegionSelection, offset: Int): Result<DealsPage> =
        capture("discounts ${store.label}") {
            when (store) {
                StoreId.EPIC -> EpicStore.fetchDiscounts(region.countryCode, offset)
                StoreId.STEAM -> SteamStore.fetchDiscounts(region.countryCode, offset)
                StoreId.GOG -> GogStore.fetchDiscounts(region, offset)
                else -> throw ApiException(Loc.s(R.string.store_error_no_paging, store.label))
            }
        }

    private suspend fun <T> capture(section: String, block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("EgsFreebies", "Failed to load section: $section", e)
        Result.failure(e)
    }

    fun friendlyError(error: Throwable): String = when (error) {
        is HttpException -> Loc.s(R.string.store_error_http, error.code)
        is UnknownHostException -> Loc.s(R.string.network_no_internet)
        is SocketTimeoutException -> Loc.s(R.string.store_error_timeout)
        is ConnectException -> Loc.s(R.string.store_error_connect)
        is JSONException -> Loc.s(R.string.store_error_bad_response)
        is ApiException -> error.message?.takeIf { it.isNotBlank() } ?: Loc.s(R.string.store_error_parse)
        is IOException -> Loc.s(R.string.store_error_network)
        else -> error.message?.take(180)?.takeIf { it.isNotBlank() } ?: Loc.s(R.string.store_error_unknown)
    }
}
