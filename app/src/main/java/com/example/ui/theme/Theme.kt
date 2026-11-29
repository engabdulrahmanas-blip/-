package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.domain.model.ThemeMode

@Immutable
data class SemanticFinanceColors(
    val good: Color,
    val alert: Color,
    val warn: Color,
    val muted: Color,
    val cardBorder: Color,
    val softSurface: Color,
    val isDark: Boolean
)

val LocalSemanticColors = staticCompositionLocalOf {
    SemanticFinanceColors(
        good = EmeraldLight,
        alert = CoralLight,
        warn = AmberLight,
        muted = LightMuted,
        cardBorder = LightOutline,
        softSurface = LightSurfaceVariant,
        isDark = false
    )
}

internal val MeezaniLightColors = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E6FF),
    onPrimaryContainer = Color(0xFF142159),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE7FF),
    onSecondaryContainer = Color(0xFF281261),
    tertiary = LightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD2F5E8),
    onTertiaryContainer = Color(0xFF063826),
    background = LightBackground,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightMuted,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = LightSurfaceContainer,
    outline = LightOutline,
    outlineVariant = LightOutline,
    error = LightError,
    onError = Color.White
)

internal val MeezaniDarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Color(0xFF0A143A),
    primaryContainer = Color(0xFF24336E),
    onPrimaryContainer = Color(0xFFDEE4FF),
    secondary = DarkSecondary,
    onSecondary = Color(0xFF1C0C4F),
    secondaryContainer = Color(0xFF33266B),
    onSecondaryContainer = Color(0xFFEDE7FF),
    tertiary = DarkTertiary,
    onTertiary = Color(0xFF032D1E),
    tertiaryContainer = Color(0xFF0E4733),
    onTertiaryContainer = Color(0xFFB5F5DC),
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMuted,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = DarkError,
    onError = Color(0xFF3D0611)
)

private val MeezaniShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun MeezaniTheme(
    themeMode: ThemeMode = ThemeMode.AUTO,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.AUTO -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val colorScheme = if (darkTheme) MeezaniDarkColors else MeezaniLightColors
    val semanticColors = if (darkTheme) {
        SemanticFinanceColors(
            good = EmeraldDark,
            alert = CoralDark,
            warn = AmberDark,
            muted = DarkMuted,
            cardBorder = DarkOutline,
            softSurface = DarkSurfaceVariant,
            isDark = true
        )
    } else {
        SemanticFinanceColors(
            good = EmeraldLight,
            alert = CoralLight,
            warn = AmberLight,
            muted = LightMuted,
            cardBorder = LightOutline,
            softSurface = LightSurfaceVariant,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = MeezaniShapes,
            content = content
        )
    }
}
