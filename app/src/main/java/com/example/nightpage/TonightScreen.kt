package com.example.nightpage

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nightpage.astro.BodyNow
import com.example.nightpage.astro.MoonPhase
import com.example.nightpage.astro.Observer
import com.example.nightpage.astro.SolarBody
import com.example.nightpage.astro.Tonight
import com.example.nightpage.astro.TonightSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// A small set of Italian cities for now; the full comune list arrives with
// the atlas. The device's own position and typed coordinates sit beside them.
private val CITIES = listOf(
    Observer("Rome", 41.9028, 12.4964),
    Observer("Milan", 45.4642, 9.1900),
    Observer("Naples", 40.8518, 14.2681),
    Observer("Turin", 45.0703, 7.6869),
    Observer("Palermo", 38.1157, 13.3615)
)

// The sky panel is a chart of the night sky whatever theme the app is in,
// so it keeps its own dark palette; everything around it takes its colours
// from MaterialTheme.
private val DomeInk = Color(0xFFF6F0E2)
private val DomeDim = Color(0xFF9AA6BC)
private val MoonLit = Color(0xFFF6F0E2)
private val MoonDark = Color(0xFF283349)

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH)
private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/**
 * The first face of Nightpage: what is in the sky tonight, computed on the
 * phone from the Phase 1 astronomy core. Location is optional everywhere: a
 * city chip, the device's own position on request, or typed coordinates.
 */
