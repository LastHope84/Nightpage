package com.example.nightpage.atlas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

/** One anchor: a point in the artwork's pixel grid and the J2000 sky position it sits on. */
data class ArtAnchor(val x: Float, val y: Float, val raDeg: Double, val decDeg: Double)

/** A constellation drawing: tinted WebP asset plus the three star anchors. */
data class ConstellationArt(
    val abbr: String,
    val file: String,
    val width: Int,
    val height: Int,
    val anchors: List<ArtAnchor>
)

/**
 * Stellarium's modern constellation illustrations, converted by
 * tools/build_constellation_art.py. The list is tiny; the WebP bitmaps are
 * decoded on demand and kept in a small LRU so memory stays modest.
 */
object ConstellationArtStore {
    @Volatile
    private var cache: List<ConstellationArt>? = null

    suspend fun all(context: Context): List<ConstellationArt> {
        cache?.let { return it }
        return withContext(Dispatchers.IO) {
            cache?.let { return@withContext it }
            val parsed = runCatching {
                val text = context.applicationContext.assets
                    .open("constellation_art.json")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                val root = JSONArray(text)
                buildList {
                    for (i in 0 until root.length()) {
                        val item = root.getJSONObject(i)
                        val array = item.getJSONArray("anchors")
                        val anchors = ArrayList<ArtAnchor>(array.length())
                        for (a in 0 until array.length()) {
                            val row = array.getJSONArray(a)
                            anchors += ArtAnchor(
                                x = row.getDouble(0).toFloat(),
                                y = row.getDouble(1).toFloat(),
                                raDeg = row.getDouble(2),
                                decDeg = row.getDouble(3)
                            )
                        }
                        add(
                            ConstellationArt(
                                abbr = item.getString("abbr"),
                                file = item.getString("file"),
                                width = item.getInt("width"),
                                height = item.getInt("height"),
                                anchors = anchors
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
            cache = parsed
            parsed
        }
    }

    private val bitmaps = object : LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean = size > 12
    }

    /** Decodes an artwork WebP on demand, keeping a small LRU of recent ones. */
    fun bitmap(context: Context, file: String): Bitmap? = synchronized(bitmaps) {
        bitmaps[file] ?: runCatching {
            context.applicationContext.assets.open(file).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()?.also { bitmaps[file] = it }
    }
}
