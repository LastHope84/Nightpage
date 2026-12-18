package com.example.nightpage.atlas

import com.example.nightpage.astro.Astro
import com.example.nightpage.astro.Equatorial
import com.example.nightpage.astro.Horizontal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import kotlin.math.atan
import kotlin.math.tan

class ProjectionTest {
    private val w = 1000.0
    private val h = 1400.0

    @Test
    fun centreProjectsToCentreAndUnprojectsBack() {
        val view = ChartView(raDeg = 80.0, decDeg = 20.0, fovDeg = 60.0)
        val p = ChartProjection.project(80.0, 20.0, view, w, h)
        assertNotNull(p)
        val point = p!!
        assertEquals(w / 2.0, point.x, 1e-6)
        assertEquals(h / 2.0, point.y, 1e-6)
        val eq = ChartProjection.unproject(point.x, point.y, view, w, h)
        assertEquals(80.0, eq.raDeg, 1e-6)
        assertEquals(20.0, eq.decDeg, 1e-6)
    }

    @Test
    fun higherRaIsToTheRightAndHigherDecIsUp() {
        val view = ChartView(raDeg = 80.0, decDeg = 20.0, fovDeg = 60.0)
        val east = ChartProjection.project(82.0, 20.0, view, w, h)!!
        val north = ChartProjection.project(80.0, 22.0, view, w, h)!!
        // East is to the right and north is up; a stereographic chart is
        // conformal, so off the exact centre the lines are gently curved.
        assertEquals(true, east.x > w / 2.0 + 10.0)
        assertEquals(true, north.y < h / 2.0 - 10.0)
        assertEquals(true, kotlin.math.abs(east.y - h / 2.0) < 20.0)
        assertEquals(true, kotlin.math.abs(north.x - w / 2.0) < 20.0)
    }

    @Test
    fun projectAndUnprojectRoundTrip() {
        val view = ChartView(raDeg = 250.0, decDeg = -15.0, fovDeg = 40.0)
        val ra = 253.5
        val dec = -12.25
        val p = ChartProjection.project(ra, dec, view, w, h)!!
        val eq = ChartProjection.unproject(p.x, p.y, view, w, h)
        assertEquals(ra, eq.raDeg, 1e-5)
        assertEquals(dec, eq.decDeg, 1e-5)
    }

    @Test
    fun projectionHandlesRaWrapAroundZero() {
        val view = ChartView(raDeg = 359.0, decDeg = 0.0, fovDeg = 30.0)
        val p = ChartProjection.project(1.0, 0.0, view, w, h)!!
        assertEquals(true, p.x > w / 2.0)
        val eq = ChartProjection.unproject(p.x, p.y, view, w, h)
        assertEquals(1.0, eq.raDeg, 1e-5)
    }

    @Test
    fun panMovesTheCentreByTheExpectedAngle() {
        val view = ChartView(raDeg = 100.0, decDeg = 0.0, fovDeg = 60.0)
        val dragged = ChartProjection.pan(view, dxPx = -100.0, dyPx = 0.0, widthPx = w, heightPx = h)
        val scale = (h / 2.0) / (2.0 * tan(kotlin.math.PI / 12.0)) // fov 60° / 4 = 15°
        val plane = 100.0 / scale
        val expected = 100.0 + Math.toDegrees(2.0 * atan(plane / 2.0))
        assertEquals(expected, dragged.raDeg, 1e-6)
        assertEquals(0.0, dragged.decDeg, 1e-6)
        assertEquals(60.0, dragged.fovDeg, 1e-9)
    }

    @Test
    fun panDownRaisesTheDeclination() {
        val view = ChartView(raDeg = 10.0, decDeg = 0.0, fovDeg = 40.0)
        // Dragging the sky down brings what was above the centre into the middle.
        val dragged = ChartProjection.pan(view, dxPx = 0.0, dyPx = 80.0, widthPx = w, heightPx = h)
        assertEquals(true, dragged.decDeg > 0.0)
        assertEquals(10.0, dragged.raDeg, 1e-6)
    }

    @Test
    fun zoomKeepsTheSkyUnderTheFocusFixed() {
        val view = ChartView(raDeg = 152.0, decDeg = 11.9, fovDeg = 60.0)
        val focusX = w * 0.75
        val focusY = h * 0.25
        val before = ChartProjection.unproject(focusX, focusY, view, w, h)
        val zoomed = ChartProjection.zoom(view, factor = 2.0, focusX = focusX, focusY = focusY, widthPx = w, heightPx = h)
        val after = ChartProjection.unproject(focusX, focusY, zoomed, w, h)
        assertEquals(30.0, zoomed.fovDeg, 1e-9)
        assertEquals(before.raDeg, after.raDeg, 0.001)
        assertEquals(before.decDeg, after.decDeg, 0.001)

        val zoomedAgain = ChartProjection.zoom(zoomed, factor = 3.0, focusX = focusX, focusY = focusY, widthPx = w, heightPx = h)
        val afterAgain = ChartProjection.unproject(focusX, focusY, zoomedAgain, w, h)
        assertEquals(before.raDeg, afterAgain.raDeg, 0.001)
        assertEquals(before.decDeg, afterAgain.decDeg, 0.001)
    }

