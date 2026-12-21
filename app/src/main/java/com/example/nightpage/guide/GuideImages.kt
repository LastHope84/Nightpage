package com.example.nightpage.guide

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** One bundled Guide picture and the credit line that belongs with it. */
data class GuideImage(
    val key: String,
    val file: String,
    val title: String,
    val credit: String,
    val license: String,
    val source: String
)

object GuideImagesStore {
    private const val ASSET = "guide_images.json"

    @Volatile
    private var cache: Map<String, GuideImage>? = null

    suspend fun load(context: Context): Map<String, GuideImage> {
        cache?.let { return it }
        return withContext(Dispatchers.IO) {
            cache?.let { return@withContext it }
            val json = context.applicationContext.assets.open(ASSET)
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(json)
            val items = root.optJSONObject("items") ?: JSONObject()
            val result = LinkedHashMap<String, GuideImage>()
            for (key in items.keys()) {
                val item = items.optJSONObject(key) ?: continue
                result[key] = GuideImage(
                    key = key,
                    file = item.optString("file", ""),
                    title = item.optString("title", ""),
                    credit = item.optString("credit", ""),
                    license = item.optString("license", ""),
                    source = item.optString("source", "")
                )
            }
            cache = result
            result
        }
    }
}
