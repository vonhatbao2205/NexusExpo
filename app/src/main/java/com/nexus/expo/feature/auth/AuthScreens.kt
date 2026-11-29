package com.nexus.expo.feature.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.nexus.expo.designsystem.theme.Elevation
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.auroraBackground
import com.nexus.expo.designsystem.theme.nexusShadow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.ButtonTone
import com.nexus.expo.designsystem.component.IconCircle
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.model.user.AuthError
import com.nexus.expo.model.user.AuthState
import com.nexus.expo.ui.NexusMark
import kotlinx.coroutines.delay

private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

/**
 * Text field: muted fill that turns white with a brand outline while focused, an animated error line and a short
 * horizontal shake whenever a new error appears.
 */
@Composable
fun NexusTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    error: String? = null,
) {
    val c = NexusTheme.colors
    var visible by rememberSaveable { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(error) {
        if (error != null) {
            for (x in listOf(10f, -8f, 6f, -4f, 0f)) shake.animateTo(x, tween(55))
        }
    }
    val border by animateColorAsState(
        when { error != null -> c.danger; focused -> c.signal; else -> c.line }, tween(NexusMotion.MEDIUM), label = "fieldBorder",
    )
    val fill by animateColorAsState(if (focused) c.surface else c.surfaceMuted, tween(NexusMotion.MEDIUM), label = "fieldFill")
    Column(modifier.fillMaxWidth().graphicsLayer { translationX = shake.value * density }) {
        Text(label, style = NexusTheme.type.label, color = if (focused) c.signal else c.inkSoft)
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().height(54.dp).clip(NexusShapes.field).background(fill)
                .border(if (focused || error != null) 1.5.dp else 1.dp, border, NexusShapes.field).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value, onValueChange, singleLine = true, textStyle = NexusTheme.type.body.copy(color = c.ink),
                cursorBrush = SolidColor(c.signal), modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
                keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboardType),
                visualTransformation = if (password && !visible) PasswordVisualTransformation() else VisualTransformation.None,
            )
            if (password) {
                Icon(if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, stringResource(R.string.cd_toggle_password),
                    tint = c.inkSoft, modifier = Modifier.size(36.dp).clip(CircleShape).androidxClick { visible = !visible }.padding(8.dp))
            }
        }
        AnimatedVisibility(error != null) {
            Text(error.orEmpty(), style = NexusTheme.type.caption, color = c.danger, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

private fun Modifier.androidxClick(onClick: () -> Unit): Modifier = this.then(Modifier.clickableNoRipple(onClick))

@Composable
private fun BrandMark(size: androidx.compose.ui.unit.Dp = 60.dp) {
    val c = NexusTheme.colors
    Box(
        Modifier.size(size).nexusShadow(Elevation.Medium, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(c.surface),
        contentAlignment = Alignment.Center,
    ) {
        NexusMark(first = c.ink, second = c.signal, modifier = Modifier.size(size * 0.6f))
    }
}

/** Shared frame for the auth flow: aurora glow behind the header and a gentle rise-in of the content. */
@Composable
private fun AuthScaffold(onBack: (() -> Unit)?, content: @Composable () -> Unit) {
    val c = NexusTheme.colors
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(NexusMotion.LONG + 80, easing = NexusMotion.EmphasizedDecelerate)) }
    Box(
        Modifier.fillMaxSize()
            .auroraBackground(c.background, c.auroraStart.copy(alpha = 0.26f), c.auroraEnd.copy(alpha = 0.16f), c.accent.copy(alpha = 0.14f), c.auroraStart.copy(alpha = 0.5f))
            .systemBarsPadding().imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)
                .graphicsLayer { alpha = appear.value; translationY = (1f - appear.value) * 24.dp.toPx() },
        ) {
            if (onBack != null) {
                IconCircle(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onClick = onBack, size = 40.dp,
                    background = c.surface, modifier = Modifier.nexusShadow(Elevation.Low, CircleShape))
            } else BrandMark()
            Spacer(Modifier.height(28.dp))
            content()
        }
    }
}

