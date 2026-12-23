package dev.ars.egsfreebies.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dev.ars.egsfreebies.MainActivity
import dev.ars.egsfreebies.R

internal object Notifier {
    private const val CHANNEL_FREEBIES = "freebies"
    private const val CHANNEL_DISCOUNTS = "discounts"
    private const val ID_FREEBIES = 1001
    private const val ID_DISCOUNTS = 1002
    private const val MAX_LINES = 5

    fun showFreebies(context: Context, current: List<String>, upcoming: List<String>) {
        ensureChannels(context)
        val title = when {
            current.isNotEmpty() && upcoming.isNotEmpty() -> "Новые бесплатные игры"
            current.isNotEmpty() -> "Бесплатно сейчас"
            else -> "Скоро бесплатно"
        }
        val body = buildString {
            var left = MAX_LINES
            if (current.isNotEmpty()) {
                append("Сейчас:")
                val shown = current.take(left)
                shown.forEach { append('\n').append(it) }
                left -= shown.size
                val rest = current.size - shown.size
                if (rest > 0) append("\n…и ещё ").append(rest)
            }
            if (upcoming.isNotEmpty() && left > 0) {
                if (isNotEmpty()) append("\n\n")
                append("Скоро:")
                val shown = upcoming.take(left)
                shown.forEach { append('\n').append(it) }
                val rest = upcoming.size - shown.size
                if (rest > 0) append("\n…и ещё ").append(rest)
            }
        }
        val summary = (current + upcoming)
            .firstOrNull()
            ?.removePrefix("• ")
            ?.substringBefore(" — ")
            ?: "Откройте приложение, чтобы посмотреть подробности."
        post(context, CHANNEL_FREEBIES, ID_FREEBIES, R.drawable.ic_gamepad, title, summary, body)
    }

    fun showDiscounts(context: Context, lines: List<String>) {
        ensureChannels(context)
        val shown = lines.take(MAX_LINES)
        val body = buildString {
            shown.forEachIndexed { index, line ->
                if (index > 0) append('\n')
                append(line)
            }
            val rest = lines.size - shown.size
            if (rest > 0) append("\n…и ещё ").append(rest)
        }
        val summary = lines.firstOrNull()?.removePrefix("• ") ?: "Появились новые скидки."
        post(context, CHANNEL_DISCOUNTS, ID_DISCOUNTS, R.drawable.ic_local_offer, "Новые скидки", summary, body)
    }

    private fun post(
        context: Context,
        channelId: String,
        id: Int,
        iconRes: Int,
        title: String,
        summary: String,
        bigText: String,
    ) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(iconRes)
            .setColor(context.getColor(R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        try {
            manager.notify(id, notification)
        } catch (_: SecurityException) {
            // Разрешение могли отозвать между проверкой и отправкой.
        }
    }

    private fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val freebies = NotificationChannel(
            CHANNEL_FREEBIES,
            "Бесплатные раздачи",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Новые бесплатные игры в Epic Games Store и Steam"
        }
        val discounts = NotificationChannel(
            CHANNEL_DISCOUNTS,
            "Скидки",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Новые скидки в топ-30 Epic Games Store и Steam"
        }
        manager.createNotificationChannels(listOf(freebies, discounts))
    }
}
