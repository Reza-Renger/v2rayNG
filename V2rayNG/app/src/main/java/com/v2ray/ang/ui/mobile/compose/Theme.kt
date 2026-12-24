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
    primary = Color(0xFF0067C0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCEBF9),
    onPrimaryContainer = Color(0xFF003E73),
    secondary = Color(0xFF0067C0),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCEBF9),
    onSecondaryContainer = Color(0xFF003E73),
    tertiary = Color(0xFF0F7B0F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDFF6DD),
    onTertiaryContainer = Color(0xFF0B5A0B),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBE4E2),
    onErrorContainer = Color(0xFF6E1510),
    background = Color(0xFFF3F3F3),
    onBackground = Color(0xFF1B1B1B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1B1B),
    surfaceVariant = Color(0xFFEDEDED),
    onSurfaceVariant = Color(0xFF5D5D5D),
    outline = Color(0xFF8A8A8A),
    outlineVariant = Color(0xFFE5E5E5),
    inverseSurface = Color(0xFF2F2F2F),
    inverseOnSurface = Color(0xFFF3F3F3),
    inversePrimary = Color(0xFF60CDFF),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFAFA),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF0F0F0),
    surfaceContainerHighest = Color(0xFFE9E9E9),
)

private val DarkColor = darkColorScheme(
    primary = Color(0xFF60CDFF),
    onPrimary = Color(0xFF00263A),
    primaryContainer = Color(0xFF173A4D),
    onPrimaryContainer = Color(0xFFC5EBFF),
    secondary = Color(0xFF60CDFF),
    onSecondary = Color(0xFF00263A),
    secondaryContainer = Color(0xFF173A4D),
    onSecondaryContainer = Color(0xFFC5EBFF),
    tertiary = Color(0xFF6CCB5F),
    onTertiary = Color(0xFF0A2A06),
    tertiaryContainer = Color(0xFF21401D),
    onTertiaryContainer = Color(0xFFC8F0C1),
    error = Color(0xFFF1A39B),
    onError = Color(0xFF4A0F0A),
    errorContainer = Color(0xFF54231F),
    onErrorContainer = Color(0xFFFFDAD5),
    background = Color(0xFF202020),
    onBackground = Color(0xFFF5F5F5),
    surface = Color(0xFF2B2B2B),
    onSurface = Color(0xFFF5F5F5),
    surfaceVariant = Color(0xFF383838),
    onSurfaceVariant = Color(0xFFB8B8B8),
    outline = Color(0xFF8C8C8C),
    outlineVariant = Color(0xFF3D3D3D),
    inverseSurface = Color(0xFFF0F0F0),
    inverseOnSurface = Color(0xFF202020),
    inversePrimary = Color(0xFF0067C0),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFF2B2B2B),
    surfaceContainerLowest = Color(0xFF1A1A1A),
    surfaceContainerLow = Color(0xFF262626),
    surfaceContainer = Color(0xFF2B2B2B),
    surfaceContainerHigh = Color(0xFF333333),
    surfaceContainerHighest = Color(0xFF3D3D3D),
)

private val AmoledColor = DarkColor.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF111111),
    surfaceVariant = Color(0xFF1F1F1F),
    outlineVariant = Color(0xFF262626),
    surfaceTint = Color(0xFF111111),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF111111),
    surfaceContainerHigh = Color(0xFF1A1A1A),
    surfaceContainerHighest = Color(0xFF242424),
)

// Semantic Colors
val colorPing = Color(0xFF16A05D) // Green
val colorPingRed = Color(0xFFD9534A) // Muted Red
val colorConfigType = Color(0xFF3A8FCB) // Calm Blue
val colorFabActive = Color(0xFF0078D4) // Blue
val dividerColorLight = Color(0xFFE5E5E5) // Light Gray
val dividerColorDark = Color(0xFF3D3D3D) // Dark Gray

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
