package com.example.nightpage.catalog

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.example.nightpage.astro.Equatorial
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class SearchKind { STAR, DEEP_SKY, BODY }

data class SearchHit(val kind: SearchKind, val id: Long, val label: String, val sub: String)

data class Constellation(
    val abbr: String,
    val name: String,
    val genitive: String,
    /** 1 for the 22 major constellations, 2 and 3 for the rest. */
    val rank: Int,
    /** Figure lines: each is a list of J2000 points joined in order. */
    val lines: List<List<Equatorial>>,
    /** IAU boundary rings (closed polygons, J2000). */
    val bounds: List<List<Equatorial>>,
    /** Where the constellation's name sits on a chart. */
    val labelRaDeg: Double,
    val labelDecDeg: Double
)

/**
 * The bundled catalogues (HYG stars and OpenNGC deep-sky objects) as a local
 * SQLite asset, plus the constellation names, figures and boundaries as JSON.
 * Every read happens off the main thread; the first call copies the database
 * out of the APK once, then opens it read-only.
 */
object CatalogRepository {
    private const val ASSET_DB = "nightpage.db"
    private const val ASSET_CONSTELLATIONS = "constellations.json"
    private const val DB_VERSION = 2
    private const val PREFS = "nightpage_prefs"
    private const val KEY_DB_VERSION = "catalog_db_version"

    private const val STAR_COLUMNS =
        "id, ra, dec, mag, name, bayer, flam, con, spec, ci, dist, hip, hd, hr, pmra, pmdec, var"
    private const val DEEP_COLUMNS =
        "id, name, type, ra, dec, con, maj, min, posang, bmag, vmag, surfbr, hubble, messier, common, identifiers, notes"

    @Volatile
    private var database: SQLiteDatabase? = null
    private val lock = Any()

    @Volatile
    private var constellationCache: List<Constellation>? = null

    private fun open(context: Context): SQLiteDatabase {
        database?.let { return it }
        synchronized(lock) {
            database?.let { return it }
            val app = context.applicationContext
            val dir = File(app.filesDir, "catalog").apply { mkdirs() }
            val target = File(dir, ASSET_DB)
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val upToDate = target.exists() &&
                target.length() > 0L &&
                prefs.getInt(KEY_DB_VERSION, 0) == DB_VERSION
            if (!upToDate) {
                // Copy to a temporary file first, so an interrupted copy never
                // leaves a half database that looks complete on the next launch.
                val temp = File(dir, "$ASSET_DB.tmp")
                app.assets.open(ASSET_DB).use { input ->
                    temp.outputStream().use { output -> input.copyTo(output, 128 * 1024) }
                }
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                prefs.edit()
                    .putInt(KEY_DB_VERSION, DB_VERSION)
                    .apply()
            }
            val opened = SQLiteDatabase.openDatabase(
                target.absolutePath, null, SQLiteDatabase.OPEN_READONLY
            )
            database = opened
            return opened
        }
    }

    // ---- Stars ----

    private fun Cursor.toStar(): Star = Star(
        id = getLong(0),
        raDeg = getDouble(1),
        decDeg = getDouble(2),
        mag = getDouble(3),
        name = getString(4) ?: "",
        bayer = getString(5) ?: "",
        flam = if (isNull(6)) null else getInt(6),
        con = getString(7) ?: "",
        spec = getString(8) ?: "",
        ci = if (isNull(9)) null else getDouble(9),
        distPc = if (isNull(10)) null else getDouble(10),
        hip = if (isNull(11)) null else getInt(11),
        hd = if (isNull(12)) null else getInt(12),
        hr = if (isNull(13)) null else getInt(13),
        pmRa = if (isNull(14)) null else getDouble(14),
        pmDec = if (isNull(15)) null else getDouble(15),
        variable = getString(16) ?: ""
    )

