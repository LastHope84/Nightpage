package com.example.nightpage

import androidx.compose.foundation.layout.Arrangement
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
import com.example.nightpage.astro.IssNow
import com.example.nightpage.astro.IssOrbit
import com.example.nightpage.astro.IssPass
import com.example.nightpage.astro.Observer
import com.example.nightpage.astro.Tle
import com.example.nightpage.atlas.horizontalDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val PASS_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val PASS_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

@Composable
fun IssScreen() {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val zone = remember { ZoneId.systemDefault() }
    var observer by remember { mutableStateOf(LocationStore.load(context) ?: CITIES[0]) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var tle by remember { mutableStateOf<Tle?>(null) }
    var now by remember { mutableStateOf<IssNow?>(null) }
    var passes by remember { mutableStateOf<List<IssPass>>(emptyList()) }
    var computedAt by remember { mutableLongStateOf(0L) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(observer, refreshKey) {
        loading = true
        message = null
        val cachedText = SkyCache.read(context, "iss_tle.txt")
        val cacheAge = System.currentTimeMillis() - SkyCache.modifiedMillis(context, "iss_tle.txt")
        var workingTle = cachedText?.let { IssOrbit.parseTle(it) }
        val needsFetch = workingTle == null || refreshKey > 0 || cacheAge > 6L * 3_600_000L
        if (needsFetch) {
            try {
                val text = withContext(Dispatchers.IO) {
                    SkyNet.getText("https://celestrak.org/NORAD/elements/gp.php?CATNR=25544&FORMAT=TLE")
                }
                val parsed = IssOrbit.parseTle(text)
                    ?: throw java.io.IOException("Unexpected reply from CelesTrak")
                SkyCache.write(context, "iss_tle.txt", text)
                workingTle = parsed
            } catch (error: Exception) {
                message = if (workingTle == null) {
                    "Could not fetch the ISS orbit (${error.message ?: "offline"}). Check the connection and try again."
                } else {
                    "Showing the last saved orbit elements — refresh failed (${error.message ?: "offline"})."
                }
            }
        }
        val current = workingTle
        if (current != null) {
            tle = current
            val startMillis = System.currentTimeMillis()
            val result = withContext(Dispatchers.Default) {
                val state = IssOrbit.now(current, observer.latitudeDeg, observer.longitudeDeg, startMillis)
                val visible = IssOrbit.visiblePasses(
                    current, observer.latitudeDeg, observer.longitudeDeg, startMillis, hours = 48
                )
                state to visible
            }
            now = result.first
            passes = result.second
            computedAt = startMillis
        }
        loading = false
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
                    "ISS",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground
                )
                Text(
                    "The International Space Station · visible passes from your place.",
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
        Text(
            "Passes for",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        LocationChips(observer) { chosen ->
            observer = chosen
            LocationStore.save(context, chosen)
        }
        Spacer(Modifier.height(14.dp))

        val state = now
        if (state != null) {
            Text(
                "Right now",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Over ${String.format(Locale.ENGLISH, "%.1f°", state.latitudeDeg)} ${if (state.latitudeDeg >= 0) "N" else "S"}, " +
                    "${String.format(Locale.ENGLISH, "%.1f°", state.longitudeDeg)} ${if (state.longitudeDeg >= 0) "E" else "W"} · " +
                    "${state.altitudeKm.roundToInt()} km up",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurface
            )
            Text(
                if (state.elevationDeg > 0.0) {
                    "In your sky: ${state.elevationDeg.roundToInt()}° above the horizon, ${horizontalDirection(state.azimuthDeg)}" +
                        if (state.sunlit) " · sunlit" else " · in Earth's shadow"
                } else {
                    "Below your horizon (${Math.abs(state.elevationDeg).roundToInt()}°)"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = colors.outlineVariant)
            Spacer(Modifier.height(12.dp))
        }

        Text(
            "Visible passes · next 48 hours",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface
        )
        Spacer(Modifier.height(6.dp))
        if (loading && state == null) {
            Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(color = colors.onBackground, strokeWidth = 2.dp)
            }
        } else if (state != null && passes.isEmpty()) {
            Text(
                "No bright passes over ${observer.name} in the next two days. The station still crosses the sky, " +
                    "but either it is in daylight or it passes below 10°.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        } else {
            passes.forEach { pass ->
                val start = Instant.ofEpochMilli(pass.startMillis).atZone(zone)
                val end = Instant.ofEpochMilli(pass.endMillis).atZone(zone)
                val dayLabel = if (start.toLocalDate() == LocalDate.now(zone)) "Tonight"
                else start.format(PASS_DAY)
                val durationMinutes = ((pass.endMillis - pass.startMillis) / 60_000.0).coerceAtLeast(0.5)
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(
                        "$dayLabel · ${start.format(PASS_TIME)}–${end.format(PASS_TIME)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurface
                    )
                    Text(
                        "Up to ${pass.maxElevationDeg.roundToInt()}° · " +
                            "${String.format(Locale.ENGLISH, "%.0f", durationMinutes)} min · " +
                            "${horizontalDirection(pass.startAzimuthDeg)} to ${horizontalDirection(pass.endAzimuthDeg)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
            }
        }
        if (loading && state != null) {
            Spacer(Modifier.height(8.dp))
            Text("Updating…", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        message?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.tertiary)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { refreshKey++ }, enabled = !loading) { Text("Try again") }
        }
        if (computedAt > 0L) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Computed ${skyTimeText(computedAt)} from the latest published orbit elements" +
                    (tle?.let {
                        val epochMillis = ((it.epochJd - 2440587.5) * 86_400_000.0).toLong()
                        " (elements from ${skyTimeText(epochMillis)})"
                    } ?: "") +
                    ". Times are approximate to a minute or two.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Orbit elements: CelesTrak (ISS NORAD 25544), cached for up to six hours.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
    }
}
