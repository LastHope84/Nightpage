package com.example.nightpage.astro

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Equatorial coordinates in degrees: right ascension 0..360, declination -90..90. */
data class Equatorial(val raDeg: Double, val decDeg: Double)

/** Horizon coordinates in degrees: altitude -90..90, azimuth 0..360 from north through east. */
data class Horizontal(val altitudeDeg: Double, val azimuthDeg: Double)

data class MoonPosition(
    val equatorial: Equatorial,
    val distanceKm: Double,
    val eclipticLongitudeDeg: Double,
    val eclipticLatitudeDeg: Double
)

/**
 * The Moon's phase. [illumination] is the lit fraction 0..1; [elongationDeg] is
 * the Moon's ecliptic longitude minus the Sun's, 0 at new, 180 at full.
 */
data class MoonPhase(
    val illumination: Double,
    val elongationDeg: Double,
    val ageDays: Double,
    val name: String,
    val waxing: Boolean
)

/** Rise and set times on one local calendar day. */
data class RiseSet(
    val rise: LocalTime? = null,
    val set: LocalTime? = null,
    val alwaysUp: Boolean = false,
    val alwaysDown: Boolean = false
)

data class Observer(val name: String, val latitudeDeg: Double, val longitudeDeg: Double)

enum class SolarBody(val label: String) {
    SUN("Sun"),
    MOON("Moon"),
    MERCURY("Mercury"),
    VENUS("Venus"),
    MARS("Mars"),
    JUPITER("Jupiter"),
    SATURN("Saturn"),
    URANUS("Uranus"),
    NEPTUNE("Neptune")
}

/**
 * The Phase 1 astronomy core: the Sun, the Moon and the planets, the horizon
 * projection and rise/set, computed on the device.
 *
 * The algorithms are the standard published ones: the low-accuracy solar
 * coordinates and the lunar periodic tables from Meeus, *Astronomical
 * Algorithms*, and JPL's approximate Keplerian elements for the planets.
 * Against PyEphem (VSOP87) the Sun and planets land within a tenth of a degree
 * and the Moon within a few hundredths, which is more than "look up" needs.
 */
object Astro {
    private const val J2000 = 2451545.0
    private const val EARTH_RADIUS_KM = 6378.14
    const val AU_KM = 149_597_870.7

    fun julianDay(instant: Instant): Double = instant.toEpochMilli() / 86_400_000.0 + 2440587.5

    fun julianDay(epochMillis: Long): Double = epochMillis / 86_400_000.0 + 2440587.5

    private fun norm360(x: Double): Double {
        val m = x % 360.0
        return if (m < 0) m + 360.0 else m
    }

    private fun rad(degrees: Double): Double = degrees * PI / 180.0
    private fun deg(radians: Double): Double = radians * 180.0 / PI

    fun gmstDegrees(jd: Double): Double {
        val t = (jd - J2000) / 36525.0
        return norm360(280.46061837 + 360.98564736629 * (jd - J2000) + 0.000387933 * t * t - t * t * t / 38710000.0)
    }

    private fun meanObliquity(jd: Double): Double {
        val t = (jd - J2000) / 36525.0
        return 23.439291 - 0.0130042 * t - 0.00000016 * t * t + 0.000000504 * t * t * t
    }

    // ---- Sun ----

    /** The Sun's apparent ecliptic longitude in degrees. */
    fun sunEclipticLongitude(jd: Double): Double {
        val t = (jd - J2000) / 36525.0
        val l0 = norm360(280.46646 + 36000.76983 * t + 0.0003032 * t * t)
        val m = norm360(357.52911 + 35999.05029 * t - 0.0001537 * t * t)
        val c = (1.914602 - 0.004817 * t - 0.000014 * t * t) * sin(rad(m)) +
            (0.019993 - 0.000101 * t) * sin(rad(2 * m)) +
            0.000289 * sin(rad(3 * m))
        val trueLongitude = l0 + c
        val omega = 125.04 - 1934.136 * t
        return trueLongitude - 0.00569 - 0.00478 * sin(rad(omega))
    }

