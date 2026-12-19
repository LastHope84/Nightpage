package com.example.nightpage.atlas

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nightpage.astro.Astro
import com.example.nightpage.astro.BodyPosition
import com.example.nightpage.astro.Equatorial
import com.example.nightpage.astro.Horizontal
import com.example.nightpage.astro.MoonPhase
import com.example.nightpage.astro.Observer
import com.example.nightpage.astro.SolarBody
import com.example.nightpage.catalog.CatalogText
import com.example.nightpage.catalog.Constellation
import com.example.nightpage.catalog.DeepSky
import com.example.nightpage.catalog.DeepSkyGroup
import com.example.nightpage.catalog.Star
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val J2000_OBLIQUITY = 23.4392911

private data class HorizonStarPoint(val star: Star, val altitudeDeg: Double, val azimuthDeg: Double)
private data class HorizonDeepPoint(val deepSky: DeepSky, val altitudeDeg: Double, val azimuthDeg: Double)
private data class HorizonArt(val art: ConstellationArt, val anchors: List<Horizontal>)

private data class HorizonInputs(
    val observer: Observer,
    val jd: Double,
    val bodies: List<BodyPosition>,
    val starPoints: List<HorizonStarPoint>,
    val deepPoints: List<HorizonDeepPoint>,
    val constellations: List<Constellation>,
    val layers: AtlasLayers,
    val moonPhase: MoonPhase,
    val target: AtlasTarget?,
    val onSelect: (AtlasTarget) -> Unit,
    val view: HorizonView,
    val onViewChange: (HorizonView) -> Unit,
    val milkyWay: MilkyWayMap,
    val horizonArt: List<HorizonArt>,
    val artBitmap: (String) -> android.graphics.Bitmap?
)

private data class SkyAreaInputs(
    val view: ChartView,
    val stars: List<Star>,
    val deepSky: List<DeepSky>,
    val bodies: List<BodyPosition>,
    val constellations: List<Constellation>,
    val layers: AtlasLayers,
    val moonPhase: MoonPhase,
    val target: AtlasTarget?,
    val onSelect: (AtlasTarget) -> Unit,
    val onViewChange: (ChartView) -> Unit,
    val observer: Observer,
    val jd: Double,
    val milkyWay: MilkyWayMap,
    val artworks: List<ConstellationArt>,
    val artBitmap: (String) -> android.graphics.Bitmap?
)

// ---- Horizon view ----

@Composable
fun HorizonChart(
    observer: Observer,
    jd: Double,
    bodies: List<BodyPosition>,
    stars: List<Star>,
    deepSky: List<DeepSky>,
    constellations: List<Constellation>,
    layers: AtlasLayers,
    moonPhase: MoonPhase,
    target: AtlasTarget?,
    onSelect: (AtlasTarget) -> Unit,
    view: HorizonView,
    onViewChange: (HorizonView) -> Unit,
    milkyWay: MilkyWayMap,
    artworks: List<ConstellationArt>,
    artBitmap: (String) -> android.graphics.Bitmap?
) {
    val density = LocalDensity.current
    val thresholdPx = with(density) { 28.dp.toPx() }

    val starPoints by produceState(
        initialValue = emptyList<HorizonStarPoint>(),
        key1 = stars,
        key2 = observer to jd
    ) {
        value = withContext(Dispatchers.Default) {
            stars.map { star ->
                val eqDate = Precession.fromJ2000(Equatorial(star.raDeg, star.decDeg), jd)
                val h = Astro.toHorizontal(eqDate, jd, observer.latitudeDeg, observer.longitudeDeg)
                HorizonStarPoint(star, h.altitudeDeg, h.azimuthDeg)
            }
        }
    }

    val deepPoints by produceState(
        initialValue = emptyList<HorizonDeepPoint>(),
        key1 = deepSky,
        key2 = listOf(observer, jd, layers)
    ) {
        value = withContext(Dispatchers.Default) {
            if (!layers.deepSky) {
                emptyList()
            } else {
                deepSky.filter { d -> deepSkyVisible(d, layers) }.map { d ->
                    val eqDate = Precession.fromJ2000(Equatorial(d.raDeg, d.decDeg), jd)
                    val h = Astro.toHorizontal(eqDate, jd, observer.latitudeDeg, observer.longitudeDeg)
                    HorizonDeepPoint(d, h.altitudeDeg, h.azimuthDeg)
                }
            }
        }
    }

    val horizonArt by produceState(
        initialValue = emptyList<HorizonArt>(),
        key1 = artworks,
        key2 = observer to jd
    ) {
        value = withContext(Dispatchers.Default) {
            artworks.map { art ->
                HorizonArt(
                    art,
                    art.anchors.map { anchor ->
                        val eqDate = Precession.fromJ2000(Equatorial(anchor.raDeg, anchor.decDeg), jd)
                        Astro.toHorizontal(eqDate, jd, observer.latitudeDeg, observer.longitudeDeg)
                    }
                )
            }
        }
    }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val latest: State<HorizonInputs> = rememberUpdatedState(
        HorizonInputs(
            observer, jd, bodies, starPoints, deepPoints, constellations, layers,
            moonPhase, target, onSelect, view, onViewChange, milkyWay, horizonArt, artBitmap
        )
    )

    Box(Modifier.fillMaxSize().background(AtlasColors.Background)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    detectTapGestures { position ->
                        val input = latest.value
                        if (canvasSize.width > 0) {
                            val hit = hitTestHorizon(position, canvasSize, input, thresholdPx)
                            if (hit != null) input.onSelect(hit)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val input = latest.value
                        val size = canvasSize
                        if (size.width == 0 || size.height == 0) return@detectTransformGestures
                        var next = input.view
                        if (zoom != 1f) {
                            next = HorizonSkyProjection.zoom(
                                next, zoom.toDouble(),
                                centroid.x.toDouble(), centroid.y.toDouble(),
                                size.width.toDouble(), size.height.toDouble()
                            )
                        }
                        if (pan != Offset.Zero) {
                            next = HorizonSkyProjection.pan(
                                next,
                                pan.x.toDouble(), pan.y.toDouble(),
                                size.width.toDouble(), size.height.toDouble(),
                                centroid.x.toDouble(), centroid.y.toDouble()
                            )
                        }
                        input.onViewChange(next)
                    }
                }
        ) {
            drawHorizonChart(latest.value, size.width, size.height)
        }
    }
}

private fun hitTestHorizon(
    position: Offset,
    size: IntSize,
    input: HorizonInputs,
    thresholdPx: Float
): AtlasTarget? {
    val w = size.width.toDouble()
    val h = size.height.toDouble()
    if (w <= 0.0 || h <= 0.0) return null

    fun screen(alt: Double, az: Double): Offset? {
        val p = HorizonSkyProjection.project(az, alt, input.view, w, h) ?: return null
        return Offset(p.x.toFloat(), p.y.toFloat())
    }

    fun onScreen(o: Offset): Boolean = o.x >= -4f && o.x <= w + 4f && o.y >= -4f && o.y <= h + 4f

    var best: AtlasTarget? = null
    var bestScore = Float.MAX_VALUE

    fun consider(target: AtlasTarget, offset: Offset, bonus: Float) {
        val d = hypot(offset.x - position.x, offset.y - position.y)
        if (d > thresholdPx) return
        val score = d - bonus
        if (score < bestScore) {
            bestScore = score
            best = target
        }
    }

    for (b in input.bodies) {
        if (!bodyVisible(b.body, input.layers)) continue
        val o = screen(b.horizontal.altitudeDeg, b.horizontal.azimuthDeg) ?: continue
        if (onScreen(o)) consider(AtlasTarget.BodyTarget(b.body), o, 8f)
    }
    for (p in input.deepPoints) {
        val o = screen(p.altitudeDeg, p.azimuthDeg) ?: continue
        if (onScreen(o)) consider(AtlasTarget.DeepSkyTarget(p.deepSky.id), o, 2f)
    }
    for (p in input.starPoints) {
        val o = screen(p.altitudeDeg, p.azimuthDeg) ?: continue
        if (onScreen(o)) {
            val bonus = ((6.0 - p.star.mag).coerceIn(0.0, 6.0) * 1.2).toFloat() + 1f
            consider(AtlasTarget.StarTarget(p.star.id), o, bonus)
        }
    }
    return best
}

