package com.example.nightpage

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.random.Random

data class EpicPicture(
    val dateUtc: String,
    val imageName: String,
    val imageUrl: String,
    val caption: String
)

/** Reads the latest Earth picture from NASA EPIC's natural-colour list. */
internal fun parseEpicJson(raw: String): EpicPicture? = runCatching {
    val array = JSONArray(raw)
    if (array.length() == 0) return@runCatching null
    // EPIC's list is not sorted; the newest picture is the one with the
    // latest date string.
    var best: EpicPicture? = null
    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val date = item.optString("date", "")
        val image = item.optString("image", "")
        if (date.length < 10 || image.isBlank()) continue
        val ymd = date.substring(0, 10).split("-")
        if (ymd.size != 3) continue
        val candidate = EpicPicture(
            dateUtc = date,
            imageName = image,
            imageUrl = "https://epic.gsfc.nasa.gov/archive/natural/${ymd[0]}/${ymd[1]}/${ymd[2]}/jpg/$image.jpg",
            caption = item.optString("caption", "")
        )
        if (best == null || candidate.dateUtc > best.dateUtc) best = candidate
    }
    best
}.getOrNull()

private val EPIC_DATE_IN: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH)
private val EPIC_DATE_OUT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy · HH:mm 'UTC'", Locale.ENGLISH)

private fun epicDateText(raw: String): String = try {
    LocalDateTime.parse(raw, EPIC_DATE_IN).format(EPIC_DATE_OUT)
} catch (_: DateTimeParseException) {
    raw
}

private fun epicAgeHours(raw: String): Long? = runCatching {
    val taken = LocalDateTime.parse(raw, EPIC_DATE_IN).toInstant(ZoneOffset.UTC).toEpochMilli()
    (System.currentTimeMillis() - taken) / 3_600_000L
}.getOrNull()

private enum class PictureSource(val label: String) {
    EARTH("Earth from L1"),
    GALLERY("NASA gallery")
}

private enum class GalleryCategory(val label: String, val query: String?) {
    ANY("Any", null),
    EARTH("Earth", "Earth from space"),
    NEBULAE("Nebulae", "nebula Hubble"),
    GALAXIES("Galaxies", "galaxy Hubble"),
    PLANETS("Planets", "Jupiter Saturn Mars planet"),
    MOONS("Moons", "Moon Europa Titan"),
    MISSIONS("Missions", "astronaut space station rocket launch")
}

private val ANY_GALLERY_QUERIES = listOf(
    "nebula Hubble", "galaxy Hubble", "Earth from space", "Jupiter planet",
    "Saturn Cassini", "Mars planet", "Moon", "astronaut", "rocket launch",
    "space station", "Sun Solar Dynamics Observatory", "Andromeda galaxy"
)

data class NasaGalleryItem(
    val nasaId: String,
    val title: String,
    val description: String,
    val imageUrl: String,
    val center: String,
    val date: String,
    val sourceUrl: String
)

/** Parses NASA's Image Library search reply into usable gallery entries. */
internal fun parseNasaGalleryItems(raw: String): List<NasaGalleryItem> = runCatching {
    val root = JSONObject(raw)
    val collection = root.optJSONObject("collection") ?: return@runCatching emptyList()
    val items = collection.optJSONArray("items") ?: return@runCatching emptyList()
    val result = ArrayList<NasaGalleryItem>()
    for (i in 0 until items.length()) {
        val item = items.optJSONObject(i) ?: continue
        val data = item.optJSONArray("data")?.optJSONObject(0) ?: continue
        val nasaId = data.optString("nasa_id", "")
        val title = data.optString("title", "")
        if (nasaId.isBlank() || title.isBlank()) continue
        val links = item.optJSONArray("links") ?: continue
        var href: String? = null
        for (j in 0 until links.length()) {
            val link = links.optJSONObject(j)?.optString("href", "").orEmpty()
            if (link.isBlank()) continue
            if (link.contains("~medium.")) {
                href = link
                break
            }
            if (href == null) href = link
        }
        if (href.isNullOrBlank()) continue
        val imageUrl = href.replace("~small.", "~medium.").replace("~thumb.", "~medium.")
        val description = data.optString("description", "")
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        result += NasaGalleryItem(
            nasaId = nasaId,
            title = title.trim(),
            description = description,
            imageUrl = imageUrl,
            center = data.optString("center", "").trim(),
            date = data.optString("date_created", "").take(10),
            sourceUrl = "https://images.nasa.gov/details/$nasaId"
        )
    }
    result
}.getOrDefault(emptyList())

private fun galleryItemToJson(item: NasaGalleryItem): String = JSONObject().apply {
    put("nasa_id", item.nasaId)
    put("title", item.title)
    put("description", item.description)
    put("image_url", item.imageUrl)
    put("center", item.center)
    put("date", item.date)
    put("source_url", item.sourceUrl)
}.toString()

