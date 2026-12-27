package dev.ars.egsfreebies.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dev.ars.egsfreebies.Loc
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
            current.isNotEmpty() && upcoming.isNotEmpty() -> Loc.s(R.string.notif_freebies_title_new)
            current.isNotEmpty() -> Loc.s(R.string.notif_freebies_title_now)
            else -> Loc.s(R.string.notif_freebies_title_soon)
        }
        val body = buildString {
            var left = MAX_LINES
            if (current.isNotEmpty()) {
                append(Loc.s(R.string.notif_section_now))
                val shown = current.take(left)
                shown.forEach { append('\n').append(it) }
                left -= shown.size
                val rest = current.size - shown.size
                if (rest > 0) append('\n').append(Loc.s(R.string.notif_more_items, rest))
            }
            if (upcoming.isNotEmpty() && left > 0) {
                if (isNotEmpty()) append("\n\n")
                append(Loc.s(R.string.notif_section_soon))
                val shown = upcoming.take(left)
                shown.forEach { append('\n').append(it) }
                val rest = upcoming.size - shown.size
                if (rest > 0) append('\n').append(Loc.s(R.string.notif_more_items, rest))
            }
        }
        val summary = (current + upcoming)
            .firstOrNull()
            ?.removePrefix("• ")
            ?.substringBefore(" — ")
            ?: Loc.s(R.string.notif_freebies_summary_fallback)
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
            if (rest > 0) append('\n').append(Loc.s(R.string.notif_more_items, rest))
        }
        val summary = lines.firstOrNull()?.removePrefix("• ") ?: Loc.s(R.string.notif_discounts_summary_fallback)
        post(context, CHANNEL_DISCOUNTS, ID_DISCOUNTS, R.drawable.ic_local_offer, Loc.s(R.string.notif_discounts_title_new), summary, body)
    }

    fun showEndingSoon(context: Context, lines: List<String>) {
        showDeadline(
            context = context,
            lines = lines,
            channelId = CHANNEL_ENDING,
            id = ID_ENDING,
            iconRes = R.drawable.ic_gamepad,
            titleSingle = Loc.s(R.string.notif_ending_giveaway_single),
            titleMany = Loc.s(R.string.notif_ending_giveaway_many),
            footer = Loc.s(R.string.notif_ending_giveaway_footer),
        )
    }

    fun showDiscountEndingSoon(context: Context, lines: List<String>) {
        showDeadline(
            context = context,
            lines = lines,
            channelId = CHANNEL_DISCOUNT_ENDING,
            id = ID_DISCOUNT_ENDING,
            iconRes = R.drawable.ic_local_offer,
            titleSingle = Loc.s(R.string.notif_ending_discount_single),
            titleMany = Loc.s(R.string.notif_ending_discount_many),
            footer = Loc.s(R.string.notif_ending_discount_footer),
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
            if (rest > 0) append('\n').append(Loc.s(R.string.notif_more_items, rest))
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

    fun refreshChannels(context: Context) {
        ensureChannels(context)
    }

    private fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val freebies = NotificationChannel(
            CHANNEL_FREEBIES,
            Loc.s(R.string.notif_channel_freebies_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = Loc.s(R.string.notif_channel_freebies_desc)
        }
        val discounts = NotificationChannel(
            CHANNEL_DISCOUNTS,
            Loc.s(R.string.notif_channel_discounts_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = Loc.s(R.string.notif_channel_discounts_desc)
        }
        val ending = NotificationChannel(
            CHANNEL_ENDING,
            Loc.s(R.string.notif_channel_ending_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = Loc.s(R.string.notif_channel_ending_desc)
        }
        val discountEnding = NotificationChannel(
            CHANNEL_DISCOUNT_ENDING,
            Loc.s(R.string.notif_channel_discount_ending_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = Loc.s(R.string.notif_channel_discount_ending_desc)
        }
        manager.createNotificationChannels(listOf(freebies, discounts, ending, discountEnding))
    }
}
