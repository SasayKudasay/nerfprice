package dev.ars.egsfreebies.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import dev.ars.egsfreebies.data.Deal
import dev.ars.egsfreebies.data.StoreId

object LinkOpener {
    const val STEAM_PACKAGE = "com.valvesoftware.android.steam.community"

    fun openEpic(context: Context, url: String): Boolean = openWeb(context, url)

    fun openSteam(context: Context, appId: String, fallbackUrl: String): Boolean {
        if (appId.isNotEmpty() && appId.all(Char::isDigit)) {
            val steamIntent = Intent(Intent.ACTION_VIEW, Uri.parse("steam://store/$appId")).apply {
                setPackage(STEAM_PACKAGE)
            }
            try {
                if (steamIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(steamIntent)
                    return true
                }
            } catch (_: ActivityNotFoundException) {
                // Клиент Steam недоступен — откроем страницу в браузере.
            } catch (_: SecurityException) {
                // То же самое: у приложения нет доступа к пакету Steam.
            }
        }
        return openWeb(context, fallbackUrl)
    }

    /** Открывает сделку: Steam — сначала в клиенте, остальные магазины — в браузере. */
    fun openDeal(context: Context, deal: Deal): Boolean =
        if (deal.store == StoreId.STEAM) {
            openSteam(context, deal.id, deal.url)
        } else {
            openWeb(context, deal.url)
        }

    fun openWeb(context: Context, url: String): Boolean {
        if (!url.startsWith("https://", ignoreCase = true)) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
