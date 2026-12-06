package com.floatplayer.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class VideoItem(
    val uri: String,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAdded: Long,
    val folder: String,
    val width: Int,
    val height: Int,
    val mime: String
)

data class SavedVideo(val uri: String, val title: String, val durationMs: Long, val time: Long)

fun VideoItem.toSaved() = SavedVideo(uri, title, durationMs, 0L)

class PrefsStore(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("float_player", Context.MODE_PRIVATE)

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) { sp.edit().putBoolean("onboarded", v).apply() }

    /** 0 = pure black, 1 = charcoal */
    var theme: Int
        get() = sp.getInt("theme", 0)
        set(v) { sp.edit().putInt("theme", v).apply() }

    /** 0 = small, 1 = medium, 2 = large */
    var floatSize: Int
        get() = sp.getInt("floatSize", 1)
        set(v) { sp.edit().putInt("floatSize", v).apply() }

    var defaultSpeed: Float
        get() = sp.getFloat("defaultSpeed", 1f)
        set(v) { sp.edit().putFloat("defaultSpeed", v).apply() }

    /** seconds, 0 = never hide */
    var autoHideSec: Int
        get() = sp.getInt("autoHideSec", 4)
        set(v) { sp.edit().putInt("autoHideSec", v).apply() }

    var rememberPosition: Boolean
        get() = sp.getBoolean("rememberPosition", true)
        set(v) { sp.edit().putBoolean("rememberPosition", v).apply() }

    var backgroundPlayback: Boolean
        get() = sp.getBoolean("backgroundPlayback", false)
        set(v) { sp.edit().putBoolean("backgroundPlayback", v).apply() }

    var autoPip: Boolean
        get() = sp.getBoolean("autoPip", true)
        set(v) { sp.edit().putBoolean("autoPip", v).apply() }

    var edgeSnap: Boolean
        get() = sp.getBoolean("edgeSnap", true)
        set(v) { sp.edit().putBoolean("edgeSnap", v).apply() }

    var rememberWindow: Boolean
        get() = sp.getBoolean("rememberWindow", true)
        set(v) { sp.edit().putBoolean("rememberWindow", v).apply() }

    var floatX: Int
        get() = sp.getInt("floatX", -1)
        set(v) { sp.edit().putInt("floatX", v).apply() }

    var floatY: Int
        get() = sp.getInt("floatY", -1)
        set(v) { sp.edit().putInt("floatY", v).apply() }

    var floatW: Int
        get() = sp.getInt("floatW", -1)
        set(v) { sp.edit().putInt("floatW", v).apply() }

    fun resetWindow() {
        sp.edit().remove("floatX").remove("floatY").remove("floatW").apply()
    }

    private fun readList(key: String): MutableList<SavedVideo> {
        val out = mutableListOf<SavedVideo>()
        try {
            val arr = JSONArray(sp.getString(key, "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(SavedVideo(o.getString("u"), o.optString("t"), o.optLong("d"), o.optLong("w")))
            }
        } catch (e: Exception) {
        }
        return out
    }

    private fun writeList(key: String, list: List<SavedVideo>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("u", it.uri).put("t", it.title).put("d", it.durationMs).put("w", it.time))
        }
        sp.edit().putString(key, arr.toString()).apply()
    }

    fun history(): List<SavedVideo> = readList("history")

    fun addHistory(v: SavedVideo) {
        val l = readList("history")
        val old = l.firstOrNull { it.uri == v.uri }
        l.removeAll { it.uri == v.uri }
        val dur = if (v.durationMs > 0) v.durationMs else (old?.durationMs ?: 0L)
        l.add(0, v.copy(durationMs = dur, time = System.currentTimeMillis()))
        writeList("history", l.take(100))
    }

    fun clearHistory() {
        sp.edit().remove("history").remove("positions").apply()
    }

    fun favorites(): List<SavedVideo> = readList("favorites")

    fun isFavorite(uri: String): Boolean = favorites().any { it.uri == uri }

    /** Returns the new favorite state. */
    fun toggleFavorite(v: SavedVideo): Boolean {
        val l = readList("favorites")
        val exists = l.any { it.uri == v.uri }
        return if (exists) {
            l.removeAll { it.uri == v.uri }
            writeList("favorites", l)
            false
        } else {
            l.add(0, v.copy(time = System.currentTimeMillis()))
            writeList("favorites", l)
            true
        }
    }

    fun getPosition(uri: String): Long = try {
        JSONObject(sp.getString("positions", "{}") ?: "{}").optLong(uri, 0L)
    } catch (e: Exception) {
        0L
    }

    fun setPosition(uri: String, pos: Long) {
        try {
            val o = JSONObject(sp.getString("positions", "{}") ?: "{}")
            if (o.length() > 300) {
                val keys = o.keys()
                val del = mutableListOf<String>()
                while (keys.hasNext() && del.size < 100) del.add(keys.next())
                del.forEach { o.remove(it) }
            }
            if (pos <= 0) o.remove(uri) else o.put(uri, pos)
            sp.edit().putString("positions", o.toString()).apply()
        } catch (e: Exception) {
        }
    }
}
