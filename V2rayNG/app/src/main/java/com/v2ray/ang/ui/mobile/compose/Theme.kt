package com.v2ray.ang.ui.mobile.compose

import android.app.Activity
import android.os.Build
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.handler.AppNotificationManager
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private val LightColor = lightColorScheme(
    primary = Color(0xFF3D5AFE),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3E8FF),
    onPrimaryContainer = Color(0xFF1B2C8F),
    secondary = Color(0xFF3D5AFE),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E8FF),
    onSecondaryContainer = Color(0xFF1B2C8F),
    tertiary = Color(0xFF0B8F62),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD8F5E8),
    onTertiaryContainer = Color(0xFF07543A),
    error = Color(0xFFD9443F),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBE4E2),
    onErrorContainer = Color(0xFF6E1510),
    background = Color(0xFFF4F6FB),
    onBackground = Color(0xFF131824),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF131824),
    surfaceVariant = Color(0xFFE9EDF6),
    onSurfaceVariant = Color(0xFF5C6780),
    outline = Color(0xFF8791A6),
    outlineVariant = Color(0xFFE4E8F1),
    inverseSurface = Color(0xFF1E2636),
    inverseOnSurface = Color(0xFFF1F4FA),
    inversePrimary = Color(0xFF8AA2FF),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9FAFD),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE9EDF6),
    surfaceContainerHighest = Color(0xFFDFE5F1),
)

private val DarkColor = darkColorScheme(
    primary = Color(0xFF7C98FF),
    onPrimary = Color(0xFF0B1020),
    primaryContainer = Color(0xFF222E52),
    onPrimaryContainer = Color(0xFFD7DFFF),
    secondary = Color(0xFF7C98FF),
    onSecondary = Color(0xFF0B1020),
    secondaryContainer = Color(0xFF222E52),
    onSecondaryContainer = Color(0xFFD7DFFF),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF062A1E),
    tertiaryContainer = Color(0xFF123A2E),
    onTertiaryContainer = Color(0xFFBDF5DE),
    error = Color(0xFFF87171),
    onError = Color(0xFF4A0F0A),
    errorContainer = Color(0xFF54231F),
    onErrorContainer = Color(0xFFFFDAD5),
    background = Color(0xFF0B0F17),
    onBackground = Color(0xFFF1F4FA),
    surface = Color(0xFF141A26),
    onSurface = Color(0xFFF1F4FA),
    surfaceVariant = Color(0xFF1E2636),
    onSurfaceVariant = Color(0xFF94A0B8),
    outline = Color(0xFF65718A),
    outlineVariant = Color(0xFF232C3E),
    inverseSurface = Color(0xFFE9EDF6),
    inverseOnSurface = Color(0xFF131824),
    inversePrimary = Color(0xFF3D5AFE),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFF141A26),
    surfaceContainerLowest = Color(0xFF080B12),
    surfaceContainerLow = Color(0xFF10151F),
    surfaceContainer = Color(0xFF141A26),
    surfaceContainerHigh = Color(0xFF1E2636),
    surfaceContainerHighest = Color(0xFF283247),
)

private val AmoledColor = DarkColor.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF0D1119),
    surfaceVariant = Color(0xFF181E2A),
    outlineVariant = Color(0xFF1C2331),
    surfaceTint = Color(0xFF0D1119),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF080A10),
    surfaceContainer = Color(0xFF0D1119),
    surfaceContainerHigh = Color(0xFF181E2A),
    surfaceContainerHighest = Color(0xFF222A39),
)

// Semantic Colors
val colorPing = Color(0xFF16A05D) // Green
val colorPingRed = Color(0xFFD9534A) // Muted Red
val colorConfigType = Color(0xFF6C8CFF) // Calm Blue
val colorFabActive = Color(0xFF3D5AFE) // Blue
val dividerColorLight = Color(0xFFE4E8F1) // Light Gray
val dividerColorDark = Color(0xFF232C3E) // Dark Gray

/** Night mode value for the pure black theme. */
const val THEME_AMOLED = "3"

object ThemeManager {
    private val _themeMode = MutableStateFlow(
        MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "0") ?: "0"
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
            MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "0") ?: "0"
        _dynamicColorEnabled.value =
            MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
    }
}

@Composable
fun resolveDarkTheme(): Boolean {
    val mode by ThemeManager.themeMode.collectAsState()
    return when (mode) {
        "1" -> false
        "2", THEME_AMOLED -> true
        else -> isSystemInDarkTheme()
    }
}

private val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

private val DefaultTypography = Typography()

private val VazirmatnTypography = with(DefaultTypography) {
    copy(
        displayLarge = displayLarge.copy(fontFamily = Vazirmatn),
        displayMedium = displayMedium.copy(fontFamily = Vazirmatn),
        displaySmall = displaySmall.copy(fontFamily = Vazirmatn),
        headlineLarge = headlineLarge.copy(fontFamily = Vazirmatn),
        headlineMedium = headlineMedium.copy(fontFamily = Vazirmatn),
        headlineSmall = headlineSmall.copy(fontFamily = Vazirmatn),
        titleLarge = titleLarge.copy(fontFamily = Vazirmatn),
        titleMedium = titleMedium.copy(fontFamily = Vazirmatn),
        titleSmall = titleSmall.copy(fontFamily = Vazirmatn),
        bodyLarge = bodyLarge.copy(fontFamily = Vazirmatn),
        bodyMedium = bodyMedium.copy(fontFamily = Vazirmatn),
        bodySmall = bodySmall.copy(fontFamily = Vazirmatn),
        labelLarge = labelLarge.copy(fontFamily = Vazirmatn),
        labelMedium = labelMedium.copy(fontFamily = Vazirmatn),
        labelSmall = labelSmall.copy(fontFamily = Vazirmatn),
    )
}

/** Vazirmatn covers the Arabic script; every other language keeps the font of the phone. */
@Composable
private fun appTypography(): Typography =
    if (LocalConfiguration.current.layoutDirection == View.LAYOUT_DIRECTION_RTL) VazirmatnTypography else DefaultTypography

val LocalDarkTheme = compositionLocalOf { false }

/** Connected, or a fast server. */
@Composable
fun successColor(): Color = if (LocalDarkTheme.current) Color(0xFF34D399) else Color(0xFF0B8F62)

/** Works, but slowly. */
@Composable
fun warningColor(): Color = if (LocalDarkTheme.current) Color(0xFFFBBF24) else Color(0xFFA86400)

@Composable
fun AppTheme(
    darkTheme: Boolean = resolveDarkTheme(),
    content: @Composable () -> Unit
) {
    val dynamicColor by ThemeManager.dynamicColorEnabled.collectAsState()
    val themeMode by ThemeManager.themeMode.collectAsState()
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        themeMode == THEME_AMOLED -> AmoledColor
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
            colorScheme = colorScheme,
            typography = appTypography()
        ) {
            Box(modifier = Modifier.fillMaxSize().background(colorScheme.background)) {
                AppNotificationBridge()
                content()
            }
        }
    }
}
