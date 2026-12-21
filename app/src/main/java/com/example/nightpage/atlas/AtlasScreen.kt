package com.example.nightpage

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.nightpage.astro.Astro
import com.example.nightpage.astro.BodyPosition
import com.example.nightpage.astro.Ephemeris
import com.example.nightpage.astro.MoonPhase
import com.example.nightpage.astro.Observer
import com.example.nightpage.astro.SolarBody
import com.example.nightpage.atlas.AtlasLayers
import com.example.nightpage.atlas.AtlasLayersStore
import com.example.nightpage.atlas.AtlasTarget
import com.example.nightpage.atlas.CatalogueSheet
import com.example.nightpage.atlas.ChartProjection
import com.example.nightpage.atlas.ChartView
import com.example.nightpage.atlas.ConstellationArt
import com.example.nightpage.atlas.ConstellationArtStore
import com.example.nightpage.atlas.FindSheet
import com.example.nightpage.atlas.HorizonChart
import com.example.nightpage.atlas.HorizonView
import com.example.nightpage.atlas.InfoSheet
import com.example.nightpage.atlas.LayersSheet
import com.example.nightpage.atlas.MilkyWayMap
import com.example.nightpage.atlas.MilkyWayStore
import com.example.nightpage.atlas.PlaceSheet
import com.example.nightpage.atlas.ResolvedTarget
import com.example.nightpage.atlas.SkyAreaChart
import com.example.nightpage.catalog.CatalogRepository
import com.example.nightpage.catalog.CatalogText
import com.example.nightpage.catalog.Constellation
import com.example.nightpage.catalog.DeepSky
import com.example.nightpage.catalog.SearchHit
import com.example.nightpage.catalog.SearchKind
import com.example.nightpage.catalog.Star
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.min

enum class AtlasViewMode(val label: String) {
    HORIZON("Horizon"),
    SKY_AREA("Sky Area")
}

private fun viewBucketKey(view: ChartView): String = String.format(
    Locale.US, "%.2f|%.2f|%.2f", view.raDeg, view.decDeg, view.fovDeg
)

/**
 * The atlas: the core of Nightpage. A horizon dome showing the whole sky
 * above the observer, and a zoomable star chart; layers, Find, and the
 * information panel for anything tapped. Everything is computed or read from
 * the bundled catalogues on the phone.
 */
