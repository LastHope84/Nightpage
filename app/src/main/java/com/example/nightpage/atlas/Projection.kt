package com.example.nightpage.atlas

import com.example.nightpage.astro.Astro
import com.example.nightpage.astro.Equatorial
import com.example.nightpage.astro.Horizontal
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** A screen offset in pixels from the projection's centre, x right, y up. */
data class XY(val x: Double, val y: Double)

/**
 * The Sky Area chart's state: the sky at the middle of the screen and the
 * vertical field of view in degrees.
 */
data class ChartView(val raDeg: Double, val decDeg: Double, val fovDeg: Double) {
    companion object {
        const val MIN_FOV = 0.5
        const val MAX_FOV = 140.0
    }
}

/**
 * The chart projection: a stereographic projection of the celestial sphere
 * around the view's centre. Circles stay circles and shapes keep their angles,
 * which is what makes constellations look right when zoomed in, and a field
 * wider than a hemisphere is still possible. All angles here are degrees.
 */
object ChartProjection {
    private fun rad(degrees: Double): Double = degrees * PI / 180.0
    private fun deg(radians: Double): Double = radians * 180.0 / PI

    fun clamp(view: ChartView): ChartView = ChartView(
        raDeg = ((view.raDeg % 360.0) + 360.0) % 360.0,
        decDeg = view.decDeg.coerceIn(-89.9, 89.9),
        fovDeg = view.fovDeg.coerceIn(ChartView.MIN_FOV, ChartView.MAX_FOV)
    )

    /** Pixels per unit of the stereographic plane at the given field of view. */
    fun scale(fovDeg: Double, heightPx: Double): Double =
        (heightPx / 2.0) / (2.0 * tan(rad(fovDeg.coerceIn(0.2, 150.0)) / 4.0))

    /**
     * Projects a J2000 sky position. Returns the offset from the centre in
     * pixels (y down, screen convention), or null for the exact antipode where
     * the stereographic projection has no finite image.
     */
    fun project(raDeg: Double, decDeg: Double, view: ChartView, widthPx: Double, heightPx: Double): XY? {
        val clamped = clamp(view)
        val ra0 = rad(clamped.raDeg)
        val dec0 = rad(clamped.decDeg)
        val ra = rad(raDeg)
        val dec = rad(decDeg)

        val cx = cos(dec0) * cos(ra0)
        val cy = cos(dec0) * sin(ra0)
        val cz = sin(dec0)
        val exx = -sin(ra0)
        val exy = cos(ra0)
        val eyx = -sin(dec0) * cos(ra0)
        val eyy = -sin(dec0) * sin(ra0)
        val eyz = cos(dec0)

        val sx = cos(dec) * cos(ra)
        val sy = cos(dec) * sin(ra)
        val sz = sin(dec)

        val dot = sx * cx + sy * cy + sz * cz
        if (dot <= -0.99999) return null
        val k = 2.0 / (1.0 + dot)
        val planeX = k * (sx * exx + sy * exy)
        val planeY = k * (sx * eyx + sy * eyy + sz * eyz)
        val scale = scale(clamped.fovDeg, heightPx)
        return XY(
            widthPx / 2.0 + planeX * scale,
            heightPx / 2.0 - planeY * scale
        )
    }

    /** The sky position under a screen point (pixels, y down). */
    fun unproject(x: Double, y: Double, view: ChartView, widthPx: Double, heightPx: Double): Equatorial {
        val clamped = clamp(view)
        val scale = scale(clamped.fovDeg, heightPx)
        val planeX = (x - widthPx / 2.0) / scale
        val planeY = -(y - heightPx / 2.0) / scale
        return directionFromPlane(clamped, planeX, planeY)
    }

    private fun directionFromPlane(view: ChartView, planeX: Double, planeY: Double): Equatorial {
        val v = directionVector(view, planeX, planeY)
        val ra = deg(atan2(v[1], v[0]))
        val dec = deg(asin(v[2].coerceIn(-1.0, 1.0)))
        return Equatorial(((ra % 360.0) + 360.0) % 360.0, dec)
    }

    private fun directionVector(view: ChartView, planeX: Double, planeY: Double): DoubleArray {
        val ra0 = rad(view.raDeg)
        val dec0 = rad(view.decDeg)
        val cx = cos(dec0) * cos(ra0)
        val cy = cos(dec0) * sin(ra0)
        val cz = sin(dec0)
        val exx = -sin(ra0)
        val exy = cos(ra0)
        val eyx = -sin(dec0) * cos(ra0)
        val eyy = -sin(dec0) * sin(ra0)
        val eyz = cos(dec0)

        val r2 = planeX * planeX + planeY * planeY
        val denom = 4.0 + r2
        val d = (4.0 - r2) / denom
        val bx = 4.0 * planeX / denom
        val by = 4.0 * planeY / denom

        return doubleArrayOf(
            d * cx + bx * exx + by * eyx,
            d * cy + bx * exy + by * eyy,
            d * cz + by * eyz
        )
    }

