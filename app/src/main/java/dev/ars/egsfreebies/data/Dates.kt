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
}
