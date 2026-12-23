package dev.ars.egsfreebies.data

import org.json.JSONArray
import org.json.JSONObject

internal fun JSONObject.stringOrNull(key: String): String? {
    if (!has(key) || isNull(key)) return null
    return opt(key) as? String
}

internal fun JSONObject.string(key: String): String = stringOrNull(key) ?: ""

internal fun JSONObject.longOrNull(key: String): Long? {
    if (!has(key) || isNull(key)) return null
    return (opt(key) as? Number)?.toLong()
}

internal fun JSONObject.intOrNull(key: String): Int? = longOrNull(key)?.toInt()

internal fun JSONArray.objects(): List<JSONObject> {
    val result = ArrayList<JSONObject>(length())
    for (index in 0 until length()) {
        optJSONObject(index)?.let(result::add)
    }
    return result
}
