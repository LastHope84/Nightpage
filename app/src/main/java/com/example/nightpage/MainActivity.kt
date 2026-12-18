package com.example.nightpage

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

/**
 * Nightpage. Phase 1 shows the astronomy core at work on the Tonight screen;
 * the atlas, modules and the rest of PLAN.md come next.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppearancePrefs.load(this)
        ModulePrefs.load(this)
        setContent {
            val mode by AppearancePrefs.mode.collectAsState()
            val amoled by AppearancePrefs.amoled.collectAsState()
            NightpageTheme(mode = mode, amoled = amoled) {
                NightpageApp()
            }
        }
    }
}