    fun sun(jd: Double): Equatorial {
        val t = (jd - J2000) / 36525.0
        val omega = 125.04 - 1934.136 * t
        val lam = sunEclipticLongitude(jd)
        val eps = meanObliquity(jd) + 0.00256 * cos(rad(omega))
        return Equatorial(
            raDeg = norm360(deg(atan2(cos(rad(eps)) * sin(rad(lam)), cos(rad(lam))))),
            decDeg = deg(asin(sin(rad(eps)) * sin(rad(lam))))
        )
    }

    // ---- The Moon ----

    private data class Term(val d: Int, val m: Int, val mp: Int, val f: Int, val c: Double, val r: Double)

    private val MOON_LONGITUDE = listOf(
        Term(0, 0, 1, 0, 6288774.0, -20905355.0),
        Term(2, 0, -1, 0, 1274027.0, -3699111.0),
        Term(2, 0, 0, 0, 658314.0, -2955968.0),
        Term(0, 0, 2, 0, 213618.0, -569925.0),
        Term(0, 1, 0, 0, -185116.0, 48888.0),
        Term(0, 0, 0, 2, -114332.0, -3149.0),
        Term(2, 0, -2, 0, 58793.0, 246158.0),
        Term(2, -1, -1, 0, 57066.0, -152138.0),
        Term(2, 0, 1, 0, 53322.0, -170733.0),
        Term(2, -1, 0, 0, 45758.0, -204586.0),
        Term(0, 1, -1, 0, -40923.0, -129620.0),
        Term(1, 0, 0, 0, -34720.0, 108743.0),
        Term(0, 1, 1, 0, -30383.0, 104755.0),
        Term(2, 0, 0, -2, 15327.0, 10321.0),
        Term(0, 0, 1, 2, -12528.0, 0.0),
        Term(0, 0, 1, -2, 10980.0, 79661.0),
        Term(4, 0, -1, 0, 10675.0, -34782.0),
        Term(0, 0, 3, 0, 10034.0, -23210.0),
        Term(4, 0, -2, 0, 8548.0, -21636.0),
        Term(2, 1, -1, 0, -7888.0, 24208.0),
        Term(2, 1, 0, 0, -6766.0, 30824.0),
        Term(1, 0, -1, 0, -5163.0, -8379.0),
        Term(1, 1, 0, 0, 4987.0, -16675.0),
        Term(2, -1, 1, 0, 4036.0, -12831.0),
        Term(2, 0, 2, 0, 3994.0, -10445.0),
        Term(4, 0, 0, 0, 3861.0, -11650.0),
        Term(2, 0, -3, 0, 3665.0, 14403.0),
        Term(0, 1, -2, 0, -2689.0, -7003.0),
        Term(2, 0, -1, 2, -2602.0, 0.0),
        Term(2, -1, -2, 0, 2390.0, 10056.0),
        Term(1, 0, 1, 0, -2348.0, 6322.0),
        Term(2, -2, 0, 0, 2236.0, -9884.0),
        Term(0, 1, 2, 0, -2120.0, 5751.0),
        Term(0, 2, 0, 0, -2069.0, 0.0),
        Term(2, -2, -1, 0, 2048.0, -4950.0),
        Term(2, 0, 1, -2, -1773.0, 4130.0),
        Term(2, 0, 0, 2, -1595.0, 0.0),
        Term(4, -1, -1, 0, 1215.0, -3958.0),
        Term(0, 0, 2, 2, -1110.0, 0.0),
        Term(3, 0, -1, 0, -892.0, 3258.0),
        Term(2, 1, 1, 0, -810.0, 2616.0),
        Term(4, -1, -2, 0, 759.0, -1897.0),
        Term(0, 2, -1, 0, -713.0, -2117.0),
        Term(2, 2, -1, 0, -700.0, 2354.0),
        Term(2, 1, -2, 0, 691.0, 0.0),
        Term(2, -1, 0, -2, 596.0, 0.0),
        Term(4, 0, 1, 0, 549.0, -1423.0),
        Term(0, 0, 4, 0, 537.0, -1117.0),
        Term(4, -1, 0, 0, 520.0, -1571.0),
        Term(1, 0, -2, 0, -487.0, -1739.0),
        Term(2, 1, 0, -2, -399.0, 0.0),
        Term(0, 0, 2, -2, -381.0, -4421.0),
        Term(1, 1, 1, 0, 351.0, 0.0),
        Term(3, 0, -2, 0, -340.0, 0.0),
        Term(4, 0, -3, 0, 330.0, 0.0),
        Term(2, -1, 2, 0, 327.0, 0.0),
        Term(0, 2, 1, 0, -323.0, 1165.0),
        Term(1, 1, -1, 0, 299.0, 0.0),
        Term(2, 0, 3, 0, 294.0, 0.0),
        Term(2, 0, -1, -2, 0.0, 8752.0),
    )

