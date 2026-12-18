package com.example.nightpage.astro

import com.example.nightpage.atlas.Precession
import java.time.Instant
import java.time.ZoneId

/** One body's position for the atlas: of date and J2000, on the horizon and in numbers. */
data class BodyPosition(
    val body: SolarBody,
    val jd: Double,
    val equatorialDate: Equatorial,
    val equatorialJ2000: Equatorial,
    val horizontal: Horizontal,
    val distanceKm: Double,
    val phaseAngleDeg: Double?,
    val illumination: Double?,
    val elongationDeg: Double?
)

data class BodyDetail(
    val position: BodyPosition,
    val magnitude: Double?,
    val lightTimeSeconds: Double,
    val riseSet: RiseSet,
    val phaseName: String?
)

/** Positions and the "numbers" panel data for the Sun, Moon and planets. */
object Ephemeris {
    val BODIES: List<SolarBody> = listOf(
        SolarBody.SUN, SolarBody.MOON, SolarBody.MERCURY, SolarBody.VENUS, SolarBody.MARS,
        SolarBody.JUPITER, SolarBody.SATURN, SolarBody.URANUS, SolarBody.NEPTUNE
    )

    fun position(body: SolarBody, jd: Double, observer: Observer): BodyPosition {
        val equatorialDate = when (body) {
            SolarBody.SUN -> Astro.sun(jd)
            SolarBody.MOON -> Astro.moon(jd).equatorial
            else -> Astro.planet(body, jd)
        }
        val distanceKm = Astro.bodyDistanceKm(body, jd)
        val horizontal = if (body == SolarBody.MOON) {
            Astro.toHorizontal(
                equatorialDate, jd, observer.latitudeDeg, observer.longitudeDeg,
                Astro.moonParallaxRad(distanceKm)
            )
        } else {
            Astro.toHorizontal(equatorialDate, jd, observer.latitudeDeg, observer.longitudeDeg)
        }
        val phaseAngle = Astro.phaseAngleDeg(body, jd)
        val illumination = when (body) {
            SolarBody.SUN -> null
            SolarBody.MOON -> Astro.moonPhase(jd).illumination
            else -> Astro.planetIllumination(body, jd)
        }
        return BodyPosition(
            body = body,
            jd = jd,
            equatorialDate = equatorialDate,
            equatorialJ2000 = Precession.toJ2000(equatorialDate, jd),
            horizontal = horizontal,
            distanceKm = distanceKm,
            phaseAngleDeg = phaseAngle,
            illumination = illumination,
            elongationDeg = Astro.elongationDeg(body, jd)
        )
    }

    fun positions(jd: Double, observer: Observer): List<BodyPosition> =
        BODIES.map { position(it, jd, observer) }

    fun detail(body: SolarBody, observer: Observer, instant: Instant, zone: ZoneId): BodyDetail {
        val jd = Astro.julianDay(instant)
        val position = position(body, jd, observer)
        val date = instant.atZone(zone).toLocalDate()
        return BodyDetail(
            position = position,
            magnitude = Astro.magnitude(body, jd),
            lightTimeSeconds = Astro.lightTimeSeconds(body, jd),
            riseSet = Astro.riseSet(body, observer, date, zone),
            phaseName = if (body == SolarBody.MOON) Astro.moonPhase(jd).name else null
        )
    }
}
