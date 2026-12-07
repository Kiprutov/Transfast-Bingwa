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

@Immutable
data class BingwaSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val heroStart: Color,
    val heroEnd: Color
)

val LocalBingwaColors = staticCompositionLocalOf {
    BingwaSemanticColors(
        success = EmeraldPrimary,
        onSuccess = Color.White,
        successContainer = EmeraldContainerLight,
        warning = AmberWarning,
        onWarning = Color(0xFF1F1600),
        warningContainer = AmberContainerLight,
        heroStart = EmeraldDeep,
        heroEnd = EmeraldPrimary
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF002110),
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = TealLight,
    onSecondary = Color(0xFF00201D),
    secondaryContainer = Color(0xFF134E4A),
    onSecondaryContainer = Color(0xFF99F6E4),
    tertiary = AmberWarning,
    onTertiary = Color(0xFF291800),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = CrimsonBright,
    onError = Color(0xFF450A0A),
    errorContainer = CrimsonContainerDark,
    onErrorContainer = Color(0xFFFECACA)
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = Color(0xFF022C17),
    secondary = TealSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = AmberWarning,
    onTertiary = Color(0xFF261700),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val BingwaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BingwaAutoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        BingwaSemanticColors(
            success = EmeraldBright,
            onSuccess = Color(0xFF002110),
            successContainer = EmeraldContainerDark,
            warning = AmberWarning,
            onWarning = Color(0xFF1F1600),
            warningContainer = AmberContainerDark,
            heroStart = Color(0xFF043D24),
            heroEnd = Color(0xFF075935)
        )
    } else {
        BingwaSemanticColors(
            success = EmeraldPrimary,
            onSuccess = Color.White,
            successContainer = EmeraldContainerLight,
            warning = AmberWarning,
            onWarning = Color(0xFF1F1600),
            warningContainer = AmberContainerLight,
            heroStart = EmeraldDeep,
            heroEnd = EmeraldPrimary
        )
    }

    CompositionLocalProvider(LocalBingwaColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = BingwaShapes,
            content = content
        )
    }
}