private fun DrawScope.drawHorizonChart(input: HorizonInputs, w: Float, h: Float) {
    if (w <= 0f || h <= 0f) return
    val cx = w / 2f
    val cy = h / 2f
    val wd = w.toDouble()
    val hd = h.toDouble()
    val view = input.view
    val centerAlt = HorizonSkyProjection.center(view).altitudeDeg

    fun projectPoint(alt: Double, az: Double): XY? {
        val p = HorizonSkyProjection.project(az, alt, view, wd, hd) ?: return null
        if (abs(p.x) > 12.0 * wd || abs(p.y) > 12.0 * hd) return null
        return p
    }

    fun screenOrNull(alt: Double, az: Double): Offset? {
        val p = projectPoint(alt, az) ?: return null
        return Offset(p.x.toFloat(), p.y.toFloat())
    }

    fun horizontalOf(ra: Double, dec: Double): Horizontal {
        val eqDate = Precession.fromJ2000(Equatorial(ra, dec), input.jd)
        return Astro.toHorizontal(eqDate, input.jd, input.observer.latitudeDeg, input.observer.longitudeDeg)
    }

    val sunAlt = input.bodies.firstOrNull { it.body == SolarBody.SUN }?.horizontal?.altitudeDeg ?: -20.0
    val skyBrush = when {
        sunAlt > -0.8 -> Brush.verticalGradient(
            listOf(AtlasColors.DayTop, AtlasColors.DayBottom),
            startY = 0f,
            endY = h
        )
        sunAlt > -18.0 -> Brush.verticalGradient(
            listOf(AtlasColors.TwilightTop, AtlasColors.BackgroundMid, AtlasColors.TwilightBottom),
            startY = 0f,
            endY = h
        )
        else -> Brush.verticalGradient(
            listOf(AtlasColors.BackgroundTop, AtlasColors.BackgroundMid, AtlasColors.BackgroundBottom),
            startY = 0f,
            endY = h
        )
    }
    drawRect(brush = skyBrush)

    // The Milky Way glow, drawn under everything else so stars and lines stay
    // crisp on top of it.
    if (input.layers.milkyWay && input.milkyWay.cols > 0) {
        val lat = input.observer.latitudeDeg
        val lon = input.observer.longitudeDeg
        val jd = input.jd
        drawMilkyWayGlow(w, h, input.milkyWay, 0.42f) { x, y ->
            val horizontal = HorizonSkyProjection.unproject(x, y, view, wd, hd)
            val ofDate = SkyTransform.horizontalToEquatorial(horizontal, jd, lat, lon)
            Precession.toJ2000(ofDate, jd)
        }
    }

    // Constellation artwork, under the horizon wash and under all stars/lines.
    val artAlpha = if (input.layers.constellationArt) constellationArtAlpha(view.fovDeg.toFloat()) else 0f
    if (artAlpha > 0f) {
        for (horizonArt in input.horizonArt) {
            val bitmap = input.artBitmap(horizonArt.art.file) ?: continue
            val anchors = ArrayList<Offset>(3)
            var ok = true
            for (anchor in horizonArt.anchors.take(3)) {
                val p = projectPoint(anchor.altitudeDeg, anchor.azimuthDeg)
                if (p == null) {
                    ok = false
                    break
                }
                anchors += Offset(p.x.toFloat(), p.y.toFloat())
            }
            if (ok) drawConstellationArt(bitmap, horizonArt.art.anchors, anchors, artAlpha)
        }
    }

    // The horizon: a great circle, which a stereographic projection maps to a
    // circle in the chart. Its plane normal is the zenith in camera
    // coordinates: (right.z, up.z, forward.z). The side containing the view
    // centre is the hemisphere the camera is in, so the other side is washed
    // darker as "below the horizon".
    val scale = HorizonSkyProjection.scale(view.fovDeg, wd, hd)
    val nx = view.rightZ
    val ny = view.upZ
    val nz = view.rightX * view.upY - view.rightY * view.upX
    if (abs(nz) >= 0.08) {
        val cxp = (w / 2.0 + 2.0 * nx / nz * scale).toFloat()
        val cyp = (h / 2.0 - 2.0 * ny / nz * scale).toFloat()
        val rp = abs(2.0 / nz * scale).toFloat()
        val dc = hypot(cxp - cx, cyp - cy)
        val halfDiag = hypot(w / 2.0, h / 2.0)
        val screenInside = dc + halfDiag < rp
        val circle = Path().apply { addOval(Rect(cxp - rp, cyp - rp, cxp + rp, cyp + rp)) }
        if (centerAlt >= 0.0) {
            if (!screenInside) {
                val full = Path().apply { addRect(Rect(0f, 0f, w, h)) }
                val outside = Path()
                outside.op(full, circle, PathOperation.Difference)
                drawPath(outside, AtlasColors.BelowHorizon)
                drawCircle(AtlasColors.HorizonLine, rp, Offset(cxp, cyp), style = Stroke(1.5.dp.toPx()))
            }
        } else {
            if (screenInside) {
                drawRect(AtlasColors.BelowHorizon)
            } else {
                drawPath(circle, AtlasColors.BelowHorizon)
                drawCircle(AtlasColors.HorizonLine, rp, Offset(cxp, cyp), style = Stroke(1.5.dp.toPx()))
            }
        }
    } else {
        // The camera is almost on the horizon, where the circle opens into a
        // line; draw the sampled horizon line without a wash.
        val horizonPath = Path()
        var horizonPen = false
        var horizonAz = 0.0
        while (horizonAz <= 360.0) {
            val p = projectPoint(0.0, horizonAz)
            if (p != null) {
                val x = p.x.toFloat()
                val y = p.y.toFloat()
                if (horizonPen) horizonPath.lineTo(x, y) else {
                    horizonPath.moveTo(x, y)
                    horizonPen = true
                }
            } else {
                horizonPen = false
            }
            horizonAz += 2.0
        }
        drawPath(horizonPath, AtlasColors.HorizonLine, style = Stroke(1.5.dp.toPx()))
    }

    // Alt-az grid: altitude circles and azimuth spokes.
    if (input.layers.altAzGrid) {
        val gridWidth = 1.dp.toPx()
        for (alt in listOf(-60.0, -30.0, 30.0, 60.0)) {
            val path = Path()
            var pen = false
            var az = 0.0
            while (az <= 360.0) {
                val o = screenOrNull(alt, az)
                if (o != null) {
                    if (pen) path.lineTo(o.x, o.y) else {
                        path.moveTo(o.x, o.y)
                        pen = true
                    }
                } else {
                    pen = false
                }
                az += 3.0
            }
            drawPath(path, AtlasColors.GridLine, style = Stroke(gridWidth))
        }
        var az = 0.0
        while (az < 360.0) {
            val path = Path()
            var pen = false
            var alt = -90.0
            while (alt <= 90.0) {
                val o = screenOrNull(alt, az)
                if (o != null) {
                    if (pen) path.lineTo(o.x, o.y) else {
                        path.moveTo(o.x, o.y)
                        pen = true
                    }
                } else {
                    pen = false
                }
                alt += 3.0
            }
            drawPath(path, AtlasColors.GridLine, style = Stroke(gridWidth))
            az += 30.0
        }
    }

    // Constellations: IAU boundaries first, then figures.
    if (input.layers.constellationBounds) {
        val stroke = Stroke(0.8.dp.toPx())
        for (c in input.constellations) {
            for (ring in c.bounds) {
                if (ring.size < 3) continue
                val path = Path()
                var pen = false
                for (i in 0..ring.size) {
                    val pt = ring[i % ring.size]
                    val hor = horizontalOf(pt.raDeg, pt.decDeg)
                    val o = screenOrNull(hor.altitudeDeg, hor.azimuthDeg)
                    if (o != null) {
                        if (pen) path.lineTo(o.x, o.y) else {
                            path.moveTo(o.x, o.y)
                            pen = true
                        }
                    } else {
                        pen = false
                    }
                }
                drawPath(path, AtlasColors.ConstellationBoundary, style = stroke)
            }
        }
    }
    if (input.layers.constellationLines) {
        val stroke = Stroke(1.dp.toPx(), cap = StrokeCap.Round)
        for (c in input.constellations) {
            for (segment in c.lines) {
                val path = Path()
                var pen = false
                for (pt in segment) {
                    val hor = horizontalOf(pt.raDeg, pt.decDeg)
                    val o = screenOrNull(hor.altitudeDeg, hor.azimuthDeg)
                    if (o != null) {
                        if (pen) path.lineTo(o.x, o.y) else {
                            path.moveTo(o.x, o.y)
                            pen = true
                        }
                    } else {
                        pen = false
                    }
                }
                drawPath(path, AtlasColors.ConstellationLine, style = stroke)
            }
        }
    }

    // Ecliptic.
    if (input.layers.ecliptic) {
        val path = Path()
        var pen = false
        var lambda = 0.0
        while (lambda <= 360.0) {
            val eq = Astro.eclipticToEquatorial(lambda, 0.0, J2000_OBLIQUITY)
            val hor = horizontalOf(eq.raDeg, eq.decDeg)
            val o = screenOrNull(hor.altitudeDeg, hor.azimuthDeg)
            if (o != null) {
                if (pen) path.lineTo(o.x, o.y) else {
                    path.moveTo(o.x, o.y)
                    pen = true
                }
            } else {
                pen = false
            }
            lambda += 2.0
        }
        drawPath(path, AtlasColors.Ecliptic, style = Stroke(1.2.dp.toPx()))
    }

    fun inView(o: Offset, margin: Float): Boolean =
        o.x >= -margin && o.x <= w + margin && o.y >= -margin && o.y <= h + margin

    // Deep-sky symbols: curated highlights, small and quiet.
    val symbolStroke = Stroke(0.9.dp.toPx())
    for (p in input.deepPoints) {
        val o = screenOrNull(p.altitudeDeg, p.azimuthDeg) ?: continue
        if (!inView(o, 20.dp.toPx())) continue
        if (input.layers.deepSkyGlow) {
            val glowAlpha = deepSkyGlowAlpha(p.deepSky)
            if (glowAlpha != null) {
                val major = (p.deepSky.majorArcmin ?: 2.0).coerceAtLeast(2.0)
                val minor = (p.deepSky.minorArcmin ?: major).coerceAtLeast(major * 0.35)
                val rx = (Math.toRadians(major / 60.0) * scale * 0.55).toFloat()
                    .coerceIn(3.dp.toPx(), 40.dp.toPx())
                val ry = (Math.toRadians(minor / 60.0) * scale * 0.55).toFloat()
                    .coerceIn(2.dp.toPx(), rx)
                drawDeepSkyGlow(o, rx, ry, AtlasColors.deepSkyColor(p.deepSky.type), glowAlpha)
            }
        }
        val size = if ((p.deepSky.majorArcmin ?: 0.0) >= 30.0) 6.dp.toPx() else 3.5.dp.toPx()
        drawDeepSkySymbol(
            center = o,
            majorPx = size,
            minorPx = size * 0.75f,
            posAngleDeg = 0.0,
            type = p.deepSky.type,
            color = AtlasColors.deepSkyColor(p.deepSky.type).copy(alpha = 0.55f),
            strokeWidth = symbolStroke.width
        )
    }

    // Stars: small points, sized for a whole hemisphere on a phone.
    for (p in input.starPoints) {
        val o = screenOrNull(p.altitudeDeg, p.azimuthDeg) ?: continue
        if (!inView(o, 10.dp.toPx())) continue
        val color = AtlasColors.starColor(p.star.ci)
        drawCircle(
            color = if (p.star.mag > 4.0) color.copy(alpha = 0.85f) else color,
            radius = horizonStarRadiusPx(p.star.mag),
            center = o
        )
    }

    // Sun, Moon and planets.
    val bodyAnchors = ArrayList<Pair<BodyPosition, Offset>>()
    for (b in input.bodies) {
        if (!bodyVisible(b.body, input.layers)) continue
        val o = screenOrNull(b.horizontal.altitudeDeg, b.horizontal.azimuthDeg) ?: continue
        if (!inView(o, 30.dp.toPx())) continue
        drawBodySymbol(o, b.body, bodyRadiusPx(b.body), input.moonPhase)
        bodyAnchors += b to o
    }

    // Selection ring.
    val selected = when (val t = input.target) {
        is AtlasTarget.BodyTarget -> input.bodies.firstOrNull {
            it.body == t.body && bodyVisible(it.body, input.layers)
        }?.let { screenOrNull(it.horizontal.altitudeDeg, it.horizontal.azimuthDeg) }
        is AtlasTarget.StarTarget -> input.starPoints.firstOrNull { it.star.id == t.id }
            ?.let { screenOrNull(it.altitudeDeg, it.azimuthDeg) }
        is AtlasTarget.DeepSkyTarget -> input.deepPoints.firstOrNull { it.deepSky.id == t.id }
            ?.let { screenOrNull(it.altitudeDeg, it.azimuthDeg) }
        null -> null
    }
    selected?.let { o ->
        drawCircle(
            AtlasColors.Selection,
            (bodyAnchors.firstOrNull { it.second == o }?.let { bodyRadiusPx(it.first.body) } ?: 6.dp.toPx()) + 5.dp.toPx(),
            o,
            style = Stroke(1.6.dp.toPx())
        )
    }

    // ---- Labels ----
    val lanes = LabelLanes()
    val native = drawContext.canvas.nativeCanvas
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun configure(sizeSp: Float, color: Color, bold: Boolean, alpha: Int = 255) {
        paint.textSize = sizeSp.sp.toPx()
        paint.color = color.toArgb()
        paint.typeface = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
        paint.alpha = alpha
    }

    fun labelFits(o: Offset): Boolean =
        o.x >= 16.dp.toPx() && o.x <= w - 16.dp.toPx() &&
            o.y >= 26.dp.toPx() && o.y <= h - 16.dp.toPx()

    // Bodies first: their names are the important ones.
    configure(11f, AtlasColors.StarLabel, true)
    for ((body, o) in bodyAnchors) {
        if (!labelFits(o)) continue
        val r = bodyRadiusPx(body.body)
        lanes.reserve(RectF(o.x - r - 2.dp.toPx(), o.y - r - 2.dp.toPx(), o.x + r + 2.dp.toPx(), o.y + r + 2.dp.toPx()))
        val label = body.body.label
        val above = o.y - r - 4.dp.toPx()
        if (!lanes.tryPlace(native, paint, label, o.x, above)) {
            lanes.tryPlace(native, paint, label, o.x, o.y + r + paint.textSize + 3.dp.toPx())
        }
    }

    // Cardinal points just inside the horizon, so they turn with the view.
    if (input.layers.cardinals) {
        configure(11f, AtlasColors.GridLabel, true, alpha = 235)
        for ((label, az) in listOf("N" to 0.0, "E" to 90.0, "S" to 180.0, "W" to 270.0)) {
            val o = screenOrNull(2.0, az) ?: continue
            if (!labelFits(o)) continue
            lanes.tryPlace(native, paint, label, o.x, o.y)
        }
    }

    // Constellation names: only the 22 major figures get a name on the dome.
    if (input.layers.constellationNames) {
        configure(10f, AtlasColors.ConstellationName, true, alpha = 225)
        for (c in input.constellations) {
            if (c.rank > 1) continue
            val hor = horizontalOf(c.labelRaDeg, c.labelDecDeg)
            val o = screenOrNull(hor.altitudeDeg, hor.azimuthDeg) ?: continue
            if (!labelFits(o)) continue
            lanes.tryPlace(native, paint, c.name.uppercase(Locale.ENGLISH), o.x, o.y)
        }
    }

    // A handful of deep-sky names: the brightest Messier objects and common names.
    configure(8.5f, AtlasColors.DeepSkyLabel, false)
    val deepCandidates = input.deepPoints
        .filter { p ->
            val mag = CatalogText.deepSkyBestMagnitude(p.deepSky)
            (p.deepSky.messier != null && (mag ?: 99.0) <= 8.0) ||
                (CatalogText.deepSkyPrimaryCommon(p.deepSky).isNotBlank() && (mag ?: 99.0) <= 7.5)
        }
        .sortedWith(
            compareBy<HorizonDeepPoint> { if (it.deepSky.messier != null) 0 else 1 }
                .thenBy { CatalogText.deepSkyBestMagnitude(it.deepSky) ?: 99.0 }
        )
        .take(6)
    for (p in deepCandidates) {
        val o = screenOrNull(p.altitudeDeg, p.azimuthDeg) ?: continue
        if (!labelFits(o)) continue
        val label = CatalogText.deepSkyChartLabel(p.deepSky)
        if (label.isNotBlank()) {
            lanes.tryPlace(native, paint, label, o.x, o.y - 7.dp.toPx())
        }
    }

    // Star names / Bayer letters: just the brightest few.
    configure(9.5f, AtlasColors.StarLabel, false)
    val starCandidates = input.starPoints
        .filter { p ->
            starLabelFor(p.star, input.layers) != null &&
                p.star.mag <= (if (input.layers.starNames && p.star.name.isNotBlank()) 2.7 else 2.2)
        }
        .sortedBy { it.star.mag }
        .take(14)
    for (p in starCandidates) {
        val o = screenOrNull(p.altitudeDeg, p.azimuthDeg) ?: continue
        if (!labelFits(o)) continue
        val label = starLabelFor(p.star, input.layers) ?: continue
        val r = horizonStarRadiusPx(p.star.mag)
        lanes.tryPlace(native, paint, label, o.x, o.y - r - 3.dp.toPx())
    }
}

