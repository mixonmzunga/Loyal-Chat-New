package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val ChatHeaderWaveGradient = Brush.horizontalGradient(
    colors = listOf(
        Color(0xFF00A6FF),
        Color(0xFF007BFF),
        Color(0xFF0064F5)
    )
)

val ChatHeaderVerticalWaveGradient = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF00AEFF),
        Color(0xFF007BFF),
        Color(0xFF0064F5)
    )
)

val ChatSkyBubbleLight = Color(0xFFC2E5FF)
val ChatSkyBubbleDark = Color(0xFF15487A)
val ChatWallpaperBgLight = Color(0xFFEAF4FC)
val ChatWallpaperBgDark = Color(0xFF0B1626)
val ChatDatePillLight = Color(0xFFC5E3FA)
val ChatDatePillDark = Color(0xFF1A314C)
val ChatPreviewSlateLight = Color(0xFF215287)
val ChatReadTickBlue = Color(0xFF007BFF)
val ChatOnlineGreen = Color(0xFF16B92A)

/**
 * Smooth organic S-wave bottom contour matching the LoyalChat curved blue header bar.
 */
fun curvedWaveHeaderShape(waveDepthPx: Float = 26f): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val d = waveDepthPx.coerceAtMost(h * 0.28f)
    moveTo(0f, 0f)
    lineTo(w, 0f)
    lineTo(w, h - d * 0.55f)
    cubicTo(
        w * 0.78f, h + d * 0.35f,
        w * 0.62f, h - d * 1.15f,
        w * 0.42f, h - d * 0.35f
    )
    cubicTo(
        w * 0.24f, h + d * 0.40f,
        w * 0.10f, h - d * 0.65f,
        0f, h - d * 0.55f
    )
    close()
}

/**
 * Directional speech bubble shape with a crisp top-left tail (incoming)
 * or top-right tail (outgoing).
 */
class ChatBubbleTailShape(
    private val isFromMe: Boolean,
    private val cornerRadius: Dp = 18.dp,
    private val tailWidth: Dp = 7.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val r = with(density) { cornerRadius.toPx() }.coerceAtMost(size.height / 2f)
        val tw = with(density) { tailWidth.toPx() }.coerceAtMost(size.width * 0.18f)
        val th = (tw * 1.35f).coerceAtMost(size.height * 0.45f)

        val path = Path().apply {
            if (isFromMe) {
                val bodyRight = (size.width - tw).coerceAtLeast(r * 2f)
                addRoundRect(
                    RoundRect(
                        rect = Rect(0f, 0f, bodyRight, size.height),
                        topLeft = CornerRadius(r, r),
                        topRight = CornerRadius(4f, 4f),
                        bottomRight = CornerRadius(r, r),
                        bottomLeft = CornerRadius(r, r)
                    )
                )
                moveTo(bodyRight - r * 0.35f, 0f)
                lineTo(size.width, 0f)
                quadraticTo(
                    bodyRight + tw * 0.15f, th * 0.55f,
                    bodyRight, th
                )
                close()
            } else {
                val bodyLeft = tw
                addRoundRect(
                    RoundRect(
                        rect = Rect(bodyLeft, 0f, size.width, size.height),
                        topLeft = CornerRadius(4f, 4f),
                        topRight = CornerRadius(r, r),
                        bottomRight = CornerRadius(r, r),
                        bottomLeft = CornerRadius(r, r)
                    )
                )
                moveTo(bodyLeft + r * 0.35f, 0f)
                lineTo(0f, 0f)
                quadraticTo(
                    bodyLeft - tw * 0.15f, th * 0.55f,
                    bodyLeft, th
                )
                close()
            }
        }
        return Outline.Generic(path)
    }
}

/**
 * Subtle icy-blue tiled doodle wallpaper (paper planes, smileys, hearts, stars, cameras)
 * drawn natively in Compose Canvas for crisp rendering at any density with zero APK bloat.
 */
