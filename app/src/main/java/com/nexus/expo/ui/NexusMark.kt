package com.nexus.expo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.min

/**
 * Left stroke of the Nexus N in the 512-unit design space of `docs/branding/n-colour`, the same path as the launcher
 * icon's vector drawables. The right stroke is this shape turned 180° about the centre (256, 256).
 */
private const val HALF_STROKE =
    "M119,369C133,348 140,326 140,302L140,191C140,159 158,137 184,137C204,137 221,149 239,171L283,226L242,261" +
        "L204,214C199,208 193,210 193,219L193,303C193,337 170,359 119,369Z"

/** Bounds of both strokes together in the design space. */
private val GlyphBounds = Rect(119f, 137f, 393f, 375f)

/**
 * The Nexus N brand mark, fitted and centred in the composable's size. [first] fills the left stroke and [second] the
 * right one, so the mark can follow the app theme: ink and signal give the light "Paper Duo", and the same roles in
 * the night palette give the launcher icon's "Night Duo".
 */
@Composable
fun NexusMark(first: Color, second: Color, modifier: Modifier = Modifier) {
    val stroke = remember { PathParser().parsePathString(HALF_STROKE).toPath() }
    Canvas(modifier) {
        val scale = min(size.width / GlyphBounds.width, size.height / GlyphBounds.height)
        withTransform({
            translate(size.width / 2 - GlyphBounds.center.x * scale, size.height / 2 - GlyphBounds.center.y * scale)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            drawPath(stroke, first)
            rotate(180f, pivot = GlyphBounds.center) { drawPath(stroke, second) }
        }
    }
}
