package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path

/**
 * Rich flowing blue wave backdrop for Splash, Onboarding, Auth, and Verification screens.
 * Matches the sky-blue & layered flowing wave visual identity from the LoyalChat brand showcase.
 */
@Composable
fun LoyalChatWaveBackground(
    modifier: Modifier = Modifier,
    isDarkHero: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val baseBg = if (isDarkHero) {
        Brush.verticalGradient(
            colors = listOf(Color(0xFFD8EEFF), Color(0xFFEFF8FF), Color(0xFFF8FCFF))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFFE3F2FF), Color(0xFFF2F9FF), Color(0xFFFAFDFF))
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft top-right ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SkyBlue.copy(alpha = 0.24f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.9f, h * 0.08f),
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = Offset(w * 0.9f, h * 0.08f)
            )

            // Soft top-left decorative circle
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        PrimaryBlue.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.08f, h * 0.22f),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(w * 0.08f, h * 0.22f)
            )

            // Flowing wave layer 1 (soft sky-blue accent along bottom edge)
            val wave1 = Path().apply {
                moveTo(0f, h * 0.91f)
                cubicTo(
                    w * 0.28f, h * 0.87f,
                    w * 0.68f, h * 0.95f,
                    w, h * 0.90f
                )
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = wave1,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SkyBlue.copy(alpha = 0.30f),
                        PrimaryBlue.copy(alpha = 0.35f)
                    ),
                    start = Offset(0f, h * 0.88f),
                    end = Offset(w, h)
                )
            )

            // Flowing wave layer 2 (vibrant blue ribbon at bottom edge)
            val wave2 = Path().apply {
                moveTo(0f, h * 0.95f)
                cubicTo(
                    w * 0.35f, h * 0.99f,
                    w * 0.65f, h * 0.91f,
                    w, h * 0.95f
                )
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = wave2,
                brush = Brush.linearGradient(
                    colors = listOf(
                        PrimaryBlue.copy(alpha = 0.85f),
                        BrightBlue.copy(alpha = 0.92f)
                    ),
                    start = Offset(0f, h * 0.92f),
                    end = Offset(w, h)
                )
            )
        }
        content()
    }
}

/**
 * Subtle pale-blue layered background for main authenticated app screens
 * (Home, Chats, Conversations, News, Profile, Settings).
 */
@Composable
fun LoyalChatAppBackground(
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.background
    val topGlow = if (isDarkTheme) PrimaryBlue.copy(alpha = 0.14f) else SkyBlue.copy(alpha = 0.16f)
    val bottomWave = if (isDarkTheme) PrimaryBlue.copy(alpha = 0.08f) else SoftBlueTint.copy(alpha = 0.75f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(topGlow, Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.05f),
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = Offset(w * 0.88f, h * 0.05f)
            )

            val subtleWave = Path().apply {
                moveTo(0f, h * 0.84f)
                cubicTo(
                    w * 0.3f, h * 0.78f,
                    w * 0.72f, h * 0.91f,
                    w, h * 0.83f
                )
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = subtleWave,
                color = bottomWave
            )
        }
        content()
    }
}