@Composable
fun AtlasScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }

    var observer by remember { mutableStateOf(LocationStore.load(context) ?: CITIES[0]) }
    var tick by remember { mutableIntStateOf(0) }
    var locating by remember { mutableStateOf(false) }
    var locationMessage by remember { mutableStateOf<String?>(null) }
    var showPlace by remember { mutableStateOf(false) }
    var showCoordinates by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showLayers by remember { mutableStateOf(false) }
    var showFind by remember { mutableStateOf(false) }
    var showCatalogue by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(AtlasViewMode.HORIZON) }
    var layers by remember { mutableStateOf(AtlasLayersStore.load(context)) }
    var view by remember { mutableStateOf(ChartView(raDeg = 0.0, decDeg = 30.0, fovDeg = 90.0)) }
    var horizonView by remember { mutableStateOf(HorizonView.default()) }
    var skyViewTouched by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<AtlasTarget?>(null) }

    fun applyLayers(next: AtlasLayers) {
        layers = next
        AtlasLayersStore.save(context, next)
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            tick++
        }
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

    val jd = remember(tick) { Astro.julianDay(Instant.now()) }
    val moonPhase: MoonPhase = remember(jd) { Astro.moonPhase(jd) }

    val constellations by produceState<List<Constellation>?>(initialValue = null) {
        value = CatalogRepository.constellations(context)
    }
    val milkyWay by produceState<MilkyWayMap>(initialValue = MilkyWayMap.EMPTY) {
        value = MilkyWayStore.load(context)
    }
    val artwork by produceState<List<ConstellationArt>>(initialValue = emptyList()) {
        value = ConstellationArtStore.all(context)
    }
    val artBitmap: (String) -> android.graphics.Bitmap? = remember(context) {
        { file: String -> ConstellationArtStore.bitmap(context, file) }
    }
    val constellationMap = remember(constellations) {
        constellations?.associateBy { it.abbr } ?: emptyMap()
    }

    val bodies by produceState<List<BodyPosition>>(
        initialValue = emptyList(),
        key1 = observer,
        key2 = jd
    ) {
        value = withContext(Dispatchers.Default) { Ephemeris.positions(jd, observer) }
    }

    // ---- Data for the two views ----

    val horizonStars by produceState<List<Star>>(
        initialValue = emptyList(),
        key1 = mode,
        key2 = layers.starMagLimit
    ) {
        if (mode != AtlasViewMode.HORIZON) {
            value = emptyList()
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            // The whole sky on a phone screen: cap the dome's stars so it looks
            // like a planisphere, not a snowstorm. Zoom in on Sky Area for more.
            CatalogRepository.allStars(
                context,
                min(layers.starMagLimit.toDouble(), AtlasLayers.HORIZON_STAR_MAG)
            )
        }
    }

    val horizonDeepSky by produceState<List<DeepSky>>(
        initialValue = emptyList(),
        key1 = mode,
        key2 = layers.deepSky
    ) {
        if (mode != AtlasViewMode.HORIZON || !layers.deepSky) {
            value = emptyList()
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            CatalogRepository.deepSkyHighlights(context, AtlasLayers.HORIZON_DEEP_SKY_MAG)
        }
    }

    val viewKey = remember(view) { viewBucketKey(view) }

    val skyStars by produceState<List<Star>>(
        initialValue = emptyList(),
        key1 = viewKey,
        key2 = Triple(mode, layers.starMagLimit, observer)
    ) {
        if (mode != AtlasViewMode.SKY_AREA) {
            value = emptyList()
            return@produceState
        }
        delay(140)
        val halfWidth = ChartProjection.raHalfWidthDeg(view, 0.75)
        val decHalf = min(90.0, view.fovDeg * 0.85)
        value = withContext(Dispatchers.IO) {
            CatalogRepository.starsNear(
                context = context,
                raCenterDeg = view.raDeg,
                raHalfWidthDeg = halfWidth,
                decMinDeg = (view.decDeg - decHalf).coerceAtLeast(-90.0),
                decMaxDeg = (view.decDeg + decHalf).coerceAtMost(90.0),
                magLimit = layers.starMagLimit.toDouble()
            )
        }
    }

    val skyDeepSky by produceState<List<DeepSky>>(
        initialValue = emptyList(),
        key1 = viewKey,
        key2 = Triple(mode, layers.deepSky, layers.deepSkyGroups)
    ) {
        if (mode != AtlasViewMode.SKY_AREA || !layers.deepSky) {
            value = emptyList()
            return@produceState
        }
        delay(170)
        val halfWidth = ChartProjection.raHalfWidthDeg(view, 0.75)
        val decHalf = min(90.0, view.fovDeg * 0.85)
        value = withContext(Dispatchers.IO) {
            CatalogRepository.deepSkyNear(
                context = context,
                raCenterDeg = view.raDeg,
                raHalfWidthDeg = halfWidth,
                decMinDeg = (view.decDeg - decHalf).coerceAtLeast(-90.0),
                decMaxDeg = (view.decDeg + decHalf).coerceAtMost(90.0)
            )
        }
    }

    fun switchMode(next: AtlasViewMode) {
        if (next == AtlasViewMode.SKY_AREA && !skyViewTouched) {
            val lst = ((Astro.gmstDegrees(jd) + observer.longitudeDeg) % 360.0 + 360.0) % 360.0
            view = ChartView(lst, observer.latitudeDeg.coerceIn(-65.0, 65.0), 90.0)
        }
        mode = next
    }

    fun selectFromSearch(hit: SearchHit) {
        showFind = false
        scope.launch {
            val target: AtlasTarget? = when (hit.kind) {
                SearchKind.STAR -> AtlasTarget.StarTarget(hit.id)
                SearchKind.DEEP_SKY -> AtlasTarget.DeepSkyTarget(hit.id)
                SearchKind.BODY -> Ephemeris.BODIES.getOrNull(hit.id.toInt())?.let { AtlasTarget.BodyTarget(it) }
            }
            if (target == null) return@launch
            val nowJd = Astro.julianDay(Instant.now())
            val resolved: ResolvedTarget? = withContext(Dispatchers.Default) {
                when (target) {
                    is AtlasTarget.StarTarget ->
                        CatalogRepository.star(context, target.id)?.let {
                            ResolvedTarget(target, it.raDeg, it.decDeg, star = it)
                        }
                    is AtlasTarget.DeepSkyTarget ->
                        CatalogRepository.deepSky(context, target.id)?.let {
                            ResolvedTarget(target, it.raDeg, it.decDeg, deepSky = it)
                        }
                    is AtlasTarget.BodyTarget -> {
                        val position = Ephemeris.position(target.body, nowJd, observer)
                        ResolvedTarget(
                            target,
                            position.equatorialJ2000.raDeg,
                            position.equatorialJ2000.decDeg,
                            body = target.body
                        )
                    }
                }
            }
            if (resolved != null) {
                val wantedFov = when (target) {
                    is AtlasTarget.BodyTarget -> 30.0
                    is AtlasTarget.DeepSkyTarget -> 12.0
                    is AtlasTarget.StarTarget -> 10.0
                }
                view = ChartView(
                    raDeg = resolved.raJ2000Deg,
                    decDeg = resolved.decJ2000Deg,
                    fovDeg = if (mode == AtlasViewMode.SKY_AREA) min(view.fovDeg, wantedFov) else wantedFov
                )
                skyViewTouched = true
                mode = AtlasViewMode.SKY_AREA
                selected = target
            }
        }
    }

    fun showOnSky(raDeg: Double, decDeg: Double, fovDeg: Double) {
        view = ChartView(
            raDeg = ((raDeg % 360.0) + 360.0) % 360.0,
            decDeg = decDeg.coerceIn(-85.0, 85.0),
            fovDeg = fovDeg
        )
        skyViewTouched = true
        mode = AtlasViewMode.SKY_AREA
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // ---- Header ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Atlas",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showFind = true }) {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = "Find",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(
                    onClick = { showCatalogue = true },
                    modifier = Modifier.semantics { contentDescription = "Catalogue" }
                ) {
                    CatalogueBookIcon(tint = MaterialTheme.colorScheme.onBackground)
                }
                IconButton(onClick = { showLayers = true }) {
                    Icon(
                        Icons.Filled.List,
                        contentDescription = "Layers",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(onClick = { showSettings = true }) {
                    Icon(
                        Icons.Filled.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
            Text(
                "${observer.name} · ${Coordinates.format(observer.latitudeDeg, observer.longitudeDeg)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable { showPlace = true }
                    .padding(vertical = 4.dp)
            )
            Spacer(Modifier.height(6.dp))

            // ---- View switch ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AtlasViewMode.entries.forEach { option ->
                    val isSelected = option == mode
                    Text(
                        option.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) MaterialTheme.colorScheme.background
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.onBackground
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { switchMode(option) }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                if (mode == AtlasViewMode.SKY_AREA) {
                    Text(
                        String.format(
                            Locale.ENGLISH, "%s · %s · %.0f°",
                            CatalogText.formatRaShort(view.raDeg),
                            CatalogText.formatDecShort(view.decDeg),
                            view.fovDeg
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (mode == AtlasViewMode.HORIZON && horizonView != HorizonView.default()) {
                    Text(
                        "Reset view",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { horizonView = HorizonView.default() }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))

            // ---- Chart ----
            // Clipped: constellation artwork mapped from anchors that sit off
            // screen can otherwise paint outside the chart and over the header.
            Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                when (mode) {
                    AtlasViewMode.HORIZON -> HorizonChart(
                        observer = observer,
                        jd = jd,
                        bodies = bodies,
                        stars = horizonStars,
                        deepSky = horizonDeepSky,
                        constellations = constellations ?: emptyList(),
                        layers = layers,
                        moonPhase = moonPhase,
                        target = selected,
                        onSelect = { selected = it },
                        view = horizonView,
                        onViewChange = { horizonView = it },
                        milkyWay = milkyWay,
                        artworks = artwork,
                        artBitmap = artBitmap
                    )
                    AtlasViewMode.SKY_AREA -> SkyAreaChart(
                        view = view,
                        onViewChange = {
                            view = it
                            skyViewTouched = true
                        },
                        stars = skyStars,
                        deepSky = skyDeepSky,
                        bodies = bodies,
                        constellations = constellations ?: emptyList(),
                        layers = layers,
                        moonPhase = moonPhase,
                        target = selected,
                        onSelect = { selected = it },
                        observer = observer,
                        jd = jd,
                        milkyWay = milkyWay,
                        artworks = artwork,
                        artBitmap = artBitmap
                    )
                }
            }
        }
    }

    // ---- Sheets and dialogs ----

    if (showSettings) {
        SettingsSheet(onDismiss = { showSettings = false })
    }

    if (showLayers) {
        LayersSheet(
            layers = layers,
            onChange = { applyLayers(it) },
            onDismiss = { showLayers = false }
        )
    }

    if (showFind) {
        FindSheet(
            onPick = { hit -> selectFromSearch(hit) },
            onDismiss = { showFind = false }
        )
    }

    if (showCatalogue) {
        CatalogueSheet(
            observer = observer,
            jd = jd,
            constellations = constellationMap,
            onPick = { obj ->
                showCatalogue = false
                selectFromSearch(
                    SearchHit(SearchKind.DEEP_SKY, obj.id, CatalogText.deepSkyTitle(obj), obj.con)
                )
            },
            onPickStar = { name ->
                showCatalogue = false
                scope.launch {
                    val star = withContext(Dispatchers.IO) {
                        CatalogRepository.starByName(context, name)
                    }
                    if (star != null) {
                        selectFromSearch(
                            SearchHit(SearchKind.STAR, star.id, CatalogText.starTitle(star), star.con)
                        )
                    }
                }
            },
            onPickBody = { body ->
                showCatalogue = false
                selectFromSearch(
                    SearchHit(SearchKind.BODY, body.ordinal.toLong(), body.label, "Sun, Moon & planets")
                )
            },
            onShowSky = { ra, dec, fov ->
                showCatalogue = false
                showOnSky(ra, dec, fov)
            },
            onDismiss = { showCatalogue = false }
        )
    }

    selected?.let { target ->
        InfoSheet(
            target = target,
            observer = observer,
            jd = jd,
            zone = zone,
            constellations = constellationMap,
            onDismiss = { selected = null }
        )
    }

    if (showPlace) {
        PlaceSheet(
            observer = observer,
            locating = locating,
            message = locationMessage,
            onPick = { chosen ->
                observer = chosen
                LocationStore.save(context, chosen)
                locationMessage = null
                showPlace = false
            },
            onUseLocation = {
                locationMessage = null
                if (LocationFinder.hasPermission(context)) {
                    locating = true
                } else {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            },
            onEnterCoordinates = {
                showPlace = false
                showCoordinates = true
            },
            onDismiss = { showPlace = false }
        )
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

/** A small open-book glyph for the Catalogue button (Material icons core has none). */
@Composable
private fun CatalogueBookIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val strokeWidth = 1.7.dp.toPx()
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val left = Path().apply {
            moveTo(w * 0.50f, h * 0.26f)
            cubicTo(w * 0.37f, h * 0.17f, w * 0.22f, h * 0.17f, w * 0.10f, h * 0.22f)
            lineTo(w * 0.10f, h * 0.74f)
            cubicTo(w * 0.22f, h * 0.69f, w * 0.37f, h * 0.69f, w * 0.50f, h * 0.78f)
        }
        val right = Path().apply {
            moveTo(w * 0.50f, h * 0.26f)
            cubicTo(w * 0.63f, h * 0.17f, w * 0.78f, h * 0.17f, w * 0.90f, h * 0.22f)
            lineTo(w * 0.90f, h * 0.74f)
            cubicTo(w * 0.78f, h * 0.69f, w * 0.63f, h * 0.69f, w * 0.50f, h * 0.78f)
        }
        drawPath(left, tint, style = stroke)
        drawPath(right, tint, style = stroke)
        drawLine(
            tint,
            Offset(w * 0.50f, h * 0.26f),
            Offset(w * 0.50f, h * 0.78f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}
