package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = SlateNavy,
    onPrimary = Color.White,
    primaryContainer = SlateNavyContainer,
    onPrimaryContainer = OnSlateNavyContainer,
    secondary = BurntAmber,
    onSecondary = Color.White,
    secondaryContainer = BurntAmberContainer,
    onSecondaryContainer = OnBurntAmberContainer,
    tertiary = ForestEmerald,
    onTertiary = Color.White,
    tertiaryContainer = ForestEmeraldContainer,
    onTertiaryContainer = OnForestEmeraldContainer,
    error = CrimsonRed,
    onError = Color.White,
    errorContainer = CrimsonRedContainer,
    onErrorContainer = OnCrimsonRedContainer,
    background = WarmPaperBackground,
    onBackground = CharcoalInk,
    surface = WarmPaperSurface,
    onSurface = CharcoalInk,
    surfaceVariant = WarmPaperSurfaceVariant,
    onSurfaceVariant = MutedSlateText,
    outline = WarmPaperOutline,
    outlineVariant = Color(0xFFE5E0D5)
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkSlatePrimary,
    onPrimary = Color(0xFF0A1B29),
    primaryContainer = DarkSlatePrimaryContainer,
    onPrimaryContainer = Color(0xFFD8E5F2),
    secondary = BurntAmberLight,
    onSecondary = Color(0xFF331402),
    secondaryContainer = DarkAmberContainer,
    onSecondaryContainer = Color(0xFFFFE4D3),
    tertiary = Color(0xFF5BD4A5),
    onTertiary = Color(0xFF03281A),
    tertiaryContainer = DarkEmeraldContainer,
    onTertiaryContainer = Color(0xFFD2F3E5),
    error = Color(0xFFFF898B),
    onError = Color(0xFF4F0A0E),
    errorContainer = Color(0xFF73191F),
    onErrorContainer = Color(0xFFFFDAD9),
    background = DarkLedgerBackground,
    onBackground = LightSandText,
    surface = DarkLedgerSurface,
    onSurface = LightSandText,
    surfaceVariant = DarkLedgerSurfaceVariant,
    onSurfaceVariant = MutedSandText,
    outline = DarkLedgerOutline,
    outlineVariant = Color(0xFF283442)
)

val WageLedgerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun WageLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = WageLedgerShapes,
        content = content
    )
}
