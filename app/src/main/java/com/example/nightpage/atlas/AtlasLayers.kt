package com.example.nightpage.atlas

import android.content.Context
import com.example.nightpage.catalog.DeepSkyGroup

/** Everything the atlas can switch on or off, remembered between launches. */
data class AtlasLayers(
    val milkyWay: Boolean = true,
    val deepSkyGlow: Boolean = true,
    val constellationLines: Boolean = true,
    val constellationArt: Boolean = true,
    val constellationNames: Boolean = true,
    val constellationBounds: Boolean = false,
    val starNames: Boolean = true,
    val bayerLabels: Boolean = false,
    val flamsteedLabels: Boolean = false,
    val planets: Boolean = true,
    val moon: Boolean = true,
    val ecliptic: Boolean = true,
    val deepSky: Boolean = true,
    val deepSkyGroups: Set<DeepSkyGroup> = DeepSkyGroup.entries.toSet(),
    val altAzGrid: Boolean = false,
    val equatorialGrid: Boolean = false,
    val cardinals: Boolean = true,
    val starMagLimit: Float = 6.5f,
    val deepSkyMagLimit: Float = 11.5f
) {
    companion object {
        const val STAR_MAG_MIN = 4.0f
        const val STAR_MAG_MAX = 9.0f
        const val DEEP_SKY_MAG_MIN = 7.0f
        const val DEEP_SKY_MAG_MAX = 14.0f

        /** The horizon dome packs the whole sky into a phone screen, so it
         *  draws fewer stars and only the curated deep-sky highlights. */
        const val HORIZON_STAR_MAG = 4.6
        const val HORIZON_DEEP_SKY_MAG = 8.0
    }
}

/**
 * A chart shows fewer stars when the whole sky is on screen and more as you
 * zoom in, so the configured magnitude limit is a ceiling rather than a
 * constant crowd of faint points.
 */
fun effectiveStarMagLimit(configured: Float, fovDeg: Double): Double = when {
    fovDeg > 100.0 -> minOf(configured.toDouble(), 4.2)
    fovDeg > 60.0 -> minOf(configured.toDouble(), 4.8)
    fovDeg > 35.0 -> minOf(configured.toDouble(), 5.4)
    fovDeg > 18.0 -> minOf(configured.toDouble(), 6.0)
    else -> configured.toDouble()
}

/** The same idea for deep sky: only brighter objects at wide fields. */
fun effectiveDeepSkyMagLimit(configured: Float, fovDeg: Double): Double = when {
    fovDeg > 100.0 -> minOf(configured.toDouble(), 8.0)
    fovDeg > 60.0 -> minOf(configured.toDouble(), 9.0)
    fovDeg > 35.0 -> minOf(configured.toDouble(), 10.0)
    fovDeg > 18.0 -> minOf(configured.toDouble(), 10.8)
    else -> configured.toDouble()
}

object AtlasLayersStore {
    private const val PREFS = "nightpage_prefs"
    private const val KEY_MILKY_WAY = "atlas_milky_way"
    private const val KEY_DEEP_SKY_GLOW = "atlas_deep_sky_glow"
    private const val KEY_LINES = "atlas_constellation_lines"
    private const val KEY_ART = "atlas_constellation_art"
    private const val KEY_NAMES = "atlas_constellation_names"
    private const val KEY_BOUNDS = "atlas_constellation_bounds"
    private const val KEY_STAR_NAMES = "atlas_star_names"
    private const val KEY_BAYER = "atlas_bayer_labels"
    private const val KEY_FLAMSTEED = "atlas_flamsteed_labels"
    private const val KEY_PLANETS = "atlas_planets"
    private const val KEY_MOON = "atlas_moon"
    private const val KEY_ECLIPTIC = "atlas_ecliptic"
    private const val KEY_DEEP_SKY = "atlas_deep_sky"
    private const val KEY_DEEP_SKY_GROUPS = "atlas_deep_sky_groups"
    private const val KEY_ALT_AZ_GRID = "atlas_alt_az_grid"
    private const val KEY_EQUATORIAL_GRID = "atlas_equatorial_grid"
    private const val KEY_CARDINALS = "atlas_cardinals"
    private const val KEY_STAR_MAG = "atlas_star_mag_limit"
    private const val KEY_DEEP_SKY_MAG = "atlas_deep_sky_mag_limit"

    private val defaults = AtlasLayers()

