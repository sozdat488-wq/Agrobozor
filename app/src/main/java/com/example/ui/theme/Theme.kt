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
    primary = AgroEmerald,
    onPrimary = Color.White,
    primaryContainer = AgroMintSoft,
    onPrimaryContainer = AgroEmeraldDark,
    secondary = AgroGold,
    onSecondary = Color(0xFF1F1600),
    secondaryContainer = AgroGoldSoft,
    onSecondaryContainer = AgroGoldDark,
    tertiary = AgroViolet,
    onTertiary = Color.White,
    tertiaryContainer = AgroVioletSoft,
    onTertiaryContainer = AgroViolet,
    error = AgroCoral,
    onError = Color.White,
    errorContainer = AgroCoralSoft,
    onErrorContainer = Color(0xFF991B1B),
    background = AgroCanvasLight,
    onBackground = AgroTextPrimaryLight,
    surface = AgroCardLight,
    onSurface = AgroTextPrimaryLight,
    surfaceVariant = AgroCardMutedLight,
    onSurfaceVariant = AgroTextSecondaryLight,
    outline = AgroBorderLight,
    outlineVariant = Color(0xFFE7EFE9)
)

private val DarkColorScheme = darkColorScheme(
    primary = AgroEmeraldLight,
    onPrimary = Color(0xFF042916),
    primaryContainer = Color(0xFF0F3D26),
    onPrimaryContainer = Color(0xFFBBF7D0),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF281900),
    secondaryContainer = Color(0xFF422E05),
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = Color(0xFFC4B5FD),
    onTertiary = Color(0xFF2E1065),
    tertiaryContainer = Color(0xFF3B1F7A),
    onTertiaryContainer = Color(0xFFEDE9FE),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = AgroCanvasDark,
    onBackground = AgroTextPrimaryDark,
    surface = AgroCardDark,
    onSurface = AgroTextPrimaryDark,
    surfaceVariant = AgroCardElevatedDark,
    onSurfaceVariant = AgroTextSecondaryDark,
    outline = AgroBorderDark,
    outlineVariant = Color(0xFF1F3128)
)

val AgroShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun AgroBozorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AgroTypography,
        shapes = AgroShapes,
        content = content
    )
}
