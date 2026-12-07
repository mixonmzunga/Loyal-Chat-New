package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Container-width breakpoints aligned with Material 3 Window Size Classes,
 * derived via BoxWithConstraints (never LocalConfiguration) so multi-window,
 * foldables, tablets, and split-screen resize smoothly.
 */
enum class AdaptiveWidthTier {
    /** Very narrow phones or split-screen (< 360dp) */
    NARROW,
    /** Standard and large handheld phones (360dp..599dp) */
    COMPACT,
    /** Unfolded foldables, small tablets, landscape phones (600dp..839dp) */
    MEDIUM,
    /** Large tablets and ChromeOS displays (>= 840dp) */
    EXPANDED
}

fun adaptiveWidthTier(availableWidth: Dp): AdaptiveWidthTier = when {
    availableWidth < 360.dp -> AdaptiveWidthTier.NARROW
    availableWidth < 600.dp -> AdaptiveWidthTier.COMPACT
    availableWidth < 840.dp -> AdaptiveWidthTier.MEDIUM
    else -> AdaptiveWidthTier.EXPANDED
}

fun adaptiveHorizontalPadding(availableWidth: Dp): Dp = when {
    availableWidth < 350.dp -> 12.dp
    availableWidth < 600.dp -> 16.dp
    availableWidth < 840.dp -> 22.dp
    else -> 28.dp
}

fun adaptiveGridColumns(availableWidth: Dp, minColumns: Int = 2, maxColumns: Int = 4): Int {
    val computed = when {
        availableWidth >= 800.dp -> 4
        availableWidth >= 540.dp -> 3
        else -> 2
    }
    return computed.coerceIn(minColumns, maxColumns)
}

/**
 * Centers content on medium/expanded screens (foldables, tablets, landscape)
 * with a clean readable max width while filling 100% width on phones.
 */
@Composable
fun AdaptiveContentContainer(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 740.dp,
    fillMaxHeight: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = if (fillMaxHeight) modifier.fillMaxSize() else modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = (if (fillMaxHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .widthIn(max = maxWidth),
            content = content
        )
    }
}

/**
 * Provides the adaptive tier and horizontal padding computed from the current container width.
 */
@Composable
fun AdaptiveBox(
    modifier: Modifier = Modifier,
    content: @Composable (availableWidth: Dp, availableHeight: Dp, tier: AdaptiveWidthTier, horizontalPadding: Dp) -> Unit
) {
    BoxWithConstraints(modifier = modifier) {
        val tier = adaptiveWidthTier(maxWidth)
        val hPad = adaptiveHorizontalPadding(maxWidth)
        content(maxWidth, maxHeight, tier, hPad)
    }
}
