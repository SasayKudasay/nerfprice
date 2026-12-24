package dev.ars.egsfreebies.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import dev.ars.egsfreebies.data.Dates
import dev.ars.egsfreebies.data.Deal
import dev.ars.egsfreebies.data.Freebie
import java.time.Instant

/**
 * Добавляет событие в календарь через стандартный ACTION_INSERT:
 * разрешения на календарь не нужны, пользователь сам сохраняет событие.
 */
object CalendarAdder {
    private const val EVENT_DURATION_MS = 60L * 60L * 1000L
    private const val END_REMINDER_LEAD_MS = 30L * 60L * 1000L

    /** Будущая раздача: событие на момент старта. */
    fun add(context: Context, item: Freebie): Boolean {
        val startMs = item.start.toEpochMilli()
        val title = "Бесплатно: ${item.title} (${item.store.label})"
        val description = buildString {
            append("Раздача в ").append(item.store.label).append('\n')
            append("Начало: ").append(item.startText).append('\n')
            append("Окончание: ").append(item.endText).append('\n')
            append(item.url)
        }
        return insert(context, startMs, startMs + EVENT_DURATION_MS, title, description)
    }

    /** Текущая раздача: событие-напоминание перед окончанием. */
    fun addEnding(context: Context, item: Freebie): Boolean {
        val endMs = item.end.toEpochMilli()
        val title = "Заканчивается раздача: ${item.title} (${item.store.label})"
        val description = buildString {
            append("Раздача в ").append(item.store.label).append('\n')
            append("Окончание: ").append(item.endText).append('\n')
            append(item.url)
        }
        return insertEnding(context, endMs, title, description)
    }

    /** Скидка или бесплатная позиция с известным сроком окончания. */
    fun addEnding(context: Context, deal: Deal): Boolean {
        val end = deal.end ?: return false
        val now = Instant.now()
        val endText = Dates.format(end, now)
        val title = if (deal.isFree) {
            "Заканчивается бесплатно: ${deal.title} (${deal.store.label})"
        } else {
            "Заканчивается скидка: ${deal.title} (${deal.store.label})"
        }
        val description = buildString {
            append("Акция в ").append(deal.store.label).append('\n')
            if (deal.isFree) {
                append("Цена: бесплатно\n")
            } else {
                append("Скидка: −").append(deal.discountPercent).append("%\n")
                if (deal.finalPrice.isNotEmpty()) {
                    append("Цена: ").append(deal.finalPrice)
                    if (deal.originalPrice.isNotEmpty()) append(" (вместо ").append(deal.originalPrice).append(')')
                    append('\n')
                }
            }
            append("Окончание: ").append(endText).append('\n')
            append(deal.url)
        }
        return insertEnding(context, end.toEpochMilli(), title, description)
    }

    private fun insertEnding(context: Context, endMs: Long, title: String, description: String): Boolean {
        val nowMs = System.currentTimeMillis()
        val beginMs = maxOf(nowMs, endMs - END_REMINDER_LEAD_MS)
        return insert(context, beginMs, beginMs + EVENT_DURATION_MS, title, description)
    }

    private fun insert(
        context: Context,
        beginMs: Long,
        endMs: Long,
        title: String,
        description: String,
    ): Boolean {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.Events.DESCRIPTION, description)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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
}
