package com.example.nightpage.astro

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Where one body is right now, and when it rises and sets on the local day. */
data class BodyNow(
    val body: SolarBody,
    val horizontal: Horizontal,
    val riseSet: RiseSet
) {
    val aboveHorizon: Boolean get() = horizontal.altitudeDeg > 0.0
}

data class SunTimes(
    val rise: LocalTime?,
    val set: LocalTime?,
    val astronomicalDawn: LocalTime?,
    val astronomicalDusk: LocalTime?
)

/** Everything the Tonight screen needs, computed on the device for one instant. */
data class TonightSnapshot(
    val observer: Observer,
    val date: LocalDate,
    val time: LocalTime,
    val zone: ZoneId,
    val sun: BodyNow,
    val moon: BodyNow,
    val moonPhase: MoonPhase,
    val planets: List<BodyNow>,
    val sunTimes: SunTimes
)

object Tonight {
    private val PLANETS = listOf(
        SolarBody.MERCURY, SolarBody.VENUS, SolarBody.MARS, SolarBody.JUPITER,
        SolarBody.SATURN, SolarBody.URANUS, SolarBody.NEPTUNE
    )

    fun snapshot(observer: Observer, instant: Instant, zone: ZoneId): TonightSnapshot {
        val jd = Astro.julianDay(instant)
        val local = instant.atZone(zone)
        val date = local.toLocalDate()

        fun bodyNow(body: SolarBody): BodyNow {
            val horizontal = when (body) {
                SolarBody.MOON -> {
                    val moon = Astro.moon(jd)
                    Astro.toHorizontal(
                        moon.equatorial, jd, observer.latitudeDeg, observer.longitudeDeg,
                        Astro.moonParallaxRad(moon.distanceKm)
                    )
                }
                else -> Astro.toHorizontal(
                    Astro.equatorialFor(body, jd), jd, observer.latitudeDeg, observer.longitudeDeg
                )
            }
            return BodyNow(body, horizontal, Astro.riseSet(body, observer, date, zone))
        }

        val sun = bodyNow(SolarBody.SUN)
        val moon = bodyNow(SolarBody.MOON)
        val twilight = Astro.astronomicalTwilight(observer, date, zone)
        return TonightSnapshot(
            observer = observer,
            date = date,
            time = local.toLocalTime(),
            zone = zone,
            sun = sun,
            moon = moon,
            moonPhase = Astro.moonPhase(jd),
            planets = PLANETS.map { bodyNow(it) },
            sunTimes = SunTimes(
                rise = sun.riseSet.rise,
                set = sun.riseSet.set,
                astronomicalDawn = twilight.rise,
                astronomicalDusk = twilight.set
            )
        )
    }
}
