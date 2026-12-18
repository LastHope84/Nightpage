package com.example.nightpage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = activeId == "atlas",
                    onClick = { screenId = "atlas" },
                    icon = { Icon(Icons.Filled.Place, contentDescription = null) },
                    label = { Text("Atlas") }
                )
                modules.forEach { module ->
                    NavigationBarItem(
                        selected = activeId == module.id,
                        onClick = { screenId = module.id },
                        icon = { Icon(module.icon, contentDescription = null) },
                        label = { Text(module.title) }
                    )
                }
            }
        }
    }
}
