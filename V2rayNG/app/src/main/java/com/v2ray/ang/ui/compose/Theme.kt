package com.v2ray.ang.ui.compose

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.handler.AppNotificationManager
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private val LightColor = lightColorScheme(
    // MIRCORE brend ranglari (MIR.UZ: lojuvard, firuza, za'faron)
    primary = Color(0xFF14306E), // lapis
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE6F7), // tint
    onPrimaryContainer = Color(0xFF0B1530),
    secondary = Color(0xFF0B6F69), // turquoise-text
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFF0EE),
    onSecondaryContainer = Color(0xFF00201E),
    tertiary = Color(0xFFB07A10), // saffron (dark)
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE7B8),
    onTertiaryContainer = Color(0xFF2A1A00),
    error = Color(0xFFC8372D),
    errorContainer = Color(0xFFFFDAD6),
    onError = Color(0xFFFFFFFF),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF5F1E8), // ground
    onBackground = Color(0xFF0B1530), // ink
    surface = Color(0xFFF5F1E8),
    onSurface = Color(0xFF0B1530),
    surfaceVariant = Color(0xFFDCE6F7),
    onSurfaceVariant = Color(0xFF4A5672), // muted
    outline = Color(0xFF7D879E),
    outlineVariant = Color(0xFFD9D2C3), // line
    inverseSurface = Color(0xFF0F1C3A),
    inverseOnSurface = Color(0xFFF5F1E8),
    inversePrimary = Color(0xFF6E93EC),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFF14306E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF8F2),
    surfaceContainer = Color(0xFFFFFFFF), // surface (kartalar)
    surfaceContainerHigh = Color(0xFFF0EBE0),
    surfaceContainerHighest = Color(0xFFE8E2D5),
)

private val DarkColor = darkColorScheme(
    // MIRCORE brend ranglari, tungi mavzu
    primary = Color(0xFF6E93EC), // lapis (dark)
    onPrimary = Color(0xFF071027),
    primaryContainer = Color(0xFF14306E),
    onPrimaryContainer = Color(0xFFDCE6F7),
    secondary = Color(0xFF2CC4BB), // turquoise
    onSecondary = Color(0xFF0B1530),
    secondaryContainer = Color(0xFF0F4A47),
    onSecondaryContainer = Color(0xFFB8F1EC),
    tertiary = Color(0xFFF2B035), // saffron
    onTertiary = Color(0xFF0B1530),
    tertiaryContainer = Color(0xFF5A4000),
    onTertiaryContainer = Color(0xFFFFE7B8),
    error = Color(0xFFFF7A6E),
    errorContainer = Color(0xFF93000A),
    onError = Color(0xFF690005),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF071027), // ground
    onBackground = Color(0xFFF5F1E8), // ink
    surface = Color(0xFF071027),
    onSurface = Color(0xFFF5F1E8),
    surfaceVariant = Color(0xFF13254D), // tint
    onSurfaceVariant = Color(0xFFA9B4CC), // muted
    outline = Color(0xFF4A5A80),
    outlineVariant = Color(0xFF22305A), // line
    inverseSurface = Color(0xFFF5F1E8),
    inverseOnSurface = Color(0xFF071027),
    inversePrimary = Color(0xFF14306E),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFF6E93EC),
    surfaceContainerLowest = Color(0xFF050C1E),
    surfaceContainerLow = Color(0xFF0B1530),
    surfaceContainer = Color(0xFF0F1C3A), // surface (kartalar)
    surfaceContainerHigh = Color(0xFF13254D),
    surfaceContainerHighest = Color(0xFF1A2E5C),
)

// Semantic Colors (MIRCORE)
val colorPing = Color(0xFF1BA7A0) // turquoise
val colorPingRed = Color(0xFFFF7A6E) // danger
val colorConfigType = Color(0xFFF2B035) // saffron
val colorFabActive = Color(0xFF1BA7A0) // turquoise
val colorFabInactiveLight = Color(0xFF7D879E)
val colorFabInactiveDark = Color(0xFF4A5A80)
val dividerColorLight = Color(0xFFD9D2C3)
val dividerColorDark = Color(0xFF22305A)

object ThemeManager {
    private val _themeMode = MutableStateFlow(
        MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "2") ?: "2"
    )
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _dynamicColorEnabled = MutableStateFlow(
        MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
    )
    val dynamicColorEnabled: StateFlow<Boolean> = _dynamicColorEnabled.asStateFlow()

    fun setThemeMode(mode: String) {
        MmkvManager.encodeSettings(AppConfig.PREF_UI_MODE_NIGHT, mode)
        _themeMode.value = mode
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        MmkvManager.encodeSettings(AppConfig.PREF_DYNAMIC_COLOR, enabled)
        _dynamicColorEnabled.value = enabled
    }

    fun refresh() {
        _themeMode.value =
            MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "2") ?: "2"
        _dynamicColorEnabled.value =
            MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
    }
}

@Composable
fun resolveDarkTheme(): Boolean {
    val mode by ThemeManager.themeMode.collectAsState()
    return when (mode) {
        "1" -> false
        "2" -> true
        else -> isSystemInDarkTheme()
    }
}

val LocalDarkTheme = compositionLocalOf { false }

@Composable
fun AppTheme(
    darkTheme: Boolean = resolveDarkTheme(),
    content: @Composable () -> Unit
) {
    val dynamicColor by ThemeManager.dynamicColorEnabled.collectAsState()
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColor
        else -> LightColor
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalAppNotification provides AppNotificationManager
    ) {
        MaterialTheme(
            colorScheme = colorScheme
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AppNotificationBridge()
                content()
            }
        }
    }
}
