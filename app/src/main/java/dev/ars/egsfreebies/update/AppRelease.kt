package dev.ars.egsfreebies.update

import java.io.File

data class AppRelease(
    val version: String,
    val tagName: String,
    val title: String,
    val notes: String,
    val htmlUrl: String,
    val apkUrl: String,
    val apkName: String,
    val apkSize: Long?,
    val sha256: String?,
)

internal object AppVersion {
    private val NUMBER = Regex("""\d+(?:\.\d+)*""")

    fun normalize(raw: String): String =
        NUMBER.find(raw)?.value ?: raw.trim().removePrefix("v").removePrefix("V")

    fun isNewer(candidate: String, current: String): Boolean {
        val newer = parse(candidate) ?: return false
        val installed = parse(current) ?: return false
        val size = maxOf(newer.size, installed.size)
        for (index in 0 until size) {
            val left = newer.getOrElse(index) { 0 }
            val right = installed.getOrElse(index) { 0 }
            if (left != right) return left > right
        }
        return false
    }

    private fun parse(value: String): List<Int>? =
        NUMBER.find(value)?.value?.split('.')?.mapNotNull { it.toIntOrNull() }
}

data class UpdateUiState(
    val currentVersion: String = "",
    val currentVersionCode: Long = 0L,
    val checking: Boolean = false,
    val checked: Boolean = false,
    val available: AppRelease? = null,
    val checkError: String? = null,
    val lastCheckedAtMillis: Long? = null,
    val downloading: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long? = null,
    val downloadedFile: File? = null,
    val checksumVerified: Boolean = false,
    val downloadError: String? = null,
) {
    val progress: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let { total ->
            (downloadedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }

    val downloadComplete: Boolean
        get() = downloadedFile?.isFile == true && !downloading
}

internal data class DownloadedApk(
    val file: File,
    val checksumVerified: Boolean,
)