    /** Plane coordinates of a unit sky direction as seen from [view]'s centre. */
    private fun planeOf(direction: DoubleArray, view: ChartView): XY {
        val ra0 = rad(view.raDeg)
        val dec0 = rad(view.decDeg)
        val cx = cos(dec0) * cos(ra0)
        val cy = cos(dec0) * sin(ra0)
        val cz = sin(dec0)
        val exx = -sin(ra0)
        val exy = cos(ra0)
        val eyx = -sin(dec0) * cos(ra0)
        val eyy = -sin(dec0) * sin(ra0)
        val eyz = cos(dec0)
        val dot = direction[0] * cx + direction[1] * cy + direction[2] * cz
        val k = 2.0 / (1.0 + dot)
        return XY(
            k * (direction[0] * exx + direction[1] * exy),
            k * (direction[0] * eyx + direction[1] * eyy + direction[2] * eyz)
        )
    }

    /** Moves the chart's centre by the given offset in the projection plane. */
    private fun shiftCenter(view: ChartView, deltaPlaneX: Double, deltaPlaneY: Double): ChartView {
        val ra0 = rad(view.raDeg)
        val dec0 = rad(view.decDeg)
        val cx = cos(dec0) * cos(ra0)
        val cy = cos(dec0) * sin(ra0)
        val cz = sin(dec0)
        val exx = -sin(ra0)
        val exy = cos(ra0)
        val eyx = -sin(dec0) * cos(ra0)
        val eyy = -sin(dec0) * sin(ra0)
        val eyz = cos(dec0)
        val x = cx + deltaPlaneX * exx + deltaPlaneY * eyx
        val y = cy + deltaPlaneX * exy + deltaPlaneY * eyy
        val z = cz + deltaPlaneY * eyz
        val length = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-12)
        val ra = deg(atan2(y / length, x / length))
        val dec = deg(asin((z / length).coerceIn(-1.0, 1.0)))
        return ChartView(((ra % 360.0) + 360.0) % 360.0, dec, view.fovDeg)
    }

    /** Drags the chart content by (dx, dy) pixels: the sky moves with the finger. */
    fun pan(view: ChartView, dxPx: Double, dyPx: Double, widthPx: Double, heightPx: Double): ChartView {
        val clamped = clamp(view)
        val scale = scale(clamped.fovDeg, heightPx)
        // Content moving right means the screen centre now shows what used to
        // be to the left of centre; y in the plane points up.
        val next = directionFromPlane(clamped, -dxPx / scale, dyPx / scale)
        return ChartView(next.raDeg, next.decDeg, clamped.fovDeg)
    }

    /** Zooms by [factor] (>1 zooms in) keeping the sky under the focus point fixed. */
    fun zoom(
        view: ChartView,
        factor: Double,
        focusX: Double,
        focusY: Double,
        widthPx: Double,
        heightPx: Double
    ): ChartView {
        val clamped = clamp(view)
        val newFov = (clamped.fovDeg / factor).coerceIn(ChartView.MIN_FOV, ChartView.MAX_FOV)
        val oldScale = scale(clamped.fovDeg, heightPx)
        val newScale = scale(newFov, heightPx)
        val p0x = (focusX - widthPx / 2.0) / oldScale
        val p0y = -(focusY - heightPx / 2.0) / oldScale
        val p1x = (focusX - widthPx / 2.0) / newScale
        val p1y = -(focusY - heightPx / 2.0) / newScale

        // Start from a small-angle shift, then refine: a rotation of the centre
        // changes the local axes slightly, so the exact focal point is found by
        // a few Newton steps on the plane coordinates of the sky point under
        // the focus.
        val sky = directionVector(clamped, p0x, p0y)
        var center = shiftCenter(clamped, p0x - p1x, p0y - p1y)
        var iteration = 0
        while (iteration < 6) {
            center = ChartView(center.raDeg, center.decDeg, newFov)
            val actual = planeOf(sky, center)
            val errorX = p1x - actual.x
            val errorY = p1y - actual.y
            if (errorX * errorX + errorY * errorY < 1e-14) break
            center = shiftCenter(center, -errorX, -errorY)
            iteration++
        }
        return center
    }

    /** Pixels per degree on the chart at its centre (small-angle approximation). */
    fun pixelsPerDegree(view: ChartView, heightPx: Double): Double =
        scale(view.fovDeg, heightPx) * PI / 180.0

    /** Half-width in degrees of the RA window visible around the centre. */
    fun raHalfWidthDeg(view: ChartView, aspect: Double): Double {
        val clamped = clamp(view)
        val halfHeight = clamped.fovDeg / 2.0
        val halfWidth = halfHeight * aspect.coerceAtLeast(0.4)
        val diagonal = hypot(halfWidth, halfHeight).coerceAtMost(120.0)
        val cosDec = cos(rad(clamped.decDeg)).coerceAtLeast(0.10)
        return (diagonal / cosDec).coerceAtMost(180.0)
    }
}

