package dev.ars.egsfreebies.update

import android.content.Context
import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
import dev.ars.egsfreebies.data.ApiException
import dev.ars.egsfreebies.data.Http
import dev.ars.egsfreebies.data.HttpException
import dev.ars.egsfreebies.data.longOrNull
import dev.ars.egsfreebies.data.objects
import dev.ars.egsfreebies.data.stringOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

internal object UpdateRepository {
    private const val RELEASES_API = "https://api.github.com/repos/SasayKudasay/nerfprice/releases/latest"
    private const val LEGACY_APK_NAME = "NerfPrice.apk"
    private val SHA256_PATTERN = Regex("""(?i)\bSHA-?256\b[^\n]*?([a-f0-9]{64})""")
    private const val PROGRESS_INTERVAL_NANOS = 80_000_000L

    private val downloadClient: OkHttpClient = Http.client.newBuilder()
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .connectTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetchLatest(): AppRelease = Http.withRetry {
        val request = Request.Builder()
            .url(RELEASES_API)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", Http.USER_AGENT)
            .build()
        val payload = JSONObject(Http.execute(request))
        val tag = payload.stringOrNull("tag_name")?.trim().orEmpty()
        if (tag.isEmpty()) throw ApiException(Loc.s(R.string.update_error_no_tag))
        val version = AppVersion.normalize(tag)
        val expectedApkName = "NerfPrice-$version.apk"
        val assets = payload.optJSONArray("assets")?.objects().orEmpty()
        val apk = assets.firstOrNull { it.stringOrNull("name").equals(expectedApkName, ignoreCase = true) }
            ?: assets.firstOrNull { it.stringOrNull("name").equals(LEGACY_APK_NAME, ignoreCase = true) }
            ?: throw ApiException(Loc.s(R.string.update_error_no_asset, tag, expectedApkName))
        val apkName = apk.stringOrNull("name")?.trim().orEmpty().ifEmpty { expectedApkName }
        val apkUrl = apk.stringOrNull("browser_download_url")?.trim().orEmpty()
        if (!isAllowedDownloadUrl(apkUrl)) {
            throw ApiException(Loc.s(R.string.update_error_bad_apk_link))
        }
        val body = payload.stringOrNull("body").orEmpty()
        val title = payload.stringOrNull("name")?.trim().takeUnless { it.isNullOrEmpty() }
            ?: "NerfPrice $version"
        val htmlUrl = payload.stringOrNull("html_url")?.trim().orEmpty()
            .ifBlank { "https://github.com/SasayKudasay/nerfprice/releases/tag/$tag" }
        AppRelease(
            version = version,
            tagName = tag,
            title = title,
            notes = body,
            htmlUrl = htmlUrl,
            apkUrl = apkUrl,
            apkName = apkName,
            apkSize = apk.longOrNull("size")?.takeIf { it > 0L },
            sha256 = SHA256_PATTERN.find(body)?.groupValues?.getOrNull(1)?.lowercase(Locale.ROOT),
        )
    }

    private fun isAllowedDownloadUrl(url: String): Boolean {
        val parsed = url.toHttpUrlOrNull() ?: return false
        if (!parsed.isHttps) return false
        val host = parsed.host.lowercase(Locale.ROOT)
        return host == "github.com" || host.endsWith(".github.com") || host.endsWith(".githubusercontent.com")
    }

    suspend fun findDownloadedApk(context: Context, release: AppRelease): DownloadedApk? =
        withContext(Dispatchers.IO) {
            val file = UpdateInstaller.apkFile(context, release)
            if (!file.isFile || file.length() <= 0L) return@withContext null
            if (release.apkSize != null && file.length() != release.apkSize) {
                file.delete()
                return@withContext null
            }
            if (release.sha256 != null) {
                if (!sha256Of(file).equals(release.sha256, ignoreCase = true)) {
                    file.delete()
                    return@withContext null
                }
                DownloadedApk(file, checksumVerified = true)
            } else {
                DownloadedApk(file, checksumVerified = false)
            }
        }

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { String.format(Locale.ROOT, "%02x", it) }