// ---- Sky Area view ----

@Composable
fun SkyAreaChart(
    view: ChartView,
    onViewChange: (ChartView) -> Unit,
    stars: List<Star>,
    deepSky: List<DeepSky>,
    bodies: List<BodyPosition>,
    constellations: List<Constellation>,
    layers: AtlasLayers,
    moonPhase: MoonPhase,
    target: AtlasTarget?,
    onSelect: (AtlasTarget) -> Unit,
    observer: Observer,
    jd: Double,
    milkyWay: MilkyWayMap,
    artworks: List<ConstellationArt>,
    artBitmap: (String) -> android.graphics.Bitmap?
) {
    val density = LocalDensity.current
    val thresholdPx = with(density) { 28.dp.toPx() }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val latest: State<SkyAreaInputs> = rememberUpdatedState(
        SkyAreaInputs(
            view, stars, deepSky, bodies, constellations, layers, moonPhase,
            target, onSelect, onViewChange, observer, jd, milkyWay, artworks, artBitmap
        )
    )

    Box(Modifier.fillMaxSize().background(AtlasColors.Background)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    detectTapGestures { position ->
                        val input = latest.value
                        if (canvasSize.width > 0) {
                            val hit = hitTestSkyArea(position, canvasSize, input, thresholdPx)
                            if (hit != null) input.onSelect(hit)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val input = latest.value
                        val size = canvasSize
                        if (size.width == 0 || size.height == 0) return@detectTransformGestures
                        var next = input.view
                        if (zoom != 1f) {
                            next = ChartProjection.zoom(
                                next, zoom.toDouble(),
                                centroid.x.toDouble(), centroid.y.toDouble(),
                                size.width.toDouble(), size.height.toDouble()
                            )
                        }
                        if (pan != Offset.Zero) {
                            next = ChartProjection.pan(
                                next,
                                pan.x.toDouble(), pan.y.toDouble(),
                                size.width.toDouble(), size.height.toDouble()
                            )
                        }
                        input.onViewChange(next)
                    }
                }
        ) {
            drawSkyAreaChart(latest.value, size.width, size.height)
        }
    }
}

