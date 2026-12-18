package com.example.nightpage.atlas

import org.junit.Assert.assertEquals
import org.junit.Test

class MilkyWayTest {
    private val map = MilkyWayMap(
        cols = 4,
        rows = 2,
        values = floatArrayOf(0f, 1f, 0f, 1f, 0f, 1f, 0f, 1f)
    )

    @Test
    fun emptyMapIsDark() {
        assertEquals(0f, MilkyWayMap.EMPTY.luminance(120.0, -20.0), 1e-6f)
    }

    @Test
    fun bilinearLookupInterpolatesBetweenCellCentres() {
        // Cell centres sit at 45°, 135°, 225°, 315°.
        assertEquals(0.5f, map.luminance(0.0, 0.0), 1e-4f)
        assertEquals(0.5f, map.luminance(90.0, 0.0), 1e-4f)
    }

    @Test
    fun lookupWrapsAroundZeroRightAscension() {
        assertEquals(0.6111f, map.luminance(350.0, 0.0), 1e-3f)
        assertEquals(0.3889f, map.luminance(10.0, 0.0), 1e-3f)
        val beforeZero = map.luminance(359.999, 0.0)
        val afterZero = map.luminance(0.001, 0.0)
        assertEquals(beforeZero, afterZero, 1e-4f)
    }

    @Test
    fun lookupClampsAtThePoles() {
        assertEquals(map.luminance(45.0, 30.0), map.luminance(45.0, 90.0), 1e-4f)
        assertEquals(map.luminance(45.0, -30.0), map.luminance(45.0, -90.0), 1e-4f)
    }
}
