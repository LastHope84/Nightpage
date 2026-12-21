package com.example.nightpage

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class LaunchInfo(
    val name: String,
    val provider: String,
    val pad: String,
    val location: String,
    val net: String,
    val status: String
)

internal fun parseLaunchesJson(raw: String): List<LaunchInfo> = runCatching {
    val root = JSONObject(raw)
    val results = root.optJSONArray("results") ?: return@runCatching emptyList()
    val launches = ArrayList<LaunchInfo>(results.length())
    for (i in 0 until results.length()) {
        val item = results.optJSONObject(i) ?: continue
        val name = item.optString("name", "").trim()
        if (name.isBlank()) continue
        val pad = item.optJSONObject("pad")
        launches += LaunchInfo(
            name = name,
            provider = item.optJSONObject("launch_service_provider")?.optString("name", "").orEmpty(),
            pad = pad?.optString("name", "").orEmpty(),
            location = pad?.optJSONObject("location")?.optString("name", "").orEmpty(),
            net = item.optString("net", ""),
            status = item.optJSONObject("status")?.optString("name", "").orEmpty()
        )
    }
    launches
}.getOrDefault(emptyList())

private val LAUNCH_DATE: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE d MMM yyyy · HH:mm", Locale.ENGLISH)

private fun launchWindowText(net: String, zone: ZoneId): String = runCatching {
    Instant.parse(net).atZone(zone).format(LAUNCH_DATE)
}.getOrDefault(net)

private fun launchCountdownText(net: String, nowMillis: Long): String? = runCatching {
    val target = Instant.parse(net).toEpochMilli()
    if (target <= nowMillis) return@runCatching null
    val duration = Duration.ofMillis(target - nowMillis)
    val days = duration.toDays()
    val hours = duration.minusDays(days).toHours()
    val minutes = duration.minusDays(days).minusHours(hours).toMinutes()
    when {
        days > 0 -> "in ${days}d ${hours}h"
        hours > 0 -> "in ${hours}h ${minutes}m"
        else -> "in ${minutes}m"
    }
}.getOrNull()

@Composable
fun LaunchesScreen(embedded: Boolean = false) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val zone = remember { ZoneId.systemDefault() }
    var launches by remember { mutableStateOf<List<LaunchInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var fetchedAt by remember { mutableStateOf(0L) }

    LaunchedEffect(refreshKey) {
        if (launches.isEmpty()) {
            val cached = SkyCache.read(context, "launches.json")
            if (cached != null) {
                launches = parseLaunchesJson(cached)
                fetchedAt = SkyCache.modifiedMillis(context, "launches.json")
            }
        }
        loading = true
        message = null
        try {
            val raw = withContext(Dispatchers.IO) {
                SkyNet.getText("https://ll.thespacedevs.com/2.2.0/launch/upcoming/?limit=6&mode=list")
            }
            val parsed = parseLaunchesJson(raw)
            if (parsed.isEmpty()) throw java.io.IOException("No launches in the reply")
            SkyCache.write(context, "launches.json", raw)
            launches = parsed
            fetchedAt = System.currentTimeMillis()
        } catch (error: Exception) {
            message = if (launches.isEmpty()) {
                "Could not fetch upcoming launches (${error.message ?: "offline"})."
            } else {
                "Showing the last saved list — refresh failed (${error.message ?: "offline"})."
            }
        } finally {
            loading = false
        }
    }

    val nowMillis = remember(fetchedAt) { System.currentTimeMillis() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .let { if (embedded) it else it.statusBarsPadding() }
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = if (embedded) 8.dp else 18.dp, bottom = 28.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (!embedded) {
                    Text(
                        "Launches",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground
                    )
                }
                Text(
                    "The next few rocket launches, in your local time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            IconButton(onClick = { refreshKey++ }, enabled = !loading) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = "Refresh",
                    tint = if (loading) colors.onSurfaceVariant else colors.onBackground
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (launches.isEmpty() && loading) {
            Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.onBackground, strokeWidth = 2.dp)
            }
        } else if (launches.isEmpty()) {
            Text(
                "No launches to show.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        } else {
            launches.forEach { launch ->
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Text(
                        launch.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        launchWindowText(launch.net, zone) +
                            (launchCountdownText(launch.net, nowMillis)?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.primary
                    )
                    val where = listOf(launch.provider, launch.pad, launch.location)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    if (where.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            where,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    if (launch.status.isNotBlank()) {
                        Text(
                            launch.status,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
            }
        }
        if (loading && launches.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Refreshing…", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        message?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.tertiary)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { refreshKey++ }, enabled = !loading) { Text("Try again") }
        }
        if (fetchedAt > 0L) {
            Spacer(Modifier.height(10.dp))
            Text(
                "List fetched ${skyTimeText(fetchedAt)}.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Data: Launch Library 2 by The Space Devs (thespacedevs.com). Launch times move; check before travelling.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
    }
}
