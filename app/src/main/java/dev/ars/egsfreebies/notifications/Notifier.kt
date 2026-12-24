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
    private const val CHANNEL_ENDING = "ending"
    private const val CHANNEL_DISCOUNT_ENDING = "discount_ending"
    private const val ID_FREEBIES = 1001
    private const val ID_DISCOUNTS = 1002
    private const val ID_ENDING = 1003
    private const val ID_DISCOUNT_ENDING = 1004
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

    fun showEndingSoon(context: Context, lines: List<String>) {
        showDeadline(
            context = context,
            lines = lines,
            channelId = CHANNEL_ENDING,
            id = ID_ENDING,
            iconRes = R.drawable.ic_gamepad,
            titleSingle = "Раздача скоро закончится",
            titleMany = "Раздачи скоро закончатся",
            footer = "Успейте забрать до окончания раздачи.",
        )
    }

    fun showDiscountEndingSoon(context: Context, lines: List<String>) {
        showDeadline(
            context = context,
            lines = lines,
            channelId = CHANNEL_DISCOUNT_ENDING,
            id = ID_DISCOUNT_ENDING,
            iconRes = R.drawable.ic_local_offer,
            titleSingle = "Скидка скоро закончится",
            titleMany = "Скидки скоро закончатся",
            footer = "Успейте купить до окончания скидки.",
        )
    }

    private fun showDeadline(
        context: Context,
        lines: List<String>,
        channelId: String,
        id: Int,
        iconRes: Int,
        titleSingle: String,
        titleMany: String,
        footer: String,
    ) {
        if (lines.isEmpty()) return
        ensureChannels(context)
        val shown = lines.take(MAX_LINES)
        val body = buildString {
            shown.forEachIndexed { index, line ->
                if (index > 0) append('\n')
                append(line)
            }
            val rest = lines.size - shown.size
            if (rest > 0) append("\n…и ещё ").append(rest)
            append("\n\n").append(footer)
        }
        val title = if (lines.size == 1) titleSingle else titleMany
        val summary = lines.firstOrNull()?.removePrefix("• ") ?: footer
        post(context, channelId, id, iconRes, title, summary, body)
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
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(iconRes)
            .setColor(context.getColor(R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
        if (channelId == CHANNEL_ENDING || channelId == CHANNEL_DISCOUNT_ENDING) {
            builder.setPriority(NotificationCompat.PRIORITY_HIGH)
        } else {
            builder.setPriority(NotificationCompat.PRIORITY_DEFAULT)
        }
        try {
            manager.notify(id, builder.build())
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
            description = "Новые бесплатные игры в Epic Games, Steam, GOG и Prime Gaming"
        }
        val discounts = NotificationChannel(
            CHANNEL_DISCOUNTS,
            "Скидки",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Новые скидки в Epic Games, Steam, GOG и Humble Bundle"
        }
        val ending = NotificationChannel(
            CHANNEL_ENDING,
            "Окончание раздач",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Напоминания о раздачах, которые заканчиваются в ближайшие сутки или пару часов"
        }
        val discountEnding = NotificationChannel(
            CHANNEL_DISCOUNT_ENDING,
            "Окончание скидок",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Напоминания о скидках, которые заканчиваются в ближайшие сутки или пару часов"
        }
        manager.createNotificationChannels(listOf(freebies, discounts, ending, discountEnding))
    }
}
