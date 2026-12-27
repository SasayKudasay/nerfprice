package dev.ars.egsfreebies.data

import android.content.Context
import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
import dev.ars.egsfreebies.widget.FreebiesWidgetProvider
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.Locale

data class CachedWidgetItem(
    val store: StoreId,
    val title: String,
    val detail: String,
)

data class CachedWidgetData(
    val current: List<CachedWidgetItem>,
    val upcoming: List<CachedWidgetItem>,
    val updatedText: String,
    val regionLabel: String,
)

/** Последний успешный срез для виджета рабочего стола. */
object DataCache {
    private const val PREFS_NAME = "nerfprice_cache"
    private const val KEY_WIDGET = "widget_data_v1"
    private const val MAX_CURRENT = 8
    private const val MAX_UPCOMING = 4

    fun save(
        context: Context,
        snapshot: StoreSnapshot,
        region: RegionSelection,
        currencyOverride: String? = null,
    ) {
        val now = Instant.now()
        val current = ArrayList<CachedWidgetItem>()
        snapshot.current.forEach { item ->
            current.add(CachedWidgetItem(item.store, item.title, Loc.s(R.string.widget_detail_until, item.endText)))
        }
        snapshot.primeCurrent.forEach { item ->
            current.add(CachedWidgetItem(item.store, item.title, Loc.s(R.string.widget_detail_until, item.endText)))
        }
        snapshot.steamFree.take(4).forEach { item ->
            current.add(CachedWidgetItem(item.store, item.title, Loc.s(R.string.widget_detail_free)))
        }
        snapshot.gogFree.take(4).forEach { item ->
            current.add(CachedWidgetItem(item.store, item.title, Loc.s(R.string.widget_detail_free)))
        }
        val upcoming = ArrayList<CachedWidgetItem>()
        snapshot.upcoming.forEach { item ->
            upcoming.add(CachedWidgetItem(item.store, item.title, Loc.s(R.string.widget_detail_from, item.startText)))
        }
        snapshot.primeUpcoming.forEach { item ->
            upcoming.add(CachedWidgetItem(item.store, item.title, Loc.s(R.string.widget_detail_from, item.startText)))
        }

        val json = JSONObject().apply {
            put("current", JSONArray().apply { current.take(MAX_CURRENT).forEach { put(itemJson(it)) } })
            put("upcoming", JSONArray().apply { upcoming.take(MAX_UPCOMING).forEach { put(itemJson(it)) } })
            put("updatedText", Dates.format(now, now))
            val currencyLabel = currencyOverride?.uppercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
                ?: Loc.s(R.string.widget_currency_stores)
            put("regionLabel", "${region.name} · $currencyLabel")
            put("savedAt", System.currentTimeMillis())
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_WIDGET, json.toString())
            .apply()
        FreebiesWidgetProvider.updateAll(context.applicationContext)
    }

    fun load(context: Context): CachedWidgetData? {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_WIDGET, null)
            ?: return null
        return try {
            val json = JSONObject(raw)
            CachedWidgetData(
                current = parseItems(json.optJSONArray("current")),
                upcoming = parseItems(json.optJSONArray("upcoming")),
                updatedText = json.stringOrNull("updatedText").orEmpty(),
                regionLabel = json.stringOrNull("regionLabel").orEmpty(),
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun itemJson(item: CachedWidgetItem): JSONObject = JSONObject().apply {
        put("store", item.store.key)
        put("title", item.title)
        put("detail", item.detail)
    }

    private fun parseItems(array: JSONArray?): List<CachedWidgetItem> {
        if (array == null) return emptyList()
        val result = ArrayList<CachedWidgetItem>()
        for (obj in array.objects()) {
            val store = StoreId.fromKey(obj.stringOrNull("store")) ?: continue
            val title = obj.stringOrNull("title")?.trim().orEmpty()
            if (title.isEmpty()) continue
            result.add(
                CachedWidgetItem(
                    store = store,
                    title = title,
                    detail = obj.stringOrNull("detail").orEmpty(),
                ),
            )
        }
        return result
    }
}
