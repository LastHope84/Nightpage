package com.example.nightpage

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class AppearanceMode(val label: String) {
    AUTO("Auto"),
    LIGHT("Light"),
    DARK("Dark")
}

/** The appearance choice, remembered between launches. */
object AppearancePrefs {
    private const val PREFS = "nightpage_prefs"
    private const val KEY_MODE = "appearance_mode"
    private const val KEY_AMOLED = "appearance_amoled"

    private val _mode = MutableStateFlow(AppearanceMode.AUTO)
    private val _amoled = MutableStateFlow(false)
    val mode: StateFlow<AppearanceMode> = _mode
    val amoled: StateFlow<Boolean> = _amoled

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _mode.value = runCatching {
            AppearanceMode.valueOf(prefs.getString(KEY_MODE, AppearanceMode.AUTO.name) ?: AppearanceMode.AUTO.name)
        }.getOrDefault(AppearanceMode.AUTO)
        _amoled.value = prefs.getBoolean(KEY_AMOLED, false)
    }

    fun setMode(context: Context, mode: AppearanceMode) {
        _mode.value = mode
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_MODE, mode.name).apply()
    }

    fun setAmoled(context: Context, enabled: Boolean) {
        _amoled.value = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AMOLED, enabled).apply()
    }
}

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFF6F0E2),
    onPrimary = Color(0xFF0B1322),
    primaryContainer = Color(0xFF16233A),
    onPrimaryContainer = Color(0xFFF6F0E2),
    secondary = Color(0xFFA9C4E8),
    onSecondary = Color(0xFF0B1322),
    secondaryContainer = Color(0xFF16233A),
    onSecondaryContainer = Color(0xFFDCE7F7),
    tertiary = Color(0xFFE0B37A),
    onTertiary = Color(0xFF231708),
    background = Color(0xFF070B14),
    onBackground = Color(0xFFF6F0E2),
    surface = Color(0xFF111B2C),
    onSurface = Color(0xFFF6F0E2),
    surfaceVariant = Color(0xFF16233A),
    onSurfaceVariant = Color(0xFF9AA6BC),
    outline = Color(0xFF2A3B57),
    outlineVariant = Color(0xFF1E2D45),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3B0A0A)
)

/** Pitch black: true black background and surfaces so an OLED panel can switch pixels off. */
private val AmoledScheme = DarkScheme.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color(0xFF0B1220),
    outline = Color(0xFF22304A),
    outlineVariant = Color(0xFF16233A)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF233754),
    onPrimary = Color(0xFFFFFDF7),
    primaryContainer = Color(0xFFE3E8F2),
    onPrimaryContainer = Color(0xFF1B2534),
    secondary = Color(0xFF48607F),
    onSecondary = Color(0xFFFFFDF7),
    secondaryContainer = Color(0xFFE3E8F2),
    onSecondaryContainer = Color(0xFF1B2534),
    tertiary = Color(0xFF9A5B1E),
    onTertiary = Color(0xFFFFFDF7),
    background = Color(0xFFF6F2E8),
    onBackground = Color(0xFF1B2534),
    surface = Color(0xFFFFFDF7),
    onSurface = Color(0xFF1B2534),
    surfaceVariant = Color(0xFFEFE9DB),
    onSurfaceVariant = Color(0xFF5E6A7C),
    outline = Color(0xFFC9C2B2),
    outlineVariant = Color(0xFFDDD6C6),
    error = Color(0xFFB3261E),
    onError = Color.White
)

@Composable
fun NightpageTheme(
    mode: AppearanceMode,
    amoled: Boolean,
    content: @Composable () -> Unit
) {
    val dark = when (mode) {
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
        AppearanceMode.AUTO -> isSystemInDarkTheme()
    }
    val colors: ColorScheme = when {
        dark && amoled -> AmoledScheme
        dark -> DarkScheme
        else -> LightScheme
    }
    MaterialTheme(colorScheme = colors, content = content)
}