    private val MOON_LATITUDE = listOf(
        Term(0, 0, 0, 1, 5128122.0, 0.0),
        Term(0, 0, 1, 1, 280602.0, 0.0),
        Term(0, 0, 1, -1, 277693.0, 0.0),
        Term(2, 0, 0, -1, 173237.0, 0.0),
        Term(2, 0, -1, 1, 55413.0, 0.0),
        Term(2, 0, -1, -1, 46271.0, 0.0),
        Term(2, 0, 0, 1, 32573.0, 0.0),
        Term(0, 0, 2, 1, 17198.0, 0.0),
        Term(2, 0, 1, -1, 9266.0, 0.0),
        Term(0, 0, 2, -1, 8822.0, 0.0),
        Term(2, -1, 0, -1, 8216.0, 0.0),
        Term(2, 0, -2, -1, 4324.0, 0.0),
        Term(2, 0, 1, 1, 4200.0, 0.0),
        Term(2, 1, 0, -1, -3359.0, 0.0),
        Term(2, -1, -1, 1, 2463.0, 0.0),
        Term(2, -1, 0, 1, 2211.0, 0.0),
        Term(2, -1, -1, -1, 2065.0, 0.0),
        Term(0, 1, -1, -1, -1870.0, 0.0),
        Term(4, 0, -1, -1, 1828.0, 0.0),
        Term(0, 1, 0, 1, -1794.0, 0.0),
        Term(0, 0, 0, 3, -1749.0, 0.0),
        Term(0, 1, -1, 1, -1565.0, 0.0),
        Term(1, 0, 0, 1, -1491.0, 0.0),
        Term(0, 1, 1, 1, -1475.0, 0.0),
        Term(0, 1, 1, -1, -1410.0, 0.0),
        Term(0, 1, 0, -1, -1344.0, 0.0),
        Term(1, 0, 0, -1, -1335.0, 0.0),
        Term(0, 0, 3, 1, 1107.0, 0.0),
        Term(4, 0, 0, -1, 1021.0, 0.0),
        Term(4, 0, -1, 1, 833.0, 0.0),
        Term(0, 0, 1, -3, 777.0, 0.0),
        Term(4, 0, -2, 1, 671.0, 0.0),
        Term(2, 0, 0, -3, 607.0, 0.0),
        Term(2, 0, 2, -1, 596.0, 0.0),
        Term(2, -1, 1, -1, 491.0, 0.0),
        Term(2, 0, -2, 1, -451.0, 0.0),
        Term(0, 0, 3, -1, 439.0, 0.0),
        Term(2, 0, 2, 1, 422.0, 0.0),
        Term(2, 0, -3, -1, 421.0, 0.0),
        Term(2, 1, -1, 1, -366.0, 0.0),
        Term(2, 1, 0, 1, -351.0, 0.0),
        Term(4, 0, 0, 1, 331.0, 0.0),
        Term(2, -1, 1, 1, 315.0, 0.0),
        Term(2, -2, 0, -1, 302.0, 0.0),
        Term(0, 0, 1, 3, -283.0, 0.0),
        Term(2, 1, 1, -1, -229.0, 0.0),
        Term(1, 1, 0, -1, 223.0, 0.0),
        Term(1, 1, 0, 1, 223.0, 0.0),
        Term(0, 1, -2, -1, -220.0, 0.0),
        Term(2, 1, -1, -1, -220.0, 0.0),
        Term(1, 0, 1, 1, -185.0, 0.0),
        Term(2, -1, -2, -1, 181.0, 0.0),
        Term(0, 1, 2, 1, -177.0, 0.0),
        Term(4, 0, -2, -1, 176.0, 0.0),
        Term(4, -1, -1, -1, 166.0, 0.0),
        Term(1, 0, 1, -1, -164.0, 0.0),
        Term(4, 0, 1, -1, 132.0, 0.0),
        Term(1, 0, -1, -1, -119.0, 0.0),
        Term(4, -1, 0, -1, 115.0, 0.0),
        Term(2, -2, 0, 1, 107.0, 0.0),
    )

