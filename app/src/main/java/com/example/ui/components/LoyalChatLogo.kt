package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrightBlue
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyBlue

/**
 * Official LoyalChat logo:
 * Two overlapping speech bubbles in a blue & sky-blue gradient (#087BF0 -> #38BDF8)
 * with three crisp white dots inside the primary bubble.
 */
@Composable
fun LoyalChatLogo(
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    useWhiteBorder: Boolean = false
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        val bubbleGradient = Brush.linearGradient(
            colors = listOf(PrimaryBlue, BrightBlue, SkyBlue),
            start = Offset(0f, h),
            end = Offset(w, 0f)
        )

        val backBubbleGradient = Brush.linearGradient(
            colors = listOf(Color(0xFF0A6EE0), SkyBlue),
            start = Offset(w * 0.3f, h),
            end = Offset(w, h * 0.25f)
        )

        // Back speech bubble (bottom-right, tail pointing right-down)
        val backCx = w * 0.65f
        val backCy = h * 0.60f
        val backRx = w * 0.28f
        val backRy = h * 0.25f
        val backPath = Path().apply {
            addOval(
                Rect(
                    left = backCx - backRx,
                    top = backCy - backRy,
                    right = backCx + backRx,
                    bottom = backCy + backRy
                )
            )
            // Tail on bottom-right
            moveTo(backCx + backRx * 0.42f, backCy + backRy * 0.65f)
            lineTo(backCx + backRx * 0.96f, backCy + backRy * 1.15f)
            lineTo(backCx + backRx * 0.78f, backCy + backRy * 0.35f)
            close()
        }
        drawPath(path = backPath, brush = backBubbleGradient)

        // Crisp separation gap behind front bubble
        val frontCx = w * 0.43f
        val frontCy = h * 0.45f
        val frontRx = w * 0.37f
        val frontRy = h * 0.33f

        val frontPath = Path().apply {
            addOval(
                Rect(
                    left = frontCx - frontRx,
                    top = frontCy - frontRy,
                    right = frontCx + frontRx,
                    bottom = frontCy + frontRy
                )
            )
            // Tail on bottom-left
            moveTo(frontCx - frontRx * 0.62f, frontCy + frontRy * 0.52f)
            lineTo(frontCx - frontRx * 0.95f, frontCy + frontRy * 1.18f)
            lineTo(frontCx - frontRx * 0.22f, frontCy + frontRy * 0.85f)
            close()
        }

        // White divider halo so overlapping bubble cleanly separates
        drawPath(
            path = frontPath,
            color = if (useWhiteBorder) PureWhite else Color(0xFFF2F9FF),
            style = Stroke(width = w * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        drawPath(path = frontPath, brush = bubbleGradient)

        // Three crisp white dots inside the front bubble
        val dotRadius = w * 0.056f
        val dotSpacing = w * 0.165f
        val dotY = frontCy
        listOf(-dotSpacing, 0f, dotSpacing).forEach { dx ->
            drawCircle(
                color = PureWhite,
                radius = dotRadius,
                center = Offset(frontCx + dx, dotY)
            )
        }
    }
}

@Composable
fun LoyalChatWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 24.sp,
    lightModeOnDarkBg: Boolean = false
) {
    val loyalColor = if (lightModeOnDarkBg) PureWhite else MaterialTheme.colorScheme.onBackground
    val chatColor = if (lightModeOnDarkBg) Color(0xFFBAE6FD) else PrimaryBlue

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = loyalColor,
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.ExtraBold
                    )
                ) {
                    append("Loyal")
                }
                withStyle(
                    SpanStyle(
                        color = chatColor,
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.ExtraBold
                    )
                ) {
                    append("Chat")
                }
            },
            fontSize = fontSize,
            letterSpacing = (-0.5).sp
        )
    }
}