    fun load(context: Context): AtlasLayers {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val groups = prefs.getString(KEY_DEEP_SKY_GROUPS, null)
            ?.split(",")
            ?.mapNotNull { name -> runCatching { DeepSkyGroup.valueOf(name) }.getOrNull() }
            ?.toSet()
            ?: defaults.deepSkyGroups
        return AtlasLayers(
            milkyWay = prefs.getBoolean(KEY_MILKY_WAY, defaults.milkyWay),
            deepSkyGlow = prefs.getBoolean(KEY_DEEP_SKY_GLOW, defaults.deepSkyGlow),
            constellationLines = prefs.getBoolean(KEY_LINES, defaults.constellationLines),
            constellationArt = prefs.getBoolean(KEY_ART, defaults.constellationArt),
            constellationNames = prefs.getBoolean(KEY_NAMES, defaults.constellationNames),
            constellationBounds = prefs.getBoolean(KEY_BOUNDS, defaults.constellationBounds),
            starNames = prefs.getBoolean(KEY_STAR_NAMES, defaults.starNames),
            bayerLabels = prefs.getBoolean(KEY_BAYER, defaults.bayerLabels),
            flamsteedLabels = prefs.getBoolean(KEY_FLAMSTEED, defaults.flamsteedLabels),
            planets = prefs.getBoolean(KEY_PLANETS, defaults.planets),
            moon = prefs.getBoolean(KEY_MOON, defaults.moon),
            ecliptic = prefs.getBoolean(KEY_ECLIPTIC, defaults.ecliptic),
            deepSky = prefs.getBoolean(KEY_DEEP_SKY, defaults.deepSky),
            deepSkyGroups = groups,
            altAzGrid = prefs.getBoolean(KEY_ALT_AZ_GRID, defaults.altAzGrid),
            equatorialGrid = prefs.getBoolean(KEY_EQUATORIAL_GRID, defaults.equatorialGrid),
            cardinals = prefs.getBoolean(KEY_CARDINALS, defaults.cardinals),
            starMagLimit = prefs.getFloat(KEY_STAR_MAG, defaults.starMagLimit)
                .coerceIn(AtlasLayers.STAR_MAG_MIN, AtlasLayers.STAR_MAG_MAX),
            deepSkyMagLimit = prefs.getFloat(KEY_DEEP_SKY_MAG, defaults.deepSkyMagLimit)
                .coerceIn(AtlasLayers.DEEP_SKY_MAG_MIN, AtlasLayers.DEEP_SKY_MAG_MAX)
        )
    }

    fun save(context: Context, layers: AtlasLayers) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_MILKY_WAY, layers.milkyWay)
            .putBoolean(KEY_DEEP_SKY_GLOW, layers.deepSkyGlow)
            .putBoolean(KEY_LINES, layers.constellationLines)
            .putBoolean(KEY_ART, layers.constellationArt)
            .putBoolean(KEY_NAMES, layers.constellationNames)
            .putBoolean(KEY_BOUNDS, layers.constellationBounds)
            .putBoolean(KEY_STAR_NAMES, layers.starNames)
            .putBoolean(KEY_BAYER, layers.bayerLabels)
            .putBoolean(KEY_FLAMSTEED, layers.flamsteedLabels)
            .putBoolean(KEY_PLANETS, layers.planets)
            .putBoolean(KEY_MOON, layers.moon)
            .putBoolean(KEY_ECLIPTIC, layers.ecliptic)
            .putBoolean(KEY_DEEP_SKY, layers.deepSky)
            .putString(KEY_DEEP_SKY_GROUPS, layers.deepSkyGroups.joinToString(",") { it.name })
            .putBoolean(KEY_ALT_AZ_GRID, layers.altAzGrid)
            .putBoolean(KEY_EQUATORIAL_GRID, layers.equatorialGrid)
            .putBoolean(KEY_CARDINALS, layers.cardinals)
            .putFloat(KEY_STAR_MAG, layers.starMagLimit)
            .putFloat(KEY_DEEP_SKY_MAG, layers.deepSkyMagLimit)
            .apply()
    }
}

/**
 * How visible the constellation artwork is at a given field of view: hidden
 * on the whole-sky views, fading in as you zoom into a constellation.
 */
fun constellationArtAlpha(fovDeg: Float): Float = when {
    fovDeg >= 85f -> 0f
    fovDeg <= 55f -> 0.62f
    else -> 0.62f * (85f - fovDeg) / 30f
}
