package com.scooterdash

import android.content.Context
import android.graphics.Bitmap
import android.media.session.MediaController
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Every tile you can put on the dashboard. Add your own here + in TileContent(). */
enum class TileType(val label: String, val weight: Float) {
    SPEED("Speed", 1f),
    MAP("Map", 2f),
    MUSIC("Music", 1f),
    NOTIFS("Notifications", 1f),
    CLOCK("Clock", 1f)
}

/** cols = columns left to right, each column = tiles stacked top to bottom. */
data class Config(
    val cols: List<List<TileType>>,
    val apps: List<String>,
    val darkMap: Boolean = true
)

object ConfigStore {
    private const val PREF = "dash"
    private val default = Config(
        cols = listOf(
            listOf(TileType.MAP),
            listOf(TileType.SPEED, TileType.MUSIC),
            listOf(TileType.NOTIFS)
        ),
        apps = emptyList()
    )

    fun load(ctx: Context): Config = try {
        val s = ctx.getSharedPreferences(PREF, 0).getString("cfg", null) ?: return default
        val o = JSONObject(s)
        val a = o.getJSONArray("cols")
        val cols = (0 until a.length()).map { i ->
            val c = a.getJSONArray(i)
            (0 until c.length()).mapNotNull { j ->
                runCatching { TileType.valueOf(c.getString(j)) }.getOrNull()
            }
        }.filter { it.isNotEmpty() }
        val ap = o.getJSONArray("apps")
        val apps = (0 until ap.length()).map { ap.getString(it) }
        Config(cols.ifEmpty { default.cols }, apps, o.optBoolean("darkMap", true))
    } catch (e: Exception) {
        default
    }

    fun save(ctx: Context, c: Config) {
        val o = JSONObject()
        o.put("cols", JSONArray(c.cols.map { col -> JSONArray(col.map { it.name }) }))
        o.put("apps", JSONArray(c.apps))
        o.put("darkMap", c.darkMap)
        ctx.getSharedPreferences(PREF, 0).edit().putString("cfg", o.toString()).apply()
    }
}

data class NotifItem(val key: String, val app: String, val title: String, val text: String, val time: Long)

data class MusicState(
    val title: String = "",
    val artist: String = "",
    val art: Bitmap? = null,
    val playing: Boolean = false
)

/** Shared state written by NotifService, read by the UI. */
object DashState {
    val notifs = MutableStateFlow<List<NotifItem>>(emptyList())
    val music = MutableStateFlow(MusicState())
    @Volatile var controller: MediaController? = null
}
