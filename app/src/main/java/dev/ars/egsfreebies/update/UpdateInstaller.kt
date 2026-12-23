package dev.ars.egsfreebies.update

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

internal object UpdateInstaller {
    private const val APK_MIME = "application/vnd.android.package-archive"

    fun updatesDir(context: Context): File =
        File(context.applicationContext.filesDir, "updates")

    fun apkFile(context: Context, release: AppRelease): File {
        val safeVersion = release.version.replace(Regex("[^0-9A-Za-z._-]"), "_")
        return File(updatesDir(context), "NerfPrice-$safeVersion.apk")
    }

    fun cleanupDownloads(context: Context, keep: File?) {
        val dir = updatesDir(context)
        if (!dir.isDirectory) return
        val keepPath = keep?.let(::canonicalPath)
        dir.listFiles()?.forEach { file ->
            if (file.isFile && canonicalPath(file) != keepPath) file.delete()
        }
    }

    private fun canonicalPath(file: File): String =
        try {
            file.canonicalPath
        } catch (_: Exception) {
            file.absolutePath
        }

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    fun openInstaller(context: Context, file: File): Boolean {
        if (!file.isFile) return false
        val uri = try {
            FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        } catch (_: Exception) {
            return false
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = ClipData.newRawUri("NerfPrice.apk", uri)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun openInstallPermissionSettings(context: Context): Boolean {
        val packageUri = Uri.parse("package:${context.packageName}")
        val intents = listOf(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, packageUri),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri),
        )
        for (intent in intents) {
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                // Пробуем следующий системный экран.
            } catch (_: SecurityException) {
                // Пробуем следующий системный экран.
            }
        }
        return false
    }
}