    /**
     * Скачивает APK во временный файл и переносит его в [target] только после
     * полной загрузки и проверки размера/SHA-256. Возвращает true, если SHA-256
     * был указан в релизе и совпал.
     */
    suspend fun downloadApk(
        release: AppRelease,
        target: File,
        onProgress: (downloaded: Long, total: Long?) -> Unit,
    ): Boolean = withContext(Dispatchers.IO) {
        val parent = target.parentFile ?: throw IOException(Loc.s(R.string.update_error_dir_not_found))
        if (!parent.isDirectory && !parent.mkdirs()) {
            throw IOException(Loc.s(R.string.update_error_dir_create))
        }
        val temp = File(parent, target.name + ".part")
        temp.delete()
        val request = Request.Builder()
            .url(release.apkUrl)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", Http.USER_AGENT)
            .build()
        val call = downloadClient.newCall(request)
        val cancellation = coroutineContext[Job]?.invokeOnCompletion { cause ->
            if (cause != null) call.cancel()
        }
        var completed = false
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) throw HttpException(response.code)
                val body = response.body ?: throw IOException(Loc.s(R.string.http_empty_response))
                val headerLength = body.contentLength().takeIf { it > 0L }
                val total = release.apkSize?.takeIf { it > 0L } ?: headerLength
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastProgressAt = 0L
                onProgress(0L, total)
                temp.outputStream().buffered().use { output ->
                    val source = body.source()
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        ensureActive()
                        val read = source.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        val now = System.nanoTime()
                        if (now - lastProgressAt >= PROGRESS_INTERVAL_NANOS) {
                            onProgress(downloaded, total)
                            lastProgressAt = now
                        }
                    }
                }
                if (downloaded <= 0L) throw IncompleteDownloadException()
                if (total != null && downloaded != total) throw IncompleteDownloadException()
                val actualHash = digest.digest().toHex()
                if (release.sha256 != null && !actualHash.equals(release.sha256, ignoreCase = true)) {
                    throw ChecksumMismatchException()
                }
                if (target.exists() && !target.delete()) {
                    throw IOException(Loc.s(R.string.update_error_replace_old))
                }
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                onProgress(downloaded, total ?: downloaded)
                completed = true
                release.sha256 != null
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            throw e
        } finally {
            cancellation?.dispose()
            if (!completed) {
                temp.delete()
                target.delete()
            }
        }
    }
}

private class ChecksumMismatchException : IOException("checksum mismatch")
private class IncompleteDownloadException : IOException("incomplete download")

internal fun describeUpdateError(error: Throwable): String = when (error) {
    is HttpException -> when (error.code) {
        403, 429 -> Loc.s(R.string.update_error_rate_limit)
        404 -> Loc.s(R.string.update_error_no_releases)
        else -> Loc.s(R.string.update_error_github_code, error.code)
    }
    is ApiException -> error.message ?: Loc.s(R.string.update_error_bad_github_response)
    is UnknownHostException -> Loc.s(R.string.network_no_internet)
    is SocketTimeoutException -> Loc.s(R.string.update_error_timeout)
    is IOException -> Loc.s(R.string.update_error_connect)
    else -> error.message?.takeIf { it.isNotBlank() } ?: Loc.s(R.string.update_error_check_failed)
}

internal fun describeDownloadError(error: Throwable): String = when (error) {
    is ChecksumMismatchException -> Loc.s(R.string.update_error_checksum)
    is IncompleteDownloadException -> Loc.s(R.string.update_error_incomplete)
    is HttpException -> Loc.s(R.string.update_error_download_server, error.code)
    is UnknownHostException -> Loc.s(R.string.network_no_internet)
    is SocketTimeoutException -> Loc.s(R.string.update_error_download_timeout)
    is IOException -> Loc.s(R.string.update_error_download_connection)
    else -> error.message?.takeIf { it.isNotBlank() } ?: Loc.s(R.string.update_error_download_failed)
}