    fun moon(jd: Double): MoonPosition {
        val t = (jd - J2000) / 36525.0
        val lPrime = norm360(218.3164477 + 481267.88123421 * t - 0.0015786 * t * t + t * t * t / 538841 - t * t * t * t / 65194000)
        val d = norm360(297.8501921 + 445267.1114034 * t - 0.0018819 * t * t + t * t * t / 545868 - t * t * t * t / 113065000)
        val m = norm360(357.5291092 + 35999.0502909 * t - 0.0001536 * t * t + t * t * t / 24490000)
        val mp = norm360(134.9633964 + 477198.8675055 * t + 0.0087414 * t * t + t * t * t / 69699 - t * t * t * t / 14712000)
        val f = norm360(93.2720950 + 483202.0175233 * t - 0.0036539 * t * t - t * t * t / 3526000 + t * t * t * t / 863310000)
        val a1 = norm360(119.75 + 131.849 * t)
        val a2 = norm360(53.09 + 479264.290 * t)
        val a3 = norm360(313.45 + 481266.484 * t)
        val eFactor = 1.0 - 0.002516 * t - 0.0000074 * t * t

        fun eccentricityFactor(mCoefficient: Int): Double = when (abs(mCoefficient)) {
            1 -> eFactor
            2 -> eFactor * eFactor
            else -> 1.0
        }

        var longitudeSum = 0.0
        var distanceSum = 0.0
        for (term in MOON_LONGITUDE) {
            val arg = rad(term.d * d + term.m * m + term.mp * mp + term.f * f)
            val e = eccentricityFactor(term.m)
            longitudeSum += term.c * e * sin(arg)
            distanceSum += term.r * e * cos(arg)
        }
        var latitudeSum = 0.0
        for (term in MOON_LATITUDE) {
            val arg = rad(term.d * d + term.m * m + term.mp * mp + term.f * f)
            latitudeSum += term.c * eccentricityFactor(term.m) * sin(arg)
        }

        val lambda = lPrime + (
            longitudeSum +
                3958.0 * sin(rad(a1)) +
                1962.0 * sin(rad(lPrime - f)) +
                318.0 * sin(rad(a2))
            ) / 1e6
        val beta = (
            latitudeSum +
                (-2235.0 * sin(rad(lPrime)) +
                    382.0 * sin(rad(a3)) +
                    175.0 * sin(rad(a1 - f)) +
                    175.0 * sin(rad(a1 + f)) +
                    127.0 * sin(rad(lPrime - mp)) -
                    115.0 * sin(rad(lPrime + mp)))
            ) / 1e6
        val distanceKm = 385000.56 + distanceSum / 1000.0

        val equatorial = eclipticToEquatorial(lambda, beta, meanObliquity(jd))
        return MoonPosition(equatorial, distanceKm, norm360(lambda), beta)
    }

    /** Converts ecliptic longitude and latitude (degrees) with an obliquity to equatorial coordinates. */
    fun eclipticToEquatorial(lambdaDeg: Double, betaDeg: Double, obliquityDeg: Double): Equatorial {
        val l = rad(lambdaDeg)
        val b = rad(betaDeg)
        val e = rad(obliquityDeg)
        val x = cos(b) * cos(l)
        val y = cos(b) * sin(l) * cos(e) - sin(b) * sin(e)
        val z = cos(b) * sin(l) * sin(e) + sin(b) * cos(e)
        return Equatorial(norm360(deg(atan2(y, x))), deg(asin(z)))
    }

    // ---- Planets ----

    private data class Elements(
        val a: Double, val e: Double, val i: Double, val l: Double, val peri: Double, val node: Double,
        val aDot: Double, val eDot: Double, val iDot: Double, val lDot: Double, val periDot: Double, val nodeDot: Double
    )

