package com.example.nightpage.atlas

import com.example.nightpage.astro.Astro
import com.example.nightpage.astro.Equatorial
import com.example.nightpage.astro.Horizontal
import kotlin.math.PI
import kotlin.math.abs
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

/**
 * The Horizon view's camera: an orientation of the sky sphere (the screen's
 * right and up directions in horizontal coordinates: x toward north, y toward
 * east, z toward the zenith) and its field of view. The default looks straight
 * up with the whole dome in view, north at the top.
 *
 * Unlike the sky chart, the camera is not locked to "north up": it carries its
 * own frame, so dragging across the zenith turns the dome like a globe instead
 * of flipping or stalling at the pole.
 */
data class HorizonView(
    val rightX: Double,
    val rightY: Double,
    val rightZ: Double,
    val upX: Double,
    val upY: Double,
    val upZ: Double,
    val fovDeg: Double
) {
    companion object {
        const val DEFAULT_FOV = 190.0
        const val MIN_FOV = 5.0
        const val MAX_FOV = 240.0
        fun default(): HorizonView = HorizonView(0.0, -1.0, 0.0, 1.0, 0.0, 0.0, DEFAULT_FOV)
    }
}

/**
 * Stereographic projection of the horizon sphere for any camera orientation.
 * The same maths as the sky chart, so dragging moves the grabbed sky with the
 * finger and pinching zooms around the pinch point; the field can reach past
 * the horizon so the ground below it can be looked at too.
 */
object HorizonSkyProjection {
    private fun rad(degrees: Double): Double = degrees * PI / 180.0
    private fun deg(radians: Double): Double = radians * 180.0 / PI

