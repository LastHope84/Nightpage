package com.example.nightpage.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoreTest {
    private val catalog = LoreCatalog(
        constellations = mapOf("Ori" to "The hunter."),
        stars = listOf(StarLore("Sirius", "The brightest star.")),
        deepSky = listOf(DeepSkyLore("M 31", "The Andromeda Galaxy.")),
        asterisms = listOf(
            Asterism("orions-belt", "Orion's Belt", "Ori", 84.1, -1.2, 35.0, "Three stars in a row.")
        ),
        solar = listOf(SolarLore("Sun", "The star at the centre."))
    )

    private val sampleDeepSky = DeepSky(
        1, "NGC 224", "G", 10.68, 41.27, "And", 177.83, 69.66, 35.0, 4.29, 3.44,
        23.63, "Sb", 31, "Andromeda Galaxy", "", ""
    )

    @Test
    fun looksUpLoreByNormalisedNames() {
        assertEquals("The brightest star.", catalog.starText("Sirius"))
        assertEquals("The brightest star.", catalog.starText("  sirius "))
        assertNull(catalog.starText("Vega"))
        assertEquals("The star at the centre.", catalog.solarText("sun"))
        assertEquals("The hunter.", catalog.constellationText("Ori"))
        assertNull(catalog.constellationText("And"))
    }

    @Test
    fun looksUpDeepSkyLoreByMessierOrCatalogueName() {
        assertEquals("The Andromeda Galaxy.", catalog.deepSkyText(sampleDeepSky))
        assertNull(catalog.deepSkyText(sampleDeepSky.copy(messier = 32)))
        val byName = catalog.copy(
            deepSky = listOf(DeepSkyLore("NGC 224", "Named entry."))
        )
        assertEquals("Named entry.", byName.deepSkyText(sampleDeepSky.copy(messier = null)))
    }

    @Test
    fun keepsAsterismCoordinatesAndZoom() {
        val belt = catalog.asterisms.single()
        assertEquals("Ori", belt.con)
        assertEquals(84.1, belt.raDeg, 1e-9)
        assertEquals(-1.2, belt.decDeg, 1e-9)
        assertEquals(35.0, belt.fovDeg, 1e-9)
    }
}