    private fun queryStars(
        db: SQLiteDatabase,
        raFrom: Double,
        raTo: Double,
        decFrom: Double,
        decTo: Double,
        magLimit: Double
    ): List<Star> {
        val stars = ArrayList<Star>(512)
        db.rawQuery(
            "SELECT $STAR_COLUMNS FROM stars WHERE ra >= ? AND ra <= ? AND dec >= ? AND dec <= ? AND mag <= ? ORDER BY mag",
            arrayOf(raFrom.toString(), raTo.toString(), decFrom.toString(), decTo.toString(), magLimit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) stars += cursor.toStar()
        }
        return stars
    }

    private fun raSegments(raCenterDeg: Double, halfWidthDeg: Double): List<Pair<Double, Double>> {
        if (halfWidthDeg >= 180.0) return listOf(0.0 to 360.0)
        val center = ((raCenterDeg % 360.0) + 360.0) % 360.0
        val low = center - halfWidthDeg
        val high = center + halfWidthDeg
        return when {
            low < 0.0 -> listOf(0.0 to high, low + 360.0 to 360.0)
            high > 360.0 -> listOf(low to 360.0, 0.0 to high - 360.0)
            else -> listOf(low to high)
        }
    }

    /** Stars inside a window of the sky, brightest first. */
    suspend fun starsNear(
        context: Context,
        raCenterDeg: Double,
        raHalfWidthDeg: Double,
        decMinDeg: Double,
        decMaxDeg: Double,
        magLimit: Double
    ): List<Star> = withContext(Dispatchers.IO) {
        val db = open(context)
        val decFrom = decMinDeg.coerceIn(-90.0, 90.0)
        val decTo = decMaxDeg.coerceIn(-90.0, 90.0)
        if (decFrom > decTo) return@withContext emptyList()
        val stars = ArrayList<Star>()
        for ((from, to) in raSegments(raCenterDeg, raHalfWidthDeg)) {
            stars += queryStars(db, from, to, decFrom, decTo, magLimit)
        }
        stars.sortBy { it.mag }
        stars
    }

    /** Every star brighter than [magLimit] — the horizon dome's sky. */
    suspend fun allStars(context: Context, magLimit: Double): List<Star> = withContext(Dispatchers.IO) {
        val db = open(context)
        val stars = ArrayList<Star>(2048)
        db.rawQuery(
            "SELECT $STAR_COLUMNS FROM stars WHERE mag <= ? ORDER BY mag",
            arrayOf(magLimit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) stars += cursor.toStar()
        }
        stars
    }

    suspend fun star(context: Context, id: Long): Star? = withContext(Dispatchers.IO) {
        open(context).rawQuery(
            "SELECT $STAR_COLUMNS FROM stars WHERE id = ?",
            arrayOf(id.toString())
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toStar() else null }
    }

    /** The brightest star carrying a proper name, for lore list entries. */
    suspend fun starByName(context: Context, name: String): Star? = withContext(Dispatchers.IO) {
        open(context).rawQuery(
            "SELECT $STAR_COLUMNS FROM stars WHERE name = ? ORDER BY mag LIMIT 1",
            arrayOf(name)
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toStar() else null }
    }

    // ---- Deep sky ----

    private fun Cursor.toDeepSky(): DeepSky = DeepSky(
        id = getLong(0),
        name = getString(1) ?: "",
        type = getString(2) ?: "",
        raDeg = getDouble(3),
        decDeg = getDouble(4),
        con = getString(5) ?: "",
        majorArcmin = if (isNull(6)) null else getDouble(6),
        minorArcmin = if (isNull(7)) null else getDouble(7),
        posAngleDeg = if (isNull(8)) null else getDouble(8),
        bMag = if (isNull(9)) null else getDouble(9),
        vMag = if (isNull(10)) null else getDouble(10),
        surfaceBrightness = if (isNull(11)) null else getDouble(11),
        hubble = getString(12) ?: "",
        messier = if (isNull(13)) null else getInt(13),
        common = getString(14) ?: "",
        identifiers = getString(15) ?: "",
        notes = getString(16) ?: ""
    )