@Composable
fun TonightScreen() {
    val context = LocalContext.current
    var observer by remember { mutableStateOf(LocationStore.load(context) ?: CITIES[0]) }
    var tick by remember { mutableIntStateOf(0) }
    var locating by remember { mutableStateOf(false) }
    var locationMessage by remember { mutableStateOf<String?>(null) }
    var showCoordinates by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            tick++
        }
    }

    LaunchedEffect(Unit) {
        // Once a day, and never on the critical path of the first screen.
        if (!UpdatePrefs.isEnabled(context)) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (now - UpdatePrefs.lastCheck(context) < 24L * 60L * 60L * 1000L) return@LaunchedEffect
        delay(2500)
        UpdateChecker.check(context)
        UpdatePrefs.saveLastCheck(context, System.currentTimeMillis())
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            LocationFinder.hasPermission(context)
        if (granted) {
            locating = true
        } else {
            locationMessage = "Location permission denied — pick a city or enter coordinates."
        }
    }

    LaunchedEffect(locating) {
        if (!locating) return@LaunchedEffect
        val location = LocationFinder.current(context)
        locating = false
        if (location != null) {
            val found = Observer("My location", location.latitude, location.longitude)
            observer = found
            LocationStore.save(context, found)
            locationMessage = null
        } else {
            locationMessage = "Couldn't get a position fix — pick a city or enter coordinates."
        }
    }

    val snapshot by produceState<TonightSnapshot?>(
        initialValue = null,
        key1 = observer,
        key2 = tick
    ) {
        val zone = ZoneId.systemDefault()
        value = withContext(Dispatchers.Default) {
            Tonight.snapshot(observer, Instant.now(), zone)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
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
                Text(
                    "Tonight",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showSettings = true }) {
                    Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onBackground)
                }
            }
            val snap = snapshot
            if (snap == null) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(320.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.onBackground, strokeWidth = 2.dp)
                }
            } else {
                Text(
                    "${snap.date.format(DATE_FORMAT)} · ${snap.time.format(TIME_FORMAT)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                LocationChips(observer) {
                    observer = it
                    LocationStore.save(context, it)
                    locationMessage = null
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            locationMessage = null
                            if (LocationFinder.hasPermission(context)) locating = true
                            else permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(
                            if (locating) "Finding you…" else "Use my location",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedButton(
                        onClick = { showCoordinates = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(
                            "Enter coordinates…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                locationMessage?.let { message ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        message,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                Spacer(Modifier.height(12.dp))
                SkyDome(snap)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MoonCard(snap, Modifier.weight(1f))
                    SunCard(snap, Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                PlanetsCard(snap)
                Spacer(Modifier.height(14.dp))
                Text(
                    "Computed on this device — the Sun, Moon and planets from Meeus and JPL elements. No network needed. ${observer.name}: " +
                        Coordinates.format(observer.latitudeDeg, observer.longitudeDeg),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }
    }

    if (showSettings) {
        SettingsSheet(onDismiss = { showSettings = false })
    }

    if (showCoordinates) {
        CoordinatesDialog(
            initial = observer,
            onDismiss = { showCoordinates = false }
        ) { parsed ->
            observer = parsed
            LocationStore.save(context, parsed)
            locationMessage = null
            showCoordinates = false
        }
    }
}

private fun Observer.samePlace(other: Observer): Boolean =
    abs(latitudeDeg - other.latitudeDeg) < 1e-4 && abs(longitudeDeg - other.longitudeDeg) < 1e-4

@Composable
private fun LocationChips(current: Observer, onSelect: (Observer) -> Unit) {
    val chips = buildList {
        if (CITIES.none { it.samePlace(current) }) add(current)
        addAll(CITIES)
    }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        chips.forEach { place ->
            val isSelected = place.samePlace(current)
            val isCity = CITIES.any { it.samePlace(place) }
            // The device's position and typed places carry their coordinates on
            // the chip itself: seeing where the sky is computed from matters.
            val label = if (isCity) place.name
                else "${place.name} · ${Coordinates.format(place.latitudeDeg, place.longitudeDeg)}"
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onSelect(place) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
        Spacer(Modifier.width(4.dp))
    }
}

@Composable
private fun CoordinatesDialog(
    initial: Observer,
    onDismiss: () -> Unit,
    onConfirm: (Observer) -> Unit
) {
    var name by remember { mutableStateOf(if (initial.name in setOf("Rome", "Milan", "Naples", "Turin", "Palermo", "My location")) "" else initial.name) }
    var latitude by remember { mutableStateOf("%.4f".format(Locale.ENGLISH, initial.latitudeDeg)) }
    var longitude by remember { mutableStateOf("%.4f".format(Locale.ENGLISH, initial.longitudeDeg)) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Enter coordinates", color = MaterialTheme.colorScheme.onSurface)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Decimal degrees. North and east positive; south and west negative.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = latitude,
                    onValueChange = { latitude = it },
                    label = { Text("Latitude") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = longitude,
                    onValueChange = { longitude = it },
                    label = { Text("Longitude") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = Coordinates.parse(name, latitude, longitude)
                if (parsed == null) {
                    error = "Use numbers between -90 and 90 for latitude and -180 and 180 for longitude."
                } else {
                    onConfirm(parsed)
                }
            }) {
                Text("Use", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun SkyDome(snap: TonightSnapshot) {
    val bodies: List<BodyNow> = buildList {
        if (snap.sun.aboveHorizon) add(snap.sun)
        if (snap.moon.aboveHorizon) add(snap.moon)
        snap.planets.filter { it.aboveHorizon }.forEach { add(it) }
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(252.dp)
            .clip(RoundedCornerShape(24.dp))
    ) {
        val w = maxWidth
        val h = maxHeight
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.verticalGradient(
                    listOf(Color(0xFF050912), Color(0xFF0D1830), Color(0xFF233A5E)),
                    startY = 0f,
                    endY = size.height
                )
            )
            val horizonY = size.height - 32.dp.toPx()
            for (altitude in listOf(30, 60)) {
                val y = horizonY - (horizonY - 10.dp.toPx()) * (altitude / 90f)
                drawLine(
                    color = Color(0xFF8FA6C8).copy(alpha = 0.12f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }
            drawLine(
                color = Color(0xFF8FA6C8).copy(alpha = 0.5f),
                start = Offset(0f, horizonY),
                end = Offset(size.width, horizonY),
                strokeWidth = 1.dp.toPx()
            )
        }
        if (bodies.isEmpty()) {
            Text(
                "No bright planets above the horizon right now.",
                style = MaterialTheme.typography.bodySmall,
                color = DomeDim,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Bodies share the strip by azimuth. When two sit close together their
        // names would land on top of each other, so labels take lanes: the
        // first below its marker, the next above it, then higher still.
        val placed = bodies.map { body ->
            val x = (w * (body.horizontal.azimuthDeg / 360.0).toFloat()).coerceIn(30.dp, w - 30.dp)
            val altitudeFraction = (body.horizontal.altitudeDeg / 90.0).coerceIn(0.0, 1.0).toFloat()
            val y = h * (0.86f - 0.74f * altitudeFraction)
            Triple(body, x, y)
        }.sortedBy { it.second }

        val laneAnchors = mutableListOf<Pair<Dp, Int>>()
        placed.forEach { (body, x, y) ->
            val takenLanes = laneAnchors
                .filter { abs((it.first - x).value) < 38f }
                .map { it.second }
                .toSet()
            var lane = 0
            while (lane in takenLanes && lane < 2) lane++
            laneAnchors.add(x to lane)

            SkyBodyDot(
                body = body.body,
                phase = snap.moonPhase,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = x - 14.dp, y = y - 14.dp)
            )
            val labelY = when (lane) {
                0 -> y + 10.dp
                1 -> y - 34.dp
                else -> y - 48.dp
            }
            Text(
                text = body.body.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = DomeInk,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = x - 32.dp, y = labelY)
                    .width(64.dp)
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("N", "E", "S", "W", "N").forEach {
                Text(it, style = MaterialTheme.typography.labelSmall, color = DomeDim)
            }
        }
    }
}

@Composable
private fun SkyBodyDot(body: SolarBody, phase: MoonPhase, modifier: Modifier) {
    Box(modifier.size(28.dp), contentAlignment = Alignment.Center) {
        when (body) {
            SolarBody.MOON -> MoonDisc(
                illumination = phase.illumination.toFloat(),
                waxing = phase.waxing,
                modifier = Modifier.size(20.dp)
            )
            SolarBody.SUN -> Box(
                Modifier.size(18.dp).clip(CircleShape).background(Color(0xFFFFD37A))
            )
            else -> Box(
                Modifier.size(11.dp).clip(CircleShape).background(bodyColor(body))
            )
        }
    }
}

/** Draws the Moon's disc with the terminator at the right place for its phase. */
@Composable
fun MoonDisc(
    illumination: Float,
    waxing: Boolean,
    modifier: Modifier = Modifier,
    lit: Color = MoonLit,
    dark: Color = MoonDark
) {
    Canvas(modifier) {
        val radius = size.minDimension / 2f
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        drawCircle(dark, radius, Offset(centerX, centerY))

        val k = illumination.coerceIn(0f, 1f)
        val outer = Rect(centerX - radius, centerY - radius, centerX + radius, centerY + radius)
        val terminatorRadius = abs(1f - 2f * k) * radius
        val terminator = Rect(centerX - terminatorRadius, centerY - radius, centerX + terminatorRadius, centerY + radius)
        val crescent = (1f - 2f * k) >= 0f

        val path = Path()
        path.moveTo(centerX, centerY - radius)
        if (waxing) {
            // Lit on the right: outer right semicircle, top to bottom.
            path.arcTo(outer, -90f, 180f, false)
        } else {
            // Lit on the left: outer left semicircle, top to bottom.
            path.arcTo(outer, -90f, -180f, false)
        }
        if (terminatorRadius < 0.5f) {
            path.lineTo(centerX, centerY - radius)
        } else if (waxing) {
            if (crescent) path.arcTo(terminator, 90f, -180f, false) else path.arcTo(terminator, 90f, 180f, false)
        } else {
            if (crescent) path.arcTo(terminator, 90f, 180f, false) else path.arcTo(terminator, 90f, -180f, false)
        }
        path.close()
        drawPath(path, lit)
    }
}

@Composable
private fun MoonCard(snap: TonightSnapshot, modifier: Modifier) {
    val phase = snap.moonPhase
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MoonDisc(phase.illumination.toFloat(), phase.waxing, Modifier.size(38.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Moon", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        phase.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "${(phase.illumination * 100).roundToInt()}% lit",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "Rises ${snap.moon.riseSet.rise.hhmm()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Sets ${snap.moon.riseSet.set.hhmm()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SunCard(snap: TonightSnapshot, modifier: Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text("Sun", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(
                "Rises ${snap.sunTimes.rise.hhmm()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Sets ${snap.sunTimes.set.hhmm()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Text("Astronomical darkness", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "${snap.sunTimes.astronomicalDusk.hhmm()} → ${snap.sunTimes.astronomicalDawn.hhmm()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PlanetsCard(snap: TonightSnapshot) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                "Planets",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            val sorted = snap.planets.sortedWith(
                compareByDescending<BodyNow> { it.aboveHorizon }.thenByDescending { it.horizontal.altitudeDeg }
            )
            sorted.forEach { planet ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(bodyColor(planet.body))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            planet.body.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (planet.aboveHorizon) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                        )
                        Text(
                            "Rises ${planet.riseSet.rise.hhmm()} · Sets ${planet.riseSet.set.hhmm()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        if (planet.aboveHorizon) {
                            "${planet.horizontal.altitudeDeg.roundToInt()}° ${compassDirection(planet.horizontal.azimuthDeg)}"
                        } else {
                            "below horizon"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (planet.aboveHorizon) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                }
            }
        }
    }
}

private fun LocalTime?.hhmm(): String = this?.format(TIME_FORMAT) ?: "—"

private fun compassDirection(azimuthDeg: Double): String {
    val directions = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val index = ((((azimuthDeg + 22.5) % 360.0) / 45.0).toInt()) % directions.size
    return directions[index]
}

private fun bodyColor(body: SolarBody): Color = when (body) {
    SolarBody.SUN -> Color(0xFFFFD37A)
    SolarBody.MOON -> Color(0xFFF1E7CF)
    SolarBody.MERCURY -> Color(0xFFBFC4CC)
    SolarBody.VENUS -> Color(0xFFFFF0C2)
    SolarBody.MARS -> Color(0xFFE8835A)
    SolarBody.JUPITER -> Color(0xFFE6C68C)
    SolarBody.SATURN -> Color(0xFFE2CE90)
    SolarBody.URANUS -> Color(0xFFA9DCE0)
    SolarBody.NEPTUNE -> Color(0xFF8BAEEA)
}
