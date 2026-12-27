package dev.ars.egsfreebies.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.MainActivity
import dev.ars.egsfreebies.R
import dev.ars.egsfreebies.data.DataCache

class FreebiesWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_WIDGET_REFRESH) {
            updateAll(context, refreshing = true)
            WidgetRefreshWorker.enqueue(context)
        }
    }

    companion object {
        const val ACTION_WIDGET_REFRESH = "dev.ars.egsfreebies.action.WIDGET_REFRESH"

        private val ROW_IDS = intArrayOf(
            R.id.widget_row_1,
            R.id.widget_row_2,
            R.id.widget_row_3,
            R.id.widget_row_4,
        )
        private val TITLE_IDS = intArrayOf(
            R.id.widget_item_title_1,
            R.id.widget_item_title_2,
            R.id.widget_item_title_3,
            R.id.widget_item_title_4,
        )
        private val META_IDS = intArrayOf(
            R.id.widget_item_meta_1,
            R.id.widget_item_meta_2,
            R.id.widget_item_meta_3,
            R.id.widget_item_meta_4,
        )

        fun updateAll(context: Context, refreshing: Boolean = false) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, FreebiesWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = buildViews(context, refreshing)
            for (id in ids) manager.updateAppWidget(id, views)
        }

        private fun buildViews(context: Context, refreshing: Boolean): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_freebies)
            val data = DataCache.load(context)
            val showUpcoming = data == null || data.current.isEmpty()
            val items = (if (showUpcoming) data?.upcoming else data?.current).orEmpty().take(ROW_IDS.size)

            views.setTextViewText(
                R.id.widget_title,
                if (showUpcoming) Loc.s(R.string.widget_title_upcoming) else Loc.s(R.string.widget_title_current),
            )
            views.setTextViewText(
                R.id.widget_subtitle,
                when {
                    refreshing -> Loc.s(R.string.widget_refreshing)
                    data == null -> Loc.s(R.string.widget_open_app_hint)
                    else -> data.regionLabel.ifBlank { Loc.s(R.string.widget_subtitle_fallback) }
                },
            )

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val refreshIntent = Intent(context, FreebiesWidgetProvider::class.java).apply {
                action = ACTION_WIDGET_REFRESH
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                1,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_refresh, refreshPending)
            views.setOnClickPendingIntent(R.id.widget_open, openPending)
            views.setOnClickPendingIntent(R.id.widget_header, openPending)

            for (index in ROW_IDS.indices) {
                val item = items.getOrNull(index)
                if (item == null) {
                    views.setViewVisibility(ROW_IDS[index], View.GONE)
                } else {
                    views.setViewVisibility(ROW_IDS[index], View.VISIBLE)
                    views.setTextViewText(TITLE_IDS[index], item.title)
                    views.setTextViewText(
                        META_IDS[index],
                        buildString {
                            append(item.store.shortLabel)
                            if (item.detail.isNotBlank()) append(" · ").append(item.detail)
                        },
                    )
                    views.setOnClickPendingIntent(ROW_IDS[index], openPending)
                }
            }
            views.setViewVisibility(R.id.widget_empty, if (items.isEmpty()) View.VISIBLE else View.GONE)
            views.setTextViewText(
                R.id.widget_empty,
                if (showUpcoming) Loc.s(R.string.widget_empty_upcoming) else Loc.s(R.string.widget_empty_current),
            )
            views.setTextViewText(
                R.id.widget_footer,
                when {
                    data == null -> ""
                    else -> Loc.s(R.string.widget_updated, data.updatedText)
                },
            )
            return views
        }
    }
}
