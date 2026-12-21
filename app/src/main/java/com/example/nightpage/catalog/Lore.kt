package com.example.nightpage.catalog

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class StarLore(val name: String, val text: String)
data class DeepSkyLore(val key: String, val text: String)
data class SolarLore(val name: String, val text: String)

/** A named star pattern with a centre and a suggested chart zoom. */
data class Asterism(
    val id: String,
    val name: String,
    val con: String,
    val raDeg: Double,
    val decDeg: Double,
    val fovDeg: Double,
    val text: String
)

/**
 * The bundled "about" text for constellations, bright stars, deep-sky
 * objects, asterisms and the solar system, keyed for lookup from the
 * information panel and the lore list in the catalogue.
 */
data class LoreCatalog(
    val constellations: Map<String, String>,
    val stars: List<StarLore>,
    val deepSky: List<DeepSkyLore>,
    val asterisms: List<Asterism>,
    val solar: List<SolarLore>
) {
    private val starMap: Map<String, String> by lazy {
        stars.associate { CatalogText.normalizeSearch(it.name) to it.text }
    }
    private val deepSkyMap: Map<String, String> by lazy {
        deepSky.associate { CatalogText.normalizeSearch(it.key) to it.text }
    }
    private val solarMap: Map<String, String> by lazy {
        solar.associate { CatalogText.normalizeSearch(it.name) to it.text }
    }

    fun starText(name: String): String? = starMap[CatalogText.normalizeSearch(name)]

    fun deepSkyText(deepSky: DeepSky): String? =
        deepSky.messier?.let { deepSkyMap["m$it"] }
            ?: deepSkyMap[CatalogText.normalizeSearch(deepSky.name)]

    fun constellationText(abbr: String): String? = constellations[abbr]

    fun solarText(label: String): String? = solarMap[CatalogText.normalizeSearch(label)]

    companion object {
        val EMPTY = LoreCatalog(
            constellations = emptyMap(),
            stars = emptyList(),
            deepSky = emptyList(),
            asterisms = emptyList(),
            solar = emptyList()
        )
    }
}

object LoreStore {
    private const val ASSET_LORE = "lore.json"

    @Volatile
    private var cache: LoreCatalog? = null

    suspend fun load(context: Context): LoreCatalog {
        cache?.let { return it }
        return withContext(Dispatchers.IO) {
            cache?.let { return@withContext it }
            val json = context.applicationContext.assets.open(ASSET_LORE)
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = parse(json)
            cache = parsed
            parsed
        }
    }

    private fun parse(json: String): LoreCatalog {
        val root = JSONObject(json)

        val constellations = LinkedHashMap<String, String>()
        val constellationJson = root.optJSONObject("constellations") ?: JSONObject()
        for (key in constellationJson.keys()) {
            constellations[key] = constellationJson.optString(key, "")
        }

        val stars = ArrayList<StarLore>()
        val starArray = root.optJSONArray("stars") ?: JSONArray()
        for (i in 0 until starArray.length()) {
            val item = starArray.getJSONObject(i)
            val name = item.optString("name", "")
            val text = item.optString("text", "")
            if (name.isNotBlank() && text.isNotBlank()) stars += StarLore(name, text)
        }

        val deepSky = ArrayList<DeepSkyLore>()
        val deepSkyArray = root.optJSONArray("deepsky") ?: JSONArray()
        for (i in 0 until deepSkyArray.length()) {
            val item = deepSkyArray.getJSONObject(i)
            val key = item.optString("key", "")
            val text = item.optString("text", "")
            if (key.isNotBlank() && text.isNotBlank()) deepSky += DeepSkyLore(key, text)
        }

        val asterisms = ArrayList<Asterism>()
        val asterismArray = root.optJSONArray("asterisms") ?: JSONArray()
        for (i in 0 until asterismArray.length()) {
            val item = asterismArray.getJSONObject(i)
            val id = item.optString("id", "")
            val name = item.optString("name", "")
            val con = item.optString("con", "")
            val text = item.optString("text", "")
            if (id.isNotBlank() && name.isNotBlank() && text.isNotBlank()) {
                asterisms += Asterism(
                    id = id,
                    name = name,
                    con = con,
                    raDeg = item.optDouble("ra", 0.0),
                    decDeg = item.optDouble("dec", 0.0),
                    fovDeg = item.optDouble("fov", 40.0),
                    text = text
                )
            }
        }

        val solar = ArrayList<SolarLore>()
        val solarArray = root.optJSONArray("solar") ?: JSONArray()
        for (i in 0 until solarArray.length()) {
            val item = solarArray.getJSONObject(i)
            val name = item.optString("name", "")
            val text = item.optString("text", "")
            if (name.isNotBlank() && text.isNotBlank()) solar += SolarLore(name, text)
        }

        return LoreCatalog(constellations, stars, deepSky, asterisms, solar)
    }
}
