package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Official LoyalChat Color Palette
val PrimaryBlue = Color(0xFF087BF0)
val SkyBlue = Color(0xFF38BDF8)
val BrightBlue = Color(0xFF00A8FF)
val DeepNavy = Color(0xFF102A56)
val LightBlueBackground = Color(0xFFEFF8FF)
val PaleBlue = Color(0xFFF5FAFF)
val PureWhite = Color(0xFFFFFFFF)
val BorderBlue = Color(0xFFDCEBFA)
val SecondaryText = Color(0xFF718096)

// Supporting Semantic Tokens
val IncomingBubbleBg = Color(0xFFE6F3FF)
val SoftBlueTint = Color(0xFFD8EEFF)
val LightSkyHighlight = Color(0xFFBAE6FD)
val DarkNavySurface = Color(0xFF0B1F42)
val OnlineAccent = Color(0xFF00A8FF)
val MissedCallRed = Color(0xFFEF4444)
val SoftRedSurface = Color(0xFFFEE2E2)
val OutgoingCallTeal = Color(0xFF0284C7)
val GoldBadge = Color(0xFFF59E0B)

// Brand Gradients
val LoyalChatPrimaryGradient = Brush.linearGradient(
    colors = listOf(PrimaryBlue, SkyBlue)
)

val LoyalChatVerticalGradient = Brush.verticalGradient(
    colors = listOf(PrimaryBlue, BrightBlue, SkyBlue)
)

val LoyalChatHeroGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF0666CC), PrimaryBlue, SkyBlue)
)

val LoyalChatCallGradient = Brush.verticalGradient(
    colors = listOf(DeepNavy, Color(0xFF0C3A7A), PrimaryBlue)
)

val LoyalChatSoftSurfaceGradient = Brush.verticalGradient(
    colors = listOf(LightBlueBackground, PaleBlue, PureWhite)
)