private fun parseCachedGalleryItem(raw: String): NasaGalleryItem? = runCatching {
    val obj = JSONObject(raw)
    val nasaId = obj.optString("nasa_id", "")
    val imageUrl = obj.optString("image_url", "")
    if (nasaId.isBlank() || imageUrl.isBlank()) return@runCatching null
    NasaGalleryItem(
        nasaId = nasaId,
        title = obj.optString("title", ""),
        description = obj.optString("description", ""),
        imageUrl = imageUrl,
        center = obj.optString("center", ""),
        date = obj.optString("date", ""),
        sourceUrl = obj.optString("source_url", "https://images.nasa.gov/details/$nasaId")
    )
}.getOrNull()

private data class GalleryResult(
    val item: NasaGalleryItem,
    val bitmap: android.graphics.Bitmap,
    val bytes: ByteArray
)

private suspend fun fetchGalleryPicture(category: GalleryCategory): GalleryResult = withContext(Dispatchers.IO) {
    val query = category.query ?: ANY_GALLERY_QUERIES[Random.nextInt(ANY_GALLERY_QUERIES.size)]
    val encoded = URLEncoder.encode(query, "UTF-8")
    val raw = SkyNet.getText(
        "https://images-api.nasa.gov/search?q=$encoded&media_type=image&page_size=20"
    )
    val items = parseNasaGalleryItems(raw)
    if (items.isEmpty()) throw java.io.IOException("No pictures found for that search")
    val order = items.indices.shuffled().take(8)
    var lastError: Exception? = null
    for (index in order) {
        val item = items[index]
        try {
            val bytes = SkyNet.getBytes(item.imageUrl)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw java.io.IOException("Could not read the picture")
            return@withContext GalleryResult(item, decoded, bytes)
        } catch (error: Exception) {
            lastError = error
        }
    }
    throw java.io.IOException(lastError?.message ?: "Could not load a picture")
}

@Composable
private fun PicturePill(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) colors.background else colors.onSurface,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) colors.onBackground else colors.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    )
}

