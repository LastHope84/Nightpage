package com.example.nightpage.catalog

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

/** One star from the bundled HYG catalogue (J2000 coordinates). */
data class Star(
    val id: Long,
    val raDeg: Double,
    val decDeg: Double,
    val mag: Double,
    val name: String,
    val bayer: String,
    val flam: Int?,
    val con: String,
    val spec: String,
    val ci: Double?,
    val distPc: Double?,
    val hip: Int?,
    val hd: Int?,
    val hr: Int?,
    val pmRa: Double?,
    val pmDec: Double?,
    val variable: String
)

/** One deep-sky object from the bundled OpenNGC catalogue (J2000 coordinates). */
data class DeepSky(
    val id: Long,
    val name: String,
    val type: String,
    val raDeg: Double,
    val decDeg: Double,
    val con: String,
    val majorArcmin: Double?,
    val minorArcmin: Double?,
    val posAngleDeg: Double?,
    val bMag: Double?,
    val vMag: Double?,
    val surfaceBrightness: Double?,
    val hubble: String,
    val messier: Int?,
    val common: String,
    val identifiers: String,
    val notes: String
)

data class BayerCode(val symbol: String, val greekName: String, val suffix: String?)

/** Groups for the deep-sky layer filter, with the OpenNGC codes each holds. */
enum class DeepSkyGroup(val label: String, val codes: Set<String>) {
    GALAXIES("Galaxies", setOf("G", "GPair", "GTrpl", "GGroup")),
    CLUSTERS("Clusters", setOf("OCl", "GCl")),
    NEBULAE("Nebulae", setOf("Neb", "HII", "Cl+N", "RfN", "EmN", "DrkN", "SNR")),
    PLANETARY("Planetary nebulae", setOf("PN")),
    OTHER("Associations & other", setOf("*Ass", "Other"));

    companion object {
        fun of(type: String): DeepSkyGroup =
            DeepSkyGroup.entries.firstOrNull { type in it.codes } ?: OTHER
    }
}

private val GREEK: Map<String, Pair<String, String>> = mapOf(
    "Alp" to ("α" to "Alpha"), "Bet" to ("β" to "Beta"), "Gam" to ("γ" to "Gamma"),
    "Del" to ("δ" to "Delta"), "Eps" to ("ε" to "Epsilon"), "Zet" to ("ζ" to "Zeta"),
    "Eta" to ("η" to "Eta"), "The" to ("θ" to "Theta"), "Iot" to ("ι" to "Iota"),
    "Kap" to ("κ" to "Kappa"), "Lam" to ("λ" to "Lambda"), "Mu" to ("μ" to "Mu"),
    "Nu" to ("ν" to "Nu"), "Xi" to ("ξ" to "Xi"), "Omi" to ("ο" to "Omicron"),
    "Pi" to ("π" to "Pi"), "Rho" to ("ρ" to "Rho"), "Sig" to ("σ" to "Sigma"),
    "Tau" to ("τ" to "Tau"), "Ups" to ("υ" to "Upsilon"), "Phi" to ("φ" to "Phi"),
    "Chi" to ("χ" to "Chi"), "Psi" to ("ψ" to "Psi"), "Ome" to ("ω" to "Omega")
)

private val SUPERSCRIPT = mapOf(
    '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴', '5' to '⁵',
    '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹'
)

/** Parses HYG's Bayer code ("Alp", "Alp-1") into its symbol and full Greek name. */
fun parseBayer(raw: String): BayerCode? {
    if (raw.isBlank()) return null
    val base = raw.substringBefore('-')
    val suffix = raw.substringAfter('-', "").ifBlank { null }
    val (symbol, name) = GREEK[base] ?: return null
    val suffixText = suffix?.map { SUPERSCRIPT[it] ?: it }?.joinToString("") ?: ""
    val suffixName = suffix?.let { " $it" } ?: ""
    return BayerCode(symbol + suffixText, name + suffixName, suffix)
}

/** The pure, unit-tested text and formatting helpers of the atlas. */
object CatalogText {
    fun starTitle(star: Star): String = when {
        star.name.isNotBlank() -> star.name
        else -> starDesignationShort(star) ?: starCatalogueFallback(star)
    }

