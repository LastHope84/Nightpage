package com.example.nightpage.astro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.min

/**
 * Reference values for the Phase 1 astronomy core, generated from PyEphem
 * (VSOP87) for a spread of dates and checked against the truncated algorithms.
 * The tolerances are the ones those comparisons actually need: the Sun and
 * planets land within a tenth of a degree, the Moon within a few hundredths
 * once its parallax is applied, and rise/set within a minute or two.
 */
class AstroTest {
    private val rome = Observer("Rome", 41.9028, 12.4964)
    private val romeZone = ZoneId.of("Europe/Rome")

    private fun assertCircleNear(message: String, expected: Double, actual: Double, toleranceDeg: Double) {
        val direct = abs(expected - actual)
        val wrapped = min(direct, 360.0 - direct)
        assertTrue("$message: expected $expected, got $actual", wrapped <= toleranceDeg)
    }

    private fun assertNear(message: String, expected: Double, actual: Double, toleranceDeg: Double) {
        assertTrue("$message: expected $expected, got $actual", abs(expected - actual) <= toleranceDeg)
    }

    @Test
    fun julianDayOfJ2000IsExact() {
        assertEquals(2451545.0, Astro.julianDay(Instant.parse("2000-01-01T12:00:00Z")), 1e-7)
    }

    // ---- The Sun ----

    private val sunReferences = listOf(
        Triple("2026-01-15T22:00:00Z", 297.7497, -20.9904),
        Triple("2026-06-21T21:00:00Z", 90.5457, 23.4370),
        Triple("2026-12-18T21:00:00Z", 266.6802, -23.4024),
        Triple("2027-03-20T02:00:00Z", 359.3008, -0.3031)
    )

    @Test
    fun sunMatchesReferencePositions() {
        for ((utc, expectedRa, expectedDec) in sunReferences) {
            val jd = Astro.julianDay(Instant.parse(utc))
            val sun = Astro.sun(jd)
            assertCircleNear("Sun RA at $utc", expectedRa, sun.raDeg, 0.05)
            assertNear("Sun Dec at $utc", expectedDec, sun.decDeg, 0.05)
        }
    }

    // ---- The Moon ----

    @Test
    fun moonMatchesReferencePositions() {
        val jd = Astro.julianDay(Instant.parse("2026-12-18T21:00:00Z"))
        val moon = Astro.moon(jd)
        assertCircleNear("Moon RA", 13.7030, moon.equatorial.raDeg, 0.1)
        assertNear("Moon Dec", 10.3792, moon.equatorial.decDeg, 0.1)
        assertEquals(380075.0, moon.distanceKm, 250.0)

        val jd2 = Astro.julianDay(Instant.parse("2026-01-15T22:00:00Z"))
        val moon2 = Astro.moon(jd2)
        assertCircleNear("Moon RA (Jan)", 262.1591, moon2.equatorial.raDeg, 0.1)
        assertNear("Moon Dec (Jan)", -28.2422, moon2.equatorial.decDeg, 0.1)
        assertEquals(403321.0, moon2.distanceKm, 250.0)
    }

    @Test
    fun moonPhaseMatchesReference() {
        data class PhaseRef(val utc: String, val illumination: Double, val name: String, val waxing: Boolean)
        val phases = listOf(
            PhaseRef("2026-01-15T22:00:00Z", 0.0811, "Waning crescent", false),
            PhaseRef("2026-06-21T21:00:00Z", 0.4993, "First quarter", true),
            PhaseRef("2026-12-18T21:00:00Z", 0.6699, "Waxing gibbous", true),
            PhaseRef("2027-03-20T02:00:00Z", 0.9282, "Waxing gibbous", true)
        )
        for (ref in phases) {
            val jd = Astro.julianDay(Instant.parse(ref.utc))
            val phase = Astro.moonPhase(jd)
            assertEquals("Illumination at ${ref.utc}", ref.illumination, phase.illumination, 0.02)
            assertEquals("Phase name at ${ref.utc}", ref.name, phase.name)
            assertEquals("Waxing at ${ref.utc}", ref.waxing, phase.waxing)
        }
    }

    // ---- Planets ----