private fun hitTestSkyArea(
    position: Offset,
    size: IntSize,
    input: SkyAreaInputs,
    thresholdPx: Float
): AtlasTarget? {
    val w = size.width.toDouble()
    val h = size.height.toDouble()
    if (w <= 0.0 || h <= 0.0) return null
    val fov = input.view.fovDeg.toDouble()
    val starLimit = effectiveStarMagLimit(input.layers.starMagLimit, fov)
    val deepLimit = effectiveDeepSkyMagLimit(input.layers.deepSkyMagLimit, fov)
    var best: AtlasTarget? = null
    var bestScore = Float.MAX_VALUE

    fun consider(target: AtlasTarget, offset: Offset, bonus: Float) {
        val d = hypot(offset.x - position.x, offset.y - position.y)
        if (d > thresholdPx) return
        val score = d - bonus
        if (score < bestScore) {
            bestScore = score
            best = target
        }
    }

    for (b in input.bodies) {
        if (!bodyVisible(b.body, input.layers)) continue
        val p = ChartProjection.project(
            b.equatorialJ2000.raDeg, b.equatorialJ2000.decDeg, input.view, w, h
        ) ?: continue
        val o = Offset(p.x.toFloat(), p.y.toFloat())
        if (o.x < 0f || o.x > w || o.y < 0f || o.y > h) continue
        consider(AtlasTarget.BodyTarget(b.body), o, 8f)
    }
    for (d in input.deepSky) {
        if (!deepSkyVisible(d, input.layers, deepLimit)) continue
        val p = ChartProjection.project(d.raDeg, d.decDeg, input.view, w, h) ?: continue
        val o = Offset(p.x.toFloat(), p.y.toFloat())
        if (o.x < 0f || o.x > w || o.y < 0f || o.y > h) continue
        consider(AtlasTarget.DeepSkyTarget(d.id), o, 2f)
    }
    for (s in input.stars) {
        if (s.mag > starLimit) continue
        val p = ChartProjection.project(s.raDeg, s.decDeg, input.view, w, h) ?: continue
        val o = Offset(p.x.toFloat(), p.y.toFloat())
        if (o.x < 0f || o.x > w || o.y < 0f || o.y > h) continue
        val bonus = ((6.0 - s.mag).coerceIn(0.0, 6.0) * 1.2).toFloat() + 1f
        consider(AtlasTarget.StarTarget(s.id), o, bonus)
    }
    return best
}

