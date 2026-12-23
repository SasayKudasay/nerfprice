package dev.ars.egsfreebies.data

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Регион магазинов определяется по IP, чтобы цены совпадали с локальными
 * версиями Epic Games Store и Steam. Для Узбекистана оба магазина отдают цены
 * в USD, поэтому формат `$X.XX` сохраняется.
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

    suspend fun countryCode(): String {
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
            Log.w("EgsFreebies", "Не удалось определить регион магазинов", e)
            FALLBACK
        }
    }

    private const val FALLBACK = "US"
}
