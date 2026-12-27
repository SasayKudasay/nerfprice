package dev.ars.egsfreebies.data

import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

class HttpException(val code: Int) : IOException("HTTP $code")

class ApiException(message: String) : Exception(message)

internal object Http {
    const val USER_AGENT = "Mozilla/5.0 (Linux; Android) egs-freebies-android/1.0"
    const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun execute(request: Request): String = execute(client, request)

    suspend fun execute(httpClient: OkHttpClient, request: Request): String = withContext(Dispatchers.IO) {
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw HttpException(response.code)
            response.body?.string() ?: throw IOException(Loc.s(R.string.http_empty_response))
        }
    }

    suspend fun <T> withRetry(attempts: Int = 2, block: suspend () -> T): T {
        var last: Exception? = null
        for (attempt in 1..attempts) {
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                last = e
                if (attempt < attempts) delay(700L * attempt)
            }
        }
        throw last ?: IOException(Loc.s(R.string.http_network_unknown))
    }
}