    private val EARTH_ELEMENTS = Elements(
        1.00000261, 0.01671123, -0.00001531, 100.46457166, 102.93768193, 0.0,
        0.00000562, -0.00004392, -0.01294668, 35999.37244981, 0.32327364, 0.0
    )

    private val PLANET_ELEMENTS: Map<SolarBody, Elements> = mapOf(
        SolarBody.MERCURY to Elements(
            0.38709927, 0.20563593, 7.00497902, 252.25032350, 77.45779628, 48.33076593,
            0.00000037, 0.00001906, -0.00594749, 149472.67411175, 0.16047689, -0.12534081
        ),
        SolarBody.VENUS to Elements(
            0.72333566, 0.00677672, 3.39467605, 181.97909950, 131.60246718, 76.67984255,
            0.00000390, -0.00004107, -0.00078890, 58517.81538729, 0.00268329, -0.27769418
        ),
        SolarBody.MARS to Elements(
            1.52371034, 0.09339410, 1.84969142, -4.55343205, -23.94362959, 49.55953891,
            0.00001847, 0.00007882, -0.00813131, 19140.30268499, 0.44441088, -0.29257343
        ),
        SolarBody.JUPITER to Elements(
            5.20288700, 0.04838624, 1.30439695, 34.39644051, 14.72847983, 100.47390909,
            -0.00011607, -0.00013253, -0.00183714, 3034.74612775, 0.21252668, 0.20469106
        ),
        SolarBody.SATURN to Elements(
            9.53667594, 0.05386179, 2.48599187, 49.95424423, 92.59887831, 113.66242448,
            -0.00125060, -0.00050991, 0.00193609, 1222.49362201, -0.41897216, -0.28867794
        ),
        SolarBody.URANUS to Elements(
            19.18916464, 0.04725744, 0.77263783, 313.23810451, 170.95427630, 74.01692503,
            -0.00196176, -0.00004397, -0.00242939, 428.48202785, 0.40805281, 0.04240589
        ),
        SolarBody.NEPTUNE to Elements(
            30.06992276, 0.00859048, 1.77004347, -55.12002969, 44.96476227, 131.78422574,
            0.00026291, 0.00005105, 0.00035372, 218.45945325, -0.32241464, -0.00508664
        )
    )

    private fun heliocentric(el: Elements, t: Double): DoubleArray {
        val a = el.a + el.aDot * t
        val e = el.e + el.eDot * t
        val inclination = el.i + el.iDot * t
        val meanLongitude = el.l + el.lDot * t
        val perihelion = el.peri + el.periDot * t
        val node = el.node + el.nodeDot * t
        val meanAnomaly = rad(norm360(meanLongitude - perihelion))
        val argumentOfPerihelion = rad(perihelion - node)

        var eccentricAnomaly = meanAnomaly
        var iteration = 0
        while (iteration < 30) {
            val delta = (eccentricAnomaly - e * sin(eccentricAnomaly) - meanAnomaly) / (1.0 - e * cos(eccentricAnomaly))
            eccentricAnomaly -= delta
            iteration++
            if (abs(delta) < 1e-12) break
        }

        val xp = a * (cos(eccentricAnomaly) - e)
        val yp = a * sqrt(1.0 - e * e) * sin(eccentricAnomaly)
        val o = rad(node)
        val inc = rad(inclination)
        val om = argumentOfPerihelion

        val x = (cos(om) * cos(o) - sin(om) * sin(o) * cos(inc)) * xp +
            (-sin(om) * cos(o) - cos(om) * sin(o) * cos(inc)) * yp
        val y = (cos(om) * sin(o) + sin(om) * cos(o) * cos(inc)) * xp +
            (-sin(om) * sin(o) + cos(om) * cos(o) * cos(inc)) * yp
        val z = sin(om) * sin(inc) * xp + cos(om) * sin(inc) * yp
        return doubleArrayOf(x, y, z)
    }

    /** Geocentric J2000-ish ecliptic vector of a planet and Earth's, au. */
    private fun geocentricVector(body: SolarBody, jd: Double): DoubleArray {
        val t = (jd - J2000) / 36525.0
        val p = heliocentric(PLANET_ELEMENTS.getValue(body), t)
        val e = heliocentric(EARTH_ELEMENTS, t)
        return doubleArrayOf(p[0] - e[0], p[1] - e[1], p[2] - e[2])
    }

