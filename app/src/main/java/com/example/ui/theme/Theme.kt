package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LoyalChatLightColorScheme = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = PureWhite,
    primaryContainer = SoftBlueTint,
    onPrimaryContainer = DeepNavy,
    secondary = SkyBlue,
    onSecondary = PureWhite,
    secondaryContainer = IncomingBubbleBg,
    onSecondaryContainer = DeepNavy,
    tertiary = BrightBlue,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = DeepNavy,
    surface = PureWhite,
    onSurface = DeepNavy,
    surfaceVariant = LightBlueBackground,
    onSurfaceVariant = SecondaryText,
    outline = BorderBlue,
    outlineVariant = Color(0xFFEAF0F7),
    error = MissedCallRed,
    onError = PureWhite,
    errorContainer = SoftRedSurface,
    onErrorContainer = Color(0xFF991B1B)
)

private val LoyalChatDarkColorScheme = darkColorScheme(
    primary = SkyBlue,
    onPrimary = DeepNavy,
    primaryContainer = Color(0xFF0A4B94),
    onPrimaryContainer = LightBlueBackground,
    secondary = PrimaryBlue,
    onSecondary = PureWhite,
    secondaryContainer = Color(0xFF153463),
    onSecondaryContainer = LightSkyHighlight,
    tertiary = BrightBlue,
    onTertiary = DeepNavy,
    background = Color(0xFF09172E),
    onBackground = PureWhite,
    surface = DarkNavySurface,
    onSurface = PureWhite,
    surfaceVariant = Color(0xFF142B52),
    onSurfaceVariant = Color(0xFFA9C1E0),
    outline = Color(0xFF254578),
    outlineVariant = Color(0xFF1C355E),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

val LoyalChatShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun LoyalChatTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) LoyalChatDarkColorScheme else LoyalChatLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = LoyalChatTypography,
        shapes = LoyalChatShapes,
        content = content
    )
}
