package com.example.nightpage

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.nightpage.guide.GuideScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * A module is one optional page beside the atlas: an id, a title, a summary,
 * an icon and a screen of its own. The atlas is the core and always present;
 * a module switched off is never composed, so it costs nothing.
 */
data class SkyModule(
    val id: String,
    val title: String,
    val summary: String,
    val defaultEnabled: Boolean,
    val icon: ImageVector,
    val screen: @Composable () -> Unit
)

/** The single list of modules. A new module is a file and one line here. */
object ModuleRegistry {
    val modules: List<SkyModule> = listOf(
        SkyModule(
            id = "tonight",
            title = "Tonight",
            summary = "Planets, Moon phase, rise and set, and the darkness window for the chosen place.",
            defaultEnabled = true,
            icon = Icons.Filled.Star,
            screen = { TonightScreen() }
        ),
        SkyModule(
            id = "guide",
            title = "Guide",
            summary = "An illustrated, offline book of the sky: Solar System and moons, constellations, deep sky, stars and asterisms.",
            defaultEnabled = true,
            icon = Icons.Filled.List,
            screen = { GuideScreen() }
        ),
        SkyModule(
            id = "iss",
            title = "ISS",
            summary = "Visible passes of the International Space Station in the next 48 hours for the chosen place.",
            defaultEnabled = true,
            icon = Icons.Filled.Send,
            screen = { IssScreen() }
        ),
        SkyModule(
            id = "picture",
            title = "Picture",
            summary = "One Picture: Earth from the NASA EPIC camera at the Sun–Earth L1 point.",
            defaultEnabled = true,
            icon = Icons.Filled.Favorite,
            screen = { OnePictureScreen() }
        ),
        SkyModule(
            id = "aurora",
            title = "Aurora",
            summary = "Tonight's geomagnetic activity from NOAA's planetary K-index, with a plain-language guide for your latitude.",
            defaultEnabled = true,
            icon = Icons.Filled.Notifications,
            screen = { AuroraScreen() }
        ),
        SkyModule(
            id = "launches",
            title = "Launches",
            summary = "The next few rocket launches, in local time, with provider and pad.",
            defaultEnabled = true,
            icon = Icons.Filled.PlayArrow,
            screen = { LaunchesScreen() }
        ),
        SkyModule(
            id = "near_earth",
            title = "Near Earth",
            summary = "Asteroids passing near Earth in the next seven days, written calmly.",
            defaultEnabled = true,
            icon = Icons.Filled.Warning,
            screen = { NearEarthScreen() }
        )
    )
}

/** Which modules are switched on, remembered between launches. */
object ModulePrefs {
    private const val PREFS = "nightpage_prefs"
    private const val KEY_PREFIX = "module_"
    private const val KEY_SUFFIX = "_enabled"

    private val _enabled = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val enabled: StateFlow<Map<String, Boolean>> = _enabled

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _enabled.value = ModuleRegistry.modules.associate { module ->
            module.id to prefs.getBoolean(KEY_PREFIX + module.id + KEY_SUFFIX, module.defaultEnabled)
        }
    }

    fun isEnabled(module: SkyModule): Boolean =
        _enabled.value[module.id] ?: module.defaultEnabled

    fun setEnabled(context: Context, module: SkyModule, enabled: Boolean) {
        _enabled.value = _enabled.value + (module.id to enabled)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_PREFIX + module.id + KEY_SUFFIX, enabled)
            .apply()
    }
}