@Composable
fun errorText(e: AuthError?): String? = e?.let {
    stringResource(when (it) {
        AuthError.INVALID_CREDENTIALS -> R.string.err_invalid_credentials
        AuthError.EMAIL_NOT_CONFIRMED -> R.string.err_not_confirmed
        AuthError.EMAIL_TAKEN -> R.string.err_email_taken
        AuthError.WEAK_PASSWORD -> R.string.err_weak_password
        AuthError.SAME_PASSWORD -> R.string.err_same_password
        AuthError.INVALID_EMAIL -> R.string.err_invalid_email
        AuthError.RATE_LIMITED -> R.string.err_rate_limited
        AuthError.SIGNUP_UNAVAILABLE -> R.string.err_signup_unavailable
        AuthError.NETWORK -> R.string.err_network
        AuthError.UNKNOWN -> R.string.err_unknown
    })
}

@Composable
fun SignInScreen(
    onSignedIn: () -> Unit,
    onCreateAccount: () -> Unit,
    onForgot: () -> Unit,
    onNeedsConfirmation: (String) -> Unit,
    vm: AuthViewModel = hiltViewModel(),
) {
    val st by vm.state.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) {
        vm.eventFlow.collect { e -> when (e) { AuthEvent.SignedIn -> onSignedIn(); is AuthEvent.NeedsConfirmation -> onNeedsConfirmation(e.email) } }
    }
    val c = NexusTheme.colors
    val emailOk = EMAIL.matches(email.trim())
    AuthScaffold(null) {
        Text(stringResource(R.string.signin_title), style = NexusTheme.type.display, color = c.ink)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.signin_body), style = NexusTheme.type.body, color = c.inkSoft)
        Spacer(Modifier.height(28.dp))
        NexusTextField(email, { email = it; vm.clearError() }, stringResource(R.string.field_email), keyboardType = KeyboardType.Email)
        Spacer(Modifier.height(14.dp))
        NexusTextField(password, { password = it; vm.clearError() }, stringResource(R.string.field_password), password = true, error = errorText(st.error))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            NexusButton(stringResource(R.string.forgot_password), onForgot, tone = ButtonTone.Ghost, compact = true)
        }
        Spacer(Modifier.height(12.dp))
        NexusButton(stringResource(R.string.sign_in), { vm.signIn(email, password) }, enabled = emailOk && password.length >= 6,
            loading = st.loading, tone = ButtonTone.Signal, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        NexusButton(stringResource(R.string.create_account), onCreateAccount, tone = ButtonTone.Primary, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(26.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(1.dp).background(c.line))
            Text("  " + stringResource(R.string.or) + "  ", style = NexusTheme.type.caption, color = c.inkFaint)
            Box(Modifier.weight(1f).height(1.dp).background(c.line))
        }
        Spacer(Modifier.height(18.dp))
        NexusButton(stringResource(R.string.continue_as_guest), vm::continueAsGuest, tone = ButtonTone.Secondary, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.guest_note), style = NexusTheme.type.caption, color = c.inkFaint, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    }
}

