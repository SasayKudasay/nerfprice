package dev.ars.egsfreebies.notifications

import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
import dev.ars.egsfreebies.data.Dates
import dev.ars.egsfreebies.data.Deal
import dev.ars.egsfreebies.data.Freebie
import dev.ars.egsfreebies.data.StoreId
import java.time.Instant
import java.time.ZoneId

internal enum class DeadlineKind { FREEBIE, DISCOUNT }

/** Срок окончания раздачи или скидки, о котором можно напомнить. */
internal data class Deadline(
    val kind: DeadlineKind,
    val store: StoreId,
    val id: String,
    val title: String,
    val end: Instant,
    /** Короткая подпись скидки: «−50%, 1 999 ₽» или «бесплатно». */
    val detail: String,
    val baseKey: String,
)

internal data class ReminderStage(
    val key: String,
    val leadMs: Long,
)

internal object Deadlines {
    private const val HOUR_MS = 60L * 60L * 1000L

    /** Сначала более близкое напоминание, чтобы не прислать два подряд. */
    val STAGES = listOf(
        ReminderStage("2h", 2L * HOUR_MS),
        ReminderStage("24h", 24L * HOUR_MS),
    )

    fun fromFreebie(item: Freebie): Deadline = Deadline(
        kind = DeadlineKind.FREEBIE,
        store = item.store,
        id = item.id,
        title = item.title,
        end = item.end,
        detail = "",
        baseKey = "freebie:${item.store.key}:${item.id}:${item.end.epochSecond}",
    )

    fun fromDeal(deal: Deal): Deadline? {
        val end = deal.end ?: return null
        return Deadline(
            kind = DeadlineKind.DISCOUNT,
            store = deal.store,
            id = deal.id,
            title = deal.title,
            end = end,
            detail = if (deal.isFree) Loc.s(R.string.deadline_free) else "−${deal.discountPercent}%, ${deal.finalPrice}",
            baseKey = "deal:${deal.store.key}:${deal.id}:${end.epochSecond}",
        )
    }

    fun key(deadline: Deadline, stage: ReminderStage): String =
        "${deadline.baseKey}:${stage.key}"

    /** Ключ напоминания за 2 часа в формате версий до 1.5.0. */
    private fun legacyKey(deadline: Deadline): String =
        "${deadline.store.key}:${deadline.id}:${deadline.end.epochSecond}"

    /**
     * Напоминание уже отправлено. Для раздач учитываем и старый ключ, чтобы
     * после обновления не прислать повторное уведомление о той же раздаче.
     */
    fun isDone(deadline: Deadline, stage: ReminderStage, reminded: Set<String>): Boolean =
        key(deadline, stage) in reminded ||
            (deadline.kind == DeadlineKind.FREEBIE && legacyKey(deadline) in reminded)

    fun line(
        deadline: Deadline,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val endText = Dates.format(deadline.end, now, zone)
        val remaining = Dates.remainingText(deadline.end, now)
        val suffix = if (remaining != null) {
            Loc.s(R.string.deadline_suffix_with_remaining, endText, remaining)
        } else {
            Loc.s(R.string.deadline_suffix, endText)
        }
        return when (deadline.kind) {
            DeadlineKind.FREEBIE -> "• ${deadline.title} (${deadline.store.shortLabel}) — $suffix"
            DeadlineKind.DISCOUNT ->
                "• ${deadline.title} (${deadline.store.shortLabel}) — ${deadline.detail}, $suffix"
        }
    }
}
