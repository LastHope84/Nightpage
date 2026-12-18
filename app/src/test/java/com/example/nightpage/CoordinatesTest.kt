package com.example.nightpage

import com.example.nightpage.astro.Observer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoordinatesTest {
    @Test
    fun parsesDecimalCoordinates() {
        val parsed = Coordinates.parse("Home", "45.4642", "9.1900")
        assertEquals(Observer("Home", 45.4642, 9.1900), parsed)
    }

    @Test
    fun acceptsACommaAsTheDecimalMark() {
        val parsed = Coordinates.parse("  ", "41,9028", "12,4964")
        assertEquals(Observer("Custom", 41.9028, 12.4964), parsed)
    }

    @Test
    fun acceptsNegativeAndBoundaryValues() {
        assertEquals(Observer("South", -33.9, -70.7), Coordinates.parse("South", "-33.9", "-70.7"))
        assertEquals(Observer("Edge", 90.0, 180.0), Coordinates.parse("Edge", "90", "180"))
    }

    @Test
    fun rejectsValuesOutsideTheEarth() {
        assertNull(Coordinates.parse("Bad", "91", "0"))
        assertNull(Coordinates.parse("Bad", "0", "-181"))
        assertNull(Coordinates.parse("Bad", "not a number", "0"))
        assertNull(Coordinates.parse("Bad", "", ""))
    }

    @Test
    fun formatsCoordinatesForTheChip() {
        assertEquals("41.90° N, 12.50° E", Coordinates.format(41.9028, 12.4964))
        assertEquals("33.90° S, 70.70° W", Coordinates.format(-33.9, -70.7))
    }
}
