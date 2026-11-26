package com.nexus.expo.designsystem.theme

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb

/** AGSL RuntimeShader needs Android 13; every effect here has a gradient fallback for older devices. */
val ShadersSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** Seconds since first composition, advanced every frame while [running]. Read it only in draw lambdas. */
@Composable
fun rememberShaderClock(running: Boolean = true): State<Float> {
    val t = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val start = withFrameNanos { it } - (t.floatValue * 1e9f).toLong()
        while (true) withFrameNanos { now -> t.floatValue = (now - start) / 1e9f }
    }
    return t
}

private const val AURORA = """
uniform float2 size;
uniform float time;
layout(color) uniform half4 base;
layout(color) uniform half4 c1;
layout(color) uniform half4 c2;
layout(color) uniform half4 c3;
layout(color) uniform half4 c4;

half4 main(float2 p) {
    float2 uv = p / size;
    float t = time * 0.12;
    // three soft light sources drifting on Lissajous paths
    float2 a = float2(0.25 + 0.20 * sin(t * 1.3), 0.18 + 0.12 * cos(t * 0.9));
    float2 b = float2(0.85 + 0.12 * cos(t * 1.1), 0.42 + 0.18 * sin(t * 0.7));
    float2 c = float2(0.40 + 0.25 * cos(t * 0.6), 0.85 + 0.10 * sin(t * 1.4));
    float2 asp = float2(size.x / size.y, 1.0);
    float ga = exp(-3.2 * dot((uv - a) * asp, (uv - a) * asp));
    float gb = exp(-3.6 * dot((uv - b) * asp, (uv - b) * asp));
    float gc = exp(-4.0 * dot((uv - c) * asp, (uv - c) * asp));
    // a faint flowing curtain
    float curtain = 0.5 + 0.5 * sin(uv.x * 6.0 + t * 3.0 + sin(uv.y * 5.0 - t * 2.0) * 1.5);
    half3 col = base.rgb;
    col = mix(col, c1.rgb, ga * c1.a);
    col = mix(col, c2.rgb, gb * c2.a);
    col = mix(col, c3.rgb, gc * c3.a);
    col = mix(col, c4.rgb, curtain * 0.18 * c4.a * (1.0 - uv.y));
    return half4(col, 1.0);
}
"""

private const val HOLOGRAM = """
uniform float2 size;
uniform float shift;
uniform float strength;

half4 main(float2 p) {
    float2 uv = p / size;
    float d = uv.x * 0.9 + uv.y * 0.55 + shift;
    half3 rainbow = 0.5 + 0.5 * cos(6.28318 * (d + half3(0.0, 0.33, 0.67)));
    float band = pow(0.5 + 0.5 * sin((uv.x - uv.y * 0.6 + shift * 1.7) * 9.0), 8.0);
    float sheen = smoothstep(0.35, 0.0, abs(uv.x - fract(shift * 0.5) * 1.6 + 0.3 - uv.y * 0.3));
    float a = strength * (0.10 + 0.32 * band + 0.35 * sheen);
    return half4(rainbow * a, a);
}
"""

/**
 * Living aurora backdrop (AGSL): four brand-coloured light pools drifting slowly over [base]. Used behind auth,
 * onboarding and the pass. Below Android 13 it draws static radial glows instead.
 */
fun Modifier.auroraBackground(base: Color, c1: Color, c2: Color, c3: Color, c4: Color = c2, animate: Boolean = true): Modifier = composed {
    val clock = rememberShaderClock(animate && !LocalReduceMotion.current)
    if (ShadersSupported) auroraShader(clock, base, c1, c2, c3, c4)
    else drawWithCache {
        val g1 = Brush.radialGradient(listOf(c1.copy(alpha = c1.alpha * 0.9f), Color.Transparent), Offset(size.width * 0.25f, size.height * 0.18f), size.width * 0.8f)
        val g2 = Brush.radialGradient(listOf(c2.copy(alpha = c2.alpha * 0.8f), Color.Transparent), Offset(size.width * 0.9f, size.height * 0.45f), size.width * 0.7f)
        val g3 = Brush.radialGradient(listOf(c3.copy(alpha = c3.alpha * 0.7f), Color.Transparent), Offset(size.width * 0.4f, size.height * 0.9f), size.width * 0.7f)
        onDrawBehind {
            drawRect(base)
            drawRect(g1); drawRect(g2); drawRect(g3)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.auroraShader(clock: State<Float>, base: Color, c1: Color, c2: Color, c3: Color, c4: Color): Modifier = drawWithCache {
    val shader = RuntimeShader(AURORA)
    shader.setFloatUniform("size", size.width, size.height)
    shader.setColorUniform("base", base.toArgb())
    shader.setColorUniform("c1", c1.toArgb())
    shader.setColorUniform("c2", c2.toArgb())
    shader.setColorUniform("c3", c3.toArgb())
    shader.setColorUniform("c4", c4.toArgb())
    val brush = ShaderBrush(shader)
    onDrawBehind {
        shader.setFloatUniform("time", clock.value)
        drawRect(brush)
    }
}

/**
 * Holographic foil (AGSL): iridescent bands and a travelling sheen whose phase follows [shift] (time, a drag offset or
 * device tilt). With [overContent] false the foil sits on the surface only, under the children, which keeps a QR code
 * on the card at full contrast for gate scanners. Below Android 13 a soft rainbow sweep stands in.
 */
fun Modifier.hologram(shift: State<Float>, strength: Float = 1f, overContent: Boolean = true): Modifier =
    if (ShadersSupported) hologramShader(shift, strength, overContent)
    else drawWithCache {
        onDrawWithContent {
            if (overContent) drawContent()
            val s = shift.value
            val x = size.width * ((s * 0.5f) % 1f) * 1.6f - size.width * 0.3f
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, Color(0x55FF7AD9), Color(0x5579E0FF), Color(0x55FFF27A), Color.Transparent),
                    start = Offset(x - size.width * 0.4f, 0f), end = Offset(x + size.width * 0.4f, size.height),
                ),
                alpha = strength, blendMode = BlendMode.Screen,
            )
            if (!overContent) drawContent()
        }
    }

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.hologramShader(shift: State<Float>, strength: Float, overContent: Boolean): Modifier = drawWithCache {
    val shader = RuntimeShader(HOLOGRAM)
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("strength", strength)
    val brush = ShaderBrush(shader)
    onDrawWithContent {
        if (overContent) drawContent()
        shader.setFloatUniform("shift", shift.value)
        drawRect(brush, blendMode = BlendMode.Screen)
        if (!overContent) drawContent()
    }
}
