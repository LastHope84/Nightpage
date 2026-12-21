package com.example.nightpage.guide

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.nightpage.atlas.ConstellationArt
import com.example.nightpage.atlas.ConstellationArtStore
import com.example.nightpage.catalog.CatalogRepository
import com.example.nightpage.catalog.CatalogText
import com.example.nightpage.catalog.Constellation
import com.example.nightpage.catalog.DeepSky
import com.example.nightpage.catalog.LoreCatalog
import com.example.nightpage.catalog.LoreStore
import com.example.nightpage.catalog.Star
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface GuidePicture {
    data class Nasa(val image: GuideImage) : GuidePicture
    data class Art(val file: String) : GuidePicture
}

data class GuideMoon(val moon: SolarMoon, val picture: GuidePicture?)

data class GuidePage(
    val key: String,
    val title: String,
    val subtitle: String,
    val text: String,
    val facts: List<SolarFact> = emptyList(),
    val moons: List<GuideMoon> = emptyList(),
    val picture: GuidePicture? = null
)

data class GuideChapter(
    val id: String,
    val title: String,
    val blurb: String,
    val pages: List<GuidePage>
)

/** The ready-made illustrated pages, looked up by key from anywhere in the atlas. */
class GuideCatalog(val chapters: List<GuideChapter>) {
    private val pageByKey: Map<String, GuidePage> =
        chapters.flatMap { it.pages }.associateBy { it.key }

    fun page(key: String): GuidePage? = pageByKey[key]

    fun solarPages(): List<GuidePage> = chapters.firstOrNull { it.id == "solar" }?.pages ?: emptyList()
}

object GuideStore {
    @Volatile
    private var cache: GuideCatalog? = null

    suspend fun load(context: Context): GuideCatalog {
        cache?.let { return it }
        return withContext(Dispatchers.IO) {
            cache?.let { return@withContext it }
            val appContext = context.applicationContext
            val lore = LoreStore.load(appContext)
            val solar = SolarSystemStore.load(appContext)
            val images = GuideImagesStore.load(appContext)
            val constellations = CatalogRepository.constellations(appContext)
            val artworks = ConstellationArtStore.all(appContext)
            val starsByName = HashMap<String, Star>()
            for (entry in lore.stars) {
                CatalogRepository.starByName(appContext, entry.name)?.let { starsByName[entry.name] = it }
            }
            val deepSkyByMessier = CatalogRepository.messierObjects(appContext)
                .mapNotNull { obj -> obj.messier?.let { it to obj } }
                .toMap()
            val built = buildGuideCatalog(
                lore = lore,
                solar = solar,
                images = images,
                constellations = constellations,
                artworks = artworks,
                starsByName = starsByName,
                deepSkyByMessier = deepSkyByMessier
            )
            cache = built
            built
        }
    }

    private fun buildGuideCatalog(
        lore: LoreCatalog,
        solar: List<SolarBodyInfo>,
        images: Map<String, GuideImage>,
        constellations: List<Constellation>,
        artworks: List<ConstellationArt>,
        starsByName: Map<String, Star>,
        deepSkyByMessier: Map<Int, DeepSky>
    ): GuideCatalog {
        val artworkByAbbr = artworks.associateBy { it.abbr }
        val conName = constellations.associate { it.abbr to it.name }

        fun artFor(abbr: String): GuidePicture? =
            artworkByAbbr[abbr]?.let { GuidePicture.Art(it.file) }

        val solarPages = solar.map { body ->
            GuidePage(
                key = "solar-${body.id}",
                title = body.name,
                subtitle = if (body.subtitle.isBlank()) body.kind else "${body.kind} · ${body.subtitle}",
                text = body.text,
                facts = body.facts,
                moons = body.moons.map { moon ->
                    GuideMoon(moon, images[moon.imageKey]?.let { GuidePicture.Nasa(it) })
                },
                picture = images[body.imageKey]?.let { GuidePicture.Nasa(it) }
            )
        }

        val constellationPages = constellations.sortedBy { it.name }.mapNotNull { constellation ->
            val text = lore.constellationText(constellation.abbr) ?: return@mapNotNull null
            GuidePage(
                key = "con-${constellation.abbr}",
                title = constellation.name,
                subtitle = "Constellation · ${constellation.abbr}",
                text = text,
                picture = artFor(constellation.abbr)
            )
        }

        val deepSkyPages = lore.deepSky.map { item ->
            val number = item.key.filter { it.isDigit() }.toIntOrNull()
            val obj = number?.let { deepSkyByMessier[it] }
            val title = obj?.let { CatalogText.messierTitle(it) } ?: item.key
            val subtitle = obj?.let { deepSky ->
                listOfNotNull(
                    "Deep sky",
                    CatalogText.deepSkyTypeLabel(deepSky.type),
                    conName[deepSky.con]
                ).joinToString(" · ")
            } ?: "Deep sky"
            GuidePage(
                key = "deepsky-${item.key}",
                title = title,
                subtitle = subtitle,
                text = item.text,
                picture = number?.let { images["m$it"] }?.let { GuidePicture.Nasa(it) }
            )
        }

        val starPages = lore.stars.map { entry ->
            val abbr = starsByName[entry.name]?.con.orEmpty()
            GuidePage(
                key = "star-${entry.name}",
                title = entry.name,
                subtitle = if (abbr.isNotBlank()) "Star · in ${conName[abbr] ?: abbr}" else "Star",
                text = entry.text,
                picture = if (abbr.isNotBlank()) artFor(abbr) else null
            )
        }

        val asterismPages = lore.asterisms.map { asterism ->
            GuidePage(
                key = "asterism-${asterism.id}",
                title = asterism.name,
                subtitle = "Asterism · in ${conName[asterism.con] ?: asterism.con}",
                text = asterism.text,
                picture = artFor(asterism.con)
            )
        }

        return GuideCatalog(
            listOf(
                GuideChapter(
                    id = "solar",
                    title = "Solar System",
                    blurb = "The Sun, the planets, our Moon and their satellites.",
                    pages = solarPages
                ),
                GuideChapter(
                    id = "constellations",
                    title = "Constellations",
                    blurb = "The 88 figures of the modern sky, with Stellarium's illustrations.",
                    pages = constellationPages
                ),
                GuideChapter(
                    id = "deepsky",
                    title = "Deep sky",
                    blurb = "Galaxies, nebulae and clusters for binoculars and telescopes.",
                    pages = deepSkyPages
                ),
                GuideChapter(
                    id = "stars",
                    title = "Bright stars",
                    blurb = "The named stars and the stories behind them.",
                    pages = starPages
                ),
                GuideChapter(
                    id = "asterisms",
                    title = "Asterisms",
                    blurb = "Patterns the eye makes, from Orion's Belt to the Teapot.",
                    pages = asterismPages
                )
            )
        )
    }
}

