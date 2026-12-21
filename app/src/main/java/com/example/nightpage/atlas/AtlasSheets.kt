package com.example.nightpage.atlas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.nightpage.Coordinates
import com.example.nightpage.LocationChips
import com.example.nightpage.astro.Astro
import com.example.nightpage.astro.BodyDetail
import com.example.nightpage.astro.Ephemeris
import com.example.nightpage.astro.Equatorial
import com.example.nightpage.astro.Observer
import com.example.nightpage.astro.SolarBody
import com.example.nightpage.catalog.CatalogRepository
import com.example.nightpage.catalog.CatalogText
import com.example.nightpage.catalog.Constellation
import com.example.nightpage.catalog.DeepSky
import com.example.nightpage.catalog.DeepSkyGroup
import com.example.nightpage.catalog.DeepSkyLore
import com.example.nightpage.catalog.LoreCatalog
import com.example.nightpage.catalog.LoreStore
import com.example.nightpage.catalog.SearchHit
import com.example.nightpage.catalog.SearchKind
import com.example.nightpage.catalog.Star
import com.example.nightpage.catalog.StarLore
import com.example.nightpage.catalog.SolarLore
import com.example.nightpage.catalog.Asterism
import com.example.nightpage.guide.GuideCatalog
import com.example.nightpage.guide.GuidePage
import com.example.nightpage.guide.GuidePageContent
import com.example.nightpage.guide.GuideStore
import com.example.nightpage.guide.guidePageMatches
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceSheet(
    observer: Observer,
    locating: Boolean,
    message: String?,
    onPick: (Observer) -> Unit,
    onUseLocation: () -> Unit,
    onEnterCoordinates: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                "Observing place",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${observer.name} · ${Coordinates.format(observer.latitudeDeg, observer.longitudeDeg)}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            LocationChips(current = observer, onSelect = onPick)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onUseLocation) {
                    Text(if (locating) "Finding you…" else "Use my location")
                }
                OutlinedButton(onClick = onEnterCoordinates) {
                    Text("Enter coordinates…")
                }
            }
            message?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.labelSmall, color = colors.tertiary)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "The horizon view, the alt-az grid and the planet numbers use this place. " +
                    "The Sky Area chart is the whole sky and does not depend on it.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayersSheet(
    layers: AtlasLayers,
    onChange: (AtlasLayers) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                "Layers",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )

            SectionLabel("Sky")
            SwitchRow("Milky Way band", layers.milkyWay) { onChange(layers.copy(milkyWay = it)) }

            SectionLabel("Constellations")
            SwitchRow("Names", layers.constellationNames) { onChange(layers.copy(constellationNames = it)) }
            SwitchRow("Figures", layers.constellationLines) { onChange(layers.copy(constellationLines = it)) }
            SwitchRow("Artwork", layers.constellationArt) { onChange(layers.copy(constellationArt = it)) }
            SwitchRow("Boundaries", layers.constellationBounds) { onChange(layers.copy(constellationBounds = it)) }

            SectionLabel("Stars")
            SwitchRow("Proper names", layers.starNames) { onChange(layers.copy(starNames = it)) }
            SwitchRow("Bayer letters", layers.bayerLabels) { onChange(layers.copy(bayerLabels = it)) }
            SwitchRow("Flamsteed numbers", layers.flamsteedLabels) { onChange(layers.copy(flamsteedLabels = it)) }
            SliderRow(
                "Magnitude limit",
                layers.starMagLimit,
                AtlasLayers.STAR_MAG_MIN..AtlasLayers.STAR_MAG_MAX
            ) { onChange(layers.copy(starMagLimit = it)) }

            SectionLabel("Solar system")
            SwitchRow("Planets", layers.planets) { onChange(layers.copy(planets = it)) }
            SwitchRow("Moon", layers.moon) { onChange(layers.copy(moon = it)) }
            SwitchRow("Ecliptic", layers.ecliptic) { onChange(layers.copy(ecliptic = it)) }

            SectionLabel("Deep sky")
            SwitchRow("Deep-sky objects", layers.deepSky) { onChange(layers.copy(deepSky = it)) }
            SwitchRow(
                "Soft glow for bright objects",
                checked = layers.deepSkyGlow,
                enabled = layers.deepSky
            ) { onChange(layers.copy(deepSkyGlow = it)) }
            DeepSkyGroup.entries.forEach { group ->
                SwitchRow(
                    group.label,
                    checked = group in layers.deepSkyGroups,
                    enabled = layers.deepSky
                ) { enabled ->
                    val updated = if (enabled) layers.deepSkyGroups + group else layers.deepSkyGroups - group
                    onChange(layers.copy(deepSkyGroups = updated))
                }
            }
            SliderRow(
                "Magnitude limit",
                layers.deepSkyMagLimit,
                AtlasLayers.DEEP_SKY_MAG_MIN..AtlasLayers.DEEP_SKY_MAG_MAX,
                enabled = layers.deepSky
            ) { onChange(layers.copy(deepSkyMagLimit = it)) }

            SectionLabel("Grids")
            SwitchRow("Equatorial grid", layers.equatorialGrid) { onChange(layers.copy(equatorialGrid = it)) }
            SwitchRow("Alt-az grid", layers.altAzGrid) { onChange(layers.copy(altAzGrid = it)) }
            SwitchRow("Cardinal points", layers.cardinals) { onChange(layers.copy(cardinals = it)) }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Spacer(Modifier.height(16.dp))
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(2.dp))
}

