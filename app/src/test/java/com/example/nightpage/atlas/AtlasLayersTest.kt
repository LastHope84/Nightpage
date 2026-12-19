package com.example.nightpage.atlas

import org.junit.Assert.assertEquals
import org.junit.Test

class AtlasLayersTest {
    @Test
    fun wideFieldsShowFewerStars() {
        assertEquals(4.2, effectiveStarMagLimit(9.0f, 120.0), 1e-6)
        assertEquals(4.8, effectiveStarMagLimit(9.0f, 80.0), 1e-6)
        assertEquals(5.4, effectiveStarMagLimit(9.0f, 45.0), 1e-6)
        assertEquals(6.0, effectiveStarMagLimit(9.0f, 25.0), 1e-6)
        assertEquals(9.0, effectiveStarMagLimit(9.0f, 10.0), 1e-6)
    }

    @Test
    fun aLowerConfiguredLimitStillWins() {
        assertEquals(4.0, effectiveStarMagLimit(4.0f, 120.0), 1e-6)
        assertEquals(7.0, effectiveDeepSkyMagLimit(7.0f, 120.0), 1e-6)
    }

    @Test
    fun constellationArtFadesInWhenZooming() {
        assertEquals(0f, constellationArtAlpha(90f), 1e-6f)
        assertEquals(0f, constellationArtAlpha(85f), 1e-6f)
        assertEquals(0.62f, constellationArtAlpha(55f), 1e-6f)
        assertEquals(0.62f, constellationArtAlpha(20f), 1e-6f)
        assertEquals(0.31f, constellationArtAlpha(70f), 0.001f)
    }

    @Test
    fun wideFieldsShowFewerDeepSkyObjects() {
        assertEquals(8.0, effectiveDeepSkyMagLimit(14.0f, 120.0), 1e-6)
        assertEquals(9.0, effectiveDeepSkyMagLimit(14.0f, 80.0), 1e-6)
        assertEquals(10.0, effectiveDeepSkyMagLimit(14.0f, 45.0), 1e-6)
        assertEquals(10.8, effectiveDeepSkyMagLimit(14.0f, 25.0), 1e-6)
        assertEquals(14.0, effectiveDeepSkyMagLimit(14.0f, 10.0), 1e-6)
    }
}
