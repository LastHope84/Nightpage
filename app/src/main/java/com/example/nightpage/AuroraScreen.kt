package com.example.nightpage

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class KpSample(val timeTag: String, val kp: Double)

/** Reads the NOAA SWPC planetary K-index JSON (header row + string rows). */
internal fun parseKpJson(raw: String): List<KpSample> = runCatching {
    val array = JSONArray(raw)
    val samples = ArrayList<KpSample>()
    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i)
        if (item != null) {
            // Current NOAA format: an array of objects.
            val time = item.optString("time_tag", "")
            val kp = item.opt("Kp")?.toString()?.toDoubleOrNull()
            if (time.isNotBlank() && kp != null) samples += KpSample(time, kp)
            continue
        }
        // Older format: a header row and arrays of strings.
        val row = array.optJSONArray(i) ?: continue
        if (row.length() < 2) continue
        val time = row.optString(0, "")
        val kp = row.optString(1, "").toDoubleOrNull() ?: continue
        if (time.isBlank()) continue
        samples += KpSample(time, kp)
    }
    samples
}.getOrDefault(emptyList())

@Composable
fun AuroraScreen(embedded: Boolean = false) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var observer by remember { mutableStateOf(LocationStore.load(context) ?: CITIES[0]) }
    var samples by remember { mutableStateOf<List<KpSample>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey) {
        if (samples.isEmpty()) {
            val cached = SkyCache.read(context, "aurora_kp.json")
            if (cached != null) samples = parseKpJson(cached)
        }
        loading = true
        message = null
        try {
            val raw = SkyNet.getText("https://services.swpc.noaa.gov/products/noaa-planetary-k-index.json")
            val parsed = parseKpJson(raw)
            if (parsed.isEmpty()) throw java.io.IOException("Unexpected reply from NOAA")
            SkyCache.write(context, "aurora_kp.json", raw)
            samples = parsed
        } catch (error: Exception) {
            message = if (samples.isEmpty()) {
                "Could not fetch the NOAA space weather data (${error.message ?: "offline"})."
            } else {
                "Showing the last saved data — refresh failed (${error.message ?: "offline"})."
            }
        } finally {
            loading = false
        }
    }

    val current = samples.lastOrNull()
    val recent = samples.takeLast(8)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .let { if (embedded) it else it.statusBarsPadding() }
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = if (embedded) 8.dp else 18.dp, bottom = 28.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (!embedded) {
                    Text(
                        "Aurora",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground
                    )
                }
                Text(
                    "Tonight's geomagnetic activity, from NOAA's planetary K-index.",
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
        Spacer(Modifier.height(10.dp))
        Text("For", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        LocationChips(observer) { chosen ->
            observer = chosen
            LocationStore.save(context, chosen)
        }
        Spacer(Modifier.height(16.dp))
        if (current == null) {
            if (loading) {
                Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.onBackground, strokeWidth = 2.dp)
                }
            } else {
                Text(
                    "No K-index data yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
        } else {
            Text(
                "Kp ${String.format(java.util.Locale.ENGLISH, "%.1f", current.kp)}",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Text(
                "Latest 3-hour reading, ${current.timeTag.replace('T', ' ').take(16)} UTC",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            val latitude = abs(observer.latitudeDeg)
            val ovalLatitude = 67.0 - 3.0 * current.kp
            val sentence = when {
                current.kp >= 7.5 ->
                    "Strong geomagnetic storm — aurora may be visible far from the poles, low on the northern horizon from ${observer.name}, if the sky is dark and clear."
                latitude >= ovalLatitude ->
                    "Aurora may be visible low on the northern horizon from ${observer.name} if the sky is dark and clear."
                else ->
                    "Unlikely to reach ${observer.name}: at Kp ${String.format(java.util.Locale.ENGLISH, "%.1f", current.kp)} the aurora oval usually reaches about ${ovalLatitude.roundToInt()}° geomagnetic latitude, and ${observer.name} is at ${latitude.roundToInt()}°."
            }
            Text(sentence, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
            Spacer(Modifier.height(14.dp))
            Text(
                "Last 24 hours · 3-hour Kp",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().height(84.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                recent.forEach { sample ->
                    val heightDp = (6 + (sample.kp.coerceIn(0.0, 9.0) / 9.0) * 66.0).dp
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(heightDp)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(if (sample.kp >= 5.0) colors.primary else colors.outlineVariant)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Scale: 0 quiet · 5 storm threshold · 9 extreme",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "The K-index is a rough, whole-planet measure; the rule-of-thumb latitude above is only a guide. Clouds and local darkness matter just as much.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
        if (loading && current != null) {
            Spacer(Modifier.height(8.dp))
            Text("Refreshing…", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        message?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.tertiary)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { refreshKey++ }, enabled = !loading) { Text("Try again") }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "Data: NOAA Space Weather Prediction Center · planetary K-index, updated every three hours.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
    }
}
