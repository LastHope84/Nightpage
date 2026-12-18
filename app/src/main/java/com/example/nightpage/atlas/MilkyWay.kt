package com.example.nightpage.atlas

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The diffuse sky as a small equirectangular brightness grid: RA 0..360 to
 * the right, Dec +90 at the top, values 0..1. Built from NASA's public
 * "Deep Star Maps 2020" by tools/build_milkyway.py, with point stars blurred
 * away so only the Milky Way and the Magellanic Clouds glow remains.
 */
data class MilkyWayMap(val cols: Int, val rows: Int, val values: FloatArray) {
    /** Bilinear brightness 0..1 at J2000 RA/Dec in degrees; wraps in RA. */
    fun luminance(raDeg: Double, decDeg: Double): Float {
        if (cols <= 0 || rows <= 0 || values.size < cols * rows) return 0f
        val fx = (((raDeg % 360.0) + 360.0) % 360.0) / 360.0 * cols - 0.5
        val fy = (90.0 - decDeg.coerceIn(-90.0, 90.0)) / 180.0 * rows - 0.5
        val x0 = kotlin.math.floor(fx).toInt()
        val y0 = kotlin.math.floor(fy).toInt()
        val tx = (fx - x0).toFloat()
        val ty = (fy - y0).toFloat()

        fun value(cx: Int, cy: Int): Float {
            val wx = ((cx % cols) + cols) % cols
            val wy = cy.coerceIn(0, rows - 1)
            return values[wy * cols + wx]
        }

        val top = value(x0, y0) * (1f - tx) + value(x0 + 1, y0) * tx
        val bottom = value(x0, y0 + 1) * (1f - tx) + value(x0 + 1, y0 + 1) * tx
        return (top * (1f - ty) + bottom * ty).coerceIn(0f, 1f)
    }

    companion object {
        val EMPTY = MilkyWayMap(0, 0, FloatArray(0))
    }
}

object MilkyWayStore {
    @Volatile
    private var cache: MilkyWayMap? = null

    suspend fun load(context: Context): MilkyWayMap {
        cache?.let { return it }
        return withContext(Dispatchers.IO) {
            cache?.let { return@withContext it }
            val map = runCatching {
                val text = context.applicationContext.assets.open("milkyway.json")
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
                val obj = JSONObject(text)
                val cols = obj.getInt("cols")
                val rows = obj.getInt("rows")
                val array = obj.getJSONArray("values")
                val values = FloatArray(cols * rows) { index -> array.getInt(index) / 255f }
                MilkyWayMap(cols, rows, values)
            }.getOrDefault(MilkyWayMap.EMPTY)
            cache = map
            map
        }
    }
}
