package com.example.nightpage.guide

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class SolarFact(val label: String, val value: String)

data class SolarMoon(
    val name: String,
    val imageKey: String,
    val facts: List<SolarFact>,
    val text: String
)

data class SolarBodyInfo(
    val id: String,
    val name: String,
    val kind: String,
    val subtitle: String,
    val imageKey: String,
    val facts: List<SolarFact>,
    val text: String,
    val moons: List<SolarMoon>
)

/** The bundled Solar System guide data: facts, "about" text and major moons. */
object SolarSystemStore {
    private const val ASSET = "solarsystem.json"

    @Volatile
    private var cache: List<SolarBodyInfo>? = null

    suspend fun load(context: Context): List<SolarBodyInfo> {
        cache?.let { return it }
        return withContext(Dispatchers.IO) {
            cache?.let { return@withContext it }
            val json = context.applicationContext.assets.open(ASSET)
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = parse(json)
            cache = parsed
            parsed
        }
    }

    private fun parseFacts(array: JSONArray?): List<SolarFact> {
        val facts = ArrayList<SolarFact>()
        if (array == null) return facts
        for (i in 0 until array.length()) {
            val pair = array.optJSONArray(i) ?: continue
            val label = pair.optString(0, "")
            val value = pair.optString(1, "")
            if (label.isNotBlank() && value.isNotBlank()) facts += SolarFact(label, value)
        }
        return facts
    }

    private fun parse(json: String): List<SolarBodyInfo> {
        val root = JSONObject(json)
        val array = root.optJSONArray("bodies") ?: JSONArray()
        val bodies = ArrayList<SolarBodyInfo>(array.length())
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val moons = ArrayList<SolarMoon>()
            val moonArray = item.optJSONArray("moons") ?: JSONArray()
            for (j in 0 until moonArray.length()) {
                val moon = moonArray.getJSONObject(j)
                moons += SolarMoon(
                    name = moon.optString("name", ""),
                    imageKey = moon.optString("imageKey", ""),
                    facts = parseFacts(moon.optJSONArray("facts")),
                    text = moon.optString("text", "")
                )
            }
            bodies += SolarBodyInfo(
                id = item.optString("id", ""),
                name = item.optString("name", ""),
                kind = item.optString("kind", ""),
                subtitle = item.optString("subtitle", ""),
                imageKey = item.optString("imageKey", ""),
                facts = parseFacts(item.optJSONArray("facts")),
                text = item.optString("text", ""),
                moons = moons
            )
        }
        return bodies
    }
}
