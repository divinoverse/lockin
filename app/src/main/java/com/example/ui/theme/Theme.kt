package com.example.ui.theme

import android.app.Activity
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.domain.ThemeMode

@Immutable
data class LockInExtendedColors(
    val secondaryBackground: Color,
    val card: Color,
    val elevated: Color,
    val divider: Color,
    val accentMuted: Color,
    val accentHighlight: Color,
    val warning: Color,
    val warningContainer: Color,
    val info: Color,
    val isDark: Boolean
)

val LocalLockInColors = staticCompositionLocalOf {
    LockInExtendedColors(
        secondaryBackground = DarkSecondaryBackground,
        card = DarkCard,
        elevated = DarkElevated,
        divider = DarkDivider,
        accentMuted = DarkAccentMuted,
        accentHighlight = DarkAccent,
        warning = DarkWarning,
        warningContainer = DarkWarningContainer,
        info = DarkInfo,
        isDark = true
    )
}

private val LockInDarkColorScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = DarkOnAccent,
    primaryContainer = DarkAccentMuted,
    onPrimaryContainer = DarkAccent,
    secondary = DarkInfo,
    onSecondary = DarkOnAccent,
    secondaryContainer = DarkElevated,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = DarkWarning,
    onTertiary = DarkOnAccent,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkElevated,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSecondaryBackground,
    surfaceContainer = DarkCard,
    surfaceContainerHigh = DarkElevated,
    surfaceContainerHighest = Color(0xFF2B332A),
    outline = DarkDivider,
    outlineVariant = Color(0xFF212720),
    error = DarkDanger,
    onError = Color(0xFF1A0808),
    errorContainer = DarkDangerContainer,
    onErrorContainer = DarkDanger
)

private val LockInLightColorScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = LightOnAccent,
    primaryContainer = LightAccentMuted,
    onPrimaryContainer = Color(0xFF284204),
    secondary = LightInfo,
    onSecondary = Color.White,
    secondaryContainer = LightElevated,
    onSecondaryContainer = LightTextPrimary,
    tertiary = LightWarning,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightCard,
    onSurface = LightTextPrimary,
    surfaceVariant = LightElevated,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightCard,
    surfaceContainerLow = LightBackground,
    surfaceContainer = LightSecondaryBackground,
    surfaceContainerHigh = LightElevated,
    surfaceContainerHighest = Color(0xFFD9DDD2),
    outline = LightDivider,
    outlineVariant = Color(0xFFE6E9E0),
    error = LightDanger,
    onError = Color.White,
    errorContainer = LightDangerContainer,
    onErrorContainer = LightDanger
)

val LockInShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        }.getOrDefault(false)
    }
}

@Composable
fun LockInTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    updateSystemBars: Boolean = true,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) LockInDarkColorScheme else LockInLightColorScheme
    val extendedColors = if (useDark) {
        LockInExtendedColors(
            secondaryBackground = DarkSecondaryBackground,
            card = DarkCard,
            elevated = DarkElevated,
            divider = DarkDivider,
            accentMuted = DarkAccentMuted,
            accentHighlight = DarkAccent,
            warning = DarkWarning,
            warningContainer = DarkWarningContainer,
            info = DarkInfo,
            isDark = true
        )
    } else {
        LockInExtendedColors(
            secondaryBackground = LightSecondaryBackground,
            card = LightCard,
            elevated = LightElevated,
            divider = LightDivider,
            accentMuted = LightAccentMuted,
            accentHighlight = LightAccentBright,
            warning = LightWarning,
            warningContainer = LightWarningContainer,
            info = LightInfo,
            isDark = false
        )
    }

    val view = LocalView.current
    if (updateSystemBars && !view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(LocalLockInColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LockInTypography,
            shapes = LockInShapes,
            content = content
        )
    }
}
