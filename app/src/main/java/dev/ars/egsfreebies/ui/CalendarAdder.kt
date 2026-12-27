package dev.ars.egsfreebies.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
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
        val title = Loc.s(R.string.calendar_event_free_title, item.title, item.store.label)
        val description = buildString {
            append(Loc.s(R.string.calendar_event_giveaway_on, item.store.label))
            append(Loc.s(R.string.calendar_event_start, item.startText))
            append(Loc.s(R.string.calendar_event_end, item.endText))
            append(item.url)
        }
        return insert(context, startMs, startMs + EVENT_DURATION_MS, title, description)
    }

    /** Текущая раздача: событие-напоминание перед окончанием. */
    fun addEnding(context: Context, item: Freebie): Boolean {
        val endMs = item.end.toEpochMilli()
        val title = Loc.s(R.string.calendar_event_giveaway_ending_title, item.title, item.store.label)
        val description = buildString {
            append(Loc.s(R.string.calendar_event_giveaway_on, item.store.label))
            append(Loc.s(R.string.calendar_event_end, item.endText))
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
            Loc.s(R.string.calendar_event_free_ending_title, deal.title, deal.store.label)
        } else {
            Loc.s(R.string.calendar_event_deal_ending_title, deal.title, deal.store.label)
        }
        val description = buildString {
            append(Loc.s(R.string.calendar_event_deal_on, deal.store.label))
            if (deal.isFree) {
                append(Loc.s(R.string.calendar_event_price_free))
            } else {
                append(Loc.s(R.string.calendar_event_discount, deal.discountPercent))
                if (deal.finalPrice.isNotEmpty()) {
                    append(Loc.s(R.string.calendar_event_price, deal.finalPrice))
                    if (deal.originalPrice.isNotEmpty()) {
                        append(Loc.s(R.string.calendar_event_instead, deal.originalPrice))
                    }
                    append('\n')
                }
            }
            append(Loc.s(R.string.calendar_event_ends, endText))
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