fun guidePageMatches(page: GuidePage, normalizedQuery: String): Boolean {
    if (normalizedQuery.isEmpty()) return true
    val haystack = buildString {
        append(page.title).append(' ')
        append(page.subtitle).append(' ')
        append(page.text).append(' ')
        page.facts.forEach { append(it.label).append(' ').append(it.value).append(' ') }
        page.moons.forEach { entry ->
            append(entry.moon.name).append(' ')
            entry.moon.facts.forEach { append(it.label).append(' ').append(it.value).append(' ') }
            append(entry.moon.text).append(' ')
        }
    }
    return CatalogText.normalizeSearch(haystack).contains(normalizedQuery)
}

/** One illustrated page: picture and credit, title, facts, text and moons. */
@Composable
fun GuidePageContent(page: GuidePage, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    Column(modifier) {
        val picture = page.picture
        if (picture != null) {
            GuidePictureView(picture, Modifier.fillMaxWidth().height(230.dp))
            Spacer(Modifier.height(6.dp))
            val credit = when (picture) {
                is GuidePicture.Nasa ->
                    "Picture: ${picture.image.title} — ${picture.image.credit} · ${picture.image.license}"
                is GuidePicture.Art ->
                    "Illustration: Stellarium 'modern' sky culture (Free Art License)"
            }
            Text(
                credit,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = if (picture is GuidePicture.Nasa && picture.image.source.isNotBlank()) {
                    Modifier.clickable {
                        runCatching { uriHandler.openUri(picture.image.source) }
                    }
                } else {
                    Modifier
                }
            )
            Spacer(Modifier.height(10.dp))
        }
        Text(
            page.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface
        )
        if (page.subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                page.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(14.dp))
        if (page.facts.isNotEmpty()) {
            page.facts.forEach { fact ->
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(
                        fact.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        fact.value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurface
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = colors.outlineVariant)
            Spacer(Modifier.height(10.dp))
        }
        if (page.text.isNotBlank()) {
            Text(
                page.text,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurface
            )
        }
        if (page.moons.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = colors.outlineVariant)
            Spacer(Modifier.height(10.dp))
            Text(
                if (page.moons.size == 1) "Satellite" else "Satellites",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(Modifier.height(4.dp))
            page.moons.forEach { entry ->
                val moon = entry.moon
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    entry.picture?.let { moonPicture ->
                        GuidePictureView(moonPicture, Modifier.fillMaxWidth().height(150.dp))
                        Spacer(Modifier.height(6.dp))
                        if (moonPicture is GuidePicture.Nasa) {
                            Text(
                                "Picture: ${moonPicture.image.credit} · ${moonPicture.image.license}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                    Text(
                        moon.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    if (moon.facts.isNotEmpty()) {
                        Text(
                            moon.facts.joinToString(" · ") { "${it.label}: ${it.value}" },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        moon.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurface
                    )
                }
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))
            }
        }
    }
}

@Composable
private fun GuidePictureView(picture: GuidePicture, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, key1 = picture) {
        value = withContext(Dispatchers.IO) {
            when (picture) {
                is GuidePicture.Nasa -> runCatching {
                    context.applicationContext.assets.open("guide/${picture.image.file}")
                        .use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
                is GuidePicture.Art -> ConstellationArtStore.bitmap(context, picture.file)
            }
        }
    }
    val decoded = bitmap ?: return
    Box(
        modifier = modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFF050912)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            bitmap = decoded.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(if (picture is GuidePicture.Art) 14.dp else 4.dp)
        )
    }
}
