package com.example.nightpage.atlas

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.nightpage.astro.Equatorial
import com.example.nightpage.astro.SolarBody
import com.example.nightpage.astro.Astro
import com.example.nightpage.astro.Horizontal
import com.example.nightpage.catalog.CatalogText
import com.example.nightpage.catalog.DeepSky
import com.example.nightpage.catalog.DeepSkyGroup
import com.example.nightpage.catalog.Star
import com.example.nightpage.catalog.parseBayer

/** Something the atlas can have selected. */
sealed interface AtlasTarget {
    data class StarTarget(val id: Long) : AtlasTarget
    data class DeepSkyTarget(val id: Long) : AtlasTarget
    data class BodyTarget(val body: SolarBody) : AtlasTarget
}

/** A selected target with its J2000 position and loaded record, when needed. */
data class ResolvedTarget(
    val target: AtlasTarget,
    val raJ2000Deg: Double,
    val decJ2000Deg: Double,
    val star: Star? = null,
    val deepSky: DeepSky? = null,
    val body: SolarBody? = null
)

/** Colours shared by the atlas charts. The charts are night-sky panels in every theme. */
object AtlasColors {
    val Background = Color(0xFF050912)
    val BackgroundTop = Color(0xFF03060E)
    val BackgroundMid = Color(0xFF091428)
    val BackgroundBottom = Color(0xFF172741)
    val DayTop = Color(0xFF0B1D3A)
    val DayBottom = Color(0xFF1E4470)
    val TwilightTop = Color(0xFF06101F)
    val TwilightBottom = Color(0xFF23253F)
    val HorizonLine = Color(0xFF8FA6C8).copy(alpha = 0.65f)
    val BelowHorizon = Color(0xFF02040A).copy(alpha = 0.55f)
    val GridLine = Color(0xFF7E97BC).copy(alpha = 0.18f)
    val GridLabel = Color(0xFF9AA6BC)
    val ConstellationLine = Color(0xFF7FA4D8).copy(alpha = 0.55f)
    val ConstellationBoundary = Color(0xFF5F7DA6).copy(alpha = 0.35f)
    val ConstellationName = Color(0xFF9FB8DD)
    val StarLabel = Color(0xFFE9E4D8)
    val StarDefault = Color(0xFFF4F1EA)
    val DeepSkyLabel = Color(0xFFA9D8D2)
    val Galaxy = Color(0xFFE3B57E)
    val Cluster = Color(0xFFEADFA8)
    val Nebula = Color(0xFF8FD1C8)
    val Planetary = Color(0xFF9FD68F)
    val DeepSkyOther = Color(0xFFB9C4D8)
    val Ecliptic = Color(0xFFC9A06A).copy(alpha = 0.5f)
    val Selection = Color(0xFFF6F0E2)
    val MilkyWayCool = Color(0xFF9FB4DE)
    val MilkyWayWarm = Color(0xFFD8C7A8)
    val Sun = Color(0xFFFFD37A)
    val MoonLit = Color(0xFFF6F0E2)
    val MoonDark = Color(0xFF283349)

    private val starStops = listOf(
        -0.4 to Color(0xFF9BB0FF),
        0.0 to Color(0xFFAABFFF),
        0.4 to Color(0xFFF8F7FF),
        0.8 to Color(0xFFFFF4EA),
        1.2 to Color(0xFFFFD2A1),
        1.6 to Color(0xFFFFCC6F),
        2.0 to Color(0xFFFFB46B)
    )

    /** A star's tint from its B−V colour index. */
    fun starColor(ci: Double?): Color {
        if (ci == null || ci.isNaN()) return StarDefault
        if (ci <= starStops.first().first) return starStops.first().second
        if (ci >= starStops.last().first) return starStops.last().second
        for (i in 0 until starStops.size - 1) {
            val (aIndex, aColor) = starStops[i]
            val (bIndex, bColor) = starStops[i + 1]
            if (ci in aIndex..bIndex) {
                val t = ((ci - aIndex) / (bIndex - aIndex)).toFloat()
                return lerp(aColor, bColor, t)
            }
        }
        return StarDefault
    }

    fun deepSkyColor(type: String): Color = when (DeepSkyGroup.of(type)) {
        DeepSkyGroup.GALAXIES -> Galaxy
        DeepSkyGroup.CLUSTERS -> Cluster
        DeepSkyGroup.NEBULAE -> Nebula
        DeepSkyGroup.PLANETARY -> Planetary
        DeepSkyGroup.OTHER -> DeepSkyOther
    }

    fun bodyColor(body: SolarBody): Color = when (body) {
        SolarBody.SUN -> Sun
        SolarBody.MOON -> MoonLit
        SolarBody.MERCURY -> Color(0xFFBFC4CC)
        SolarBody.VENUS -> Color(0xFFFFF0C2)
        SolarBody.MARS -> Color(0xFFE8835A)
        SolarBody.JUPITER -> Color(0xFFE6C68C)
        SolarBody.SATURN -> Color(0xFFE2CE90)
        SolarBody.URANUS -> Color(0xFFA9DCE0)
        SolarBody.NEPTUNE -> Color(0xFF8BAEEA)
    }
}

/** The label a star should carry, according to the layers switched on. */
fun starLabelFor(star: Star, layers: AtlasLayers): String? {
    if (layers.starNames && star.name.isNotBlank()) return star.name
    if (layers.bayerLabels) {
        parseBayer(star.bayer)?.let { bayer ->
            return listOf(bayer.symbol, star.con).filter { it.isNotBlank() }.joinToString(" ")
        }
    }
    if (layers.flamsteedLabels && star.flam != null) {
        return listOf(star.flam.toString(), star.con).filter { it.isNotBlank() }.joinToString(" ")
    }
    return null
}

fun deepSkyVisible(
    deepSky: DeepSky,
    layers: AtlasLayers,
    magLimit: Double = layers.deepSkyMagLimit.toDouble()
): Boolean {
    if (!layers.deepSky) return false
    if (DeepSkyGroup.of(deepSky.type) !in layers.deepSkyGroups) return false
    val mag = CatalogText.deepSkyBestMagnitude(deepSky) ?: return true
    return mag <= magLimit
}

fun bodyVisible(body: SolarBody, layers: AtlasLayers): Boolean =
    if (body == SolarBody.MOON) layers.moon else layers.planets

/**
 * How strong a soft "sky glow" a deep-sky object gets: only the brighter,
 * larger objects, strongest for the brightest, so the sky gains a few faint
 * smudges without every faint galaxy turning into a blob.
 */
fun deepSkyGlowAlpha(deepSky: DeepSky): Float? {
    val mag = CatalogText.deepSkyBestMagnitude(deepSky) ?: return null
    val size = deepSky.majorArcmin ?: return null
    if (size < 1.5 || mag > 9.5) return null
    val brightness = ((9.5 - mag) / 7.5).coerceIn(0.0, 1.0).toFloat()
    return 0.10f + 0.22f * brightness
}

/** Horizontal coordinates said simply, e.g. "41° S" or "12° NE". */
fun horizontalDirection(azimuthDeg: Double): String {
    val directions = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val index = ((((azimuthDeg + 22.5) % 360.0) / 45.0).toInt()) % directions.size
    return directions[index]
}

/** Inverse horizon transform: a direction in the sky → horizontal coordinates. */
fun horizontalOf(equatorial: Equatorial, jd: Double, latitudeDeg: Double, longitudeDeg: Double): Horizontal =
    Astro.toHorizontal(equatorial, jd, latitudeDeg, longitudeDeg)
