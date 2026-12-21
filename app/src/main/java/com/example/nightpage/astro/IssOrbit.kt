package com.example.nightpage.astro

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** One parsed Two-Line Element set (only the fields the ISS module needs). */
data class Tle(
    val name: String,
    val epochJd: Double,
    val inclinationRad: Double,
    val raanRad: Double,
    val eccentricity: Double,
    val argPerigeeRad: Double,
    val meanAnomalyRad: Double,
    val meanMotionRevPerDay: Double
)

data class IssNow(
    val latitudeDeg: Double,
    val longitudeDeg: Double,
    val altitudeKm: Double,
    val elevationDeg: Double,
    val azimuthDeg: Double,
    val sunlit: Boolean
)

data class IssPass(
    val startMillis: Long,
    val peakMillis: Long,
    val endMillis: Long,
    val maxElevationDeg: Double,
    val startAzimuthDeg: Double,
    val peakAzimuthDeg: Double,
    val endAzimuthDeg: Double
)

/**
 * A compact, deliberately simple orbit propagator for the ISS module: the
 * mean elements from a CelesTrak TLE with the main J2 precession of the node
 * and perigee, then a two-body Kepler step. It is not full SGP4, but over the
 * fresh elements the module uses (a day or two) it puts passes within a
 * minute or so — enough for "look up tonight", and honest about being
 * approximate. Unit-tested for sanity, not certified against CelesTrak.
 */
object IssOrbit {
    private const val MU = 398600.4418
    private const val EARTH_EQUATORIAL_KM = 6378.137
    private const val EARTH_RADIUS_KM = 6371.0
    private const val J2 = 1.08262668e-3
    private const val TWO_PI = 2.0 * Math.PI

    private fun jdFromEpochMillis(millis: Long): Double = millis / 86_400_000.0 + 2440587.5

    private fun jan1Jd(year: Int): Double =
        367.0 * year - floor(7.0 * year / 4.0) + 31.0 + 1721013.5

    fun parseTle(text: String): Tle? {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val line1 = lines.firstOrNull { it.startsWith("1 ") } ?: return null
        val line2 = lines.firstOrNull { it.startsWith("2 ") } ?: return null
        if (line1.length < 32 || line2.length < 63) return null
        val name = lines.firstOrNull { !it.startsWith("1 ") && !it.startsWith("2 ") }?.removePrefix("0 ")
            ?.trim().orEmpty().ifBlank { "ISS (ZARYA)" }
        return runCatching {
            val epochRaw = line1.substring(18, 32).trim()
            val year2 = epochRaw.substring(0, 2).toInt()
            val year = if (year2 < 57) 2000 + year2 else 1900 + year2
            val dayOfYear = epochRaw.substring(2).toDouble()
            val epochJd = jan1Jd(year) + (dayOfYear - 1.0)
            Tle(
                name = name,
                epochJd = epochJd,
                inclinationRad = Math.toRadians(line2.substring(8, 16).trim().toDouble()),
                raanRad = Math.toRadians(line2.substring(17, 25).trim().toDouble()),
                eccentricity = ("0." + line2.substring(26, 33).trim()).toDouble(),
                argPerigeeRad = Math.toRadians(line2.substring(34, 42).trim().toDouble()),
                meanAnomalyRad = Math.toRadians(line2.substring(43, 51).trim().toDouble()),
                meanMotionRevPerDay = line2.substring(52, 63).trim().toDouble()
            )
        }.getOrNull()
    }

    private data class Eci(val x: Double, val y: Double, val z: Double)

    private fun solveKepler(meanAnomaly: Double, eccentricity: Double): Double {
        val m = ((meanAnomaly % TWO_PI) + TWO_PI) % TWO_PI
        var e = m + eccentricity * sin(m)
        repeat(8) {
            val delta = (e - eccentricity * sin(e) - m) / (1.0 - eccentricity * cos(e))
            e -= delta
        }
        return e
    }

    private fun semimajorAxisKm(meanMotionRevPerDay: Double): Double {
        val n = meanMotionRevPerDay * TWO_PI / 86_400.0
        return cbrt(MU / (n * n))
    }

    private fun positionEci(tle: Tle, secondsFromEpoch: Double): Eci {
        val n = tle.meanMotionRevPerDay * TWO_PI / 86_400.0
        val a = semimajorAxisKm(tle.meanMotionRevPerDay)
        val e = tle.eccentricity
        val p = a * (1.0 - e * e)
        val ratio = EARTH_EQUATORIAL_KM / p
        val k = 1.5 * J2 * ratio * ratio * n
        val cosI = cos(tle.inclinationRad)
        val raanDot = -k * cosI
        val argpDot = 0.5 * k * (5.0 * cosI * cosI - 1.0)

        val meanAnomaly = tle.meanAnomalyRad + n * secondsFromEpoch
        val eccAnomaly = solveKepler(meanAnomaly, e)
        val trueAnomaly = atan2(
            sqrt(1.0 - e * e) * sin(eccAnomaly),
            cos(eccAnomaly) - e
        )
        val radius = a * (1.0 - e * cos(eccAnomaly))
        val u = trueAnomaly + tle.argPerigeeRad + argpDot * secondsFromEpoch
        val raan = tle.raanRad + raanDot * secondsFromEpoch

        val cosU = cos(u)
        val sinU = sin(u)
        val cosO = cos(raan)
        val sinO = sin(raan)
        val sinI = sin(tle.inclinationRad)
        return Eci(
            x = radius * (cosO * cosU - sinO * sinU * cosI),
            y = radius * (sinO * cosU + cosO * sinU * cosI),
            z = radius * sinU * sinI
        )
    }

    private fun gmstRad(jd: Double): Double =
        Math.toRadians(((Astro.gmstDegrees(jd) % 360.0) + 360.0) % 360.0)

