package com.example.nightpage.guide

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

private sealed interface GuidePicture {
    data class Nasa(val image: GuideImage) : GuidePicture
    data class Art(val file: String) : GuidePicture
}

private data class GuideMoon(
    val moon: SolarMoon,
    val picture: GuidePicture?
)

private data class GuidePage(
    val key: String,
    val title: String,
    val subtitle: String,
    val text: String,
    val facts: List<SolarFact> = emptyList(),
    val moons: List<GuideMoon> = emptyList(),
    val picture: GuidePicture? = null
)

private data class GuideChapter(
    val id: String,
    val title: String,
    val blurb: String,
    val pages: List<GuidePage>
)

/**
 * The Guide: a browsable, illustrated book assembled from the bundled lore,
 * Solar System facts and pictures. Offline, like the atlas.
 */
@Composable
fun GuideScreen() {
    val context = LocalContext.current
    var chapterId by remember { mutableStateOf<String?>(null) }
    var pageKey by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }

    val lore by produceState<LoreCatalog?>(initialValue = null) {
        value = LoreStore.load(context)
    }
    val solar by produceState<List<SolarBodyInfo>?>(initialValue = null) {
        value = SolarSystemStore.load(context)
    }
    val images by produceState<Map<String, GuideImage>?>(initialValue = null) {
        value = GuideImagesStore.load(context)
    }
    val constellations by produceState<List<Constellation>?>(initialValue = null) {
        value = CatalogRepository.constellations(context)
    }
    val artworks by produceState<List<ConstellationArt>>(initialValue = emptyList()) {
        value = ConstellationArtStore.all(context)
    }
    val starsByName by produceState<Map<String, Star>>(initialValue = emptyMap(), key1 = lore) {
        val catalog = lore
        if (catalog != null) {
            value = withContext(Dispatchers.IO) {
                val found = HashMap<String, Star>()
                for (entry in catalog.stars) {
                    CatalogRepository.starByName(context, entry.name)?.let { found[entry.name] = it }
                }
                found
            }
        }
    }
    val deepSkyByMessier by produceState<Map<Int, DeepSky>>(initialValue = emptyMap(), key1 = lore) {
        if (lore != null) {
            value = withContext(Dispatchers.IO) {
                CatalogRepository.messierObjects(context)
                    .mapNotNull { obj -> obj.messier?.let { it to obj } }
                    .toMap()
            }
        }
    }

    val chapters = remember(lore, solar, images, constellations, artworks, starsByName, deepSkyByMessier) {
        buildChapters(lore, solar, images, constellations, artworks, starsByName, deepSkyByMessier)
    }
    val ready = lore != null && solar != null && images != null && constellations != null

    val chapter = chapters.firstOrNull { it.id == chapterId }
    val pageIndex = chapter?.pages?.indexOfFirst { it.key == pageKey } ?: -1

    when {
        chapter != null && pageIndex >= 0 -> {
            val page = chapter.pages[pageIndex]
            GuidePageView(
                chapter = chapter,
                page = page,
                index = pageIndex,
                onBack = { pageKey = null },
                onPrev = { if (pageIndex > 0) pageKey = chapter.pages[pageIndex - 1].key },
                onNext = { if (pageIndex < chapter.pages.lastIndex) pageKey = chapter.pages[pageIndex + 1].key }
            )
        }
        chapter != null -> GuideChapterView(
            chapter = chapter,
            onBack = { chapterId = null },
            onOpenPage = { key -> pageKey = key }
        )
        else -> GuideHomeView(
            chapters = chapters,
            ready = ready,
            query = query,
            onQueryChange = { query = it },
            onOpenChapter = { chapterId = it },
            onOpenPage = { cid, key ->
                chapterId = cid
                pageKey = key
            }
        )
    }
}

private fun buildChapters(
    lore: LoreCatalog?,
    solar: List<SolarBodyInfo>?,
    images: Map<String, GuideImage>?,
    constellations: List<Constellation>?,
    artworks: List<ConstellationArt>,
    starsByName: Map<String, Star>,
    deepSkyByMessier: Map<Int, DeepSky>
): List<GuideChapter> {
    if (lore == null || solar == null || images == null || constellations == null) return emptyList()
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

    return listOf(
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
}

private fun pageMatches(page: GuidePage, normalizedQuery: String): Boolean {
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

@Composable
private fun GuideHomeView(
    chapters: List<GuideChapter>,
    ready: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenChapter: (String) -> Unit,
    onOpenPage: (String, String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 18.dp, bottom = 28.dp)
    ) {
        Text(
            "Guide",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onBackground
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "A quiet illustrated book of the sky, read offline.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = { Text("Search the guide — Saturn, Orion, Europa…") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        if (!ready) {
            Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.onBackground, strokeWidth = 2.dp)
            }
        } else {
            val normalized = CatalogText.normalizeSearch(query.trim())
            if (normalized.isNotEmpty()) {
                val results = chapters.flatMap { chapter ->
                    chapter.pages.filter { pageMatches(it, normalized) }.map { chapter to it }
                }.take(80)
                if (results.isEmpty()) {
                    Text(
                        "Nothing in the Guide matches \"${query.trim()}\".",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                } else {
                    Text(
                        "${results.size} ${if (results.size == 1) "match" else "matches"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    results.forEach { (chapter, page) ->
                        GuideRow(
                            title = page.title,
                            subtitle = "${chapter.title} · ${page.subtitle}",
                            onClick = { onOpenPage(chapter.id, page.key) }
                        )
                    }
                }
            } else {
                chapters.forEach { chapter ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenChapter(chapter.id) }
                            .padding(vertical = 12.dp)
                    ) {
                        Text(
                            chapter.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            chapter.blurb,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${chapter.pages.size} pages",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary
                        )
                    }
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun GuideRow(title: String, subtitle: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
        if (subtitle.isNotBlank()) {
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
}

@Composable
private fun GuideChapterView(
    chapter: GuideChapter,
    onBack: () -> Unit,
    onOpenPage: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = 12.dp)) {
            Text(
                "← Guide",
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                chapter.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground
            )
            Spacer(Modifier.height(2.dp))
            Text(
                chapter.blurb,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 18.dp)) {
            itemsIndexed(chapter.pages, key = { _, page -> page.key }) { _, page ->
                GuideRow(page.title, page.subtitle) { onOpenPage(page.key) }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun GuidePageView(
    chapter: GuideChapter,
    page: GuidePage,
    index: Int,
    onBack: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 12.dp, bottom = 28.dp)
    ) {
        Text(
            "← ${chapter.title}",
            style = MaterialTheme.typography.labelMedium,
            color = colors.primary,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onBack)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )
        Spacer(Modifier.height(4.dp))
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
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (index > 0) OutlinedButton(onClick = onPrev) { Text("Previous") }
            Spacer(Modifier.weight(1f))
            if (index < chapter.pages.lastIndex) OutlinedButton(onClick = onNext) { Text("Next") }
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