@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean = true,
    onChange: (Float) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                String.format(Locale.ENGLISH, "%.1f mag", value),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            enabled = enabled
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindSheet(
    onPick: (SearchHit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }

    val results by produceState<List<SearchHit>>(initialValue = emptyList(), key1 = query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            value = emptyList()
            return@produceState
        }
        delay(180)
        val key = CatalogText.normalizeSearch(trimmed)
        val bodyHits = Ephemeris.BODIES.filter {
            CatalogText.normalizeSearch(it.label).startsWith(key)
        }.map {
            SearchHit(SearchKind.BODY, it.ordinal.toLong(), it.label, "Sun, Moon & planets")
        }
        value = bodyHits + CatalogRepository.search(context, trimmed, 25)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                "Find",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("M31, Albireo, Jupiter…") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            when {
                query.trim().isEmpty() -> Text(
                    "Search stars by name or Bayer letter, deep-sky objects by Messier, NGC or common name, and the Sun, Moon and planets.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
                results.isEmpty() -> Text(
                    "Nothing found for \"${query.trim()}\".",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
                else -> LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                    itemsIndexed(results, key = { _, hit -> "${hit.kind}-${hit.id}" }) { _, hit ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(hit) }
                                .padding(vertical = 9.dp)
                        ) {
                            Text(
                                hit.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurface
                            )
                            val kindLabel = when (hit.kind) {
                                SearchKind.STAR -> "Star"
                                SearchKind.DEEP_SKY -> "Deep sky"
                                SearchKind.BODY -> "Solar system"
                            }
                            Text(
                                if (hit.sub.isBlank()) kindLabel else "$kindLabel · ${hit.sub}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

private enum class CatalogueSection(val label: String) {
    MESSIER("Messier"),
    LORE("Lore"),
    SOLAR("Solar System")
}

private enum class LoreCategory(val label: String) {
    ASTERISMS("Asterisms"),
    STARS("Stars"),
    DEEP_SKY("Deep sky"),
    CONSTELLATIONS("Constellations"),
    SOLAR("Solar system")
}

private sealed interface ChartAction {
    data class Sky(val raDeg: Double, val decDeg: Double, val fovDeg: Double) : ChartAction
    data class StarName(val name: String) : ChartAction
    data class DeepSkyObject(val deepSky: DeepSky) : ChartAction
    data class SolarBodyAction(val body: SolarBody) : ChartAction
}

private sealed interface LoreListEntry {
    val key: String
    val category: LoreCategory

    data class AsterismEntry(val asterism: Asterism, val conName: String) : LoreListEntry {
        override val key: String get() = "asterism-${asterism.id}"
        override val category: LoreCategory get() = LoreCategory.ASTERISMS
    }

    data class StarEntry(val lore: StarLore) : LoreListEntry {
        override val key: String get() = "star-${lore.name}"
        override val category: LoreCategory get() = LoreCategory.STARS
    }

    data class DeepSkyEntry(val lore: DeepSkyLore, val deepSky: DeepSky?) : LoreListEntry {
        override val key: String get() = "deepsky-${lore.key}"
        override val category: LoreCategory get() = LoreCategory.DEEP_SKY
    }

    data class ConstellationEntry(val constellation: Constellation, val text: String) : LoreListEntry {
        override val key: String get() = "constellation-${constellation.abbr}"
        override val category: LoreCategory get() = LoreCategory.CONSTELLATIONS
    }

    data class SolarEntry(val lore: SolarLore) : LoreListEntry {
        override val key: String get() = "solar-${lore.name}"
        override val category: LoreCategory get() = LoreCategory.SOLAR
    }
}

private fun deepSkyMatchesQuery(obj: DeepSky, normalizedQuery: String): Boolean {
    if (normalizedQuery.isEmpty()) return true
    val text = listOfNotNull(
        CatalogText.messierTitle(obj),
        obj.name,
        obj.common,
        obj.con,
        CatalogText.deepSkyTypeLabel(obj.type),
        obj.messier?.let { "m$it" }
    ).joinToString(" ")
    return CatalogText.normalizeSearch(text).contains(normalizedQuery)
}

private fun loreEntrySearchText(entry: LoreListEntry): String = when (entry) {
    is LoreListEntry.AsterismEntry ->
        "asterism ${entry.asterism.name} ${entry.conName} ${entry.asterism.text}"
    is LoreListEntry.StarEntry -> "star ${entry.lore.name} ${entry.lore.text}"
    is LoreListEntry.DeepSkyEntry -> {
        val deepSky = entry.deepSky
        val heading = deepSky?.let { CatalogText.messierTitle(it) } ?: entry.lore.key
        val meta = deepSky?.let {
            "${it.name} ${it.common} ${CatalogText.deepSkyTypeLabel(it.type)}"
        } ?: ""
        "deep sky ${entry.lore.key} $heading $meta ${entry.lore.text}"
    }
    is LoreListEntry.ConstellationEntry ->
        "constellation ${entry.constellation.name} ${entry.constellation.abbr} ${entry.text}"
    is LoreListEntry.SolarEntry -> "solar system ${entry.lore.name} ${entry.lore.text}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogueSheet(
    observer: Observer,
    jd: Double,
    constellations: Map<String, Constellation>,
    onPick: (DeepSky) -> Unit,
    onPickStar: (String) -> Unit,
    onPickBody: (SolarBody) -> Unit,
    onShowSky: (Double, Double, Double) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var section by remember { mutableStateOf(CatalogueSection.MESSIER) }
    var group by remember { mutableStateOf<DeepSkyGroup?>(null) }
    var upOnly by remember { mutableStateOf(false) }
    var loreCategory by remember { mutableStateOf<LoreCategory?>(null) }
    var query by remember { mutableStateOf("") }
    var detailPage by remember { mutableStateOf<GuidePage?>(null) }
    var detailAction by remember { mutableStateOf<ChartAction?>(null) }

    val objects by produceState<List<DeepSky>?>(initialValue = null) {
        value = CatalogRepository.messierObjects(context)
    }
    val lore by produceState<LoreCatalog?>(initialValue = null) {
        value = LoreStore.load(context)
    }
    val guide by produceState<GuideCatalog?>(initialValue = null) {
        value = GuideStore.load(context)
    }

    // Where each object sits right now for this place: computed once per
    // catalogue load, place or minute rather than on every row redraw.
    val horizontalById = remember(objects, observer, jd) {
        objects?.associate { obj ->
            val ofDate = Precession.fromJ2000(Equatorial(obj.raDeg, obj.decDeg), jd)
            obj.id to Astro.toHorizontal(ofDate, jd, observer.latitudeDeg, observer.longitudeDeg)
        } ?: emptyMap()
    }

    val loreEntries = remember(lore, objects, constellations, loreCategory) {
        val entries = ArrayList<LoreListEntry>()
        val catalog = lore
        if (catalog != null) {
            val category = loreCategory
            if (category == null || category == LoreCategory.ASTERISMS) {
                catalog.asterisms.forEach { asterism ->
                    entries += LoreListEntry.AsterismEntry(
                        asterism,
                        constellations[asterism.con]?.name ?: asterism.con
                    )
                }
            }
            if (category == null || category == LoreCategory.STARS) {
                catalog.stars.forEach { entries += LoreListEntry.StarEntry(it) }
            }
            if (category == null || category == LoreCategory.DEEP_SKY) {
                catalog.deepSky.forEach { item ->
                    val number = item.key.filter { it.isDigit() }.toIntOrNull()
                    val deepSky = objects?.firstOrNull { it.messier == number }
                    entries += LoreListEntry.DeepSkyEntry(item, deepSky)
                }
            }
            if (category == null || category == LoreCategory.CONSTELLATIONS) {
                constellations.values.sortedBy { it.name }.forEach { constellation ->
                    val text = catalog.constellationText(constellation.abbr)
                    if (text != null) {
                        entries += LoreListEntry.ConstellationEntry(constellation, text)
                    }
                }
            }
            if (category == null || category == LoreCategory.SOLAR) {
                catalog.solar.forEach { entries += LoreListEntry.SolarEntry(it) }
            }
        }
        entries
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface
    ) {
        val activePage = detailPage
        if (activePage != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    "← Back to catalogue",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            detailPage = null
                            detailAction = null
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
                Spacer(Modifier.height(4.dp))
                GuidePageContent(activePage)
                val action = detailAction
                if (action != null) {
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = {
                            detailPage = null
                            detailAction = null
                            when (action) {
                                is ChartAction.Sky -> onShowSky(action.raDeg, action.decDeg, action.fovDeg)
                                is ChartAction.StarName -> onPickStar(action.name)
                                is ChartAction.DeepSkyObject -> onPick(action.deepSky)
                                is ChartAction.SolarBodyAction -> onPickBody(action.body)
                            }
                        }
                    ) {
                        Text("Show on chart")
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                "Catalogue",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = {
                    Text(
                        when (section) {
                            CatalogueSection.MESSIER -> "Search Messier number or name…"
                            CatalogueSection.LORE -> "Search lore — Orion, galaxy, myth…"
                            CatalogueSection.SOLAR -> "Search planets, moons, facts…"
                        }
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CatalogueSection.entries.forEach { option ->
                    CataloguePill(option.label, section == option) {
                        if (section != option) {
                            section = option
                            query = ""
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                when (section) {
                    CatalogueSection.MESSIER ->
                        "The Messier catalogue — 110 deep-sky highlights, offline. Tap one to find it on the chart."
                    CatalogueSection.LORE ->
                        "Words for constellations, bright stars, deep-sky objects, asterisms and the planets."
                    CatalogueSection.SOLAR ->
                        "The Sun, the planets, our Moon and their satellites — facts, pictures and moon notes."
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))

            when (section) {
                CatalogueSection.MESSIER -> {
                    val all = objects
                    if (all == null) {
                        Text(
                            "Reading the catalogue…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(24.dp))
                    } else {
                        val normalizedQuery = CatalogText.normalizeSearch(query.trim())
                        val filtered = all
                            .filter { obj ->
                                deepSkyMatchesQuery(obj, normalizedQuery) &&
                                    (group == null || DeepSkyGroup.of(obj.type) == group) &&
                                    (!upOnly || (horizontalById[obj.id]?.altitudeDeg ?: -90.0) > 0.0)
                            }
                            .let { list ->
                                if (upOnly) list.sortedByDescending { horizontalById[it.id]?.altitudeDeg ?: -90.0 }
                                else list
                            }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CataloguePill("All", group == null) { group = null }
                            DeepSkyGroup.entries.forEach { option ->
                                CataloguePill(option.label, group == option) { group = option }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CataloguePill("Up now", upOnly) { upOnly = !upOnly }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "${filtered.size} of ${all.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        if (filtered.isEmpty()) {
                            Text(
                                if (query.isBlank()) "Nothing in the Messier catalogue matches that right now."
                                else "Nothing in the Messier catalogue matches \"${query.trim()}\".",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp)) {
                                itemsIndexed(filtered, key = { _, obj -> obj.id }) { _, obj ->
                                    val horizontal = horizontalById[obj.id]
                                    val altitudeText = horizontal?.let {
                                        if (it.altitudeDeg > 0.0) {
                                            "up ${it.altitudeDeg.roundToInt()}° ${horizontalDirection(it.azimuthDeg)}"
                                        } else {
                                            "below horizon"
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onPick(obj) }
                                            .padding(vertical = 9.dp)
                                    ) {
                                        Text(
                                            CatalogText.messierTitle(obj),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = colors.onSurface
                                        )
                                        Text(
                                            CatalogText.messierMeta(
                                                obj,
                                                constellations[obj.con]?.name ?: obj.con,
                                                altitudeText
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                }
                CatalogueSection.LORE -> {
                    val catalog = lore
                    if (catalog == null) {
                        Text(
                            "Reading the lore…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(24.dp))
                    } else {
                        val normalizedQuery = CatalogText.normalizeSearch(query.trim())
                        val shownEntries = if (normalizedQuery.isEmpty()) loreEntries
                        else loreEntries.filter { entry ->
                            CatalogText.normalizeSearch(loreEntrySearchText(entry)).contains(normalizedQuery)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CataloguePill("All", loreCategory == null) { loreCategory = null }
                            LoreCategory.entries.forEach { option ->
                                CataloguePill(option.label, loreCategory == option) { loreCategory = option }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (query.isBlank()) "${loreEntries.size} entries"
                            else "${shownEntries.size} of ${loreEntries.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        if (shownEntries.isEmpty()) {
                            Text(
                                "Nothing in the lore matches \"${query.trim()}\".",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp)) {
                            itemsIndexed(shownEntries, key = { _, entry -> entry.key }) { _, entry ->
                                val (title, subtitle) = when (entry) {
                                    is LoreListEntry.AsterismEntry -> entry.asterism.name to
                                        "Asterism · in ${entry.conName}"
                                    is LoreListEntry.StarEntry -> entry.lore.name to "Star"
                                    is LoreListEntry.DeepSkyEntry -> {
                                        val deepSky = entry.deepSky
                                        val heading = deepSky?.let { CatalogText.messierTitle(it) }
                                            ?: entry.lore.key
                                        val meta = deepSky?.let { obj ->
                                            val conName = constellations[obj.con]?.name ?: obj.con
                                            listOfNotNull(
                                                CatalogText.deepSkyTypeLabel(obj.type),
                                                conName.takeIf { it.isNotBlank() }
                                            ).joinToString(" · ")
                                        } ?: "Deep-sky object"
                                        heading to meta
                                    }
                                    is LoreListEntry.ConstellationEntry ->
                                        entry.constellation.name to "Constellation · ${entry.constellation.abbr}"
                                    is LoreListEntry.SolarEntry -> entry.lore.name to "Solar system"
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val activeGuide = guide
                                            when (entry) {
                                                is LoreListEntry.AsterismEntry -> {
                                                    detailPage = activeGuide?.page("asterism-${entry.asterism.id}")
                                                        ?: GuidePage(
                                                            key = "asterism-${entry.asterism.id}",
                                                            title = entry.asterism.name,
                                                            subtitle = "Asterism · in ${entry.conName}",
                                                            text = entry.asterism.text
                                                        )
                                                    detailAction = ChartAction.Sky(
                                                        entry.asterism.raDeg,
                                                        entry.asterism.decDeg,
                                                        entry.asterism.fovDeg
                                                    )
                                                }
                                                is LoreListEntry.StarEntry -> {
                                                    detailPage = activeGuide?.page("star-${entry.lore.name}")
                                                        ?: GuidePage(
                                                            key = "star-${entry.lore.name}",
                                                            title = entry.lore.name,
                                                            subtitle = "Star",
                                                            text = entry.lore.text
                                                        )
                                                    detailAction = ChartAction.StarName(entry.lore.name)
                                                }
                                                is LoreListEntry.DeepSkyEntry -> {
                                                    val deepSky = entry.deepSky
                                                    detailPage = activeGuide?.page("deepsky-${entry.lore.key}")
                                                        ?: GuidePage(
                                                            key = "deepsky-${entry.lore.key}",
                                                            title = deepSky?.let { CatalogText.messierTitle(it) } ?: entry.lore.key,
                                                            subtitle = "Deep sky",
                                                            text = entry.lore.text
                                                        )
                                                    detailAction = deepSky?.let { ChartAction.DeepSkyObject(it) }
                                                }
                                                is LoreListEntry.ConstellationEntry -> {
                                                    detailPage = activeGuide?.page("con-${entry.constellation.abbr}")
                                                        ?: GuidePage(
                                                            key = "con-${entry.constellation.abbr}",
                                                            title = entry.constellation.name,
                                                            subtitle = "Constellation · ${entry.constellation.abbr}",
                                                            text = entry.text
                                                        )
                                                    detailAction = ChartAction.Sky(
                                                        entry.constellation.labelRaDeg,
                                                        entry.constellation.labelDecDeg,
                                                        70.0
                                                    )
                                                }
                                                is LoreListEntry.SolarEntry -> {
                                                    detailPage = activeGuide?.page(
                                                        "solar-${entry.lore.name.lowercase(Locale.ENGLISH)}"
                                                    ) ?: GuidePage(
                                                        key = "solar-${entry.lore.name.lowercase(Locale.ENGLISH)}",
                                                        title = entry.lore.name,
                                                        subtitle = "Solar system",
                                                        text = entry.lore.text
                                                    )
                                                    val body = Ephemeris.BODIES.firstOrNull { it.label == entry.lore.name }
                                                    detailAction = body?.let { ChartAction.SolarBodyAction(it) }
                                                }
                                            }
                                        }
                                        .padding(vertical = 9.dp)
                                ) {
                                    Text(
                                        title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                        }
                    }
                }
                CatalogueSection.SOLAR -> {
                    val catalog = guide
                    if (catalog == null) {
                        Text(
                            "Reading the Solar System…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(24.dp))
                    } else {
                        val normalizedQuery = CatalogText.normalizeSearch(query.trim())
                        val solarPages = catalog.solarPages()
                        val shownPages = if (normalizedQuery.isEmpty()) solarPages
                        else solarPages.filter { guidePageMatches(it, normalizedQuery) }
                        Text(
                            if (query.isBlank()) "${solarPages.size} pages"
                            else "${shownPages.size} of ${solarPages.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        if (shownPages.isEmpty()) {
                            Text(
                                "Nothing in the Solar System matches \"${query.trim()}\".",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp)) {
                                itemsIndexed(shownPages, key = { _, page -> page.key }) { _, page ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                detailPage = page
                                                detailAction = Ephemeris.BODIES
                                                    .firstOrNull { it.label == page.title }
                                                    ?.let { ChartAction.SolarBodyAction(it) }
                                            }
                                            .padding(vertical = 9.dp)
                                    ) {
                                        Text(
                                            page.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = colors.onSurface
                                        )
                                        Text(
                                            page.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun CataloguePill(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) colors.background else colors.onSurface,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) colors.onBackground else colors.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    )
}

private sealed interface InfoDetail {
    data class StarInfo(val star: Star) : InfoDetail
    data class DeepSkyInfo(val deepSky: DeepSky) : InfoDetail
    data class BodyInfo(val detail: BodyDetail) : InfoDetail
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoSheet(
    target: AtlasTarget,
    observer: Observer,
    jd: Double,
    zone: ZoneId,
    constellations: Map<String, Constellation>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val bodyKey = if (target is AtlasTarget.BodyTarget) jd else 0.0
    val lore by produceState<LoreCatalog?>(initialValue = null, key1 = context) {
        value = LoreStore.load(context)
    }
    val info by produceState<InfoDetail?>(initialValue = null, key1 = target, key2 = bodyKey) {
        value = withContext(Dispatchers.Default) {
            when (target) {
                is AtlasTarget.StarTarget ->
                    CatalogRepository.star(context, target.id)?.let { InfoDetail.StarInfo(it) }
                is AtlasTarget.DeepSkyTarget ->
                    CatalogRepository.deepSky(context, target.id)?.let { InfoDetail.DeepSkyInfo(it) }
                is AtlasTarget.BodyTarget ->
                    InfoDetail.BodyInfo(
                        Ephemeris.detail(target.body, observer, Instant.now(), zone)
                    )
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp)
        ) {
            val detail = info
            if (detail == null) {
                Text(
                    "Reading…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.height(24.dp))
            } else {
                when (detail) {
                    is InfoDetail.StarInfo -> StarPanel(
                        detail.star,
                        constellations,
                        lore?.starText(detail.star.name)
                    )
                    is InfoDetail.DeepSkyInfo -> DeepSkyPanel(
                        detail.deepSky,
                        constellations,
                        lore?.deepSkyText(detail.deepSky)
                    )
                    is InfoDetail.BodyInfo -> BodyPanel(
                        detail.detail,
                        observer,
                        lore?.solarText(detail.detail.position.body.label)
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "Catalogue data bundled with Nightpage — no network needed.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SheetTitle(title: String, subtitle: String?) {
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface
    )
    if (!subtitle.isNullOrBlank()) {
        Spacer(Modifier.height(2.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Spacer(Modifier.height(10.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun InfoRow(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** The "About" paragraph from the bundled lore, shown under a panel's title. */
@Composable
private fun AboutBlock(text: String?) {
    if (text.isNullOrBlank()) return
    val colors = MaterialTheme.colorScheme
    Spacer(Modifier.height(2.dp))
    Text(
        "About",
        style = MaterialTheme.typography.labelSmall,
        color = colors.primary
    )
    Spacer(Modifier.height(2.dp))
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.onSurface
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun StarPanel(
    star: Star,
    constellations: Map<String, Constellation>,
    about: String?
) {
    val constellation = constellations[star.con]
    val conName = constellation?.name ?: star.con
    val conGenitive = constellation?.genitive ?: conName
    val designation = CatalogText.starDesignationLong(star, conGenitive)
    val subtitle = listOfNotNull(
        if (conName.isNotBlank()) "Star in $conName" else "Star",
        designation
    ).joinToString(" · ")
    SheetTitle(CatalogText.starTitle(star), subtitle)
    AboutBlock(about)

    InfoRow("Apparent magnitude", CatalogText.formatMagnitude(star.mag))
    InfoRow("Colour index", CatalogText.starColorIndexText(star))
    InfoRow("Spectral class", star.spec)
    InfoRow("Distance", CatalogText.formatDistance(star.distPc))
    InfoRow("Proper motion", CatalogText.formatProperMotion(star.pmRa, star.pmDec))
    if (star.variable.isNotBlank() && star.variable.any { it.isDigit() }) {
        InfoRow("Variable star", star.variable)
    }
    val catalogue = listOfNotNull(
        star.hip?.let { "HIP $it" },
        star.hd?.let { "HD $it" },
        star.hr?.let { "HR $it" }
    ).joinToString(" · ")
    InfoRow("Catalogue numbers", catalogue.ifBlank { null })
    InfoRow("Right ascension (J2000)", CatalogText.formatRa(star.raDeg))
    InfoRow("Declination (J2000)", CatalogText.formatDec(star.decDeg))
}

@Composable
private fun DeepSkyPanel(
    deepSky: DeepSky,
    constellations: Map<String, Constellation>,
    about: String?
) {
    val constellation = constellations[deepSky.con]
    val conName = constellation?.name ?: deepSky.con
    val title = CatalogText.deepSkyTitle(deepSky)
    val catalogLine = CatalogText.deepSkyCatalogueLine(deepSky)
    val subtitle = listOfNotNull(
        catalogLine.takeIf { it != title },
        CatalogText.deepSkyTypeLabel(deepSky.type),
        conName.takeIf { it.isNotBlank() }?.let { "in $it" }
    ).joinToString(" · ")
    SheetTitle(title, subtitle)
    AboutBlock(about)

    InfoRow("Type", CatalogText.deepSkyTypeLabel(deepSky.type))
    InfoRow("Constellation", conName.takeIf { it.isNotBlank() })
    val magLabel = if (deepSky.vMag != null) "Apparent magnitude (V)" else "Apparent magnitude (B)"
    InfoRow(magLabel, CatalogText.formatMagnitude(CatalogText.deepSkyBestMagnitude(deepSky)))
    InfoRow("Surface brightness", CatalogText.formatSurfaceBrightness(deepSky.surfaceBrightness))
    InfoRow("Apparent size", CatalogText.formatSize(deepSky.majorArcmin, deepSky.minorArcmin))
    InfoRow(
        "Position angle",
        deepSky.posAngleDeg?.let { String.format(Locale.ENGLISH, "%.0f°", it) }
    )
    InfoRow("Hubble type", deepSky.hubble.takeIf { it.isNotBlank() })
    val commonNames = deepSky.common.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    if (commonNames.size > 1 || (commonNames.size == 1 && commonNames[0] != title)) {
        InfoRow("Also known as", commonNames.joinToString(", "))
    }
    InfoRow("Right ascension (J2000)", CatalogText.formatRa(deepSky.raDeg))
    InfoRow("Declination (J2000)", CatalogText.formatDec(deepSky.decDeg))
    InfoRow("Notes", deepSky.notes.takeIf { it.isNotBlank() })
    InfoRow("Cross-identifications", deepSky.identifiers.takeIf { it.isNotBlank() })
}

@Composable
private fun BodyPanel(detail: BodyDetail, observer: Observer, about: String?) {
    val position = detail.position
    val body = position.body
    val subtitle = when {
        detail.phaseName != null -> "Moon · ${detail.phaseName}"
        body == SolarBody.SUN -> "The Sun"
        else -> "Planet"
    }
    SheetTitle(body.label, subtitle)
    AboutBlock(about)

    InfoRow("Right ascension", CatalogText.formatRa(position.equatorialDate.raDeg))
    InfoRow("Declination", CatalogText.formatDec(position.equatorialDate.decDeg))
    InfoRow(
        "Altitude",
        String.format(
            Locale.ENGLISH, "%.1f° (%s)",
            position.horizontal.altitudeDeg,
            if (position.horizontal.altitudeDeg >= 0.0) "above the horizon" else "below the horizon"
        )
    )
    InfoRow(
        "Azimuth",
        String.format(
            Locale.ENGLISH, "%.1f° %s",
            position.horizontal.azimuthDeg,
            horizontalDirection(position.horizontal.azimuthDeg)
        )
    )
    InfoRow("Rise / set", riseSetText(detail, observer))
    InfoRow("Distance", distanceText(body, position.distanceKm))
    InfoRow("Light time", lightTimeText(detail.lightTimeSeconds))
    InfoRow("Magnitude", detail.magnitude?.let { "≈ " + String.format(Locale.ENGLISH, "%.2f", it) })
    InfoRow("Phase", phaseText(body, position.illumination, position.phaseAngleDeg))
    InfoRow(
        "Elongation from Sun",
        position.elongationDeg?.let { String.format(Locale.ENGLISH, "%.1f°", it) }
    )
    InfoRow(
        "Computed for",
        "${observer.name} · ${Coordinates.format(observer.latitudeDeg, observer.longitudeDeg)}"
    )
}

private fun riseSetText(detail: BodyDetail, observer: Observer): String {
    val riseSet = detail.riseSet
    return when {
        riseSet.alwaysUp -> "Never sets at this place"
        riseSet.alwaysDown -> "Never rises at this place"
        else -> {
            val rise = riseSet.rise?.format(TIME_FORMAT) ?: "—"
            val set = riseSet.set?.format(TIME_FORMAT) ?: "—"
            "Rises $rise · Sets $set (local time)"
        }
    }
}

private fun distanceText(body: SolarBody, distanceKm: Double): String {
    if (body == SolarBody.MOON) {
        return String.format(Locale.ENGLISH, "%,.0f km", distanceKm)
    }
    val au = distanceKm / Astro.AU_KM
    return String.format(Locale.ENGLISH, "%.3f au · %,.0f km", au, distanceKm)
}

private fun lightTimeText(seconds: Double): String = when {
    seconds < 60.0 -> String.format(Locale.ENGLISH, "%.1f s", seconds)
    seconds < 3600.0 -> String.format(Locale.ENGLISH, "%.1f min", seconds / 60.0)
    else -> String.format(Locale.ENGLISH, "%.2f h", seconds / 3600.0)
}

private fun phaseText(body: SolarBody, illumination: Double?, phaseAngleDeg: Double?): String? {
    if (body == SolarBody.SUN) return null
    if (illumination == null) return null
    val percent = (illumination * 100.0).roundToInt()
    return when {
        body == SolarBody.MOON -> "$percent% illuminated"
        phaseAngleDeg != null -> String.format(
            Locale.ENGLISH, "%d%% illuminated · phase angle %.0f°", percent, phaseAngleDeg
        )
        else -> "$percent% illuminated"
    }
}