    /** "α And" / "61 Cyg" — the short label a chart shows beside a star. */
    fun starDesignationShort(star: Star): String? {
        parseBayer(star.bayer)?.let { bayer ->
            return listOf(bayer.symbol, star.con).filter { it.isNotBlank() }.joinToString(" ")
        }
        star.flam?.let { flam ->
            return listOf(flam.toString(), star.con).filter { it.isNotBlank() }.joinToString(" ")
        }
        return null
    }

    fun starCatalogueFallback(star: Star): String = when {
        star.hip != null -> "HIP ${star.hip}"
        star.hd != null -> "HD ${star.hd}"
        star.hr != null -> "HR ${star.hr}"
        else -> "Star ${star.id}"
    }

    /** Long designation line for the information panel, e.g. "α Andromedae · Flamsteed 1 Andromedae". */
    fun starDesignationLong(star: Star, constellationGenitive: String): String? {
        val parts = mutableListOf<String>()
        parseBayer(star.bayer)?.let { bayer ->
            parts += listOf(bayer.greekName, constellationGenitive).filter { it.isNotBlank() }.joinToString(" ")
            parts += "${bayer.symbol} ${star.con}".trim()
        }
        star.flam?.let { flam ->
            parts += "Flamsteed $flam ${constellationGenitive.ifBlank { star.con }}".trim()
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    fun starColorIndexText(star: Star): String? = star.ci?.let {
        String.format(Locale.ENGLISH, "%+.2f (B−V)", it)
    }

    fun formatMagnitude(mag: Double?): String? =
        mag?.let { String.format(Locale.ENGLISH, "%.2f", it) }

    fun formatDistance(pc: Double?): String? {
        if (pc == null || pc <= 0.0 || pc >= 100_000.0) return null
        val ly = pc * 3.26156
        val lyText = if (ly < 100.0) String.format(Locale.ENGLISH, "%.1f ly", ly)
        else String.format(Locale.ENGLISH, "%,.0f ly", ly)
        val pcText = if (pc < 100.0) String.format(Locale.ENGLISH, "%.1f pc", pc)
        else String.format(Locale.ENGLISH, "%,.0f pc", pc)
        return "$lyText · $pcText"
    }

    fun formatProperMotion(pmRa: Double?, pmDec: Double?): String? {
        if (pmRa == null && pmDec == null) return null
        fun part(value: Double?): String =
            value?.let { String.format(Locale.ENGLISH, "%+.2f", it) } ?: "—"
        val total = if (pmRa != null && pmDec != null) {
            String.format(Locale.ENGLISH, " · %.2f″/yr total", kotlin.math.hypot(pmRa, pmDec) / 1000.0)
        } else ""
        return "μα ${part(pmRa)} · μδ ${part(pmDec)} mas/yr$total"
    }

    fun formatRa(raDeg: Double): String {
        var total = Math.round(((raDeg % 360.0 + 360.0) % 360.0) / 15.0 * 3600.0)
        total %= 86_400L
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return String.format(Locale.ENGLISH, "%02dh %02dm %02ds", h, m, s)
    }

    fun formatDec(decDeg: Double): String {
        val sign = if (decDeg < 0.0) "−" else "+"
        val total = Math.round(abs(decDeg) * 3600.0)
        val d = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return String.format(Locale.ENGLISH, "%s%d° %02d′ %02d″", sign, d, m, s)
    }

    fun formatRaShort(raDeg: Double): String {
        var totalMinutes = Math.round(((raDeg % 360.0 + 360.0) % 360.0) / 15.0 * 60.0)
        totalMinutes %= 1440L
        return String.format(Locale.ENGLISH, "%02dh %02dm", totalMinutes / 60, totalMinutes % 60)
    }

    fun formatDecShort(decDeg: Double): String {
        val sign = if (decDeg < 0.0) "−" else "+"
        val totalMinutes = Math.round(abs(decDeg) * 60.0)
        return String.format(Locale.ENGLISH, "%s%d° %02d′", sign, totalMinutes / 60, totalMinutes % 60)
    }

    fun formatSize(majorArcmin: Double?, minorArcmin: Double?): String? {
        if (majorArcmin == null && minorArcmin == null) return null
        fun fmt(value: Double): String =
            if (value >= 10.0) String.format(Locale.ENGLISH, "%.0f′", value)
            else String.format(Locale.ENGLISH, "%.1f′", value)
        val major = majorArcmin?.let { fmt(it) }
        val minor = minorArcmin?.takeIf { it > 0.0 && it != majorArcmin }?.let { fmt(it) }
        return when {
            major != null && minor != null -> "$major × $minor"
            major != null -> major
            minor != null -> minor
            else -> null
        }
    }

    fun formatSurfaceBrightness(value: Double?): String? =
        value?.let { String.format(Locale.ENGLISH, "%.1f mag/arcmin²", it) }

    fun deepSkyTypeLabel(code: String): String = when (code) {
        "G" -> "Galaxy"
        "GPair" -> "Galaxy pair"
        "GTrpl" -> "Galaxy triple"
        "GGroup" -> "Galaxy group"
        "OCl" -> "Open cluster"
        "GCl" -> "Globular cluster"
        "PN" -> "Planetary nebula"
        "Neb" -> "Nebula"
        "HII" -> "H II region"
        "Cl+N" -> "Cluster with nebulosity"
        "*Ass" -> "Stellar association"
        "RfN" -> "Reflection nebula"
        "SNR" -> "Supernova remnant"
        "EmN" -> "Emission nebula"
        "DrkN" -> "Dark nebula"
        "**" -> "Double star"
        else -> "Deep-sky object"
    }

    fun deepSkyCatalogueLine(deepSky: DeepSky): String =
        if (deepSky.messier != null && deepSky.name != "M ${deepSky.messier}") {
            "M ${deepSky.messier} · ${deepSky.name}"
        } else {
            deepSky.name
        }

    fun deepSkyPrimaryCommon(deepSky: DeepSky): String =
        deepSky.common.split(",").firstOrNull()?.trim().orEmpty()

    fun deepSkyTitle(deepSky: DeepSky): String =
        deepSkyPrimaryCommon(deepSky).ifBlank { deepSkyCatalogueLine(deepSky) }

    /** The label drawn on the chart: common name if there is one, else the catalogue number. */
    fun deepSkyChartLabel(deepSky: DeepSky): String =
        deepSkyPrimaryCommon(deepSky).ifBlank {
            if (deepSky.messier != null) "M ${deepSky.messier}" else deepSky.name
        }

    fun deepSkyBestMagnitude(deepSky: DeepSky): Double? =
        deepSky.vMag ?: deepSky.bMag

    /** Heading for a row in the Messier catalogue, e.g. "M 31 · Andromeda Galaxy". */
    fun messierTitle(deepSky: DeepSky): String {
        val number = deepSky.messier ?: return deepSkyTitle(deepSky)
        val common = deepSkyPrimaryCommon(deepSky)
        val second = common.ifBlank { if (deepSky.name != "M $number") deepSky.name else "" }
        return if (second.isBlank()) "M $number" else "M $number · $second"
    }

    /** One quiet line under a Messier row: type, constellation, magnitude, size, altitude. */
    fun messierMeta(deepSky: DeepSky, constellationName: String?, altitudeText: String?): String {
        val parts = mutableListOf<String>()
        parts += deepSkyTypeLabel(deepSky.type)
        if (!constellationName.isNullOrBlank()) parts += constellationName
        deepSkyBestMagnitude(deepSky)?.let { parts += "mag ${formatMagnitude(it)}" }
        formatSize(deepSky.majorArcmin, deepSky.minorArcmin)?.let { parts += it }
        if (!altitudeText.isNullOrBlank()) parts += altitudeText
        return parts.joinToString(" · ")
    }

    /** Search key: lowercase, accents folded, spaces and punctuation removed. */
    fun normalizeSearch(query: String): String {
        val folded = Normalizer.normalize(query, Normalizer.Form.NFKD)
        val builder = StringBuilder(folded.length)
        for (ch in folded) {
            if (Character.getType(ch) == Character.NON_SPACING_MARK.toInt()) continue
            if (ch.isLetterOrDigit()) builder.append(ch.lowercaseChar())
        }
        return builder.toString()
    }
}
