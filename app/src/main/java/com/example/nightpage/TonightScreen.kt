package com.example.nightpage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nightpage.astro.BodyNow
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

// A small set of Italian cities for Phase 1. The full comune list and an
// opt-in "use my location" arrive with the atlas.
private val CITIES = listOf(
    Observer("Rome", 41.9028, 12.4964),
    Observer("Milan", 45.4642, 9.1900),
    Observer("Naples", 40.8518, 14.2681),
    Observer("Turin", 45.0703, 7.6869),
    Observer("Palermo", 38.1157, 13.3615)
)

private val NightPageNight = Color(0xFF070B14)
private val NightPageInk = Color(0xFFF6F0E2)
private val NightPageDim = Color(0xFF9AA6BC)
private val NightPageCard = Color(0xFF111B2C)
private val NightPageCardEdge = Color(0xFF1E2D45)

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH)
private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/**
 * The first face of Nightpage: what is in the sky tonight, computed on the
 * phone from the Phase 1 astronomy core. The atlas comes later; this is the
 * phase's window onto the maths.
 */
@Composable
fun TonightScreen() {
    var cityIndex by rememberSaveable { mutableIntStateOf(0) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            tick++
        }
    }
    val snapshot by produceState<TonightSnapshot?>(
        initialValue = null,
        key1 = cityIndex,
        key2 = tick
    ) {
        val zone = ZoneId.systemDefault()
        value = withContext(Dispatchers.Default) {
            Tonight.snapshot(CITIES[cityIndex], Instant.now(), zone)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NightPageNight, Color(0xFF0B1322), Color(0xFF101A2C))))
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
            Text(
                "Tonight",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = NightPageInk
            )
            val snap = snapshot
            if (snap == null) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(320.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = NightPageInk, strokeWidth = 2.dp)
                }
            } else {
                Text(
                    "${snap.date.format(DATE_FORMAT)} · ${snap.time.format(TIME_FORMAT)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NightPageDim
                )
                Spacer(Modifier.height(12.dp))
                CityChips(cityIndex) { cityIndex = it }
                Spacer(Modifier.height(14.dp))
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
                    "Computed on this device — the Sun, Moon and planets from Meeus and JPL elements. No network needed.",
                    style = MaterialTheme.typography.labelSmall,
                    color = NightPageDim.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun CityChips(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CITIES.forEachIndexed { index, city ->
            val isSelected = index == selected
            Text(
                text = city.name,
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) Color(0xFF0B1322) else NightPageInk,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) NightPageInk else Color(0xFF16233A))
                    .clickable { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
    }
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
                color = NightPageDim,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        bodies.forEach { body ->
            val x = (w * (body.horizontal.azimuthDeg / 360.0).toFloat()).coerceIn(28.dp, w - 28.dp)
            val altitudeFraction = (body.horizontal.altitudeDeg / 90.0).coerceIn(0.0, 1.0).toFloat()
            val y = h * (0.90f - 0.78f * altitudeFraction)
            SkyBodyMarker(
                body = body,
                phase = snap.moonPhase,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = x - 28.dp, y = y - 16.dp)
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
                Text(it, style = MaterialTheme.typography.labelSmall, color = NightPageDim)
            }
        }
    }
}

@Composable
private fun SkyBodyMarker(body: BodyNow, phase: com.example.nightpage.astro.MoonPhase, modifier: Modifier) {
    Column(
        modifier = modifier.width(56.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.height(24.dp), contentAlignment = Alignment.Center) {
            when (body.body) {
                SolarBody.MOON -> MoonDisc(
                    illumination = phase.illumination.toFloat(),
                    waxing = phase.waxing,
                    modifier = Modifier.size(20.dp)
                )
                SolarBody.SUN -> Box(
                    Modifier.size(18.dp).clip(CircleShape).background(Color(0xFFFFD37A))
                )
                else -> Box(
                    Modifier.size(11.dp).clip(CircleShape).background(bodyColor(body.body))
                )
            }
        }
        Text(
            text = body.body.label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = NightPageInk,
            maxLines = 1
        )
    }
}

/** Draws the Moon's disc with the terminator at the right place for its phase. */
@Composable
fun MoonDisc(
    illumination: Float,
    waxing: Boolean,
    modifier: Modifier = Modifier,
    lit: Color = NightPageInk,
    dark: Color = Color(0xFF283349)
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
        colors = CardDefaults.cardColors(containerColor = NightPageCard),
        border = androidx.compose.foundation.BorderStroke(1.dp, NightPageCardEdge)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MoonDisc(phase.illumination.toFloat(), phase.waxing, Modifier.size(38.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Moon", style = MaterialTheme.typography.labelMedium, color = NightPageDim)
                    Text(
                        phase.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = NightPageInk
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "${(phase.illumination * 100).roundToInt()}% lit",
                style = MaterialTheme.typography.bodySmall,
                color = NightPageInk
            )
            Text(
                "Rises ${snap.moon.riseSet.rise.hhmm()}",
                style = MaterialTheme.typography.bodySmall,
                color = NightPageDim
            )
            Text(
                "Sets ${snap.moon.riseSet.set.hhmm()}",
                style = MaterialTheme.typography.bodySmall,
                color = NightPageDim
            )
        }
    }
}

@Composable
private fun SunCard(snap: TonightSnapshot, modifier: Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = NightPageCard),
        border = androidx.compose.foundation.BorderStroke(1.dp, NightPageCardEdge)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text("Sun", style = MaterialTheme.typography.labelMedium, color = NightPageDim)
            Spacer(Modifier.height(6.dp))
            Text(
                "Rises ${snap.sunTimes.rise.hhmm()}",
                style = MaterialTheme.typography.bodySmall,
                color = NightPageDim
            )
            Text(
                "Sets ${snap.sunTimes.set.hhmm()}",
                style = MaterialTheme.typography.bodySmall,
                color = NightPageDim
            )
            Spacer(Modifier.height(8.dp))
            Text("Astronomical darkness", style = MaterialTheme.typography.labelSmall, color = NightPageDim)
            Text(
                "${snap.sunTimes.astronomicalDusk.hhmm()} → ${snap.sunTimes.astronomicalDawn.hhmm()}",
                style = MaterialTheme.typography.bodySmall,
                color = NightPageInk
            )
        }
    }
}

@Composable
private fun PlanetsCard(snap: TonightSnapshot) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = NightPageCard),
        border = androidx.compose.foundation.BorderStroke(1.dp, NightPageCardEdge)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                "Planets",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = NightPageInk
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
                            color = if (planet.aboveHorizon) NightPageInk else NightPageDim.copy(alpha = 0.75f)
                        )
                        Text(
                            "Rises ${planet.riseSet.rise.hhmm()} · Sets ${planet.riseSet.set.hhmm()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NightPageDim
                        )
                    }
                    Text(
                        if (planet.aboveHorizon) {
                            "${planet.horizontal.altitudeDeg.roundToInt()}° ${compassDirection(planet.horizontal.azimuthDeg)}"
                        } else {
                            "below horizon"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (planet.aboveHorizon) NightPageInk else NightPageDim.copy(alpha = 0.75f)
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
