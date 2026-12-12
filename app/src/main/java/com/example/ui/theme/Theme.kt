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
    val goodContainer: Color,
    val onGoodContainer: Color,
    val alert: Color,
    val alertContainer: Color,
    val onAlertContainer: Color,
    val warn: Color,
    val warnContainer: Color,
    val onWarnContainer: Color,
    val muted: Color,
    val cardBorder: Color,
    val softSurface: Color,
    val isDark: Boolean
)

val LocalSemanticColors = staticCompositionLocalOf {
    SemanticFinanceColors(
        good = EmeraldLight,
        goodContainer = EmeraldContainerLight,
        onGoodContainer = OnEmeraldContainerLight,
        alert = CoralLight,
        alertContainer = CoralContainerLight,
        onAlertContainer = OnCoralContainerLight,
        warn = AmberLight,
        warnContainer = AmberContainerLight,
        onWarnContainer = OnAmberContainerLight,
        muted = LightMuted,
        cardBorder = LightOutline,
        softSurface = LightSurfaceVariant,
        isDark = false
    )
}

internal val MeezaniLightColors = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD4ECFA),
    onTertiaryContainer = Color(0xFF063247),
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
    onPrimary = Color(0xFF042E20),
    primaryContainer = Color(0xFF0F4D3B),
    onPrimaryContainer = Color(0xFFBDF7E1),
    secondary = DarkSecondary,
    onSecondary = Color(0xFF3A2404),
    secondaryContainer = Color(0xFF4A3510),
    onSecondaryContainer = Color(0xFFFCE6BE),
    tertiary = DarkTertiary,
    onTertiary = Color(0xFF042B3D),
    tertiaryContainer = Color(0xFF0E4159),
    onTertiaryContainer = Color(0xFFCDECFB),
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
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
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
            goodContainer = EmeraldContainerDark,
            onGoodContainer = OnEmeraldContainerDark,
            alert = CoralDark,
            alertContainer = CoralContainerDark,
            onAlertContainer = OnCoralContainerDark,
            warn = AmberDark,
            warnContainer = AmberContainerDark,
            onWarnContainer = OnAmberContainerDark,
            muted = DarkMuted,
            cardBorder = DarkOutline,
            softSurface = DarkSurfaceVariant,
            isDark = true
        )
    } else {
        SemanticFinanceColors(
            good = EmeraldLight,
            goodContainer = EmeraldContainerLight,
            onGoodContainer = OnEmeraldContainerLight,
            alert = CoralLight,
            alertContainer = CoralContainerLight,
            onAlertContainer = OnCoralContainerLight,
            warn = AmberLight,
            warnContainer = AmberContainerLight,
            onWarnContainer = OnAmberContainerLight,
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