    private val planetReferences = mapOf(
        "2026-01-15T22:00:00Z" to mapOf(
            SolarBody.MERCURY to doubleArrayOf(294.2159, -23.4327),
            SolarBody.VENUS to doubleArrayOf(300.2787, -21.5517),
            SolarBody.MARS to doubleArrayOf(296.2722, -22.2341),
            SolarBody.JUPITER to doubleArrayOf(110.9986, 22.3115),
            SolarBody.SATURN to doubleArrayOf(358.3121, -3.1438),
            SolarBody.URANUS to doubleArrayOf(55.3944, 19.4395),
            SolarBody.NEPTUNE to doubleArrayOf(0.2994, -1.3126)
        ),
        "2026-06-21T21:00:00Z" to mapOf(
            SolarBody.MERCURY to doubleArrayOf(115.7699, 21.1334),
            SolarBody.VENUS to doubleArrayOf(132.7658, 19.7085),
            SolarBody.MARS to doubleArrayOf(52.7796, 18.6279),
            SolarBody.JUPITER to doubleArrayOf(120.4282, 20.9353),
            SolarBody.SATURN to doubleArrayOf(13.5462, 3.2578),
            SolarBody.URANUS to doubleArrayOf(61.2329, 20.6478),
            SolarBody.NEPTUNE to doubleArrayOf(4.5332, 0.4829)
        ),
        "2026-12-18T21:00:00Z" to mapOf(
            SolarBody.MERCURY to doubleArrayOf(258.2379, -23.5526),
            SolarBody.VENUS to doubleArrayOf(219.6696, -12.2778),
            SolarBody.MARS to doubleArrayOf(160.2587, 11.3912),
            SolarBody.JUPITER to doubleArrayOf(149.4900, 13.3455),
            SolarBody.SATURN to doubleArrayOf(8.3272, 0.8602),
            SolarBody.URANUS to doubleArrayOf(60.7204, 20.5668),
            SolarBody.NEPTUNE to doubleArrayOf(2.0408, -0.6266)
        ),
        "2027-03-20T02:00:00Z" to mapOf(
            SolarBody.MERCURY to doubleArrayOf(334.2925, -12.0703),
            SolarBody.VENUS to doubleArrayOf(324.9492, -14.3717),
            SolarBody.MARS to doubleArrayOf(145.5436, 17.7159),
            SolarBody.JUPITER to doubleArrayOf(140.6759, 16.4807),
            SolarBody.SATURN to doubleArrayOf(14.9894, 3.9704),
            SolarBody.URANUS to doubleArrayOf(60.3065, 20.5133),
            SolarBody.NEPTUNE to doubleArrayOf(4.1141, 0.3132)
        )
    )

    @Test
    fun planetsMatchReferencePositions() {
        for ((utc, bodyMap) in planetReferences) {
            val jd = Astro.julianDay(Instant.parse(utc))
            for ((body, expected) in bodyMap) {
                val position = Astro.planet(body, jd)
                assertCircleNear("${body.label} RA at $utc", expected[0], position.raDeg, 0.12)
                assertNear("${body.label} Dec at $utc", expected[1], position.decDeg, 0.12)
            }
        }
    }

    // ---- Horizon ----

    @Test
    fun horizonMatchesReferencePositions() {
        val jd = Astro.julianDay(Instant.parse("2026-12-18T21:00:00Z"))
        val jupiter = Astro.toHorizontal(Astro.planet(SolarBody.JUPITER, jd), jd, rome.latitudeDeg, rome.longitudeDeg)
        assertNear("Jupiter altitude", 5.581, jupiter.altitudeDeg, 0.05)
        assertCircleNear("Jupiter azimuth", 77.061, jupiter.azimuthDeg, 0.05)

        val mars = Astro.toHorizontal(Astro.planet(SolarBody.MARS, jd), jd, 41.9028, 12.4964)
        assertNear("Mars altitude", -3.460, mars.altitudeDeg, 0.05)
        assertCircleNear("Mars azimuth", 71.333, mars.azimuthDeg, 0.05)

        val sun = Astro.toHorizontal(Astro.sun(jd), jd, rome.latitudeDeg, rome.longitudeDeg)
        assertNear("Sun altitude", -57.828, sun.altitudeDeg, 0.05)
        assertCircleNear("Sun azimuth", 295.102, sun.azimuthDeg, 0.05)
    }

