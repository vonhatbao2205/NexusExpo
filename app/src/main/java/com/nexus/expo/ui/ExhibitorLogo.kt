package com.nexus.expo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexus.expo.core.LogoStore
import com.nexus.expo.designsystem.component.Monogram
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.model.venue.Exhibitor
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface LogoStoreEntryPoint {
    fun logoStore(): LogoStore
}

@Composable
fun rememberLogoStore(): LogoStore {
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    return androidx.compose.runtime.remember { EntryPointAccessors.fromApplication(context, LogoStoreEntryPoint::class.java).logoStore() }
}

/** Exhibitor logo on a white tile; falls back to the brand-coloured monogram while loading or if missing. */
@Composable
fun ExhibitorLogo(exhibitor: Exhibitor, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val store = rememberLogoStore()
    // LogoStore picks the largest power-of-two sample that fits maxPx, so only drop to the 96 px decode when the tile
    // itself is at most 96 px; larger tiles keep the full 192 px asset and stay sharp
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { size.roundToPx() }
    val maxPx = if (px <= 96) 96 else 192
    val logo by produceState<ImageBitmap?>(null, exhibitor.id, maxPx) { value = store.load(exhibitor.id, maxPx = maxPx) }
    val bmp = logo
    if (bmp == null) {
        Monogram(exhibitor.monogram, hexColor(exhibitor.brandColor), modifier, size)
    } else {
        Box(
            modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(Color.White)
                .border(1.dp, NexusTheme.colors.line, RoundedCornerShape(size * 0.28f)).padding(size * 0.06f),
        ) {
            Image(bmp, contentDescription = null, modifier = Modifier.size(size))
        }
    }
}
