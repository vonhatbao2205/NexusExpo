package com.nexus.expo.feature.immersive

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
import com.nexus.expo.designsystem.component.MapControlButton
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

/** On-demand 3D model: the Filament engine is created when this screen opens and released when it closes. */
@Composable
fun ImmersiveRouteScreen(levelId: Int, objectId: String?, onBack: () -> Unit, vm: ImmersiveViewModel = hiltViewModel()) {
    val venue by vm.venue.collectAsStateWithLifecycle()
    var exploded by rememberSaveable { mutableStateOf(levelId == 2) }
    var night by rememberSaveable { mutableStateOf(vm.night) }
    val c = NexusTheme.colors
    Box(Modifier.fillMaxSize().background(if (night) c.background else androidx.compose.ui.graphics.Color(0xFFE9E4D9))) {
        val v = venue
        if (v == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = c.ink)
        } else {
            Venue3DView(v, highlightId = objectId, exploded = exploded, night = night, modifier = Modifier.fillMaxSize())
        }
        Row(Modifier.fillMaxWidth().systemBarsPadding().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            MapControlButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.immersive_title), style = NexusTheme.type.title, color = c.ink)
                Text(stringResource(R.string.immersive_hint), style = NexusTheme.type.caption, color = c.inkSoft)
            }
        }
        Column(Modifier.align(Alignment.BottomEnd).systemBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MapControlButton(Icons.Rounded.Layers, stringResource(R.string.cd_explode_levels), { exploded = !exploded }, active = exploded)
            MapControlButton(Icons.Rounded.NightsStay, stringResource(R.string.cd_night_mode), { night = !night }, active = night)
        }
    }
}