    private fun queryDeepSky(
        db: SQLiteDatabase,
        raFrom: Double,
        raTo: Double,
        decFrom: Double,
        decTo: Double
    ): List<DeepSky> {
        val objects = ArrayList<DeepSky>(256)
        db.rawQuery(
            "SELECT $DEEP_COLUMNS FROM deepsky WHERE ra >= ? AND ra <= ? AND dec >= ? AND dec <= ?",
            arrayOf(raFrom.toString(), raTo.toString(), decFrom.toString(), decTo.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) objects += cursor.toDeepSky()
        }
        return objects
    }

    suspend fun deepSkyNear(
        context: Context,
        raCenterDeg: Double,
        raHalfWidthDeg: Double,
        decMinDeg: Double,
        decMaxDeg: Double
    ): List<DeepSky> = withContext(Dispatchers.IO) {
        val db = open(context)
        val decFrom = decMinDeg.coerceIn(-90.0, 90.0)
        val decTo = decMaxDeg.coerceIn(-90.0, 90.0)
        if (decFrom > decTo) return@withContext emptyList()
        val objects = ArrayList<DeepSky>()
        for ((from, to) in raSegments(raCenterDeg, raHalfWidthDeg)) {
            objects += queryDeepSky(db, from, to, decFrom, decTo)
        }
        objects
    }

    /**
     * The curated deep-sky set for the whole-sky dome: every Messier object
     * plus the brighter named objects. Keeps the dome readable instead of
     * drawing thousands of faint galaxies.
     */
    suspend fun deepSkyHighlights(context: Context, magLimit: Double = 8.0): List<DeepSky> =
        withContext(Dispatchers.IO) {
            val db = open(context)
            val objects = ArrayList<DeepSky>(160)
            db.rawQuery(
                "SELECT $DEEP_COLUMNS FROM deepsky " +
                    "WHERE messier IS NOT NULL OR (common != '' AND COALESCE(vmag, bmag, 99) <= ?)",
                arrayOf(magLimit.toString())
            ).use { cursor ->
                while (cursor.moveToNext()) objects += cursor.toDeepSky()
            }
            objects
        }

