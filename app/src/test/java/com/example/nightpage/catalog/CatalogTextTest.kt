package com.example.nightpage.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTextTest {
    @Test
    fun parsesBayerCodes() {
        val alpha = parseBayer("Alp")!!
        assertEquals("α", alpha.symbol)
        assertEquals("Alpha", alpha.greekName)
        assertNull(parseBayer(""))

        val alphaOne = parseBayer("Alp-1")!!
        assertEquals("α¹", alphaOne.symbol)
        assertEquals("Alpha 1", alphaOne.greekName)
        assertNull(parseBayer("NotAGreekCode"))
    }

    @Test
    fun formatsRaAndDec() {
        // M31: RA 00h 42m 44s, Dec +41° 16′ 09″.
        assertEquals("00h 42m 44s", CatalogText.formatRa(10.6847916667))
        assertEquals("+41° 16′ 09″", CatalogText.formatDec(41.2690555556))
        assertEquals("00h 00m 00s", CatalogText.formatRa(0.0))
        assertEquals("−33° 30′ 00″", CatalogText.formatDec(-33.5))
        assertEquals("00h 43m", CatalogText.formatRaShort(10.6847916667))
        assertEquals("+41° 16′", CatalogText.formatDecShort(41.2690555556))
    }

    @Test
    fun formatsDistances() {
        assertEquals("3.3 ly · 1.0 pc", CatalogText.formatDistance(1.0))
        assertEquals("433 ly · 133 pc", CatalogText.formatDistance(132.626))
        assertNull(CatalogText.formatDistance(null))
        assertNull(CatalogText.formatDistance(100_000.0))
    }

    @Test
    fun formatsMagnitudesAndSizes() {
        assertEquals("1.97", CatalogText.formatMagnitude(1.97))
        assertEquals("178′ × 70′", CatalogText.formatSize(177.83, 69.66))
        assertEquals("5.0′", CatalogText.formatSize(5.0, 0.0))
        assertNull(CatalogText.formatSize(null, null))
    }

    @Test
    fun labelsMessierCatalogueRows() {
        val m31 = DeepSky(
            1, "NGC 224", "G", 10.68, 41.27, "And", 177.83, 69.66, 35.0, 4.29, 3.44,
            23.63, "Sb", 31, "Andromeda Galaxy", "", ""
        )
        assertEquals("M 31 · Andromeda Galaxy", CatalogText.messierTitle(m31))
        assertEquals("M 31 · NGC 224", CatalogText.messierTitle(m31.copy(common = "")))
        assertEquals(
            "Galaxy · Andromeda · mag 3.44 · 178′ × 70′ · up 61° NE",
            CatalogText.messierMeta(m31, "Andromeda", "up 61° NE")
        )
        val m40 = m31.copy(
            id = 2, name = "Winnecke 4", type = "**", messier = 40,
            common = "Winnecke 4", vMag = 8.4, majorArcmin = 0.85, minorArcmin = null
        )
        assertEquals("Double star", CatalogText.deepSkyTypeLabel("**"))
        assertEquals("M 40 · Winnecke 4", CatalogText.messierTitle(m40))
        val m40Meta = CatalogText.messierMeta(m40, "Ursa Major", null)
        assertTrue(m40Meta.startsWith("Double star · Ursa Major · mag 8.40 · 0."))
        assertTrue(!m40Meta.contains("below"))
    }

    @Test
    fun normalisesSearchQueries() {
        assertEquals("m31", CatalogText.normalizeSearch("M 31"))
        assertEquals("bootes", CatalogText.normalizeSearch("Boötes"))
        assertEquals("ngc224", CatalogText.normalizeSearch("NGC-224"))
        assertEquals("andromedagalaxy", CatalogText.normalizeSearch("Andromeda Galaxy"))
        assertEquals("αand", CatalogText.normalizeSearch("α And"))
        assertEquals("alphaandromedae", CatalogText.normalizeSearch("Alpha Andromedae"))
    }

    @Test
    fun labelsStarsAndDeepSky() {
        val named = Star(
            1, 37.95, 89.26, 1.97, "Polaris", "Alp", 1, "UMi", "F7", 0.636, 132.6,
            11767, 8890, 424, 44.22, -11.74, ""
        )
        assertEquals("Polaris", CatalogText.starTitle(named))
        assertEquals("α UMi", CatalogText.starDesignationShort(named))

        val bayerOnly = named.copy(name = "", bayer = "Alp-1", con = "Cap")
        assertEquals("α¹ Cap", CatalogText.starTitle(bayerOnly))

        val flamOnly = named.copy(name = "", bayer = "", flam = 61, con = "Cyg")
        assertEquals("61 Cyg", CatalogText.starTitle(flamOnly))

        val catalogueOnly = named.copy(name = "", bayer = "", flam = null, con = "Cyg")
        assertEquals("HIP 11767", CatalogText.starTitle(catalogueOnly))

        val m31 = DeepSky(
            1, "NGC 224", "G", 10.68, 41.27, "And", 177.83, 69.66, 35.0, 4.29, 3.44,
            23.63, "Sb", 31, "Andromeda Galaxy", "", ""
        )
        assertEquals("Andromeda Galaxy", CatalogText.deepSkyTitle(m31))
        assertEquals("Andromeda Galaxy", CatalogText.deepSkyChartLabel(m31))
        assertEquals("M 31 · NGC 224", CatalogText.deepSkyCatalogueLine(m31))
        assertEquals("Galaxy", CatalogText.deepSkyTypeLabel(m31.type))
        assertEquals(DeepSkyGroup.GALAXIES, DeepSkyGroup.of(m31.type))
        assertEquals(DeepSkyGroup.PLANETARY, DeepSkyGroup.of("PN"))
        assertEquals(DeepSkyGroup.NEBULAE, DeepSkyGroup.of("HII"))
        assertEquals(DeepSkyGroup.CLUSTERS, DeepSkyGroup.of("OCl"))
        assertEquals(DeepSkyGroup.OTHER, DeepSkyGroup.of("SomethingNew"))

        val unnamed = m31.copy(common = "", messier = 31)
        assertEquals("M 31", CatalogText.deepSkyChartLabel(unnamed))
        assertTrue(CatalogText.formatProperMotion(44.22, -11.74)!!.contains("0.05″/yr total"))
    }
}
