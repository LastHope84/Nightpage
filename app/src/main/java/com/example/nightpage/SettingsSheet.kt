package com.example.nightpage

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Settings: appearance (light, dark, auto, pitch-black OLED) and the updater.
 * The module switches of later phases will live beside these.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    var autoCheck by remember { mutableStateOf(UpdatePrefs.isEnabled(context)) }
    val updateState by UpdateChecker.state.collectAsState()
    val mode by AppearancePrefs.mode.collectAsState()
    val amoled by AppearancePrefs.amoled.collectAsState()
    val current = updateState.current.ifBlank { UpdateChecker.currentVersion(context) }

    fun checkNow() {
        scope.launch {
            UpdateChecker.check(context)
            UpdatePrefs.saveLastCheck(context, System.currentTimeMillis())
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp)
        ) {
            Text(
                "Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text("Version $current", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)

            // ---- Appearance ----
            Spacer(Modifier.height(18.dp))
            Text("Appearance", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppearanceMode.values().forEach { option ->
                    val selected = option == mode
                    Text(
                        option.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) colors.surface else colors.onSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) colors.onSurface else colors.surfaceVariant)
                            .clickable { AppearancePrefs.setMode(context, option) }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pitch-black background (OLED)", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                    Text(
                        "Uses pure black when the app is dark.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Switch(
                    checked = amoled,
                    onCheckedChange = { enabled -> AppearancePrefs.setAmoled(context, enabled) }
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 16.dp),
                color = colors.outlineVariant
            )

            // ---- Updates ----
            Text("Updates", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Check for updates", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                    Text(
                        "Asks GitHub once a day whether a newer build exists. Nothing about you is sent.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoCheck,
                    onCheckedChange = { enabled ->
                        autoCheck = enabled
                        UpdatePrefs.saveEnabled(context, enabled)
                        if (enabled) checkNow()
                    }
                )
            }

            Spacer(Modifier.height(10.dp))
            when {
                updateState.checking -> Text(
                    "Checking…",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
                updateState.error != null -> Text(
                    updateState.error ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.tertiary
                )
                updateState.latest != null -> {
                    Text(
                        if (updateState.newer) "Version ${updateState.latest} is available."
                        else "You have the newest version ($current).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurface
                    )
                    val download = updateState.url
                    if (updateState.newer && download != null) {
                        val host = runCatching { Uri.parse(download).host.orEmpty() }.getOrDefault("")
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(download)))
                                }
                            }
                        ) {
                            // Name the destination: an APK from an unfamiliar
                            // domain is what a careful person refuses.
                            Text(
                                when {
                                    host.endsWith("github.com") -> "Download from GitHub"
                                    host.isNotBlank() -> "Download from $host"
                                    else -> "Open download page"
                                }
                            )
                        }
                        if (host.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "The download opens on $host.",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
                else -> Text(
                    "Tap below to ask whether a newer build exists.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { checkNow() },
                enabled = !updateState.checking
            ) {
                Text("Check now")
            }
        }
    }
}