@Composable
fun OnePictureScreen() {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current

    var source by remember { mutableStateOf(PictureSource.EARTH) }

    // ---- Earth from L1 (NASA EPIC) ----
    var epicLoading by remember { mutableStateOf(false) }
    var epicMessage by remember { mutableStateOf<String?>(null) }
    var epicPicture by remember { mutableStateOf<EpicPicture?>(null) }
    var epicBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var epicFromCache by remember { mutableStateOf(false) }
    var epicSavedAt by remember { mutableLongStateOf(0L) }
    var epicRefreshKey by remember { mutableIntStateOf(0) }

    // ---- NASA Image Library gallery ----
    var category by remember { mutableStateOf(GalleryCategory.ANY) }
    var galleryLoading by remember { mutableStateOf(false) }
    var galleryMessage by remember { mutableStateOf<String?>(null) }
    var galleryItem by remember { mutableStateOf<NasaGalleryItem?>(null) }
    var galleryBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var galleryFromCache by remember { mutableStateOf(false) }
    var galleryRefreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(epicRefreshKey) {
        if (epicPicture == null) {
            val cachedRaw = SkyCache.read(context, "epic.json")
            val cachedPicture = cachedRaw?.let { parseEpicJson(it) }
            val cachedBytes = SkyCache.readBytes(context, "epic.jpg")
            if (cachedPicture != null && cachedBytes != null) {
                val decoded = runCatching { BitmapFactory.decodeByteArray(cachedBytes, 0, cachedBytes.size) }.getOrNull()
                if (decoded != null) {
                    epicPicture = cachedPicture
                    epicBitmap = decoded
                    epicFromCache = true
                    epicSavedAt = SkyCache.modifiedMillis(context, "epic.jpg")
                }
            }
        }
        epicLoading = true
        epicMessage = null
        try {
            val fetched = withContext(Dispatchers.IO) {
                val raw = SkyNet.getText("https://epic.gsfc.nasa.gov/api/natural/images")
                val parsed = parseEpicJson(raw) ?: throw java.io.IOException("Unexpected reply from NASA EPIC")
                val bytes = SkyNet.getBytes(parsed.imageUrl)
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw java.io.IOException("Could not read the picture")
                SkyCache.write(context, "epic.json", raw)
                SkyCache.writeBytes(context, "epic.jpg", bytes)
                Triple(parsed, decoded, bytes)
            }
            epicPicture = fetched.first
            epicBitmap = fetched.second
            epicFromCache = false
            epicSavedAt = System.currentTimeMillis()
        } catch (error: Exception) {
            epicMessage = if (epicPicture == null) {
                "Could not fetch the picture from NASA (${error.message ?: "offline"})."
            } else {
                "Showing the last saved picture — refresh failed (${error.message ?: "offline"})."
            }
        } finally {
            epicLoading = false
        }
    }

    LaunchedEffect(source, category, galleryRefreshKey) {
        if (source != PictureSource.GALLERY) return@LaunchedEffect
        if (galleryItem == null) {
            val cachedMeta = SkyCache.read(context, "gallery.json")?.let { parseCachedGalleryItem(it) }
            val cachedBytes = SkyCache.readBytes(context, "gallery.jpg")
            if (cachedMeta != null && cachedBytes != null) {
                val decoded = runCatching { BitmapFactory.decodeByteArray(cachedBytes, 0, cachedBytes.size) }.getOrNull()
                if (decoded != null) {
                    galleryItem = cachedMeta
                    galleryBitmap = decoded
                    galleryFromCache = true
                }
            }
        }
        galleryLoading = true
        galleryMessage = null
        try {
            val result = fetchGalleryPicture(category)
            SkyCache.write(context, "gallery.json", galleryItemToJson(result.item))
            SkyCache.writeBytes(context, "gallery.jpg", result.bytes)
            galleryItem = result.item
            galleryBitmap = result.bitmap
            galleryFromCache = false
        } catch (error: Exception) {
            galleryMessage = if (galleryItem == null) {
                "Could not fetch a picture from NASA's image library (${error.message ?: "offline"})."
            } else {
                "Showing the last saved picture — could not fetch a new one (${error.message ?: "offline"})."
            }
        } finally {
            galleryLoading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 18.dp, bottom = 28.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Picture",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground
                )
                Text(
                    if (source == PictureSource.EARTH) {
                        "Earth from the Sun–Earth L1 point, by NASA's EPIC camera."
                    } else {
                        "A random picture from NASA's public image library."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            val busy = if (source == PictureSource.EARTH) epicLoading else galleryLoading
            IconButton(
                onClick = {
                    if (source == PictureSource.EARTH) epicRefreshKey++ else galleryRefreshKey++
                },
                enabled = !busy
            ) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = "Refresh",
                    tint = if (busy) colors.onSurfaceVariant else colors.onBackground
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PictureSource.entries.forEach { option ->
                PicturePill(option.label, source == option) {
                    if (source != option) {
                        source = option
                        galleryMessage = null
                        epicMessage = null
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (source == PictureSource.EARTH) {
            val currentPicture = epicPicture
            val currentBitmap = epicBitmap
            if (currentBitmap != null && currentPicture != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF02040A)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = currentBitmap.asImageBitmap(),
                        contentDescription = "Earth seen from space",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Latest available from NASA · ${epicDateText(currentPicture.dateUtc)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface
                )
                val ageHours = epicAgeHours(currentPicture.dateUtc)
                if (ageHours != null && ageHours > 36) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "NASA's EPIC archive has not published anything newer yet — it usually updates daily, but sometimes pauses for a few days. This is the newest picture NASA has released.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                if (currentPicture.caption.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        currentPicture.caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurface
                    )
                }
                if (epicFromCache && epicSavedAt > 0L) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Saved copy · ${skyTimeText(epicSavedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            } else if (epicLoading) {
                Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.onBackground, strokeWidth = 2.dp)
                }
            } else {
                Text("No picture yet.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            if (epicLoading && currentBitmap != null) {
                Spacer(Modifier.height(8.dp))
                Text("Refreshing…", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            epicMessage?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.tertiary)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { epicRefreshKey++ }, enabled = !epicLoading) { Text("Try again") }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Credit: NASA EPIC (Earth Polychromatic Imaging Camera) aboard the DSCOVR spacecraft, " +
                    "1.5 million km sunward of Earth. Public domain.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GalleryCategory.entries.forEach { option ->
                    PicturePill(option.label, category == option) {
                        if (category != option) {
                            category = option
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            val item = galleryItem
            val bitmap = galleryBitmap
            if (bitmap != null && item != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF02040A)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                val meta = listOfNotNull(
                    item.center.takeIf { it.isNotBlank() }?.let { "NASA · $it" },
                    item.date.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(meta, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                if (item.description.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    val short = if (item.description.length > 420) {
                        item.description.take(417).trimEnd() + "…"
                    } else {
                        item.description
                    }
                    Text(short, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                }
                if (galleryFromCache) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Saved copy",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = { galleryRefreshKey++ }, enabled = !galleryLoading) {
                        Text(if (galleryLoading) "Loading…" else "Another picture")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "View on NASA's image library",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary,
                    modifier = Modifier.clickable {
                        runCatching { uriHandler.openUri(item.sourceUrl) }
                    }
                )
            } else if (galleryLoading) {
                Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.onBackground, strokeWidth = 2.dp)
                }
            } else {
                Text(
                    "No gallery picture yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
            if (galleryLoading && bitmap != null) {
                Spacer(Modifier.height(8.dp))
                Text("Finding another picture…", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            galleryMessage?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.tertiary)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { galleryRefreshKey++ }, enabled = !galleryLoading) { Text("Try again") }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Pictures: NASA Image Library (images.nasa.gov), mostly public-domain NASA/ESA imagery; " +
                    "each card names its NASA centre. Descriptions come from NASA's catalogue.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}
