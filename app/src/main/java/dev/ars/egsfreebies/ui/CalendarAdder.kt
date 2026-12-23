package dev.ars.egsfreebies.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import dev.ars.egsfreebies.data.Freebie

/**
 * Добавляет будущую раздачу в календарь через стандартный ACTION_INSERT:
 * разрешения на календарь не нужны, пользователь сам сохраняет событие.
 */
object CalendarAdder {
    private const val EVENT_DURATION_MS = 60L * 60L * 1000L

    fun add(context: Context, item: Freebie): Boolean {
        val startMs = item.start.toEpochMilli()
        val title = "Бесплатно: ${item.title} (${item.store.label})"
        val description = buildString {
            append("Раздача в ").append(item.store.label).append('\n')
            append("Начало: ").append(item.startText).append('\n')
            append("Окончание: ").append(item.endText).append('\n')
            append(item.url)
        }
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMs + EVENT_DURATION_MS)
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