    /** The Messier catalogue, M 1 to M 110, in catalogue order. */
    suspend fun messierObjects(context: Context): List<DeepSky> = withContext(Dispatchers.IO) {
        val db = open(context)
        val objects = ArrayList<DeepSky>(112)
        db.rawQuery(
            "SELECT $DEEP_COLUMNS FROM deepsky WHERE messier IS NOT NULL ORDER BY messier",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) objects += cursor.toDeepSky()
        }
        objects
    }

    suspend fun allDeepSky(context: Context): List<DeepSky> = withContext(Dispatchers.IO) {
        val db = open(context)
        val objects = ArrayList<DeepSky>(12578)
        db.rawQuery("SELECT $DEEP_COLUMNS FROM deepsky", null).use { cursor ->
            while (cursor.moveToNext()) objects += cursor.toDeepSky()
        }
        objects
    }

    suspend fun deepSky(context: Context, id: Long): DeepSky? = withContext(Dispatchers.IO) {
        open(context).rawQuery(
            "SELECT $DEEP_COLUMNS FROM deepsky WHERE id = ?",
            arrayOf(id.toString())
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toDeepSky() else null }
    }

    // ---- Search ----

    suspend fun search(context: Context, rawQuery: String, limit: Int = 30): List<SearchHit> =
        withContext(Dispatchers.IO) {
            val query = CatalogText.normalizeSearch(rawQuery)
            if (query.isEmpty()) return@withContext emptyList()
            val db = open(context)
            val hits = ArrayList<SearchHit>()

            // Catalogue numbers are answered straight from the stars table.
            val numberMatch = Regex("^(hip|hd|hr)(\\d+)$").matchEntire(query)
            if (numberMatch != null) {
                val column = numberMatch.groupValues[1].uppercase()
                val value = numberMatch.groupValues[2].toLongOrNull()
                if (value != null) {
                    db.rawQuery(
                        "SELECT $STAR_COLUMNS FROM stars WHERE $column = ? ORDER BY mag LIMIT 10",
                        arrayOf(value.toString())
                    ).use { cursor ->
                        while (cursor.moveToNext()) {
                            val star = cursor.toStar()
                            hits += SearchHit(
                                SearchKind.STAR, star.id, CatalogText.starTitle(star),
                                star.con
                            )
                        }
                    }
                }
            }

            val upper = query + "\uFFFF"
            db.rawQuery(
                "SELECT kind, ref, label, sub, MIN(rank) AS r, MIN(length(term)) AS len " +
                    "FROM search WHERE term >= ? AND term < ? " +
                    "GROUP BY kind, ref ORDER BY len, r LIMIT ?",
                arrayOf(query, upper, limit.toString())
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val kind = when (cursor.getString(0)) {
                        "star" -> SearchKind.STAR
                        "deepsky" -> SearchKind.DEEP_SKY
                        else -> null
                    }
                    if (kind != null) {
                        val hit = SearchHit(kind, cursor.getLong(1), cursor.getString(2), cursor.getString(3) ?: "")
                        val duplicate = hits.any { it.kind == hit.kind && it.id == hit.id }
                        if (!duplicate) hits += hit
                    }
                }
            }
            hits
        }

    // ---- Constellations ----

    private fun parsePoints(array: JSONArray): List<Equatorial> {
        val points = ArrayList<Equatorial>(array.length())
        for (i in 0 until array.length()) {
            val pair = array.getJSONArray(i)
            var ra = pair.getDouble(0)
            if (ra < 0.0) ra += 360.0
            points += Equatorial(ra % 360.0, pair.getDouble(1))
        }
        return points
    }

    private fun parseConstellations(json: String): List<Constellation> {
        val root = JSONArray(json)
        val result = ArrayList<Constellation>(root.length())
        for (i in 0 until root.length()) {
            val item = root.getJSONObject(i)
            val abbr = item.getString("abbr")
            val name = item.getString("name")
            val genitive = item.getString("genitive")
            val lines = ArrayList<List<Equatorial>>()
            val lineArray = item.getJSONArray("lines")
            for (l in 0 until lineArray.length()) {
                val segment = parsePoints(lineArray.getJSONArray(l))
                if (segment.size >= 2) lines += segment
            }
            val bounds = ArrayList<List<Equatorial>>()
            val boundArray = item.getJSONArray("bounds")
            for (b in 0 until boundArray.length()) {
                val ring = parsePoints(boundArray.getJSONArray(b))
                if (ring.size >= 3) bounds += ring
            }
            // Label position: the mean direction of the figure's points. It is
            // the middle of the figure on the sky, not a chart-space average,
            // so figures straddling the 0h line don't land in the wrong place.
            var x = 0.0
            var y = 0.0
            var z = 0.0
            for (segment in lines) for (point in segment) {
                val ra = Math.toRadians(point.raDeg)
                val dec = Math.toRadians(point.decDeg)
                x += cos(dec) * cos(ra)
                y += cos(dec) * sin(ra)
                z += sin(dec)
            }
            val length = sqrt(x * x + y * y + z * z)
            val labelRa: Double
            val labelDec: Double
            if (length > 1e-6) {
                labelRa = ((Math.toDegrees(kotlin.math.atan2(y, x)) + 360.0) % 360.0)
                labelDec = Math.toDegrees(kotlin.math.asin((z / length).coerceIn(-1.0, 1.0)))
            } else {
                labelRa = 0.0
                labelDec = 0.0
            }
            result += Constellation(
                abbr, name, genitive, item.optInt("rank", 3), lines, bounds, labelRa, labelDec
            )
        }
        return result
    }

    suspend fun constellations(context: Context): List<Constellation> {
        constellationCache?.let { return it }
        return withContext(Dispatchers.IO) {
            constellationCache?.let { return@withContext it }
            val json = context.applicationContext.assets.open(ASSET_CONSTELLATIONS)
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = parseConstellations(json)
            constellationCache = parsed
            parsed
        }
    }
}
