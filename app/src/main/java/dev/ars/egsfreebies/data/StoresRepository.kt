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
    val current: List<Freebie>,
    val upcoming: List<Freebie>,
    val epicDiscounts: List<EpicDiscount>,
    val steamFree: List<SteamItem>,
    val steamDiscounts: List<SteamItem>,
    val epicFreebiesError: String?,
    val epicDiscountsError: String?,
    val steamFreeError: String?,
    val steamDiscountsError: String?,
) {
    val hasAnySuccess: Boolean
        get() = epicFreebiesError == null ||
            epicDiscountsError == null ||
            steamFreeError == null ||
            steamDiscountsError == null
}

class StoresRepository {
    suspend fun fetchAll(): StoreSnapshot = coroutineScope {
        val epicFreebies = async { capture("раздачи Epic") { EpicStore.fetchFreebies() } }
        val epicDiscounts = async { capture("скидки Epic") { EpicStore.fetchDiscounts() } }
        val steamFree = async { capture("раздачи Steam") { SteamStore.fetchFree() } }
        val steamDiscounts = async { capture("скидки Steam") { SteamStore.fetchDiscounts() } }

        val freebiesResult = epicFreebies.await()
        val discountsResult = epicDiscounts.await()
        val steamFreeResult = steamFree.await()
        val steamDiscountsResult = steamDiscounts.await()
        val freebies = freebiesResult.getOrNull()

        StoreSnapshot(
            current = freebies?.current.orEmpty(),
            upcoming = freebies?.upcoming.orEmpty(),
            epicDiscounts = discountsResult.getOrNull().orEmpty(),
            steamFree = steamFreeResult.getOrNull().orEmpty(),
            steamDiscounts = steamDiscountsResult.getOrNull().orEmpty(),
            epicFreebiesError = freebiesResult.exceptionOrNull()?.let(::friendlyError),
            epicDiscountsError = discountsResult.exceptionOrNull()?.let(::friendlyError),
            steamFreeError = steamFreeResult.exceptionOrNull()?.let(::friendlyError),
            steamDiscountsError = steamDiscountsResult.exceptionOrNull()?.let(::friendlyError),
        )
    }

    private suspend fun <T> capture(section: String, block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("EgsFreebies", "Не удалось загрузить раздел: $section", e)
        Result.failure(e)
    }

    private fun friendlyError(error: Throwable): String = when (error) {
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
