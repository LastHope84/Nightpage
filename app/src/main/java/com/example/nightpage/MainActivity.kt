package com.example.nightpage

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Phase 0 of Nightpage: the scaffolding standing up and saying hello.
 * The atlas, the almanac modules and everything in PLAN.md come next.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NightpageTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = NightpageNight) {
                    HelloScreen()
                }
            }
        }
    }
}

private val NightpageNight = Color(0xFF10141B)
private val NightpageInk = Color(0xFFF6F0E2)
private val NightpageDim = Color(0xFF9AA3B2)

@Composable
private fun NightpageTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = NightpageInk,
            onPrimary = NightpageNight,
            background = NightpageNight,
            onBackground = NightpageInk,
            surface = NightpageNight,
            onSurface = NightpageInk
        ),
        content = content
    )
}

@Composable
private fun HelloScreen() {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("✦", color = NightpageInk, fontSize = 44.sp)
        Spacer(Modifier.height(18.dp))
        Text(
            "Nightpage",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = NightpageInk,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "A sky atlas and almanac",
            style = MaterialTheme.typography.bodyLarge,
            color = NightpageDim,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Text(
            "Phase 0 — the scaffolding is standing. The atlas comes next.",
            style = MaterialTheme.typography.bodyMedium,
            color = NightpageDim,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.labelSmall,
            color = NightpageDim
        )
    }
}
