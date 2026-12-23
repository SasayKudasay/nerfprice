package dev.ars.egsfreebies.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.ars.egsfreebies.R
import dev.ars.egsfreebies.data.Http
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

object ImageLoader {
    private val memory = object : LruCache<String, Bitmap>(cacheSizeKb()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private fun cacheSizeKb(): Int =
        minOf(Runtime.getRuntime().maxMemory() / 1024 / 8, 24 * 1024).toInt()

    fun peek(url: String): Bitmap? = if (url.isBlank()) null else memory.get(url)

    suspend fun load(primaryUrl: String, fallbackUrl: String? = null): Bitmap? {
        if (primaryUrl.isBlank()) return null
        peek(primaryUrl)?.let { return it }
        val candidates = buildList {
            add(primaryUrl)
            if (!fallbackUrl.isNullOrBlank() && fallbackUrl != primaryUrl) add(fallbackUrl)
        }
        for (url in candidates) {
            try {
                val bitmap = withContext(Dispatchers.IO) { download(url) } ?: continue
                memory.put(primaryUrl, bitmap)
                return bitmap
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Пробуем запасной URL, если он есть.
            }
        }
        return null
    }

    private fun download(url: String): Bitmap? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", Http.USER_AGENT)
            .build()
        return Http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            response.body?.byteStream()?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
    }
}

@Composable
fun RemoteImage(
    primaryUrl: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    fallbackUrl: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val bitmap by produceState<Bitmap?>(
        initialValue = ImageLoader.peek(primaryUrl),
        key1 = primaryUrl,
        key2 = fallbackUrl,
    ) {
        value = ImageLoader.peek(primaryUrl) ?: ImageLoader.load(primaryUrl, fallbackUrl)
    }
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_gamepad),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.size(34.dp),
            )
        }
    }
}
