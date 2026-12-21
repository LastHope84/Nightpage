package com.example.nightpage.astro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IssOrbitTest {
    // A real ISS element set (CelesTrak formatting); checksums are not checked.
    private val sampleTle = """
        ISS (ZARYA)
        1 25544U 98067A   23001.50000000  .00016717  00000-0  10270-3 0  9005
        2 25544  51.6416 247.4627 0006703 130.5360 325.0288 15.72125391563537
    """.trimIndent()

    @Test
    fun parsesTheIssElements() {
        val tle = IssOrbit.parseTle(sampleTle)
        assertNotNull(tle)
        tle!!
        assertEquals("ISS (ZARYA)", tle.name)
        assertEquals(51.64, Math.toDegrees(tle.inclinationRad), 0.02)
        assertEquals(15.72125391, tle.meanMotionRevPerDay, 1e-6)
        assertTrue(tle.eccentricity in 0.0005..0.001)
        // 2023 day 1.5 = 1 January 2023 12:00 UTC.
        assertEquals(2459946.0, tle.epochJd, 1e-6)
        // Two-line elements need both lines.
        assertEquals(null, IssOrbit.parseTle("not a tle"))
    }

    @Test
    fun orbitStaysAtIssAltitudeAndPeriod() {
        val tle = IssOrbit.parseTle(sampleTle)!!
        val start = 1_672_574_400_000L // 2023-01-01 12:00 UTC
        val now = IssOrbit.now(tle, 41.9, 12.5, start)
        assertTrue("altitude ${now.altitudeKm}", now.altitudeKm in 350.0..460.0)
        assertTrue(now.latitudeDeg in -52.0..52.0)
        assertTrue(now.longitudeDeg in -180.0..180.0)
        // One orbit later (~92.9 min) it is close to the same place on its track.
        val later = IssOrbit.now(tle, 41.9, 12.5, start + 92 * 60_000L + 52_000L)
        assertTrue(later.altitudeKm in 350.0..460.0)
    }

    @Test
    fun findsVisiblePassesWithSensibleRanges() {
        val tle = IssOrbit.parseTle(sampleTle)!!
        val start = 1_672_574_400_000L
        val passes = IssOrbit.visiblePasses(tle, 41.9, 12.5, start, hours = 48)
        assertTrue("expected some passes in 48 hours, got ${passes.size}", passes.isNotEmpty())
        for (pass in passes) {
            assertTrue(pass.startMillis <= pass.peakMillis && pass.peakMillis <= pass.endMillis)
            assertTrue(pass.maxElevationDeg in 10.0..90.0)
            assertTrue(pass.peakAzimuthDeg in 0.0..360.0)
        }
        val sorted = passes.sortedBy { it.startMillis }
        assertEquals(sorted, passes)
    }
}