    private fun cross(a: DoubleArray, b: DoubleArray): DoubleArray = doubleArrayOf(
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0]
    )

    private fun dot(a: DoubleArray, b: DoubleArray): Double =
        a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

    private fun normalize(v: DoubleArray): DoubleArray {
        val length = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).coerceAtLeast(1e-12)
        return doubleArrayOf(v[0] / length, v[1] / length, v[2] / length)
    }

    private fun rightOf(view: HorizonView) = doubleArrayOf(view.rightX, view.rightY, view.rightZ)
    private fun upOf(view: HorizonView) = doubleArrayOf(view.upX, view.upY, view.upZ)
    private fun forwardOf(view: HorizonView) = cross(rightOf(view), upOf(view))

    fun clamp(view: HorizonView): HorizonView {
        val forward = normalize(forwardOf(view))
        val right = normalize(cross(upOf(view), forward))
        val up = cross(forward, right)
        return HorizonView(
            right[0], right[1], right[2],
            up[0], up[1], up[2],
            view.fovDeg.coerceIn(HorizonView.MIN_FOV, HorizonView.MAX_FOV)
        )
    }

    /** Which way the camera is pointing, in horizontal coordinates. */
    fun center(view: HorizonView): Horizontal {
        val f = forwardOf(clamp(view))
        return Horizontal(deg(asin(f[2].coerceIn(-1.0, 1.0))), ((deg(atan2(f[1], f[0])) % 360.0) + 360.0) % 360.0)
    }

    fun scale(fovDeg: Double, widthPx: Double, heightPx: Double): Double =
        (minOf(widthPx, heightPx) / 2.0) /
            (2.0 * tan(rad(fovDeg.coerceIn(HorizonView.MIN_FOV, HorizonView.MAX_FOV)) / 4.0))

    fun project(
        azDeg: Double,
        altDeg: Double,
        view: HorizonView,
        widthPx: Double,
        heightPx: Double
    ): XY? {
        val clamped = clamp(view)
        val right = rightOf(clamped)
        val up = upOf(clamped)
        val forward = forwardOf(clamped)
        val ra = rad(azDeg)
        val dec = rad(altDeg)
        val s = doubleArrayOf(cos(dec) * cos(ra), cos(dec) * sin(ra), sin(dec))
        val z = dot(s, forward)
        if (z <= -0.99999) return null
        val k = 2.0 / (1.0 + z)
        val planeX = k * dot(s, right)
        val planeY = k * dot(s, up)
        val scale = scale(clamped.fovDeg, widthPx, heightPx)
        return XY(widthPx / 2.0 + planeX * scale, heightPx / 2.0 - planeY * scale)
    }

    private fun localFromPlane(planeX: Double, planeY: Double): DoubleArray {
        val r2 = planeX * planeX + planeY * planeY
        val denom = 4.0 + r2
        return doubleArrayOf(4.0 * planeX / denom, 4.0 * planeY / denom, (4.0 - r2) / denom)
    }

    private fun planeFromLocal(v: DoubleArray): XY? {
        if (v[2] <= -0.99999) return null
        val k = 2.0 / (1.0 + v[2])
        return XY(k * v[0], k * v[1])
    }

    private fun horizontalFromVector(v: DoubleArray): Horizontal {
        val alt = deg(asin(v[2].coerceIn(-1.0, 1.0)))
        val az = ((deg(atan2(v[1], v[0])) % 360.0) + 360.0) % 360.0
        return Horizontal(alt, az)
    }

    /** The sky direction under a screen point. */
    fun unproject(x: Double, y: Double, view: HorizonView, widthPx: Double, heightPx: Double): Horizontal {
        val clamped = clamp(view)
        val scale = scale(clamped.fovDeg, widthPx, heightPx)
        val planeX = (x - widthPx / 2.0) / scale
        val planeY = -(y - heightPx / 2.0) / scale
        val local = localFromPlane(planeX, planeY)
        val right = rightOf(clamped)
        val up = upOf(clamped)
        val forward = forwardOf(clamped)
        val world = doubleArrayOf(
            local[0] * right[0] + local[1] * up[0] + local[2] * forward[0],
            local[0] * right[1] + local[1] * up[1] + local[2] * forward[1],
            local[0] * right[2] + local[1] * up[2] + local[2] * forward[2]
        )
        return horizontalFromVector(world)
    }

    /**
     * Rotates the camera by the minimal rotation that moves the direction at
     * plane coordinates (fromX, fromY) to (toX, toY). This is exact for any
     * anchor, which is what makes dragging and focal zooming feel glued to
     * the finger.
     */
    private fun rotateFrame(
        view: HorizonView,
        fromX: Double,
        fromY: Double,
        toX: Double,
        toY: Double
    ): HorizonView {
        val from = localFromPlane(fromX, fromY)
        val to = localFromPlane(toX, toY)
        val axis = cross(from, to)
        val sinTheta = sqrt(dot(axis, axis))
        val cosTheta = dot(from, to)
        val m = Array(3) { DoubleArray(3) }
        if (sinTheta < 1e-12) {
            if (cosTheta > 0.0) return view
            // Half turn around any axis perpendicular to `from`.
            val helper = if (abs(from[0]) < 0.9) doubleArrayOf(1.0, 0.0, 0.0) else doubleArrayOf(0.0, 1.0, 0.0)
            val a = normalize(cross(from, helper))
            for (i in 0..2) for (j in 0..2) {
                m[i][j] = 2.0 * a[i] * a[j] - (if (i == j) 1.0 else 0.0)
            }
        } else {
            val k = doubleArrayOf(axis[0] / sinTheta, axis[1] / sinTheta, axis[2] / sinTheta)
            val kx = doubleArrayOf(0.0, -k[2], k[1])
            val ky = doubleArrayOf(k[2], 0.0, -k[0])
            val kz = doubleArrayOf(-k[1], k[0], 0.0)
            val km = arrayOf(kx, ky, kz)
            for (i in 0..2) for (j in 0..2) {
                val k2 = km[i][0] * km[0][j] + km[i][1] * km[1][j] + km[i][2] * km[2][j]
                m[i][j] = (if (i == j) 1.0 else 0.0) + sinTheta * km[i][j] + (1.0 - cosTheta) * k2
            }
        }
        val right = rightOf(view)
        val up = upOf(view)
        val forward = forwardOf(view)
        fun row(r: Int): DoubleArray = doubleArrayOf(
            m[r][0] * right[0] + m[r][1] * up[0] + m[r][2] * forward[0],
            m[r][0] * right[1] + m[r][1] * up[1] + m[r][2] * forward[1],
            m[r][0] * right[2] + m[r][1] * up[2] + m[r][2] * forward[2]
        )
        val newRight = normalize(row(0))
        val newUp = normalize(row(1))
        return HorizonView(
            newRight[0], newRight[1], newRight[2],
            newUp[0], newUp[1], newUp[2],
            view.fovDeg
        )
    }

    /** Drags the sky by (dx, dy) pixels around the finger at (anchorX, anchorY). */
    fun pan(
        view: HorizonView,
        dxPx: Double,
        dyPx: Double,
        widthPx: Double,
        heightPx: Double,
        anchorX: Double = widthPx / 2.0,
        anchorY: Double = heightPx / 2.0
    ): HorizonView {
        val clamped = clamp(view)
        val scale = scale(clamped.fovDeg, widthPx, heightPx)
        val fromX = (anchorX - widthPx / 2.0) / scale
        val fromY = -(anchorY - heightPx / 2.0) / scale
        val toX = (anchorX + dxPx - widthPx / 2.0) / scale
        val toY = -(anchorY + dyPx - heightPx / 2.0) / scale
        return rotateFrame(clamped, fromX, fromY, toX, toY)
    }

    /** Zooms by [factor] (>1 zooms in), keeping the sky under the focus fixed. */
    fun zoom(
        view: HorizonView,
        factor: Double,
        focusX: Double,
        focusY: Double,
        widthPx: Double,
        heightPx: Double
    ): HorizonView {
        val clamped = clamp(view)
        val newFov = (clamped.fovDeg / factor).coerceIn(HorizonView.MIN_FOV, HorizonView.MAX_FOV)
        val oldScale = scale(clamped.fovDeg, widthPx, heightPx)
        val newScale = scale(newFov, widthPx, heightPx)
        val p0x = (focusX - widthPx / 2.0) / oldScale
        val p0y = -(focusY - heightPx / 2.0) / oldScale
        // The same sky under the same screen pixel has plane coordinates
        // scaled by oldScale/newScale after the zoom.
        val p1x = p0x * oldScale / newScale
        val p1y = p0y * oldScale / newScale
        val rotated = rotateFrame(clamped, p0x, p0y, p1x, p1y)
        return HorizonView(
            rotated.rightX, rotated.rightY, rotated.rightZ,
            rotated.upX, rotated.upY, rotated.upZ,
            newFov
        )
    }
}
