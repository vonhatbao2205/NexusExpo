package com.nexus.expo.feature.profile

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.rounded.Accessible
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import com.nexus.expo.designsystem.component.GroupedList
import com.nexus.expo.designsystem.component.ListRow
import com.nexus.expo.designsystem.theme.Elevation
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.auroraBackground
import com.nexus.expo.designsystem.theme.hologram
import com.nexus.expo.designsystem.theme.nexusShadow
import com.nexus.expo.ui.sharedContainer
import com.nexus.expo.ui.NexusMark
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.State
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
import com.google.zxing.common.BitMatrix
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

/**
 * Full-screen entry pass. The card rises in on open, a soft light sweep crosses it once, and the screen brightness is
 * maxed while it is shown so gate scanners read the QR code reliably.
 */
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
    val c = NexusTheme.colors
    com.nexus.expo.ui.StatusBarOverDarkContent(true)
    val ui = st
    val profile = (ui?.auth as? AuthState.SignedIn)?.profile
    val name = profile?.displayName?.ifBlank { null } ?: stringResource(R.string.guest_name)
    val payload = "NEXUS26|${profile?.id ?: "GUEST"}|${profile?.badgeTier ?: "visitor"}"
    val matrix = remember(payload) {
        QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 1))
    }
    val holo = com.nexus.expo.ui.rememberHoloPhase()
    val appear = remember { Animatable(0f) }
    val sweep = remember { Animatable(-0.4f) }
    val viaShared = com.nexus.expo.ui.LocalSharedTransitionScope.current != null
    LaunchedEffect(Unit) {
        if (viaShared) appear.snapTo(1f)
        else appear.animateTo(1f, tween(NexusMotion.LONG + 120, easing = NexusMotion.EmphasizedDecelerate))
        sweep.animateTo(1.4f, tween(1100, easing = NexusMotion.Emphasized))
    }
    Box(
        Modifier.fillMaxSize()
            .auroraBackground(Color(0xFF06080F), c.auroraStart.copy(alpha = 0.55f), c.auroraEnd.copy(alpha = 0.32f), c.accent.copy(alpha = 0.35f), c.auroraStart)
            .systemBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconCircle(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onClick = onBack,
                    background = Color.White.copy(alpha = 0.12f), tint = Color.White, size = 40.dp)
                Spacer(Modifier.weight(1f))
                Text(stringResource(R.string.badge_title), style = NexusTheme.type.titleSmall, color = Color.White)
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(40.dp))
            }
            val tier = (profile?.badgeTier ?: "visitor").uppercase()
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                // In landscape the pass lies on its side, so the QR code keeps the full height instead of being cut off.
                val sideways = maxWidth > maxHeight
                val surface = Modifier.ticketSurface(appear, sweep, holo, sideways)
                if (sideways) {
                    val height = (maxHeight - 12.dp).coerceAtMost(360.dp)
                    Row(
                        Modifier.align(Alignment.Center).width((height * 2.2f).coerceAtMost(maxWidth)).height(height).then(surface),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                            TicketHeader(tier)
                            TicketHolder(name, Alignment.Start)
                        }
                        // the perforation runs down the middle of this gap
                        Spacer(Modifier.width(48.dp))
                        TicketQr(matrix, Modifier.fillMaxHeight().aspectRatio(1f))
                    }
                } else {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.weight(0.6f))
                        Column(Modifier.widthIn(max = 380.dp).fillMaxWidth().then(surface), horizontalAlignment = Alignment.CenterHorizontally) {
                            TicketHeader(tier)
                            Spacer(Modifier.height(40.dp))
                            TicketQr(matrix, Modifier.fillMaxWidth(0.8f).aspectRatio(1f))
                            Spacer(Modifier.height(20.dp))
                            TicketHolder(name, Alignment.CenterHorizontally)
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * The pass itself: aurora card with a hologram, a one-off light sweep, rings in the corner and the ticket notches
 * with a dashed perforation. Upright, the perforation crosses under the header; [sideways], it runs down between the
 * details and the QR code, whose square takes the card's full inner height.
 */
@Composable
private fun Modifier.ticketSurface(appear: Animatable<Float, *>, sweep: Animatable<Float, *>, holo: State<Float>, sideways: Boolean): Modifier {
    val c = NexusTheme.colors
    return this
        .graphicsLayer {
            alpha = appear.value
            translationY = (1f - appear.value) * 80.dp.toPx()
            rotationX = (1f - appear.value) * 18f
            cameraDistance = 16f * density
        }
        .sharedContainer("pass", RoundedCornerShape(30.dp))
        .clip(RoundedCornerShape(30.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF151B3A), c.auroraStart, c.auroraMid, c.auroraEnd)))
        .hologram(holo, strength = 0.9f, overContent = false)
        .drawWithContent {
            drawContent()
            // one-off light sweep
            val x = size.width * sweep.value
            drawRect(Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.Transparent),
                start = Offset(x - size.width * 0.25f, 0f), end = Offset(x + size.width * 0.25f, size.height),
            ))
        }
        .drawBehind {
            val center = Offset(size.width * 0.9f, size.height * 0.05f)
            for (i in 1..6) drawCircle(Color.White.copy(alpha = 0.07f), radius = size.minDimension * 0.14f * i, center = center, style = Stroke(1.dp.toPx()))
            val notch = 12.dp.toPx()
            val inset = 20.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))
            val line = Color.White.copy(alpha = 0.35f)
            if (sideways) {
                // middle of the 48 dp gap before the QR square (24 dp padding on each side)
                val x = size.width - size.height
                drawCircle(Color(0xFF06080F), notch, Offset(x, 0f))
                drawCircle(Color(0xFF06080F), notch, Offset(x, size.height))
                drawLine(line, Offset(x, inset), Offset(x, size.height - inset), 1.5.dp.toPx(), pathEffect = dash)
            } else {
                val y = 118.dp.toPx()
                drawCircle(Color(0xFF06080F), notch, Offset(0f, y))
                drawCircle(Color(0xFF06080F), notch, Offset(size.width, y))
                drawLine(line, Offset(inset, y), Offset(size.width - inset, y), 1.5.dp.toPx(), pathEffect = dash)
            }
        }
        .padding(24.dp)
}