/** The horizon dome: azimuthal equidistant, north up, east to the right. */
object HorizonProjection {
    private fun rad(degrees: Double): Double = degrees * PI / 180.0
    private fun deg(radians: Double): Double = radians * 180.0 / PI

    /** Offset from the zenith in pixels, y down. */
    fun project(horizontal: Horizontal, radius: Double): XY {
        val r = ((90.0 - horizontal.altitudeDeg).coerceIn(0.0, 180.0) / 90.0) * radius
        val az = rad(horizontal.azimuthDeg)
        return XY(r * sin(az), -r * cos(az))
    }

    fun unproject(x: Double, y: Double, radius: Double): Horizontal {
        val r = hypot(x, y)
        val alt = 90.0 * (1.0 - r / radius)
        var az = deg(atan2(x, -y))
        if (az < 0.0) az += 360.0
        return Horizontal(alt.coerceIn(-90.0, 90.0), az)
    }
}

/**
 * A first-order precession between J2000 and the equinox of date (Meeus's
 * ζ, z, θ angles). The star catalogue is J2000 while the planets, Sun and Moon
 * are of date; this puts them on the same chart, to a few arcseconds over
 * the app's useful span.
 */
object Precession {
    private const val J2000 = 2451545.0

    private fun rad(degrees: Double): Double = degrees * PI / 180.0
    private fun deg(radians: Double): Double = radians * 180.0 / PI

    private fun precess(equatorial: Equatorial, centuries: Double): Equatorial {
        val t = centuries
        val zeta = rad((2306.2181 * t + 0.30188 * t * t + 0.017998 * t * t * t) / 3600.0)
        val z = rad((2306.2181 * t + 1.09468 * t * t + 0.018203 * t * t * t) / 3600.0)
        val theta = rad((2004.3109 * t - 0.42665 * t * t - 0.041833 * t * t * t) / 3600.0)
        val ra = rad(equatorial.raDeg)
        val dec = rad(equatorial.decDeg)
        val a = cos(dec) * sin(ra + zeta)
        val b = cos(theta) * cos(dec) * cos(ra + zeta) - sin(theta) * sin(dec)
        val c = sin(theta) * cos(dec) * cos(ra + zeta) + cos(theta) * sin(dec)
        val newRa = deg(atan2(a, b) + z)
        val newDec = deg(asin(c.coerceIn(-1.0, 1.0)))
        return Equatorial(((newRa % 360.0) + 360.0) % 360.0, newDec)
    }

    private fun centuries(jd: Double): Double = (jd - J2000) / 36525.0

    /** J2000 → equinox of date. */
    fun fromJ2000(equatorial: Equatorial, jd: Double): Equatorial =
        precess(equatorial, centuries(jd))

    /** Equinox of date → J2000 (the same rotation run backward). */
    fun toJ2000(equatorial: Equatorial, jd: Double): Equatorial =
        precess(equatorial, -centuries(jd))
}

/** Turns horizon coordinates back into equatorial ones, for drawing the alt-az grid. */
object SkyTransform {
    private fun rad(degrees: Double): Double = degrees * PI / 180.0
    private fun deg(radians: Double): Double = radians * 180.0 / PI

    /** The inverse of [Astro.toHorizontal]: horizontal → equatorial of date. */
    fun horizontalToEquatorial(
        horizontal: Horizontal,
        jd: Double,
        latitudeDeg: Double,
        longitudeDeg: Double
    ): Equatorial {
        val lat = rad(latitudeDeg)
        val alt = rad(horizontal.altitudeDeg)
        val az = rad(horizontal.azimuthDeg)
        val sinDec = sin(alt) * sin(lat) + cos(alt) * cos(lat) * cos(az)
        val dec = asin(sinDec.coerceIn(-1.0, 1.0))
        val hourAngle = atan2(
            -cos(alt) * sin(az),
            sin(alt) * cos(lat) - cos(alt) * sin(lat) * cos(az)
        )
        val lst = Astro.gmstDegrees(jd) + longitudeDeg
        val ra = ((lst - deg(hourAngle)) % 360.0 + 360.0) % 360.0
        return Equatorial(ra, deg(dec))
    }

    /** Horizontal → J2000, for the alt-az grid on the J2000 chart. */
    fun horizontalToJ2000(
        horizontal: Horizontal,
        jd: Double,
        latitudeDeg: Double,
        longitudeDeg: Double
    ): Equatorial = Precession.toJ2000(
        horizontalToEquatorial(horizontal, jd, latitudeDeg, longitudeDeg), jd
    )
}
