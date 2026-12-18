package com.example.nightpage

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Nightpage. Phase 1 shows the astronomy core at work on the Tonight screen;
 * the atlas, modules and the rest of PLAN.md come next.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NightpageTheme {
                TonightScreen()
            }
        }
    }
}

private val ThemeNight = Color(0xFF070B14)
private val ThemeInk = Color(0xFFF6F0E2)

@Composable
private fun NightpageTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = ThemeInk,
            onPrimary = ThemeNight,
            background = ThemeNight,
            onBackground = ThemeInk,
            surface = ThemeNight,
            onSurface = ThemeInk
        ),
        content = content
    )
}
