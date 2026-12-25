package dev.ars.egsfreebies.data

import android.util.Log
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
        val epicFreebies = async { capture("раздачи Epic") { EpicStore.fetchFreebies(region.countryCode) } }
        val epicDiscounts = async { capture("скидки Epic") { EpicStore.fetchDiscounts(region.countryCode) } }
        val steamFree = async { capture("раздачи Steam") { SteamStore.fetchFree(region.countryCode) } }
        val steamDiscounts = async { capture("скидки Steam") { SteamStore.fetchDiscounts(region.countryCode) } }
        val gogFree = async { capture("бесплатные игры GOG") { GogStore.fetchFree(region) } }
        val gogDiscounts = async { capture("скидки GOG") { GogStore.fetchDiscounts(region) } }
        val primeFreebies = async { capture("раздачи Prime Gaming") { PrimeStore.fetchFreebies() } }
        val humbleDiscounts = async { capture("скидки Humble Bundle") { HumbleStore.fetchDiscounts() } }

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
        capture("скидки ${store.label}") {
            when (store) {
                StoreId.EPIC -> EpicStore.fetchDiscounts(region.countryCode, offset)
                StoreId.STEAM -> SteamStore.fetchDiscounts(region.countryCode, offset)
                StoreId.GOG -> GogStore.fetchDiscounts(region, offset)
                else -> throw ApiException("Для ${store.label} нет постраничной загрузки скидок")
            }
        }

    private suspend fun <T> capture(section: String, block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("EgsFreebies", "Не удалось загрузить раздел: $section", e)
        Result.failure(e)
    }

    fun friendlyError(error: Throwable): String = when (error) {
        is HttpException -> "Сервер вернул ошибку HTTP ${error.code}."
        is UnknownHostException -> "Нет подключения к интернету."
        is SocketTimeoutException -> "Сервер не ответил вовремя."
        is ConnectException -> "Не удалось подключиться к серверу."
        is JSONException -> "Сервер вернул неожиданный ответ."
        is ApiException -> error.message?.takeIf { it.isNotBlank() } ?: "Ошибка при разборе ответа сервера."
        is IOException -> "Ошибка сети. Проверьте подключение и попробуйте ещё раз."
        else -> error.message?.take(180)?.takeIf { it.isNotBlank() } ?: "Неизвестная ошибка."
    }
}
