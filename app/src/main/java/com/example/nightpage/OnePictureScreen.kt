package com.example.nightpage

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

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

private val EPIC_DATE_IN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH)
private val EPIC_DATE_OUT = DateTimeFormatter.ofPattern("d MMMM yyyy · HH:mm 'UTC'", Locale.ENGLISH)

private fun epicDateText(raw: String): String = try {
    LocalDateTime.parse(raw, EPIC_DATE_IN).format(EPIC_DATE_OUT)
} catch (_: DateTimeParseException) {
    raw
}

@Composable
fun OnePictureScreen() {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var picture by remember { mutableStateOf<EpicPicture?>(null) }
    var bitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var fromCache by remember { mutableStateOf(false) }
    var savedAt by remember { mutableLongStateOf(0L) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey) {
        if (picture == null) {
            val cachedRaw = SkyCache.read(context, "epic.json")
            val cachedPicture = cachedRaw?.let { parseEpicJson(it) }
            val cachedBytes = SkyCache.readBytes(context, "epic.jpg")
            if (cachedPicture != null && cachedBytes != null) {
                val decoded = runCatching { BitmapFactory.decodeByteArray(cachedBytes, 0, cachedBytes.size) }.getOrNull()
                if (decoded != null) {
                    picture = cachedPicture
                    bitmap = decoded
                    fromCache = true
                    savedAt = SkyCache.modifiedMillis(context, "epic.jpg")
                }
            }
        }
        loading = true
        message = null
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
            picture = fetched.first
            bitmap = fetched.second
            fromCache = false
            savedAt = System.currentTimeMillis()
        } catch (error: Exception) {
            message = if (picture == null) {
                "Could not fetch the picture from NASA (${error.message ?: "offline"})."
            } else {
                "Showing the last saved picture — refresh failed (${error.message ?: "offline"})."
            }
        } finally {
            loading = false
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
                    "One Picture",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground
                )
                Text(
                    "Earth from the Sun–Earth L1 point, by NASA's EPIC camera.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            IconButton(onClick = { refreshKey++ }, enabled = !loading) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = "Refresh",
                    tint = if (loading) colors.onSurfaceVariant else colors.onBackground
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        val currentPicture = picture
        val currentBitmap = bitmap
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
                epicDateText(currentPicture.dateUtc),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurface
            )
            if (currentPicture.caption.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    currentPicture.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface
                )
            }
            if (fromCache && savedAt > 0L) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Saved copy · ${skyTimeText(savedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
        } else if (loading) {
            Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.onBackground, strokeWidth = 2.dp)
            }
        } else {
            Text(
                "No picture yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
        if (loading && currentBitmap != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Refreshing…",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
        message?.let {
            Spacer(Modifier.height(10.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = colors.tertiary
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { refreshKey++ }, enabled = !loading) { Text("Try again") }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Credit: NASA EPIC (Earth Polychromatic Imaging Camera) aboard the DSCOVR spacecraft, " +
                "1.5 million km sunward of Earth. Public domain.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
    }
}
