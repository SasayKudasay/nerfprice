package dev.ars.egsfreebies.data

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

object Dates {
    private val months = arrayOf(
        "янв.", "февр.", "мар.", "апр.", "мая", "июня",
        "июля", "авг.", "сент.", "окт.", "нояб.", "дек.",
    )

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
        val yearSuffix = if (local.year != nowLocal.year) " ${local.year}" else ""
        return String.format(
            Locale.US,
            "%d %s%s, %02d:%02d",
            local.dayOfMonth,
            months[local.monthValue - 1],
            yearSuffix,
            local.hour,
            local.minute,
        )
    }

    /**
     * Сколько осталось до [end]: «2 ч 15 мин.», «2 дня 4 ч», «меньше минуты».
     * Для прошедшего срока возвращает null.
     */
    fun remainingText(end: Instant, now: Instant = Instant.now()): String? {
        val millis = end.toEpochMilli() - now.toEpochMilli()
        if (millis <= 0L) return null
        val totalMinutes = millis / 60_000L
        // Неразрывные пробелы, чтобы «5 дней 9 ч» переносилось целиком.
        if (totalMinutes < 1L) return "меньше\u00A0минуты"
        if (totalMinutes < 60L) return "$totalMinutes\u00A0мин."
        val totalHours = totalMinutes / 60L
        if (totalHours < 24L) {
            val minutes = totalMinutes % 60L
            return buildString {
                append(totalHours).append("\u00A0ч")
                if (minutes > 0L) append('\u00A0').append(minutes).append("\u00A0мин.")
            }
        }
        val days = totalHours / 24L
        val hours = totalHours % 24L
        val dayWord = when {
            days % 10L == 1L && days % 100L != 11L -> "день"
            days % 10L in 2L..4L && days % 100L !in 12L..14L -> "дня"
            else -> "дней"
        }
        val prefix = if (days % 10L == 1L && days % 100L != 11L) "остался" else "осталось"
        return buildString {
            append(prefix).append('\u00A0').append(days).append('\u00A0').append(dayWord)
            if (hours > 0L) append('\u00A0').append(hours).append("\u00A0ч")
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
        return if (remaining == null) "До $formatted" else "До $formatted · $remaining"
    }

    fun isEndingSoon(end: Instant, now: Instant = Instant.now(), windowMs: Long = 2L * 60L * 60L * 1000L): Boolean {
        val left = end.toEpochMilli() - now.toEpochMilli()
        return left in 1..windowMs
    }
}