private fun DrawScope.drawSkyAreaChart(input: SkyAreaInputs, w: Float, h: Float) {
    drawRect(AtlasColors.Background)
    if (w <= 0f || h <= 0f) return
    val view = input.view
    val fov = view.fovDeg
    val wd = w.toDouble()
    val hd = h.toDouble()
    val starLimit = effectiveStarMagLimit(input.layers.starMagLimit, fov.toDouble())
    val deepLimit = effectiveDeepSkyMagLimit(input.layers.deepSkyMagLimit, fov.toDouble())

    if (input.layers.milkyWay && input.milkyWay.cols > 0) {
        drawMilkyWayGlow(w, h, input.milkyWay, 0.42f) { x, y ->
            ChartProjection.unproject(x, y, view, wd, hd)
        }
    }

    val artAlpha = if (input.layers.constellationArt) constellationArtAlpha(fov.toFloat()) else 0f
    if (artAlpha > 0f) {
        for (art in input.artworks) {
            val bitmap = input.artBitmap(art.file) ?: continue
            val anchors = ArrayList<Offset>(3)
            var ok = true
            for (anchor in art.anchors.take(3)) {
                val p = ChartProjection.project(anchor.raDeg, anchor.decDeg, view, wd, hd)
                if (p == null || abs(p.x) > 8.0 * wd || abs(p.y) > 8.0 * hd) {
                    ok = false
                    break
                }
                anchors += Offset(p.x.toFloat(), p.y.toFloat())
            }
            if (ok) drawConstellationArt(bitmap, art.anchors, anchors, artAlpha)
        }
    }

    fun project(ra: Double, dec: Double): Offset? {
        val p = ChartProjection.project(ra, dec, view, wd, hd) ?: return null
        val x = p.x.toFloat()
        val y = p.y.toFloat()
        if (x < -3f * w || x > 4f * w || y < -3f * h || y > 4f * h) return null
        return Offset(x, y)
    }

    fun stroke(path: Path, color: Color, width: Float) {
        drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round))
    }

    // Equatorial grid.
    if (input.layers.equatorialGrid) {
        val step = gridStepDeg(fov.toDouble())
        val gridWidth = 1.dp.toPx()
        val decHalf = min(90.0, fov * 0.9 + step)
        val decFrom = max(-85.0, view.decDeg - decHalf)
        val decTo = min(85.0, view.decDeg + decHalf)
        val cosDec = max(cos(Math.toRadians(view.decDeg)), 0.15)
        val raHalf = min(180.0, fov * 1.5 / cosDec + step)

        var ra = 0.0
        while (ra < 360.0) {
            if (angleDiffDeg(ra, view.raDeg) <= raHalf) {
                val path = Path()
                var pen = false
                val samples = 28
                for (i in 0..samples) {
                    val dec = decFrom + (decTo - decFrom) * i / samples
                    val o = project(ra, dec)
                    if (o != null) {
                        if (pen) path.lineTo(o.x, o.y) else {
                            path.moveTo(o.x, o.y)
                            pen = true
                        }
                    } else {
                        pen = false
                    }
                }
                stroke(path, AtlasColors.GridLine, gridWidth)
            }
            ra += step
        }

        var dec = ceil(decFrom / step) * step
        while (dec <= decTo) {
            val cosD = max(cos(Math.toRadians(dec)), 0.15)
            val half = min(180.0, fov * 1.5 / cosD + step)
            val path = Path()
            var pen = false
            val samples = 48
            for (i in 0..samples) {
                val r = view.raDeg - half + (2.0 * half) * i / samples
                val o = project(r, dec)
                if (o != null) {
                    if (pen) path.lineTo(o.x, o.y) else {
                        path.moveTo(o.x, o.y)
                        pen = true
                    }
                } else {
                    pen = false
                }
            }
            stroke(path, AtlasColors.GridLine, gridWidth)
            dec += step
        }
    }

    // Alt-az grid, transformed back from the horizon to J2000.
    if (input.layers.altAzGrid) {
        val gridWidth = 1.dp.toPx()
        val lat = input.observer.latitudeDeg
        val lon = input.observer.longitudeDeg

        fun projectHorizontal(alt: Double, az: Double): Offset? {
            val eq = SkyTransform.horizontalToJ2000(Horizontal(alt, az), input.jd, lat, lon)
            return project(eq.raDeg, eq.decDeg)
        }

        var alt = 0.0
        while (alt <= 90.0) {
            val path = Path()
            var pen = false
            val samples = 72
            for (i in 0..samples) {
                val az = 360.0 * i / samples
                val o = projectHorizontal(alt, az)
                if (o != null) {
                    if (pen) path.lineTo(o.x, o.y) else {
                        path.moveTo(o.x, o.y)
                        pen = true
                    }
                } else {
                    pen = false
                }
            }
            stroke(path, AtlasColors.GridLine, gridWidth)
            alt += 15.0
        }
        var az = 0.0
        while (az < 360.0) {
            val path = Path()
            var pen = false
            for (i in 0..30) {
                val alt = 90.0 * i / 30.0
                val o = projectHorizontal(alt, az)
                if (o != null) {
                    if (pen) path.lineTo(o.x, o.y) else {
                        path.moveTo(o.x, o.y)
                        pen = true
                    }
                } else {
                    pen = false
                }
            }
            stroke(path, AtlasColors.GridLine, gridWidth)
            az += 30.0
        }
    }

    // Ecliptic.
    if (input.layers.ecliptic) {
        val path = Path()
        var pen = false
        var lambda = 0.0
        while (lambda <= 360.0) {
            val eq = Astro.eclipticToEquatorial(lambda, 0.0, J2000_OBLIQUITY)
            val o = project(eq.raDeg, eq.decDeg)
            if (o != null) {
                if (pen) path.lineTo(o.x, o.y) else {
                    path.moveTo(o.x, o.y)
                    pen = true
                }
            } else {
                pen = false
            }
            lambda += 2.0
        }
        stroke(path, AtlasColors.Ecliptic, 1.2.dp.toPx())
    }

    // Constellation boundaries.
    if (input.layers.constellationBounds) {
        val width = 0.8.dp.toPx()
        for (c in input.constellations) {
            for (ring in c.bounds) {
                if (ring.size < 3) continue
                val path = Path()
                var pen = false
                for (i in 0..ring.size) {
                    val pt = ring[i % ring.size]
                    val o = project(pt.raDeg, pt.decDeg)
                    if (o != null) {
                        if (pen) path.lineTo(o.x, o.y) else {
                            path.moveTo(o.x, o.y)
                            pen = true
                        }
                    } else {
                        pen = false
                    }
                }
                stroke(path, AtlasColors.ConstellationBoundary, width)
            }
        }
    }

    // Constellation figures.
    if (input.layers.constellationLines) {
        val width = 1.dp.toPx()
        for (c in input.constellations) {
            for (segment in c.lines) {
                val path = Path()
                var pen = false
                for (pt in segment) {
                    val o = project(pt.raDeg, pt.decDeg)
                    if (o != null) {
                        if (pen) path.lineTo(o.x, o.y) else {
                            path.moveTo(o.x, o.y)
                            pen = true
                        }
                    } else {
                        pen = false
                    }
                }
                stroke(path, AtlasColors.ConstellationLine, width)
            }
        }
    }

    // Deep-sky symbols sized by their real extent on the chart.
    val pxPerDeg = ChartProjection.pixelsPerDegree(view, hd)
    val minSymbol = 7.dp.toPx()
    val maxSymbol = max(w, h)
    val symbolStroke = Stroke(1.15.dp.toPx())
    val selectedDeepId = (input.target as? AtlasTarget.DeepSkyTarget)?.id
    for (d in input.deepSky) {
        if (!deepSkyVisible(d, input.layers, deepLimit) && d.id != selectedDeepId) continue
        val o = project(d.raDeg, d.decDeg) ?: continue
        if (o.x < -maxSymbol || o.x > w + maxSymbol || o.y < -maxSymbol || o.y > h + maxSymbol) continue
        val majorArcmin = d.majorArcmin ?: 1.0
        val minorArcmin = d.minorArcmin ?: majorArcmin
        val majorPx = (majorArcmin / 60.0 * pxPerDeg).toFloat().coerceIn(minSymbol, maxSymbol)
        val minorPx = (minorArcmin / 60.0 * pxPerDeg).toFloat().coerceIn(minSymbol * 0.45f, majorPx)
        if (input.layers.deepSkyGlow) {
            val glowAlpha = deepSkyGlowAlpha(d)
            if (glowAlpha != null) {
                val rx = (majorPx * 0.6f).coerceIn(4.dp.toPx(), max(w, h) * 0.4f)
                val ry = (minorPx * 0.6f).coerceIn(3.dp.toPx(), rx)
                drawDeepSkyGlow(o, rx, ry, AtlasColors.deepSkyColor(d.type), glowAlpha)
            }
        }
        drawDeepSkySymbol(
            center = o,
            majorPx = majorPx,
            minorPx = minorPx,
            posAngleDeg = d.posAngleDeg ?: 0.0,
            type = d.type,
            color = AtlasColors.deepSkyColor(d.type).copy(alpha = 0.9f),
            strokeWidth = symbolStroke.width
        )
    }

    // Stars, down to the effective limit for this field of view. A star chosen
    // from Find is always drawn, even if it sits below the chart's limit.
    val selectedStarId = (input.target as? AtlasTarget.StarTarget)?.id
    for (s in input.stars) {
        if (s.mag > starLimit && s.id != selectedStarId) continue
        val o = project(s.raDeg, s.decDeg) ?: continue
        if (o.x < -8f || o.x > w + 8f || o.y < -8f || o.y > h + 8f) continue
        drawCircle(AtlasColors.starColor(s.ci), starRadiusPx(s.mag), o)
    }

    // Sun, Moon and planets.
    val bodyAnchors = ArrayList<Pair<BodyPosition, Offset>>()
    for (b in input.bodies) {
        if (!bodyVisible(b.body, input.layers)) continue
        val o = project(b.equatorialJ2000.raDeg, b.equatorialJ2000.decDeg) ?: continue
        if (o.x < -40f || o.x > w + 40f || o.y < -40f || o.y > h + 40f) continue
        drawBodySymbol(o, b.body, bodyRadiusPx(b.body), input.moonPhase)
        bodyAnchors += b to o
    }

    // Selection ring.
    val selected = when (val t = input.target) {
        is AtlasTarget.BodyTarget -> input.bodies.firstOrNull { it.body == t.body && bodyVisible(it.body, input.layers) }
            ?.let { project(it.equatorialJ2000.raDeg, it.equatorialJ2000.decDeg) }
        is AtlasTarget.StarTarget -> input.stars.firstOrNull { it.id == t.id }
            ?.let { project(it.raDeg, it.decDeg) }
        is AtlasTarget.DeepSkyTarget -> input.deepSky.firstOrNull { it.id == t.id }
            ?.let { project(it.raDeg, it.decDeg) }
        null -> null
    }
    selected?.let { o ->
        drawCircle(AtlasColors.Selection, 12.dp.toPx(), o, style = Stroke(1.6.dp.toPx()))
    }

    // ---- Labels ----
    val lanes = LabelLanes()
    val native = drawContext.canvas.nativeCanvas
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun configure(sizeSp: Float, color: Color, bold: Boolean, alpha: Int = 255) {
        paint.textSize = sizeSp.sp.toPx()
        paint.color = color.toArgb()
        paint.typeface = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
        paint.alpha = alpha
    }

    fun onScreen(o: Offset, marginX: Float = 10.dp.toPx(), marginTop: Float = 26.dp.toPx(), marginBottom: Float = 10.dp.toPx()): Boolean =
        o.x >= marginX && o.x <= w - marginX && o.y >= marginTop && o.y <= h - marginBottom

    // Bodies.
    configure(11f, AtlasColors.StarLabel, true)
    for ((body, o) in bodyAnchors) {
        if (!onScreen(o)) continue
        val r = bodyRadiusPx(body.body)
        lanes.reserve(RectF(o.x - r - 2.dp.toPx(), o.y - r - 2.dp.toPx(), o.x + r + 2.dp.toPx(), o.y + r + 2.dp.toPx()))
        val label = body.body.label
        if (!lanes.tryPlace(native, paint, label, o.x, o.y - r - 4.dp.toPx())) {
            lanes.tryPlace(native, paint, label, o.x, o.y + r + paint.textSize + 3.dp.toPx())
        }
    }

    // Constellation names.
    if (input.layers.constellationNames) {
        configure(12f, AtlasColors.ConstellationName, true, alpha = 225)
        for (c in input.constellations) {
            val o = project(c.labelRaDeg, c.labelDecDeg) ?: continue
            if (!onScreen(o, 24.dp.toPx(), 32.dp.toPx(), 14.dp.toPx())) continue
            lanes.tryPlace(native, paint, c.name.uppercase(Locale.ENGLISH), o.x, o.y)
        }
    }

    // Deep-sky labels.
    val deepLabelMagLimit = when {
        fov > 80f -> 8.5
        fov > 40f -> 9.5
        fov > 18f -> 11.0
        else -> 99.0
    }
    val maxDeepLabels = when {
        fov > 60f -> 10
        fov > 25f -> 16
        else -> 40
    }
    configure(9.5f, AtlasColors.DeepSkyLabel, false)
    val deepCandidates = input.deepSky
        .filter { d ->
            deepSkyVisible(d, input.layers, deepLimit) &&
                (d.messier != null || CatalogText.deepSkyPrimaryCommon(d).isNotBlank()) &&
                (CatalogText.deepSkyBestMagnitude(d) ?: (if (d.messier != null) 0.0 else 99.0)) <= deepLabelMagLimit
        }
        .sortedWith(
            compareBy<DeepSky> { if (it.messier != null) 0 else 1 }
                .thenBy { CatalogText.deepSkyBestMagnitude(it) ?: 99.0 }
        )
        .take(maxDeepLabels)
    for (d in deepCandidates) {
        val o = project(d.raDeg, d.decDeg) ?: continue
        if (!onScreen(o, 12.dp.toPx(), 18.dp.toPx(), 10.dp.toPx())) continue
        val label = CatalogText.deepSkyChartLabel(d)
        if (label.isNotBlank()) {
            lanes.tryPlace(native, paint, label, o.x, o.y - 9.dp.toPx())
        }
    }

    // Star labels.
    val starLabelLimit = minOf(starLabelMagThreshold(fov.toDouble()), starLimit)
    configure(10f, AtlasColors.StarLabel, false)
    val starCandidates = input.stars
        .filter { it.mag <= starLabelLimit && starLabelFor(it, input.layers) != null }
        .sortedBy { it.mag }
        .take(70)
    for (s in starCandidates) {
        val o = project(s.raDeg, s.decDeg) ?: continue
        if (!onScreen(o, 12.dp.toPx(), 18.dp.toPx(), 10.dp.toPx())) continue
        val label = starLabelFor(s, input.layers) ?: continue
        val r = starRadiusPx(s.mag)
        lanes.tryPlace(native, paint, label, o.x, o.y - r - 3.dp.toPx())
    }
}

