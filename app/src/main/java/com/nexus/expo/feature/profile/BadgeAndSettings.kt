package com.nexus.expo.feature.profile

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.nexus.expo.BuildConfig
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.ButtonTone
import com.nexus.expo.designsystem.component.FilterChip
import com.nexus.expo.designsystem.component.IconCircle
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.component.SectionHeader
import com.nexus.expo.designsystem.component.SegmentedTabs
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.feature.auth.NexusTextField
import com.nexus.expo.model.user.AuthState
import com.nexus.expo.model.user.ThemeMode

/** Full-screen entry badge with a QR code; screen brightness is maxed while it is shown. */
@Composable
fun BadgeScreen(onBack: () -> Unit, vm: ProfileViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity
    DisposableEffect(Unit) {
        val w = activity?.window
        val old = w?.attributes?.screenBrightness
        w?.attributes = w?.attributes?.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL }
        onDispose { w?.attributes = w?.attributes?.apply { screenBrightness = old ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE } }
    }
    val ui = st
    val profile = (ui?.auth as? AuthState.SignedIn)?.profile
    val name = profile?.displayName ?: stringResource(R.string.guest_name)
    val payload = "NEXUS26|${profile?.id ?: "GUEST"}|${profile?.badgeTier ?: "visitor"}"
    val matrix = remember(payload) {
        QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 1))
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF070A12)).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth()) { IconCircle(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onClick = onBack, background = Color.White.copy(alpha = 0.12f), tint = Color.White) }
            Spacer(Modifier.height(18.dp))
            Column(
                Modifier.widthIn(max = 380.dp).fillMaxWidth().clip(RoundedCornerShape(32.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF1A2140), Color(0xFF3B4BFF), Color(0xFFC08A3E))))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.size(64.dp)) {
                    drawCircle(Color.White, size.minDimension * 0.32f, style = Stroke(5f))
                    drawOval(Color(0xFFB7C0FF), Offset(size.width * 0.04f, size.height * 0.36f), Size(size.width * 0.92f, size.height * 0.28f), style = Stroke(3f))
                    drawCircle(Color.White, size.minDimension * 0.08f)
                }
                Text("NEXUS EXPO 2026", style = NexusTheme.type.overline, color = Color.White.copy(alpha = 0.85f))
                Spacer(Modifier.height(18.dp))
                Box(Modifier.fillMaxWidth(0.82f).aspectRatio(1f).clip(RoundedCornerShape(22.dp)).background(Color.White).padding(14.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val n = matrix.width
                        val cell = size.minDimension / n
                        for (y in 0 until n) for (x in 0 until n) if (matrix.get(x, y)) {
                            drawRect(Color(0xFF0B0E16), Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(name, style = NexusTheme.type.headline, color = Color.White)
                Text((profile?.badgeTier ?: "visitor").uppercase() + " · " + stringResource(R.string.badge_days), style = NexusTheme.type.label, color = Color.White.copy(alpha = 0.85f))
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.badge_hint), style = NexusTheme.type.caption, color = Color.White.copy(alpha = 0.7f))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, vm: ProfileViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val c = NexusTheme.colors
    val context = LocalContext.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val ui = st ?: return Box(Modifier.fillMaxSize().background(c.background))
    val s = ui.settings
    Column(Modifier.fillMaxSize().background(c.background).verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.statusBars).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconCircle(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onClick = onBack)
            Spacer(Modifier.size(12.dp))
            Text(stringResource(R.string.settings), style = NexusTheme.type.headline, color = c.ink)
        }
        Spacer(Modifier.height(22.dp))
        SectionHeader(stringResource(R.string.appearance))
        Spacer(Modifier.height(8.dp))
        SegmentedTabs(
            listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
            s.themeMode.ordinal, { i -> vm.updateSettings { it.copy(themeMode = ThemeMode.entries[i]) } }, Modifier.fillMaxWidth(),
        )
        SettingSwitch(stringResource(R.string.reduce_motion), stringResource(R.string.reduce_motion_d), s.reduceMotion) { v -> vm.updateSettings { it.copy(reduceMotion = v) } }
        if (Build.VERSION.SDK_INT >= 33) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                context.startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS).setData(android.net.Uri.parse("package:${context.packageName}")))
            }.padding(vertical = 14.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.language), style = NexusTheme.type.bodyStrong, color = c.ink)
                    Text(stringResource(R.string.language_d), style = NexusTheme.type.caption, color = c.inkSoft)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        SectionHeader(stringResource(R.string.notifications))
        SettingSwitch(stringResource(R.string.session_reminders), stringResource(R.string.session_reminders_d), s.remindersEnabled) { v -> vm.updateSettings { it.copy(remindersEnabled = v) } }
        if (s.remindersEnabled) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 30).forEach { m -> FilterChip(stringResource(R.string.minutes_before, m), s.reminderLeadMin == m, { vm.updateSettings { it.copy(reminderLeadMin = m) } }) }
            }
        }
        Spacer(Modifier.height(16.dp))
        SectionHeader(stringResource(R.string.navigation_settings))
        SettingSwitch(stringResource(R.string.step_free), stringResource(R.string.step_free_d), s.stepFreeRoutes) { v -> vm.updateSettings { it.copy(stepFreeRoutes = v) } }
        Spacer(Modifier.height(16.dp))
        SectionHeader(stringResource(R.string.about))
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.about_body), style = NexusTheme.type.caption, color = c.inkSoft)
        Spacer(Modifier.height(10.dp))
        ui.venue.zones.forEach { z ->
            z.inspiredBy.forEach { insp ->
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(hexColor(z.color)))
                    Spacer(Modifier.size(8.dp))
                    Text("${z.shortName}: ${insp.event} (${insp.city})", style = NexusTheme.type.caption, color = c.inkSoft)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("NEXUS Expo ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = NexusTheme.type.caption, color = c.inkFaint)
        if (ui.auth is AuthState.SignedIn) {
            Spacer(Modifier.height(24.dp))
            SectionHeader(stringResource(R.string.danger_zone))
            Spacer(Modifier.height(8.dp))
            NexusButton(stringResource(R.string.delete_account), { confirmDelete = true }, tone = ButtonTone.Danger, loading = busy, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(24.dp))
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_account_q)) },
            text = { Text(stringResource(R.string.delete_account_body)) },
            confirmButton = { TextButton({ confirmDelete = false; vm.deleteAccount() }) { Text(stringResource(R.string.delete), color = c.danger) } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SettingSwitch(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = NexusTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = NexusTheme.type.bodyStrong, color = c.ink)
            Text(body, style = NexusTheme.type.caption, color = c.inkSoft)
        }
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = c.ink, checkedThumbColor = c.background))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditProfileScreen(onBack: () -> Unit, vm: ProfileViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val c = NexusTheme.colors
    val ui = st ?: return Box(Modifier.fillMaxSize().background(c.background))
    val p = (ui.auth as? AuthState.SignedIn)?.profile
    var name by rememberSaveable { mutableStateOf(p?.displayName.orEmpty()) }
    var company by rememberSaveable { mutableStateOf(p?.company.orEmpty()) }
    var title by rememberSaveable { mutableStateOf(p?.jobTitle.orEmpty()) }
    var interests by rememberSaveable { mutableStateOf(p?.interests.orEmpty()) }
    LaunchedEffect(Unit) { vm.eventFlow.collect { if (it == "saved") onBack() } }
    Column(Modifier.fillMaxSize().background(c.background).verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.statusBars).imePadding().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconCircle(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onClick = onBack)
            Spacer(Modifier.size(12.dp))
            Text(stringResource(R.string.edit_profile), style = NexusTheme.type.headline, color = c.ink)
        }
        Spacer(Modifier.height(22.dp))
        NexusTextField(name, { name = it.take(80) }, stringResource(R.string.field_name))
        Spacer(Modifier.height(12.dp))
        NexusTextField(company, { company = it.take(120) }, stringResource(R.string.field_company))
        Spacer(Modifier.height(12.dp))
        NexusTextField(title, { title = it.take(120) }, stringResource(R.string.field_job_title))
        Spacer(Modifier.height(18.dp))
        SectionHeader(stringResource(R.string.interests))
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ui.venue.zones.filter { it.id !in setOf("CORE", "CONFERENCE") }.forEach { z ->
                FilterChip(z.shortName, z.id in interests, { interests = if (z.id in interests) interests - z.id else interests + z.id }, dot = hexColor(z.color))
            }
        }
        Spacer(Modifier.height(28.dp))
        NexusButton(stringResource(R.string.save), { vm.saveProfile(name, company, title, interests) }, loading = busy, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth())
    }
}