    @Test
    fun zoomIsClampedToItsRange() {
        val view = ChartView(raDeg = 0.0, decDeg = 0.0, fovDeg = 60.0)
        val deep = ChartProjection.zoom(view, factor = 10_000.0, focusX = w / 2, focusY = h / 2, widthPx = w, heightPx = h)
        assertEquals(ChartView.MIN_FOV, deep.fovDeg, 1e-9)
        val wide = ChartProjection.zoom(deep, factor = 1e-6, focusX = w / 2, focusY = h / 2, widthPx = w, heightPx = h)
        assertEquals(ChartView.MAX_FOV, wide.fovDeg, 1e-9)
    }

    @Test
    fun raHalfWidthGrowsNearThePole() {
        val equator = ChartProjection.raHalfWidthDeg(ChartView(0.0, 0.0, 60.0), 0.6)
        val nearPole = ChartProjection.raHalfWidthDeg(ChartView(0.0, 80.0, 60.0), 0.6)
        assertEquals(true, nearPole > equator)
        assertEquals(true, equator > 0.0)
    }

    @Test
    fun horizonProjectionPutsNorthUpAndEastRight() {
        val radius = 100.0
        val north = HorizonProjection.project(Horizontal(0.0, 0.0), radius)
        assertEquals(0.0, north.x, 1e-9)
        assertEquals(-100.0, north.y, 1e-9)
        val east = HorizonProjection.project(Horizontal(0.0, 90.0), radius)
        assertEquals(100.0, east.x, 1e-9)
        assertEquals(0.0, east.y, 1e-9)
        val zenith = HorizonProjection.project(Horizontal(90.0, 123.0), radius)
        assertEquals(0.0, zenith.x, 1e-9)
        assertEquals(0.0, zenith.y, 1e-9)
    }

    @Test
    fun horizonProjectionRoundTrips() {
        val radius = 200.0
        val original = Horizontal(35.0, 123.0)
        val p = HorizonProjection.project(original, radius)
        val back = HorizonProjection.unproject(p.x, p.y, radius)
        assertEquals(original.altitudeDeg, back.altitudeDeg, 1e-6)
        assertEquals(original.azimuthDeg, back.azimuthDeg, 1e-6)
    }

    @Test
    fun precessionMatchesPyEphemForRegulusIn2026() {
        // Regulus J2000 152.0929611°, +11.96720709°; PyEphem's of-date position
        // at 2026-12-18 00:00 UTC is 152.4584654°, +11.8333571°.
        val jd = 2461392.5
        val date = Precession.fromJ2000(Equatorial(152.0929611, 11.96720709), jd)
        assertEquals(152.4584654, date.raDeg, 0.02)
        assertEquals(11.8333571, date.decDeg, 0.02)
        val back = Precession.toJ2000(date, jd)
        assertEquals(152.0929611, back.raDeg, 0.001)
        assertEquals(11.96720709, back.decDeg, 0.001)
    }

    @Test
    fun horizontalTransformIsTheInverseOfAstroToHorizontal() {
        val jd = 2461392.5
        val lat = 41.9028
        val lon = 12.4964
        val eq = Equatorial(120.0, 25.0)
        val horizontal = Astro.toHorizontal(eq, jd, lat, lon)
        val back = SkyTransform.horizontalToEquatorial(horizontal, jd, lat, lon)
        assertEquals(eq.raDeg, back.raDeg, 1e-6)
        assertEquals(eq.decDeg, back.decDeg, 1e-6)
        val j2000 = SkyTransform.horizontalToJ2000(horizontal, jd, lat, lon)
        val date = Precession.fromJ2000(j2000, jd)
        assertEquals(eq.raDeg, date.raDeg, 0.01)
        assertEquals(eq.decDeg, date.decDeg, 0.01)
    }
}

class HorizonSkyProjectionTest {
    private val w = 1000.0
    private val h = 1800.0