// ---- Shared drawing helpers ----

private class LabelLanes {
    private val placed = ArrayList<RectF>()

    fun reserve(rect: RectF) {
        placed += rect
    }

    fun tryPlace(canvas: android.graphics.Canvas, paint: Paint, text: String, x: Float, baselineY: Float): Boolean {
        paint.textAlign = Paint.Align.CENTER
        val width = paint.measureText(text)
        val left = x - width / 2f
        val top = baselineY + paint.ascent()
        val rect = RectF(left - 3f, top - 1f, left + width + 3f, baselineY + paint.descent() + 1f)
        for (r in placed) {
            if (RectF.intersects(r, rect)) return false
        }
        placed += rect
        canvas.drawText(text, x, baselineY, paint)
        return true
    }
}

private fun DrawScope.starRadiusPx(mag: Double): Float =
    (5.0f - 0.58f * mag.toFloat()).coerceIn(0.8f, 4.8f).dp.toPx()

private fun DrawScope.horizonStarRadiusPx(mag: Double): Float =
    (3.6f - 0.55f * mag.toFloat()).coerceIn(0.65f, 2.7f).dp.toPx()

private fun DrawScope.bodyRadiusPx(body: SolarBody): Float = when (body) {
    SolarBody.SUN -> 6.dp.toPx()
    SolarBody.MOON -> 5.5.dp.toPx()
    SolarBody.VENUS, SolarBody.JUPITER -> 3.6.dp.toPx()
    SolarBody.SATURN -> 3.2.dp.toPx()
    SolarBody.MARS -> 2.7.dp.toPx()
    else -> 2.3.dp.toPx()
}