@Composable
fun SignUpScreen(onBack: () -> Unit, onSignedIn: () -> Unit, onNeedsConfirmation: (String) -> Unit, vm: AuthViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) {
        vm.eventFlow.collect { e -> when (e) { AuthEvent.SignedIn -> onSignedIn(); is AuthEvent.NeedsConfirmation -> onNeedsConfirmation(e.email) } }
    }
    val c = NexusTheme.colors
    val rules = PasswordPolicy.met(password)
    AuthScaffold(onBack) {
        Text(stringResource(R.string.signup_title), style = NexusTheme.type.display, color = c.ink)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.signup_body), style = NexusTheme.type.body, color = c.inkSoft)
        Spacer(Modifier.height(26.dp))
        NexusTextField(name, { name = it.take(80) }, stringResource(R.string.field_name))
        Spacer(Modifier.height(14.dp))
        NexusTextField(email, { email = it; vm.clearError() }, stringResource(R.string.field_email), keyboardType = KeyboardType.Email,
            error = if (email.isNotBlank() && !EMAIL.matches(email.trim())) stringResource(R.string.err_invalid_email) else null)
        Spacer(Modifier.height(14.dp))
        NexusTextField(password, { password = it; vm.clearError() }, stringResource(R.string.field_password), password = true, error = errorText(st.error))
        Spacer(Modifier.height(10.dp))
        PasswordChecklist(rules)
        Spacer(Modifier.height(24.dp))
        NexusButton(stringResource(R.string.create_account), { vm.signUp(name, email, password) },
            enabled = name.isNotBlank() && EMAIL.matches(email.trim()) && PasswordPolicy.isValid(password), loading = st.loading, tone = ButtonTone.Signal,
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.terms_note), style = NexusTheme.type.caption, color = c.inkFaint)
    }
}

/** The five Supabase password requirements as chips that tick themselves off while the visitor types. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PasswordChecklist(met: Set<PasswordPolicy.Rule>) {
    val c = NexusTheme.colors
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PasswordPolicy.Rule.entries.forEach { rule ->
            val ok = rule in met
            val fg by animateColorAsState(if (ok) c.success else c.inkSoft, tween(NexusMotion.MEDIUM), label = "ruleFg")
            val bg by animateColorAsState(if (ok) c.success.copy(alpha = 0.12f) else c.surfaceMuted, tween(NexusMotion.MEDIUM), label = "ruleBg")
            Row(
                Modifier.clip(NexusShapes.pill).background(bg).padding(start = 8.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.animation.AnimatedContent(ok, label = "ruleIcon") { done ->
                    Icon(
                        if (done) androidx.compose.material.icons.Icons.Rounded.CheckCircle else androidx.compose.material.icons.Icons.Rounded.RadioButtonUnchecked,
                        null, tint = fg, modifier = Modifier.size(14.dp),
                    )
                }
                Spacer(Modifier.width(5.dp))
                Text(
                    stringResource(when (rule) {
                        PasswordPolicy.Rule.LENGTH -> R.string.pw_rule_length
                        PasswordPolicy.Rule.LOWER -> R.string.pw_rule_lower
                        PasswordPolicy.Rule.UPPER -> R.string.pw_rule_upper
                        PasswordPolicy.Rule.DIGIT -> R.string.pw_rule_digit
                        PasswordPolicy.Rule.SYMBOL -> R.string.pw_rule_symbol
                    }),
                    style = NexusTheme.type.caption, color = fg,
                )
            }
        }
    }
}

@Composable
fun VerifyEmailScreen(email: String, onBackToSignIn: () -> Unit, vm: AuthViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    var cooldown by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(cooldown) { if (cooldown > 0) { delay(1000); cooldown-- } }
    val c = NexusTheme.colors
    AuthScaffold(onBackToSignIn) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(c.signalSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MarkEmailRead, null, tint = c.signal, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.verify_title), style = NexusTheme.type.display, color = c.ink)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.verify_body, email), style = NexusTheme.type.body, color = c.inkSoft)
        AnimatedVisibility(st.info) { Text(stringResource(R.string.verify_resent), style = NexusTheme.type.caption, color = c.success, modifier = Modifier.padding(top = 10.dp)) }
        errorText(st.error)?.let { Text(it, style = NexusTheme.type.caption, color = c.danger, modifier = Modifier.padding(top = 10.dp)) }
        Spacer(Modifier.height(26.dp))
        NexusButton(stringResource(R.string.verify_done), onBackToSignIn, tone = ButtonTone.Signal, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        NexusButton(
            if (cooldown > 0) stringResource(R.string.resend_in, cooldown) else stringResource(R.string.resend_email),
            { vm.resend(email); cooldown = 60 }, tone = ButtonTone.Secondary, enabled = cooldown == 0, loading = st.loading, modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun ForgotPasswordScreen(onBack: () -> Unit, vm: AuthViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    val c = NexusTheme.colors
    AuthScaffold(onBack) {
        Text(stringResource(R.string.forgot_title), style = NexusTheme.type.display, color = c.ink)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.forgot_body), style = NexusTheme.type.body, color = c.inkSoft)
        Spacer(Modifier.height(26.dp))
        NexusTextField(email, { email = it; vm.clearError() }, stringResource(R.string.field_email), keyboardType = KeyboardType.Email, error = errorText(st.error))
        AnimatedVisibility(st.info) { Text(stringResource(R.string.forgot_sent), style = NexusTheme.type.caption, color = c.success, modifier = Modifier.padding(top = 10.dp)) }
        Spacer(Modifier.height(22.dp))
        NexusButton(stringResource(R.string.send_reset), { vm.sendReset(email) }, enabled = EMAIL.matches(email.trim()), loading = st.loading,
            tone = ButtonTone.Signal, modifier = Modifier.fillMaxWidth())
    }
}

/**
 * Reached from a password-reset link, which has already signed the visitor in. They choose the new password here
 * (same rules as sign-up, typed twice) or cancel, which signs them out again. After saving, the screen confirms
 * the change and continues to the app.
 */
