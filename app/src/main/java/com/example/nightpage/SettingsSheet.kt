package com.example.nightpage

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Settings for now: the updater. The module switches of later phases will
 * live beside it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var autoCheck by remember { mutableStateOf(UpdatePrefs.isEnabled(context)) }
    val updateState by UpdateChecker.state.collectAsState()
    val current = updateState.current.ifBlank { UpdateChecker.currentVersion(context) }

    fun checkNow() {
        scope.launch {
            UpdateChecker.check(context)
            UpdatePrefs.saveLastCheck(context, System.currentTimeMillis())
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = NightPageCard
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
                color = NightPageInk
            )
            Spacer(Modifier.height(4.dp))
            Text("Version $current", style = MaterialTheme.typography.labelSmall, color = NightPageDim)

            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Check for updates", style = MaterialTheme.typography.bodyLarge, color = NightPageInk)
                    Text(
                        "Asks GitHub once a day whether a newer build exists. Nothing about you is sent.",
                        style = MaterialTheme.typography.labelSmall,
                        color = NightPageDim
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
                    color = NightPageDim
                )
                updateState.error != null -> Text(
                    updateState.error ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = NightPageWarning
                )
                updateState.latest != null -> {
                    Text(
                        if (updateState.newer) "Version ${updateState.latest} is available."
                        else "You have the newest version ($current).",
                        style = MaterialTheme.typography.bodySmall,
                        color = NightPageInk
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
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NightPageInk,
                                contentColor = NightPageNight
                            )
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
                                color = NightPageDim
                            )
                        }
                    }
                }
                else -> Text(
                    "Tap below to ask whether a newer build exists.",
                    style = MaterialTheme.typography.labelSmall,
                    color = NightPageDim
                )
            }

            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { checkNow() },
                enabled = !updateState.checking
            ) {
                Text("Check now", color = if (updateState.checking) NightPageDim else NightPageInk)
            }
        }
    }
}

private val NightPageInk = Color(0xFFF6F0E2)
private val NightPageDim = Color(0xFF9AA6BC)
private val NightPageCard = Color(0xFF111B2C)
private val NightPageNight = Color(0xFF0B1322)
private val NightPageWarning = Color(0xFFE0B37A)