private fun DrawScope.drawBodySymbol(center: Offset, body: SolarBody, radius: Float, moonPhase: MoonPhase?) {
    when (body) {
        SolarBody.SUN -> {
            drawCircle(AtlasColors.Sun.copy(alpha = 0.22f), radius * 2.4f, center)
            drawCircle(AtlasColors.Sun, radius, center)
        }
        SolarBody.MOON -> if (moonPhase != null) {
            drawMoonDisc(center, radius, moonPhase.illumination.toFloat(), moonPhase.waxing)
        } else {
            drawCircle(AtlasColors.MoonLit, radius, center)
        }
        SolarBody.SATURN -> {
            drawOval(
                color = AtlasColors.bodyColor(body).copy(alpha = 0.85f),
                topLeft = Offset(center.x - radius * 2.1f, center.y - radius * 0.4f),
                size = Size(radius * 4.2f, radius * 0.8f),
                style = Stroke(1.dp.toPx())
            )
            drawCircle(AtlasColors.bodyColor(body), radius, center)
        }
        else -> drawCircle(AtlasColors.bodyColor(body), radius, center)
    }
}

private fun DrawScope.drawMoonDisc(center: Offset, radius: Float, illumination: Float, waxing: Boolean) {
    drawCircle(AtlasColors.MoonDark, radius, center)
    val k = illumination.coerceIn(0f, 1f)
    val outer = Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius)
    val terminatorRadius = abs(1f - 2f * k) * radius
    val terminator = Rect(center.x - terminatorRadius, center.y - radius, center.x + terminatorRadius, center.y + radius)
    val crescent = (1f - 2f * k) >= 0f
    val path = Path()
    path.moveTo(center.x, center.y - radius)
    if (waxing) path.arcTo(outer, -90f, 180f, false) else path.arcTo(outer, -90f, -180f, false)
    if (terminatorRadius < 0.5f) {
        path.lineTo(center.x, center.y - radius)
    } else if (waxing) {
        if (crescent) path.arcTo(terminator, 90f, -180f, false) else path.arcTo(terminator, 90f, 180f, false)
    } else {
        if (crescent) path.arcTo(terminator, 90f, 180f, false) else path.arcTo(terminator, 90f, -180f, false)
    }
    path.close()
    drawPath(path, AtlasColors.MoonLit)
}

private fun DrawScope.drawDeepSkySymbol(
    center: Offset,
    majorPx: Float,
    minorPx: Float,
    posAngleDeg: Double,
    type: String,
    color: Color,
    strokeWidth: Float
) {
    val group = DeepSkyGroup.of(type)
    val width = max(majorPx, 2f)
    val height = max(minorPx, 2f)
    when (group) {
        DeepSkyGroup.GALAXIES -> rotate(degrees = posAngleDeg.toFloat(), pivot = center) {
            drawOval(
                color = color,
                topLeft = Offset(center.x - width / 2f, center.y - height / 2f),
                size = Size(width, height),
                style = Stroke(strokeWidth)
            )
        }
        DeepSkyGroup.CLUSTERS -> {
            drawCircle(color = color, radius = width / 2f, center = center, style = Stroke(strokeWidth))
            drawCircle(color = color.copy(alpha = color.alpha * 0.55f), radius = 1.dp.toPx(), center = center)
        }
        DeepSkyGroup.NEBULAE -> rotate(degrees = posAngleDeg.toFloat(), pivot = center) {
            drawRect(
                color = color,
                topLeft = Offset(center.x - width / 2f, center.y - height / 2f),
                size = Size(width, height),
                style = Stroke(strokeWidth)
            )
        }
        DeepSkyGroup.PLANETARY -> {
            val r = width / 2f
            val path = Path().apply {
                moveTo(center.x, center.y - r)
                lineTo(center.x + r, center.y)
                lineTo(center.x, center.y + r)
                lineTo(center.x - r, center.y)
                close()
            }
            drawPath(path, color, style = Stroke(strokeWidth))
        }
        DeepSkyGroup.OTHER -> drawCircle(color = color, radius = width / 2f, center = center, style = Stroke(strokeWidth))
    }
}