/** Brand mark, event name and days, and the holder's tier tag. */
@Composable
private fun TicketHeader(tier: String) {
    Row(Modifier.fillMaxWidth().height(70.dp), verticalAlignment = Alignment.CenterVertically) {
        NexusMark(first = Color.White, second = Color(0xFFB7C0FF), modifier = Modifier.size(36.dp))
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text("NEXUS EXPO 2026", style = NexusTheme.type.overline, color = Color.White.copy(alpha = 0.85f))
            Text(stringResource(R.string.badge_days), style = NexusTheme.type.label, color = Color.White)
        }
        Text(
            tier, style = NexusTheme.type.overline, color = Color(0xFF0D1220),
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

/** The entry QR code on a white tile, sized by [modifier] (always a square). */
@Composable
private fun TicketQr(matrix: BitMatrix, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(24.dp)).background(Color.White).padding(16.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val n = matrix.width
            val cell = size.minDimension / n
            for (y in 0 until n) for (x in 0 until n) if (matrix.get(x, y)) {
                drawRoundRect(Color(0xFF0B0E16), Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f), CornerRadius(cell * 0.18f))
            }
        }
    }
}

/** Holder name and the scanning hint. */
@Composable
private fun TicketHolder(name: String, alignment: Alignment.Horizontal) {
    Column(horizontalAlignment = alignment) {
        Text(name, style = NexusTheme.type.headline, color = Color.White, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.badge_hint), style = NexusTheme.type.caption, color = Color.White.copy(alpha = 0.75f))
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
    Column(Modifier.fillMaxSize().background(c.background).verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 20.dp, vertical = 12.dp)) {
        BackHeader(stringResource(R.string.settings), onBack)
        Spacer(Modifier.height(22.dp))
        SectionHeader(stringResource(R.string.appearance))
        Spacer(Modifier.height(10.dp))
        GroupedList {
            Column(Modifier.padding(16.dp)) {
                SegmentedTabs(
                    listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                    s.themeMode.ordinal, { i -> vm.updateSettings { it.copy(themeMode = ThemeMode.entries[i]) } }, Modifier.fillMaxWidth(),
                )
            }
            Divider(inset = 16.dp)
            SettingSwitch(Icons.Rounded.Animation, c.accent, stringResource(R.string.reduce_motion), stringResource(R.string.reduce_motion_d), s.reduceMotion) { v -> vm.updateSettings { it.copy(reduceMotion = v) } }
            if (Build.VERSION.SDK_INT >= 33) {
                Divider()
                ListRow(
                    stringResource(R.string.language), icon = Icons.Rounded.Translate, iconTint = c.signal, iconBackground = c.signalSoft,
                    subtitle = stringResource(R.string.language_d),
                    onClick = { context.startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS).setData(android.net.Uri.parse("package:${context.packageName}"))) },
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        SectionHeader(stringResource(R.string.notifications))
        Spacer(Modifier.height(10.dp))
        GroupedList {
            SettingSwitch(Icons.Rounded.NotificationsActive, c.warning, stringResource(R.string.session_reminders), stringResource(R.string.session_reminders_d), s.remindersEnabled) { v -> vm.updateSettings { it.copy(remindersEnabled = v) } }
            AnimatedVisibility(s.remindersEnabled) {
                FlowRow(Modifier.padding(start = 66.dp, end = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 30).forEach { m -> FilterChip(stringResource(R.string.minutes_before, m), s.reminderLeadMin == m, { vm.updateSettings { it.copy(reminderLeadMin = m) } }) }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        SectionHeader(stringResource(R.string.navigation_settings))
        Spacer(Modifier.height(10.dp))
        GroupedList {
            SettingSwitch(Icons.Rounded.Accessible, c.success, stringResource(R.string.step_free), stringResource(R.string.step_free_d), s.stepFreeRoutes) { v -> vm.updateSettings { it.copy(stepFreeRoutes = v) } }
        }
        Spacer(Modifier.height(24.dp))
        SectionHeader(stringResource(R.string.about))
        Spacer(Modifier.height(10.dp))
        GroupedList {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.about_body), style = NexusTheme.type.caption, color = c.inkSoft)
                Spacer(Modifier.height(12.dp))
                ui.venue.zones.forEach { z ->
                    z.inspiredBy.forEach { insp ->
                        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(hexColor(z.color)))
                            Spacer(Modifier.size(10.dp))
                            Text("${z.shortName}: ${insp.event} (${insp.city})", style = NexusTheme.type.caption, color = c.ink)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("NEXUS Expo ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = NexusTheme.type.caption, color = c.inkFaint)
            }
        }
        if (ui.auth is AuthState.SignedIn) {
            Spacer(Modifier.height(24.dp))
            SectionHeader(stringResource(R.string.danger_zone))
            Spacer(Modifier.height(10.dp))
            NexusButton(stringResource(R.string.delete_account), { confirmDelete = true }, tone = ButtonTone.Danger, loading = busy, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(28.dp))
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = c.surface,
            shape = NexusShapes.card,
            title = { Text(stringResource(R.string.delete_account_q), style = NexusTheme.type.title, color = c.ink) },
            text = { Text(stringResource(R.string.delete_account_body), style = NexusTheme.type.body, color = c.inkSoft) },
            confirmButton = { TextButton({ confirmDelete = false; vm.deleteAccount() }) { Text(stringResource(R.string.delete), color = c.danger) } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text(stringResource(R.string.cancel), color = c.ink) } },
        )
    }
}

/** Back button + large title used by secondary screens. */
@Composable
internal fun BackHeader(title: String, onBack: () -> Unit) {
    val c = NexusTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconCircle(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onClick = onBack, size = 40.dp,
            background = c.surface, modifier = Modifier.nexusShadow(Elevation.Low, androidx.compose.foundation.shape.CircleShape))
        Spacer(Modifier.size(14.dp))
        Text(title, style = NexusTheme.type.headline, color = c.ink)
    }
}

@Composable
private fun SettingSwitch(icon: ImageVector, tint: Color, title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = NexusTheme.colors
    ListRow(
        title, subtitle = body, icon = icon, iconTint = tint, iconBackground = tint.copy(alpha = 0.13f),
        onClick = { onChange(!checked) },
        trailing = {
            Switch(
                checked, onChange,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = c.signal, checkedThumbColor = c.onSignal, checkedBorderColor = c.signal,
                    uncheckedTrackColor = c.surfaceMuted, uncheckedThumbColor = c.inkFaint, uncheckedBorderColor = c.lineStrong,
                ),
            )
        },
    )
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
        BackHeader(stringResource(R.string.edit_profile), onBack)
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
        NexusButton(stringResource(R.string.save), { vm.saveProfile(name, company, title, interests) }, tone = ButtonTone.Signal, loading = busy, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth())
    }
}