    @Test
    fun defaultViewLooksAtTheZenithWithNorthUpAndEastLeft() {
        val view = HorizonView.default()
        assertEquals(90.0, HorizonSkyProjection.center(view).altitudeDeg, 1e-9)
        val zenith = HorizonSkyProjection.project(0.0, 90.0, view, w, h)!!
        assertEquals(w / 2.0, zenith.x, 1e-6)
        assertEquals(h / 2.0, zenith.y, 1e-6)

        val north = HorizonSkyProjection.project(0.0, 0.0, view, w, h)!!
        assertEquals(w / 2.0, north.x, 0.05)
        assertEquals(true, north.y < h / 2.0 - 300.0)
        val east = HorizonSkyProjection.project(90.0, 0.0, view, w, h)!!
        assertEquals(true, east.x < w / 2.0 - 300.0)
        assertEquals(h / 2.0, east.y, 0.05)

        // Every horizon point is the same distance from the centre: a circle.
        val expectedRadius = 2.0 * HorizonSkyProjection.scale(HorizonView.DEFAULT_FOV, w, h)
        for (az in listOf(0.0, 45.0, 90.0, 180.0, 270.0)) {
            val p = HorizonSkyProjection.project(az, 0.0, view, w, h)!!
            val r = kotlin.math.hypot(p.x - w / 2.0, p.y - h / 2.0)
            assertEquals(expectedRadius, r, 0.05)
        }
    }

    @Test
    fun projectAndUnprojectRoundTripOnTheHorizonSphere() {
        val view = HorizonSkyProjection.pan(
            HorizonView.default(), 120.0, -80.0, w, h, anchorX = 400.0, anchorY = 1200.0
        )
        val az = 137.0
        val alt = -22.0
        val p = HorizonSkyProjection.project(az, alt, view, w, h)!!
        val back = HorizonSkyProjection.unproject(p.x, p.y, view, w, h)
        assertEquals(az, back.azimuthDeg, 1e-4)
        assertEquals(alt, back.altitudeDeg, 1e-4)
    }

    @Test
    fun panKeepsTheGrabbedSkyUnderTheFinger() {
        val view = HorizonView.default()
        val anchorX = 300.0
        val anchorY = 1100.0
        val grabbed = HorizonSkyProjection.unproject(anchorX, anchorY, view, w, h)
        val panned = HorizonSkyProjection.pan(view, 60.0, 40.0, w, h, anchorX, anchorY)
        val after = HorizonSkyProjection.project(
            grabbed.azimuthDeg, grabbed.altitudeDeg, panned, w, h
        )!!
        assertEquals(anchorX + 60.0, after.x, 0.01)
        assertEquals(anchorY + 40.0, after.y, 0.01)
        // A large drag from a corner works too: the anchored rotation is exact.
        val corner = HorizonSkyProjection.unproject(100.0, 1600.0, view, w, h)
        val big = HorizonSkyProjection.pan(view, -180.0, 90.0, w, h, 100.0, 1600.0)
        val bigAfter = HorizonSkyProjection.project(
            corner.azimuthDeg, corner.altitudeDeg, big, w, h
        )!!
        assertEquals(100.0 - 180.0, bigAfter.x, 0.01)
        assertEquals(1600.0 + 90.0, bigAfter.y, 0.01)
    }

    @Test
    fun zoomKeepsTheSkyUnderTheFocusFixed() {
        val view = HorizonView.default()
        val focusX = 750.0
        val focusY = 450.0
        val before = HorizonSkyProjection.unproject(focusX, focusY, view, w, h)
        val zoomed = HorizonSkyProjection.zoom(view, 2.0, focusX, focusY, w, h)
        assertEquals(HorizonView.DEFAULT_FOV / 2.0, zoomed.fovDeg, 1e-9)
        val after = HorizonSkyProjection.project(
            before.azimuthDeg, before.altitudeDeg, zoomed, w, h
        )!!
        assertEquals(focusX, after.x, 0.01)
        assertEquals(focusY, after.y, 0.01)
    }

    @Test
    fun zoomIsClampedAndTheFrameStaysOrthonormal() {
        val view = HorizonView.default()
        val deep = HorizonSkyProjection.zoom(view, 10_000.0, w / 2, h / 2, w, h)
        assertEquals(HorizonView.MIN_FOV, deep.fovDeg, 1e-9)
        val wide = HorizonSkyProjection.zoom(deep, 1e-6, w / 2, h / 2, w, h)
        assertEquals(HorizonView.MAX_FOV, wide.fovDeg, 1e-9)

        val panned = HorizonSkyProjection.pan(view, 250.0, -170.0, w, h, 200.0, 300.0)
        val right = doubleArrayOf(panned.rightX, panned.rightY, panned.rightZ)
        val up = doubleArrayOf(panned.upX, panned.upY, panned.upZ)
        val rightLen = kotlin.math.sqrt(right[0] * right[0] + right[1] * right[1] + right[2] * right[2])
        val upLen = kotlin.math.sqrt(up[0] * up[0] + up[1] * up[1] + up[2] * up[2])
        val dot = right[0] * up[0] + right[1] * up[1] + right[2] * up[2]
        assertEquals(1.0, rightLen, 1e-9)
        assertEquals(1.0, upLen, 1e-9)
        assertEquals(0.0, dot, 1e-9)
    }
}
