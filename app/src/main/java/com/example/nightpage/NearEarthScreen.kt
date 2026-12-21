package com.example.nightpage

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.pow

data class CloseApproach(
    val name: String,
    val dateUtc: String,
    val distanceAu: Double,
    val velocityKmS: Double,
    val diameterMeters: Double?
)

internal fun parseCadJson(raw: String): List<CloseApproach> = runCatching {
    val root = JSONObject(raw)
    val fields = root.optJSONArray("fields") ?: return@runCatching emptyList()
    val data = root.optJSONArray("data") ?: return@runCatching emptyList()
    val index = HashMap<String, Int>()
    for (i in 0 until fields.length()) index[fields.optString(i)] = i
    val des = index["des"] ?: return@runCatching emptyList()
    val cd = index["cd"] ?: return@runCatching emptyList()
    val dist = index["dist"] ?: return@runCatching emptyList()
    val vRel = index["v_rel"] ?: return@runCatching emptyList()
    val hIndex = index["h"]
    val result = ArrayList<CloseApproach>()
    for (i in 0 until data.length()) {
        val row = data.optJSONArray(i) ?: continue
        val name = row.optString(des, "")
        val date = row.optString(cd, "")
        val distance = row.optString(dist, "").toDoubleOrNull()
        val speed = row.optString(vRel, "").toDoubleOrNull()
        if (name.isBlank() || date.isBlank() || distance == null || speed == null) continue
        val h = hIndex?.let { row.optString(it, "").toDoubleOrNull() }
        val diameter = h?.let { 3.432e6 * 10.0.pow(-it / 5.0) }
        result += CloseApproach(name, date, distance, speed, diameter)
    }
    result
}.getOrDefault(emptyList())

private val CAD_IN: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MMM-dd HH:mm", Locale.ENGLISH)
private val CAD_OUT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE d MMM · HH:mm", Locale.ENGLISH)

private fun closeApproachDateText(raw: String): String = runCatching {
    LocalDateTime.parse(raw, CAD_IN)
        .atOffset(ZoneOffset.UTC)
        .atZoneSameInstant(ZoneId.systemDefault())
        .format(CAD_OUT)
}.getOrDefault(raw)

private fun sizeText(meters: Double?): String? {
    if (meters == null || meters <= 0.0) return null
    return if (meters < 1000.0) "~${meters.toInt().coerceAtLeast(1)} m across"
    else String.format(Locale.ENGLISH, "~%.1f km across", meters / 1000.0)
}

@Composable
fun NearEarthScreen(embedded: Boolean = false) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var approaches by remember { mutableStateOf<List<CloseApproach>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var fetchedAt by remember { mutableLongStateOf(0L) }

    LaunchedEffect(refreshKey) {
        if (approaches.isEmpty()) {
            val cached = SkyCache.read(context, "nearearth_cad.json")
            if (cached != null) {
                approaches = parseCadJson(cached)
                fetchedAt = SkyCache.modifiedMillis(context, "nearearth_cad.json")
            }
        }
        loading = true
        message = null
        try {
            val raw = withContext(Dispatchers.IO) {
                SkyNet.getText(
                    "https://ssd-api.jpl.nasa.gov/cad.api?date-min=now&date-max=%2B7&dist-max=0.1&sort=dist&limit=8"
                )
            }
            val parsed = parseCadJson(raw)
            SkyCache.write(context, "nearearth_cad.json", raw)
            approaches = parsed
            fetchedAt = System.currentTimeMillis()
        } catch (error: Exception) {
            message = if (approaches.isEmpty()) {
                "Could not fetch the close-approach list (${error.message ?: "offline"})."
            } else {
                "Showing the last saved list — refresh failed (${error.message ?: "offline"})."
            }
        } finally {
            loading = false
        }
    }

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
                        "Near Earth",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground
                    )
                }
                Text(
                    "Close approaches in the next seven days — calm, not a doom feed.",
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
        Spacer(Modifier.height(12.dp))
        if (approaches.isEmpty() && loading) {
            Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.onBackground, strokeWidth = 2.dp)
            }
        } else if (approaches.isEmpty()) {
            Text(
                "No asteroids pass close to Earth in the next week (within 0.1 au).",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        } else {
            approaches.forEach { approach ->
                val lunar = approach.distanceAu * 389.17
                val size = sizeText(approach.diameterMeters)
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Text(
                        approach.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        closeApproachDateText(approach.dateUtc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.primary
                    )
                    val details = buildList {
                        add(String.format(Locale.ENGLISH, "%.4f au", approach.distanceAu))
                        add(String.format(Locale.ENGLISH, "%.1f lunar distances", lunar))
                        add(String.format(Locale.ENGLISH, "%.1f km/s", approach.velocityKmS))
                        size?.let { add(it) }
                    }.joinToString(" · ")
                    Spacer(Modifier.height(2.dp))
                    Text(
                        details,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Sizes are rough estimates from the object's brightness. None of these is a hazard unless the list says otherwise — most are small and far away.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
        if (loading && approaches.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Refreshing…", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        message?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.tertiary)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { refreshKey++ }, enabled = !loading) { Text("Try again") }
        }
        if (fetchedAt > 0L) {
            Spacer(Modifier.height(10.dp))
            Text(
                "List fetched ${skyTimeText(fetchedAt)}.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Data: NASA/JPL CNEOS Close Approach Data (ssd-api.jpl.nasa.gov).",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
    }
}
