package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val ShahryarLightColors = lightColorScheme(
    primary = TurquoisePrimary,
    onPrimary = Color.White,
    primaryContainer = TurquoiseContainer,
    onPrimaryContainer = OnTurquoiseContainer,
    secondary = TerracottaSecondary,
    onSecondary = Color.White,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = OnTerracottaContainer,
    tertiary = SaffronGold,
    onTertiary = Color.White,
    tertiaryContainer = SaffronContainer,
    onTertiaryContainer = OnSaffronContainer,
    background = KahgelCream,
    onBackground = WarmCharcoal,
    surface = WarmParchment,
    onSurface = WarmCharcoal,
    surfaceVariant = AdobeSand,
    onSurfaceVariant = MutedWalnut,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = WarmParchment,
    surfaceContainer = AdobeSand,
    surfaceContainerHigh = SoftClay,
    outline = ClayBorder,
    outlineVariant = SoftClay,
    error = PomegranateRed,
    onError = Color.White,
    errorContainer = PomegranateContainer,
    onErrorContainer = OnPomegranateContainer
)

private val ShahryarDarkColors = darkColorScheme(
    primary = DarkTurquoise,
    onPrimary = Color(0xFF003638),
    primaryContainer = DarkTurquoiseContainer,
    onPrimaryContainer = Color(0xFF9EEFF2),
    secondary = DarkTerracotta,
    onSecondary = Color(0xFF42190A),
    secondaryContainer = DarkTerracottaContainer,
    onSecondaryContainer = Color(0xFFFFD8C8),
    tertiary = DarkSaffron,
    onTertiary = Color(0xFF3E2800),
    tertiaryContainer = DarkSaffronContainer,
    onTertiaryContainer = Color(0xFFFFDF9E),
    background = DarkAdobeBg,
    onBackground = DarkParchmentText,
    surface = DarkAdobeSurface,
    onSurface = DarkParchmentText,
    surfaceVariant = DarkAdobeVariant,
    onSurfaceVariant = DarkMutedSand,
    outline = Color(0xFF5E4E3E),
    error = Color(0xFFF28B8B),
    onError = Color(0xFF541010),
    errorContainer = Color(0xFF6B1E1E),
    onErrorContainer = Color(0xFFFFDADA)
)

val ShahryarShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ShahryarTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ShahryarDarkColors else ShahryarLightColors
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ShahryarTypography,
            shapes = ShahryarShapes,
            content = content
        )
    }
}
