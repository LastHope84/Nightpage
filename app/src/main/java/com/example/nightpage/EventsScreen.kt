package com.example.nightpage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private enum class EventTab(val label: String) {
    AURORA("Aurora"),
    LAUNCHES("Launches"),
    NEAR_EARTH("Near Earth")
}

/**
 * One page for the small space-event modules: aurora, launches and near-Earth
 * objects. Merging them keeps every tab of the bottom bar visible on a phone.
 */
@Composable
fun EventsScreen() {
    val colors = MaterialTheme.colorScheme
    var tab by remember { mutableStateOf(EventTab.AURORA) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(top = 18.dp)
        ) {
            Text(
                "Events",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EventTab.entries.forEach { option ->
                    EventPill(option.label, tab == option) { tab = option }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                EventTab.AURORA -> AuroraScreen(embedded = true)
                EventTab.LAUNCHES -> LaunchesScreen(embedded = true)
                EventTab.NEAR_EARTH -> NearEarthScreen(embedded = true)
            }
        }
    }
}

@Composable
private fun EventPill(label: String, selected: Boolean, onClick: () -> Unit) {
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