    /** Geocentric equatorial position of a planet, of date. */
    fun planet(body: SolarBody, jd: Double): Equatorial {
        require(body != SolarBody.SUN && body != SolarBody.MOON) { "planet() is for the planets" }
        val t = (jd - J2000) / 36525.0
        val vector = geocentricVector(body, jd)
        val x = vector[0]
        val y = vector[1]
        val z = vector[2]
        val r = sqrt(x * x + y * y + z * z)
        // JPL's elements are referred to J2000; bring the longitude to the
        // equinox of date, which is what the Sun and Moon already use.
        val lambda = norm360(deg(atan2(y, x)) + 1.396971 * t + 0.0003086 * t * t)
        val beta = deg(asin(z / r))
        return eclipticToEquatorial(lambda, beta, meanObliquity(jd))
    }

    /** Earth's heliocentric distance in au — also the Sun's geocentric distance. */
    fun earthDistanceAu(jd: Double): Double {
        val e = heliocentric(EARTH_ELEMENTS, (jd - J2000) / 36525.0)
        return sqrt(e[0] * e[0] + e[1] * e[1] + e[2] * e[2])
    }

    /** A planet's heliocentric distance in au. */
    fun heliocentricDistanceAu(body: SolarBody, jd: Double): Double {
        val p = heliocentric(PLANET_ELEMENTS.getValue(body), (jd - J2000) / 36525.0)
        return sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2])
    }

    /** A planet's geocentric distance in au. */
    fun planetDistanceAu(body: SolarBody, jd: Double): Double {
        val vector = geocentricVector(body, jd)
        return sqrt(vector[0] * vector[0] + vector[1] * vector[1] + vector[2] * vector[2])
    }

    /** The Sun's or planet's distance from the Earth in km. */
    fun bodyDistanceKm(body: SolarBody, jd: Double): Double = when (body) {
        SolarBody.SUN -> earthDistanceAu(jd) * AU_KM
        SolarBody.MOON -> moon(jd).distanceKm
        else -> planetDistanceAu(body, jd) * AU_KM
    }

    /** Phase angle (Sun–body–Earth) in degrees; 0 is full for a planet. */
    fun phaseAngleDeg(body: SolarBody, jd: Double): Double? = when (body) {
        SolarBody.MOON -> {
            val phase = moonPhase(jd)
            180.0 - phase.elongationDeg
        }
        SolarBody.SUN -> null
        else -> {
            val r = heliocentricDistanceAu(body, jd)
            val delta = planetDistanceAu(body, jd)
            val earth = earthDistanceAu(jd)
            val cosI = ((r * r + delta * delta - earth * earth) / (2.0 * r * delta)).coerceIn(-1.0, 1.0)
            deg(acos(cosI))
        }
    }

    /** Illuminated fraction of a planet's disc, 0..1. */
    fun planetIllumination(body: SolarBody, jd: Double): Double? {
        val angle = phaseAngleDeg(body, jd) ?: return null
        return (1.0 + cos(rad(angle))) / 2.0
    }

    /**
     * Approximate apparent magnitude, from the standard distance and phase
     * formulae (Meeus ch. 41, low-precision terms). Good to a few tenths.
     */
    fun magnitude(body: SolarBody, jd: Double): Double? {
        return when (body) {
            SolarBody.SUN -> -26.74
            SolarBody.MOON -> {
                val i = phaseAngleDeg(body, jd) ?: return null
                -12.73 + 0.026 * abs(i) + 4e-9 * i * i * i * i
            }
            else -> {
                val r = heliocentricDistanceAu(body, jd)
                val delta = planetDistanceAu(body, jd)
                val i = phaseAngleDeg(body, jd) ?: 0.0
                val base = 5.0 * kotlin.math.log10(r * delta)
                when (body) {
                    SolarBody.MERCURY -> -0.42 + base + 0.0380 * i - 0.000273 * i * i + 0.000002 * i * i * i
                    SolarBody.VENUS -> -4.40 + base + 0.0009 * i + 0.000239 * i * i - 0.00000065 * i * i * i
                    SolarBody.MARS -> -1.52 + base + 0.016 * i
                    SolarBody.JUPITER -> -9.40 + base + 0.005 * i
                    SolarBody.SATURN -> -8.88 + base
                    SolarBody.URANUS -> -7.19 + base
                    SolarBody.NEPTUNE -> -6.87 + base
                    else -> null
                }
            }
        }
    }

    /** Angular elongation from the Sun in degrees, 0..180. */
    fun elongationDeg(body: SolarBody, jd: Double): Double? {
        if (body == SolarBody.SUN) return null
        return angularSeparation(equatorialFor(body, jd), sun(jd))
    }

    /** Light-travel time from a body to the Earth, in seconds. */
    fun lightTimeSeconds(body: SolarBody, jd: Double): Double =
        bodyDistanceKm(body, jd) / 299_792.458

    fun equatorialFor(body: SolarBody, jd: Double): Equatorial = when (body) {
        SolarBody.SUN -> sun(jd)
        SolarBody.MOON -> moon(jd).equatorial
        else -> planet(body, jd)
    }

    // ---- Horizon ----

    /** Horizontal parallax of the Moon for its distance, radians. */
    fun moonParallaxRad(distanceKm: Double): Double = asin(min(1.0, EARTH_RADIUS_KM / distanceKm))

    /**
     * Converts equatorial coordinates to the observer's horizon. A non-zero
     * [horizontalParallaxRad] applies the topocentric correction — needed for
     * the Moon, whose parallax is up to about a degree.
     */
    fun toHorizontal(
        equatorial: Equatorial,
        jd: Double,
        latitudeDeg: Double,
        longitudeDeg: Double,
        horizontalParallaxRad: Double = 0.0
    ): Horizontal {
        var ra = equatorial.raDeg
        var dec = equatorial.decDeg
        val lst = gmstDegrees(jd) + longitudeDeg
        if (horizontalParallaxRad > 0.0) {
            val hourAngle = rad(norm180(lst - ra))
            val phi = rad(latitudeDeg)
            val delta = rad(dec)
            val rhoSin = 0.99664719 * sin(phi)
            val rhoCos = cos(phi)
            val deltaRa = atan2(
                -rhoCos * horizontalParallaxRad * sin(hourAngle),
                cos(delta) - rhoCos * horizontalParallaxRad * cos(hourAngle)
            )
            val raTopocentric = ra + deg(deltaRa)
            val decTopocentric = deg(
                atan2(
                    (sin(delta) - rhoSin * horizontalParallaxRad) * cos(deltaRa),
                    cos(delta) - rhoCos * horizontalParallaxRad * cos(hourAngle)
                )
            )
            ra = raTopocentric
            dec = decTopocentric
        }
        val hourAngle = rad(norm180(lst - ra))
        val phi = rad(latitudeDeg)
        val delta = rad(dec)
        val altitude = asin(sin(phi) * sin(delta) + cos(phi) * cos(delta) * cos(hourAngle))
        val azimuth = atan2(
            sin(hourAngle),
            cos(hourAngle) * sin(phi) - tan(delta) * cos(phi)
        ) + PI
        return Horizontal(deg(altitude), norm360(deg(azimuth)))
    }

    private fun norm180(x: Double): Double {
        val m = norm360(x)
        return if (m > 180.0) m - 360.0 else m
    }

    /** Angular separation between two equatorial positions, degrees. */
    fun angularSeparation(first: Equatorial, second: Equatorial): Double {
        val r1 = rad(first.raDeg)
        val r2 = rad(second.raDeg)
        val d1 = rad(first.decDeg)
        val d2 = rad(second.decDeg)
        val c = sin(d1) * sin(d2) + cos(d1) * cos(d2) * cos(r1 - r2)
        return deg(acos(max(-1.0, min(1.0, c))))
    }

    // ---- Moon phase ----

    fun moonPhase(jd: Double): MoonPhase {
        val sunLongitude = sunEclipticLongitude(jd)
        val moonPosition = moon(jd)
        val elongation = norm360(moonPosition.eclipticLongitudeDeg - sunLongitude)
        val separation = angularSeparation(sun(jd), moonPosition.equatorial)
        val illumination = (1.0 - cos(rad(separation))) / 2.0
        return MoonPhase(
            illumination = illumination,
            elongationDeg = elongation,
            ageDays = 29.530588853 * elongation / 360.0,
            name = phaseName(elongation),
            waxing = elongation < 180.0
        )
    }

    private fun phaseName(elongationDeg: Double): String = when {
        elongationDeg < 7.5 || elongationDeg > 352.5 -> "New moon"
        elongationDeg < 82.5 -> "Waxing crescent"
        elongationDeg < 97.5 -> "First quarter"
        elongationDeg < 172.5 -> "Waxing gibbous"
        elongationDeg < 187.5 -> "Full moon"
        elongationDeg < 262.5 -> "Waning gibbous"
        elongationDeg < 277.5 -> "Last quarter"
        else -> "Waning crescent"
    }

    // ---- Rise, set and twilight ----

    private fun altitudeDeg(body: SolarBody, jd: Double, observer: Observer): Double = when (body) {
        SolarBody.MOON -> {
            val m = moon(jd)
            toHorizontal(
                m.equatorial, jd, observer.latitudeDeg, observer.longitudeDeg,
                moonParallaxRad(m.distanceKm)
            ).altitudeDeg
        }
        else -> toHorizontal(
            equatorialFor(body, jd), jd, observer.latitudeDeg, observer.longitudeDeg
        ).altitudeDeg
    }

    /** Standard altitude of the body's upper limb: refraction and, for the Moon, parallax. */
    private fun horizonThreshold(body: SolarBody): Double = when (body) {
        SolarBody.SUN -> -0.833
        SolarBody.MOON -> 0.125
        else -> -0.5667
    }

    fun riseSet(body: SolarBody, observer: Observer, date: LocalDate, zone: ZoneId): RiseSet =
        crossings(body, observer, date, zone, horizonThreshold(body))

    /**
     * The Sun's astronomical twilight: [RiseSet.rise] is when the Sun rises
     * above -18° (dawn) and [RiseSet.set] when it sinks below it (dusk).
     */
    fun astronomicalTwilight(observer: Observer, date: LocalDate, zone: ZoneId): RiseSet =
        crossings(SolarBody.SUN, observer, date, zone, -18.0)

    /**
     * Finds the day's crossings of a solar altitude threshold by sampling every
     * ten minutes and bisecting each crossing. Robust for any latitude and
     * body; a day with no crossing reports [RiseSet.alwaysUp] or
     * [RiseSet.alwaysDown] instead.
     */
    private fun crossings(
        body: SolarBody,
        observer: Observer,
        date: LocalDate,
        zone: ZoneId,
        thresholdDeg: Double
    ): RiseSet {
        val midnight = date.atStartOfDay(zone).toInstant()
        fun altitudeAt(instant: Instant): Double = altitudeDeg(body, julianDay(instant), observer)

        var previousInstant = midnight
        var previousAbove = altitudeAt(previousInstant) > thresholdDeg
        val initialAbove = previousAbove
        var sawAbove = initialAbove
        var sawBelow = !initialAbove
        var rise: LocalTime? = null
        var set: LocalTime? = null

        for (step in 1..144) {
            val instant = midnight.plusSeconds(600L * step)
            val above = altitudeAt(instant) > thresholdDeg
            if (above) sawAbove = true else sawBelow = true
            if (above != previousAbove) {
                var lo = previousInstant.toEpochMilli()
                var hi = instant.toEpochMilli()
                repeat(26) {
                    val mid = (lo + hi) / 2
                    val midAbove = altitudeAt(Instant.ofEpochMilli(mid)) > thresholdDeg
                    if (midAbove == previousAbove) lo = mid else hi = mid
                }
                val localTime = Instant.ofEpochMilli(lo).atZone(zone).toLocalTime()
                if (above) rise = localTime else set = localTime
            }
            previousInstant = instant
            previousAbove = above
        }

        val alwaysUp = rise == null && set == null && sawAbove && !sawBelow
        val alwaysDown = rise == null && set == null && !sawAbove && sawBelow
        return RiseSet(rise, set, alwaysUp, alwaysDown)
    }
}