@Composable
fun ResetPasswordScreen(onDone: () -> Unit, vm: AuthViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    val auth by vm.authState.collectAsStateWithLifecycle()
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    val c = NexusTheme.colors
    val email = (auth as? AuthState.SignedIn)?.profile?.email.orEmpty()
    AuthScaffold(null) {
        if (st.info) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(c.success.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.CheckCircle, null, tint = c.success, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.reset_done_title), style = NexusTheme.type.display, color = c.ink)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.reset_done_body), style = NexusTheme.type.body, color = c.inkSoft)
            Spacer(Modifier.height(26.dp))
            NexusButton(stringResource(R.string.reset_continue), onDone, tone = ButtonTone.Signal, modifier = Modifier.fillMaxWidth())
        } else {
            Box(Modifier.size(64.dp).clip(CircleShape).background(c.signalSoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.LockReset, null, tint = c.signal, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.reset_title), style = NexusTheme.type.display, color = c.ink)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.reset_body, email), style = NexusTheme.type.body, color = c.inkSoft)
            Spacer(Modifier.height(26.dp))
            NexusTextField(password, { password = it; vm.clearError() }, stringResource(R.string.field_new_password), password = true, error = errorText(st.error))
            Spacer(Modifier.height(10.dp))
            PasswordChecklist(PasswordPolicy.met(password))
            Spacer(Modifier.height(14.dp))
            NexusTextField(confirm, { confirm = it; vm.clearError() }, stringResource(R.string.field_confirm_password), password = true,
                error = if (confirm.isNotEmpty() && confirm != password) stringResource(R.string.err_password_mismatch) else null)
            Spacer(Modifier.height(24.dp))
            NexusButton(stringResource(R.string.reset_save), { vm.updatePassword(password) },
                enabled = PasswordPolicy.isValid(password) && confirm == password, loading = st.loading, tone = ButtonTone.Signal,
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            NexusButton(stringResource(R.string.reset_cancel), { vm.cancelPasswordRecovery() }, tone = ButtonTone.Secondary, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** A confirmation or reset link that could not be used, shown over whatever screen is open. */
@Composable
fun AuthLinkFailedDialog(onDismiss: () -> Unit) {
    val c = NexusTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = NexusShapes.card,
        icon = { Icon(Icons.Rounded.LinkOff, null, tint = c.danger) },
        title = { Text(stringResource(R.string.link_failed_title), style = NexusTheme.type.title, color = c.ink) },
        text = { Text(stringResource(R.string.link_failed_body), style = NexusTheme.type.body, color = c.inkSoft) },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.link_failed_ok), color = c.signal) } },
    )
}