@Composable
fun ChatDoodleWallpaper(
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isDarkTheme) ChatWallpaperBgDark else ChatWallpaperBgLight
    val strokeColor = if (isDarkTheme) {
        Color(0xFF60A5FA).copy(alpha = 0.08f)
    } else {
        Color(0xFF7CB6E8).copy(alpha = 0.24f)
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        val cell = 64.dp.toPx()
        val stroke = Stroke(
            width = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        val cols = (size.width / cell).toInt() + 2
        val rows = (size.height / cell).toInt() + 2

        for (row in 0 until rows) {
            val xShift = if (row % 2 == 0) 0f else cell * 0.45f
            for (col in 0 until cols) {
                val cx = col * cell + xShift + cell * 0.35f
                val cy = row * cell + cell * 0.38f
                val motif = (row * 5 + col * 3) % 6
                val angle = when (motif) {
                    0 -> -18f
                    1 -> 8f
                    2 -> -10f
                    3 -> 14f
                    4 -> -14f
                    else -> 10f
                }
                translate(left = cx, top = cy) {
                    rotate(degrees = angle, pivot = Offset.Zero) {
                        when (motif) {
                            0 -> drawPaperPlane(strokeColor, stroke, cell * 0.25f)
                            1 -> drawSmiley(strokeColor, stroke, cell * 0.20f)
                            2 -> drawHeart(strokeColor, stroke, cell * 0.18f)
                            3 -> drawStar(strokeColor, stroke, cell * 0.17f)
                            4 -> drawMiniCamera(strokeColor, stroke, cell * 0.21f)
                            else -> drawSpeechBubble(strokeColor, stroke, cell * 0.19f)
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawPaperPlane(color: Color, stroke: Stroke, s: Float) {
    val path = Path().apply {
        moveTo(-s, -s * 0.15f)
        lineTo(s, -s * 0.75f)
        lineTo(s * 0.28f, s * 0.85f)
        lineTo(-s * 0.08f, s * 0.20f)
        close()
        moveTo(s, -s * 0.75f)
        lineTo(-s * 0.08f, s * 0.20f)
    }
    drawPath(path, color = color, style = stroke)
}

private fun DrawScope.drawSmiley(color: Color, stroke: Stroke, r: Float) {
    drawCircle(color = color, radius = r, center = Offset.Zero, style = stroke)
    drawCircle(color = color, radius = r * 0.11f, center = Offset(-r * 0.34f, -r * 0.20f))
    drawCircle(color = color, radius = r * 0.11f, center = Offset(r * 0.34f, -r * 0.20f))
    drawArc(
        color = color,
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(-r * 0.48f, -r * 0.32f),
        size = Size(r * 0.96f, r * 0.82f),
        style = stroke
    )
}

private fun DrawScope.drawHeart(color: Color, stroke: Stroke, s: Float) {
    val path = Path().apply {
        moveTo(0f, s * 0.78f)
        cubicTo(-s * 1.15f, s * 0.12f, -s * 0.95f, -s * 0.90f, 0f, -s * 0.32f)
        cubicTo(s * 0.95f, -s * 0.90f, s * 1.15f, s * 0.12f, 0f, s * 0.78f)
        close()
    }
    drawPath(path, color = color, style = stroke)
}

private fun DrawScope.drawStar(color: Color, stroke: Stroke, outer: Float) {
    val inner = outer * 0.48f
    val path = Path()
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) outer else inner
        val rad = (-90.0 + i * 36.0) * PI / 180.0
        val x = (cos(rad) * radius).toFloat()
        val y = (sin(rad) * radius).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color, style = stroke)
}

private fun DrawScope.drawMiniCamera(color: Color, stroke: Stroke, s: Float) {
    drawRoundRect(
        color = color,
        topLeft = Offset(-s, -s * 0.58f),
        size = Size(s * 2f, s * 1.32f),
        cornerRadius = CornerRadius(s * 0.32f, s * 0.32f),
        style = stroke
    )
    drawCircle(color = color, radius = s * 0.36f, center = Offset(0f, s * 0.08f), style = stroke)
}

private fun DrawScope.drawSpeechBubble(color: Color, stroke: Stroke, s: Float) {
    val path = Path().apply {
        addRoundRect(
            RoundRect(
                left = -s,
                top = -s * 0.65f,
                right = s,
                bottom = s * 0.52f,
                cornerRadius = CornerRadius(s * 0.42f, s * 0.42f)
            )
        )
        moveTo(-s * 0.45f, s * 0.52f)
        lineTo(-s * 0.75f, s * 0.90f)
        lineTo(-s * 0.12f, s * 0.52f)
    }
    drawPath(path, color = color, style = stroke)
}
