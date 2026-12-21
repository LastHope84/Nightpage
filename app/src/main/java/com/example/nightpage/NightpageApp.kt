package com.example.nightpage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * The app shell: the atlas is always the first page, enabled modules sit
 * beside it in the bottom bar, and the daily update check belongs to the app
 * rather than to any one module.
 */
@Composable
fun NightpageApp() {
    val context = LocalContext.current
    val enabled by ModulePrefs.enabled.collectAsState()
    val modules = ModuleRegistry.modules.filter { enabled[it.id] ?: it.defaultEnabled }
    var screenId by rememberSaveable { mutableStateOf("atlas") }

    // A module switched off while it is open falls back to the atlas.
    val activeId = if (screenId == "atlas" || modules.any { it.id == screenId }) screenId else "atlas"
    if (activeId != screenId) {
        LaunchedEffect(activeId) { screenId = activeId }
    }

    LaunchedEffect(Unit) {
        // Once a day, and never on the critical path of the first screen.
        if (!UpdatePrefs.isEnabled(context)) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (now - UpdatePrefs.lastCheck(context) < 24L * 60L * 60L * 1000L) return@LaunchedEffect
        delay(2500)
        UpdateChecker.check(context)
        UpdatePrefs.saveLastCheck(context, System.currentTimeMillis())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeId) {
                "atlas" -> AtlasScreen()
                else -> modules.firstOrNull { it.id == activeId }?.screen?.invoke()
            }
        }
        if (modules.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomTab(
                    label = "Atlas",
                    icon = Icons.Filled.Place,
                    selected = activeId == "atlas",
                    onClick = { screenId = "atlas" }
                )
                modules.forEach { module ->
                    BottomTab(
                        label = module.title,
                        icon = module.icon,
                        selected = activeId == module.id,
                        onClick = { screenId = module.id }
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.BottomTab(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .weight(1f)
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.surfaceVariant else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = if (selected) colors.onBackground else colors.onSurfaceVariant
        )
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.onBackground else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}