    private fun sunUnitEci(jd: Double): DoubleArray {
        val sun = Astro.equatorialFor(SolarBody.SUN, jd)
        val ra = Math.toRadians(sun.raDeg)
        val dec = Math.toRadians(sun.decDeg)
        return doubleArrayOf(cos(dec) * cos(ra), cos(dec) * sin(ra), sin(dec))
    }

    private fun sunlit(eci: Eci, jd: Double): Boolean {
        val s = sunUnitEci(jd)
        val dot = eci.x * s[0] + eci.y * s[1] + eci.z * s[2]
        if (dot >= 0.0) return true // on the day side of the terminator plane
        val px = eci.x - dot * s[0]
        val py = eci.y - dot * s[1]
        val pz = eci.z - dot * s[2]
        return (px * px + py * py + pz * pz) >= EARTH_EQUATORIAL_KM * EARTH_EQUATORIAL_KM
    }

    private fun lookAngles(eci: Eci, jd: Double, latitudeDeg: Double, longitudeDeg: Double): Triple<Double, Double, Double> {
        val theta = gmstRad(jd)
        val cosT = cos(theta)
        val sinT = sin(theta)
        // Rotate ECI → ECEF.
        val sx = eci.x * cosT + eci.y * sinT
        val sy = -eci.x * sinT + eci.y * cosT
        val sz = eci.z
        val phi = Math.toRadians(latitudeDeg)
        val lam = Math.toRadians(longitudeDeg)
        val obsX = EARTH_RADIUS_KM * cos(phi) * cos(lam)
        val obsY = EARTH_RADIUS_KM * cos(phi) * sin(lam)
        val obsZ = EARTH_RADIUS_KM * sin(phi)
        val dx = sx - obsX
        val dy = sy - obsY
        val dz = sz - obsZ
        val east = -sin(lam) * dx + cos(lam) * dy
        val north = -sin(phi) * cos(lam) * dx - sin(phi) * sin(lam) * dy + cos(phi) * dz
        val up = cos(phi) * cos(lam) * dx + cos(phi) * sin(lam) * dy + sin(phi) * dz
        val range = sqrt(dx * dx + dy * dy + dz * dz)
        val elevation = Math.toDegrees(asin((up / range).coerceIn(-1.0, 1.0)))
        var azimuth = Math.toDegrees(atan2(east, north))
        if (azimuth < 0.0) azimuth += 360.0
        return Triple(elevation, azimuth, range)
    }

    fun now(tle: Tle, latitudeDeg: Double, longitudeDeg: Double, millis: Long): IssNow {
        val jd = jdFromEpochMillis(millis)
        val eci = positionEci(tle, (jd - tle.epochJd) * 86_400.0)
        val theta = gmstRad(jd)
        val cosT = cos(theta)
        val sinT = sin(theta)
        val x = eci.x * cosT + eci.y * sinT
        val y = -eci.x * sinT + eci.y * cosT
        val z = eci.z
        val lon = Math.toDegrees(atan2(y, x))
        val lat = Math.toDegrees(atan2(z, hypot(x, y)))
        val (elevation, azimuth, _) = lookAngles(eci, jd, latitudeDeg, longitudeDeg)
        return IssNow(
            latitudeDeg = lat,
            longitudeDeg = lon,
            altitudeKm = hypot(hypot(eci.x, eci.y), eci.z) - EARTH_RADIUS_KM,
            elevationDeg = elevation,
            azimuthDeg = azimuth,
            sunlit = sunlit(eci, jd)
        )
    }

    /**
     * Visible passes in the next [hours] hours: the ISS above [minElevationDeg],
     * sunlit, and the observer's Sun below [maxSunAltitudeDeg].
     */
    fun visiblePasses(
        tle: Tle,
        latitudeDeg: Double,
        longitudeDeg: Double,
        startMillis: Long,
        hours: Int = 48,
        minElevationDeg: Double = 10.0,
        maxSunAltitudeDeg: Double = -6.0
    ): List<IssPass> {
        val stepMillis = 10_000L
        val endMillis = startMillis + hours * 3_600_000L
        val passes = ArrayList<IssPass>()
        var inPass = false
        var startMs = 0L
        var startAz = 0.0
        var peakMs = 0L
        var peakElev = -90.0
        var peakAz = 0.0
        var lastMs = 0L
        var lastAz = 0.0
        var millis = startMillis
        while (millis <= endMillis) {
            val jd = jdFromEpochMillis(millis)
            val eci = positionEci(tle, (jd - tle.epochJd) * 86_400.0)
            val (elevation, azimuth, _) = lookAngles(eci, jd, latitudeDeg, longitudeDeg)
            val sunAlt = Astro.toHorizontal(
                Astro.equatorialFor(SolarBody.SUN, jd), jd, latitudeDeg, longitudeDeg
            ).altitudeDeg
            val visible = elevation >= minElevationDeg &&
                sunAlt <= maxSunAltitudeDeg &&
                sunlit(eci, jd)
            if (visible) {
                if (!inPass) {
                    inPass = true
                    startMs = millis
                    startAz = azimuth
                    peakMs = millis
                    peakElev = elevation
                    peakAz = azimuth
                }
                if (elevation > peakElev) {
                    peakElev = elevation
                    peakMs = millis
                    peakAz = azimuth
                }
                lastMs = millis
                lastAz = azimuth
            } else if (inPass) {
                passes += IssPass(startMs, peakMs, lastMs, peakElev, startAz, peakAz, lastAz)
                inPass = false
            }
            millis += stepMillis
        }
        if (inPass) {
            passes += IssPass(startMs, peakMs, lastMs, peakElev, startAz, peakAz, lastAz)
        }
        return passes
    }
}