    @Test
    fun moonOnTheHorizonUsesParallax() {
        val jd = Astro.julianDay(Instant.parse("2026-12-18T21:00:00Z"))
        val moon = Astro.moon(jd)
        val horizontal = Astro.toHorizontal(
            moon.equatorial, jd, rome.latitudeDeg, rome.longitudeDeg,
            Astro.moonParallaxRad(moon.distanceKm)
        )
        assertNear("Moon altitude", 41.385, horizontal.altitudeDeg, 0.15)
        assertCircleNear("Moon azimuth", 241.013, horizontal.azimuthDeg, 0.15)

        // Without the parallax correction the Moon is up to a degree out;
        // checking it is different makes the test say why the correction exists.
        val geocentric = Astro.toHorizontal(moon.equatorial, jd, rome.latitudeDeg, rome.longitudeDeg)
        assertTrue(abs(geocentric.altitudeDeg - horizontal.altitudeDeg) > 0.3)
    }

    // ---- Rise and set ----

    private fun assertTimeNear(message: String, expected: String, actual: LocalTime?, toleranceMinutes: Long = 3) {
        assertTrue("$message: expected $expected, got null", actual != null)
        val expectedTime = LocalTime.parse(expected)
        val difference = abs(Duration.between(expectedTime, actual!!).seconds)
        val wrapped = min(difference, 86_400 - difference)
        assertTrue("$message: expected $expected, got $actual", wrapped <= toleranceMinutes * 60)
    }

    @Test
    fun sunRiseAndSetMatchReference() {
        val january = Astro.riseSet(SolarBody.SUN, rome, LocalDate.of(2026, 1, 15), romeZone)
        assertTimeNear("Sun rise 15 Jan", "07:35:19", january.rise)
        assertTimeNear("Sun set 15 Jan", "17:03:47", january.set)

        val june = Astro.riseSet(SolarBody.SUN, rome, LocalDate.of(2026, 6, 21), romeZone)
        assertTimeNear("Sun rise 21 Jun", "05:34:52", june.rise)
        assertTimeNear("Sun set 21 Jun", "20:48:46", june.set)

        val december = Astro.riseSet(SolarBody.SUN, rome, LocalDate.of(2026, 12, 18), romeZone)
        assertTimeNear("Sun rise 18 Dec", "07:32:34", december.rise)
        assertTimeNear("Sun set 18 Dec", "16:40:32", december.set)
    }

    @Test
    fun moonAndPlanetRiseAndSetMatchReference() {
        val moon = Astro.riseSet(SolarBody.MOON, rome, LocalDate.of(2026, 12, 18), romeZone)
        assertTimeNear("Moon rise 18 Dec", "12:34:02", moon.rise, 5)
        assertTimeNear("Moon set 18 Dec", "00:49:06", moon.set, 5)

        val jupiter = Astro.riseSet(SolarBody.JUPITER, rome, LocalDate.of(2026, 12, 18), romeZone)
        assertTimeNear("Jupiter rise 18 Dec", "21:25:44", jupiter.rise)
        assertTimeNear("Jupiter set 18 Dec", "11:12:10", jupiter.set)

        val mars = Astro.riseSet(SolarBody.MARS, rome, LocalDate.of(2026, 12, 18), romeZone)
        assertTimeNear("Mars rise 18 Dec", "22:16:15", mars.rise)
        assertTimeNear("Mars set 18 Dec", "11:47:16", mars.set)
    }

    @Test
    fun astronomicalDarknessIsComputedFromAFlatSun() {
        val twilight = Astro.astronomicalTwilight(rome, LocalDate.of(2026, 12, 18), romeZone)
        assertTrue("There is an evening dusk", twilight.set != null)
        assertTrue("There is a morning dawn", twilight.rise != null)
        // Dusk on 18 December in Rome is late afternoon, well after sunset.
        assertTrue("Dusk is in the evening", twilight.set!!.hour >= 17)
    }

    // ---- The snapshot the screen draws ----

    @Test
    fun snapshotPutsTheBodiesWhereTheReferenceSays() {
        val instant = Instant.parse("2026-12-18T21:00:00Z")
        val snapshot = Tonight.snapshot(rome, instant, romeZone)
        assertEquals(LocalDate.of(2026, 12, 18), snapshot.date)
        assertEquals(22, snapshot.time.hour)
        assertEquals(7, snapshot.planets.size)
        assertFalse("Sun is below the horizon at 22:00 in December", snapshot.sun.aboveHorizon)
        assertTrue("Moon is up at 22:00 on 18 December", snapshot.moon.aboveHorizon)
        val jupiter = snapshot.planets.first { it.body == SolarBody.JUPITER }
        assertTrue("Jupiter is low but up", jupiter.aboveHorizon)
        assertNear("Jupiter's altitude", 5.581, jupiter.horizontal.altitudeDeg, 0.15)
    }
}
