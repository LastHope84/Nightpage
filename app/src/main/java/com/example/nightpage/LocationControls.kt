package com.example.nightpage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.nightpage.astro.Observer
import java.util.Locale
import kotlin.math.abs

internal fun Observer.samePlace(other: Observer): Boolean =
    abs(latitudeDeg - other.latitudeDeg) < 1e-4 && abs(longitudeDeg - other.longitudeDeg) < 1e-4

@Composable
internal fun LocationChips(current: Observer, onSelect: (Observer) -> Unit) {
    val chips = buildList {
        if (CITIES.none { it.samePlace(current) }) add(current)
        addAll(CITIES)
    }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        chips.forEach { place ->
            val isSelected = place.samePlace(current)
            val isCity = CITIES.any { it.samePlace(place) }
            // The device's position and typed places carry their coordinates on
            // the chip itself: seeing where the sky is computed from matters.
            val label = if (isCity) place.name
            else "${place.name} · ${Coordinates.format(place.latitudeDeg, place.longitudeDeg)}"
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onSelect(place) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
        Spacer(Modifier.width(4.dp))
    }
}

@Composable
internal fun CoordinatesDialog(
    initial: Observer,
    onDismiss: () -> Unit,
    onConfirm: (Observer) -> Unit
) {
    var name by remember {
        mutableStateOf(
            if (initial.name in setOf("Rome", "Milan", "Naples", "Turin", "Palermo", "My location")) ""
            else initial.name
        )
    }
    var latitude by remember { mutableStateOf("%.4f".format(Locale.ENGLISH, initial.latitudeDeg)) }
    var longitude by remember { mutableStateOf("%.4f".format(Locale.ENGLISH, initial.longitudeDeg)) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Enter coordinates", color = MaterialTheme.colorScheme.onSurface)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Decimal degrees. North and east positive; south and west negative.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = latitude,
                    onValueChange = { latitude = it },
                    label = { Text("Latitude") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = longitude,
                    onValueChange = { longitude = it },
                    label = { Text("Longitude") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = Coordinates.parse(name, latitude, longitude)
                if (parsed == null) {
                    error = "Use numbers between -90 and 90 for latitude and -180 and 180 for longitude."
                } else {
                    onConfirm(parsed)
                }
            }) {
                Text("Use", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
