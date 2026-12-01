package com.zxn.wallet.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** Subtle two-tone "flat gradient" built from a single base colour (used for icons, cards, chart segments). */
fun flatGradient(base: Color): Brush = Brush.linearGradient(
    colors = listOf(lerp(base, Color.White, 0.14f), lerp(base, Color.Black, 0.16f)),
    start = Offset.Zero,
    end = Offset.Infinite,
)

/** Vertical flat gradient for chart bars between [top] and [bottom] pixel Y. */
fun verticalFlat(base: Color, top: Float, bottom: Float): Brush = Brush.verticalGradient(
    colors = listOf(lerp(base, Color.White, 0.25f), base),
    startY = top,
    endY = bottom,
)
