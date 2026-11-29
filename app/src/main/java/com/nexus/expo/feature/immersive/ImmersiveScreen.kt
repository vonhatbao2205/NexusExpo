package com.nexus.expo.feature.immersive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.nexus.expo.designsystem.component.IconCircle
import com.nexus.expo.designsystem.theme.Elevation
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.auroraBackground
import com.nexus.expo.designsystem.theme.nexusClickable
import com.nexus.expo.designsystem.theme.nexusShadow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.nexus.expo.R
import com.nexus.expo.core.ExpoClock
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.model.repository.VenueRepository
import com.nexus.expo.model.venue.Venue
import com.nexus.expo.venue3d.Venue3DView
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class ImmersiveViewModel @Inject constructor(venueRepository: VenueRepository, clock: ExpoClock) : ViewModel() {
    val venue = MutableStateFlow<Venue?>(null)
    val night = clock.time.value.isEvening
    init { viewModelScope.launch { venue.value = venueRepository.venue() } }
}

/**
 * On-demand 3D model: the Filament engine is created when this screen opens and released when it closes.
 * The chrome floats over the model: a title capsule, a glass control capsule (separate levels / night lighting)
 * and, when the visitor arrived from a booth, a card naming the highlighted object.
 *
 * Two separate switches drive the look. The app theme decides the chrome and the backdrop, so a dark app never
 * opens on a pale sky. Night lighting dims the model itself; it starts on in the evening or with a dark theme, and
 * the visitor can still turn it off.
 */
@Composable
fun ImmersiveRouteScreen(levelId: Int, objectId: String?, onBack: () -> Unit, vm: ImmersiveViewModel = hiltViewModel()) {
    val venue by vm.venue.collectAsStateWithLifecycle()
    var exploded by rememberSaveable { mutableStateOf(levelId == 2) }
    val c = NexusTheme.colors
    var night by rememberSaveable { mutableStateOf(vm.night || c.isDark) }
    val dark = night || c.isDark
    com.nexus.expo.ui.StatusBarOverDarkContent(dark)
    val sky = when {
        night -> Modifier.auroraBackground(Color(0xFF060914), c.auroraStart.copy(alpha = 0.45f), c.auroraMid.copy(alpha = 0.30f), Color(0xFF0E2A4A).copy(alpha = 0.8f))
        // dark theme with day lighting: a dusk backdrop that ends on the app's own background
        c.isDark -> Modifier.background(Brush.verticalGradient(listOf(Color(0xFF1C2438), Color(0xFF121827), c.background)))
        else -> Modifier.background(Brush.verticalGradient(listOf(Color(0xFFD5E2F4), Color(0xFFEAF0F8), Color(0xFFF5F6FA))))
    }
    Box(Modifier.fillMaxSize().then(sky)) {
        val v = venue
        AnimatedVisibility(v == null, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.Center)) {
            CircularProgressIndicator(color = if (dark) Color.White else c.signal)
        }
        if (v != null) {
            Venue3DView(v, highlightId = objectId, exploded = exploded, night = night, modifier = Modifier.fillMaxSize())
        }
        val fg = if (dark) Color.White else c.ink
        val sub = if (dark) Color.White.copy(alpha = 0.7f) else c.inkSoft
        val capsule = if (dark) Color(0xFF151A28).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.86f)
        val rim = if (dark) Color.White.copy(alpha = 0.10f) else Color.White
        Row(
            Modifier.fillMaxWidth().systemBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconCircle(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onClick = onBack, size = 44.dp,
                background = capsule, tint = fg, modifier = Modifier.nexusShadow(Elevation.Medium, CircleShape))
            Spacer(Modifier.width(10.dp))
            Column(
                Modifier.weight(1f).nexusShadow(Elevation.Medium, NexusShapes.pill).clip(NexusShapes.pill).background(capsule)
                    .border(1.dp, rim, NexusShapes.pill).padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Text(stringResource(R.string.immersive_title), style = NexusTheme.type.titleSmall, color = fg, maxLines = 1)
                Text(stringResource(R.string.immersive_hint), style = NexusTheme.type.caption, color = sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val target = v?.objectById?.get(objectId)
            AnimatedVisibility(target != null, enter = NexusMotion.riseIn, exit = fadeOut()) {
                target ?: return@AnimatedVisibility
                val zone = v?.zoneById?.get(target.zoneId)
                Row(
                    Modifier.padding(bottom = 12.dp).nexusShadow(Elevation.Medium, NexusShapes.card).clip(NexusShapes.card).background(capsule)
                        .border(1.dp, rim, NexusShapes.card).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(c.signal))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(target.name, style = NexusTheme.type.bodyStrong, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(target.code, zone?.name, v?.levels?.firstOrNull { it.id == target.levelId }?.name).joinToString(" · "),
                            style = NexusTheme.type.caption, color = sub, maxLines = 1)
                    }
                }
            }
            Row(
                Modifier.nexusShadow(Elevation.High, NexusShapes.pill).clip(NexusShapes.pill).background(capsule)
                    .border(1.dp, rim, NexusShapes.pill).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ToggleChip(Icons.Rounded.Layers, stringResource(R.string.cd_explode_levels), exploded, dark) { exploded = !exploded }
                ToggleChip(Icons.Rounded.NightsStay, stringResource(R.string.cd_night_mode), night, dark) { night = !night }
            }
        }
    }
}

@Composable
private fun ToggleChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, dark: Boolean, onClick: () -> Unit) {
    val c = NexusTheme.colors
    val bg by animateColorAsState(if (on) c.signal else Color.Transparent, label = "toggleBg")
    // c.onSignal is near-black in the dark theme (its signal is a light indigo), so the "on" state follows it
    val fg by animateColorAsState(if (on) c.onSignal else if (dark) Color.White.copy(alpha = 0.85f) else c.ink, label = "toggleFg")
    Row(
        Modifier.clip(NexusShapes.pill).background(bg).nexusClickable(pressedScale = 0.94f, haptic = true, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = NexusTheme.type.label, color = fg, maxLines = 1)
    }
}
