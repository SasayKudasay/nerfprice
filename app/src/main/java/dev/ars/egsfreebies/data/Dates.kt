package dev.ars.egsfreebies.data

import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

object Dates {
    private fun monthShort(month: Int): String =
        Loc.array(R.array.dates_months_short)[month - 1]

    fun parseIso(value: String?): Instant? {
        if (value.isNullOrBlank()) return null
        return try {
            OffsetDateTime.parse(value).toInstant()
        } catch (_: Exception) {
            try {
                Instant.parse(value)
            } catch (_: Exception) {
                null
            }
        }
    }

    fun format(
        instant: Instant,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val local = ZonedDateTime.ofInstant(instant, zone)
        val nowLocal = ZonedDateTime.ofInstant(now, zone)
        val month = monthShort(local.monthValue)
        return if (local.year != nowLocal.year) {
            Loc.s(
                R.string.dates_format_with_year,
                local.dayOfMonth,
                month,
                local.year,
                local.hour,
                local.minute,
            )
        } else {
            Loc.s(
                R.string.dates_format_no_year,
                local.dayOfMonth,
                month,
                local.hour,
                local.minute,
            )
        }
    }

    /**
     * Сколько осталось до [end]: «2 ч 15 мин.», «2 дня 4 ч», «меньше минуты».
     * Для прошедшего срока возвращает null.
     */
    fun remainingText(end: Instant, now: Instant = Instant.now()): String? {
        val millis = end.toEpochMilli() - now.toEpochMilli()
        if (millis <= 0L) return null
        val totalMinutes = millis / 60_000L
        if (totalMinutes < 1L) return Loc.s(R.string.dates_less_than_minute)
        if (totalMinutes < 60L) return Loc.s(R.string.dates_minutes_remaining, totalMinutes)
        val totalHours = totalMinutes / 60L
        if (totalHours < 24L) {
            val minutes = totalMinutes % 60L
            return if (minutes == 0L) {
                Loc.s(R.string.dates_hours_remaining, totalHours)
            } else {
                Loc.s(R.string.dates_hours_minutes_remaining, totalHours, minutes)
            }
        }
        val days = totalHours / 24L
        val hours = totalHours % 24L
        return if (hours == 0L) {
            Loc.qty(R.plurals.dates_remaining_days, days.toInt())
        } else {
            Loc.qty(R.plurals.dates_remaining_days_hours, days.toInt(), hours.toInt())
        }
    }

    /** Текст срока: «До 5 янв., 21:00 · осталось 2 дня 4 ч». */
    fun deadlineText(
        end: Instant,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val formatted = format(end, now, zone)
        val remaining = remainingText(end, now)
        return if (remaining == null) {
            Loc.s(R.string.dates_until, formatted)
        } else {
            Loc.s(R.string.dates_until_with_remaining, formatted, remaining)
        }
    }

    fun isEndingSoon(end: Instant, now: Instant = Instant.now(), windowMs: Long = 2L * 60L * 60L * 1000L): Boolean {
        val left = end.toEpochMilli() - now.toEpochMilli()
        return left in 1..windowMs
    }
}