private fun angleDiffDeg(a: Double, b: Double): Double {
    var d = abs(a - b) % 360.0
    if (d > 180.0) d = 360.0 - d
    return d
}

private fun gridStepDeg(fov: Double): Double = when {
    fov > 100.0 -> 30.0
    fov > 55.0 -> 15.0
    fov > 28.0 -> 5.0
    fov > 13.0 -> 2.0
    fov > 6.0 -> 1.0
    else -> 0.5
}

private fun starLabelMagThreshold(fov: Double): Double = when {
    fov > 100.0 -> 2.8
    fov > 60.0 -> 3.6
    fov > 30.0 -> 4.6
    fov > 15.0 -> 5.8
    fov > 6.0 -> 7.2
    else -> 10.5
}


/**
 * Places a constellation illustration on the sky with the affine transform
 * that maps its three star anchors to their projected screen positions.
 */
private fun DrawScope.drawConstellationArt(
    bitmap: android.graphics.Bitmap,
    imageAnchors: List<ArtAnchor>,
    screenAnchors: List<Offset>,
    alpha: Float
) {
    if (imageAnchors.size < 3 || screenAnchors.size < 3 || alpha <= 0.005f) return
    val src = floatArrayOf(
        imageAnchors[0].x, imageAnchors[0].y,
        imageAnchors[1].x, imageAnchors[1].y,
        imageAnchors[2].x, imageAnchors[2].y
    )
    val dst = floatArrayOf(
        screenAnchors[0].x, screenAnchors[0].y,
        screenAnchors[1].x, screenAnchors[1].y,
        screenAnchors[2].x, screenAnchors[2].y
    )
    val matrix = android.graphics.Matrix()
    if (!matrix.setPolyToPoly(src, 0, dst, 0, 3)) return

    // Skip if the drawing's bounding box lies well outside the screen.
    val corners = floatArrayOf(
        0f, 0f,
        bitmap.width.toFloat(), 0f,
        bitmap.width.toFloat(), bitmap.height.toFloat(),
        0f, bitmap.height.toFloat()
    )
    matrix.mapPoints(corners)
    val minX = minOf(corners[0], corners[2], corners[4], corners[6])
    val maxX = maxOf(corners[0], corners[2], corners[4], corners[6])
    val minY = minOf(corners[1], corners[3], corners[5], corners[7])
    val maxY = maxOf(corners[1], corners[3], corners[5], corners[7])
    if (maxX < 0f || minX > size.width || maxY < 0f || minY > size.height) return

    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        this.alpha = (alpha.coerceIn(0f, 1f) * 255f).toInt()
    }
    drawContext.canvas.nativeCanvas.drawBitmap(bitmap, matrix, paint)
}

// ---- Soft sky sprites ----

private object SkySprites {
    val softBlob: android.graphics.Bitmap by lazy {
        val size = 64
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = (x + 0.5f) / size * 2f - 1f
                val dy = (y + 0.5f) / size * 2f - 1f
                val r = kotlin.math.sqrt(dx * dx + dy * dy)
                val alpha = if (r >= 1f) 0f else (1f - r) * (1f - r)
                pixels[y * size + x] = android.graphics.Color.argb(
                    (alpha * 255f).toInt(), 255, 255, 255
                )
            }
        }
        android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888)
    }

    /**
     * A small palette of tinted soft blobs in the Milky Way colours (cool to
     * warm). Using pre-tinted bitmaps avoids allocating a colour filter for
     * every blob on every frame.
     */
    val milkyBlobs: Array<android.graphics.Bitmap> by lazy {
        val count = 16
        val size = 64
        val cool = AtlasColors.MilkyWayCool
        val warm = AtlasColors.MilkyWayWarm
        Array(count) { step ->
            val t = step.toFloat() / (count - 1)
            val r = ((cool.red + (warm.red - cool.red) * t) * 255f).toInt().coerceIn(0, 255)
            val g = ((cool.green + (warm.green - cool.green) * t) * 255f).toInt().coerceIn(0, 255)
            val b = ((cool.blue + (warm.blue - cool.blue) * t) * 255f).toInt().coerceIn(0, 255)
            val pixels = IntArray(size * size)
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val dx = (x + 0.5f) / size * 2f - 1f
                    val dy = (y + 0.5f) / size * 2f - 1f
                    val r2 = dx * dx + dy * dy
                    val alpha = if (r2 >= 1f) 0f else (1f - r2) * (1f - r2)
                    pixels[y * size + x] = android.graphics.Color.argb(
                        (alpha * 255f).toInt(), r, g, b
                    )
                }
            }
            android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888)
        }
    }
}

/** A faint soft-edged tinted oval: the "smudge" of a bright nebula or galaxy. */
private fun DrawScope.drawDeepSkyGlow(center: Offset, rx: Float, ry: Float, color: Color, alpha: Float) {
    if (rx <= 0.5f || ry <= 0.5f || alpha <= 0.005f) return
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.alpha = (alpha.coerceIn(0f, 1f) * 255f).toInt()
        colorFilter = android.graphics.PorterDuffColorFilter(
            color.toArgb(),
            android.graphics.PorterDuff.Mode.SRC_IN
        )
    }
    val dst = RectF(center.x - rx, center.y - ry, center.x + rx, center.y + ry)
    drawContext.canvas.nativeCanvas.drawBitmap(SkySprites.softBlob, null, dst, paint)
}

/**
 * Draws the Milky Way glow as a dense layer of soft overlapping blobs: a
 * hex-staggered screen grid, each blob tinted from the baked brightness grid
 * at that screen point. Per-vertex `drawVertices` meshes proved unreliable on
 * device GPUs (hard horizontal cut, then banding), while soft bitmaps are
 * rendered the same way everywhere and blend into a smooth diffuse band.
 */
private fun DrawScope.drawMilkyWayGlow(
    w: Float,
    h: Float,
    map: MilkyWayMap,
    maxAlpha: Float,
    sampler: (Double, Double) -> Equatorial
) {
    if (map.cols <= 0 || map.rows <= 0 || w <= 0f || h <= 0f) return
    val step = 24.dp.toPx().coerceAtLeast(6f)
    val rowStep = step * 0.8660254f
    val radius = step * 1.3f
    val rows = ceil(h / rowStep).toInt().coerceIn(1, 160)
    val cols = (ceil(w / step).toInt() + 2).coerceIn(1, 160)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val nativeCanvas = drawContext.canvas.nativeCanvas
    val dst = RectF()
    val blobs = SkySprites.milkyBlobs
    for (j in 0 until rows) {
        val y = rowStep * (j + 0.5f)
        val xShift = if (j % 2 == 0) 0f else step * 0.5f
        for (i in 0 until cols) {
            val x = i * step + xShift - step
            val eq = sampler(x.toDouble(), y.toDouble())
            val lum = map.luminance(eq.raDeg, eq.decDeg)
            if (lum <= 0.056f) continue
            val effective = (Math.pow(lum.toDouble(), 0.85) * maxAlpha).toFloat()
            val alpha = (effective * 0.49f).coerceIn(0f, 1f)
            if (alpha < 0.004f) continue
            val tint = (lum.coerceIn(0f, 1f) * (blobs.size - 1)).toInt()
            paint.alpha = (alpha * 255f).toInt()
            dst.set(x - radius, y - radius, x + radius, y + radius)
            nativeCanvas.drawBitmap(blobs[tint], null, dst, paint)
        }
    }
}
