package com.nexus.expo.feature.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlinx.coroutines.delay

private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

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
    Column(modifier.fillMaxWidth()) {
        Text(label, style = NexusTheme.type.label, color = c.inkSoft)
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(c.surface)
                .border(1.dp, if (error != null) c.danger else c.line, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value, onValueChange, singleLine = true, textStyle = NexusTheme.type.body.copy(color = c.ink),
                cursorBrush = SolidColor(c.signal), modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboardType),
                visualTransformation = if (password && !visible) PasswordVisualTransformation() else VisualTransformation.None,
            )
            if (password) {
                Icon(if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, stringResource(R.string.cd_toggle_password),
                    tint = c.inkSoft, modifier = Modifier.size(36.dp).clip(CircleShape).androidxClick { visible = !visible }.padding(8.dp))
            }
        }
        if (error != null) {
            Spacer(Modifier.height(4.dp))
            Text(error, style = NexusTheme.type.caption, color = c.danger)
        }
    }
}

private fun Modifier.androidxClick(onClick: () -> Unit): Modifier = this.then(Modifier.clickableNoRipple(onClick))

@Composable
private fun BrandMark(size: androidx.compose.ui.unit.Dp = 56.dp) {
    val c = NexusTheme.colors
    Canvas(Modifier.size(size)) {
        drawCircle(c.ink, this.size.minDimension * 0.3f, style = Stroke(this.size.minDimension * 0.07f))
        drawOval(c.signal, Offset(this.size.width * 0.04f, this.size.height * 0.37f), Size(this.size.width * 0.92f, this.size.height * 0.26f),
            style = Stroke(this.size.minDimension * 0.045f))
        drawCircle(c.gold, this.size.minDimension * 0.09f)
    }
}

@Composable
private fun AuthScaffold(onBack: (() -> Unit)?, content: @Composable () -> Unit) {
    val c = NexusTheme.colors
    Box(Modifier.fillMaxSize().background(c.background).systemBarsPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
            if (onBack != null) IconCircle(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onClick = onBack)
            else BrandMark()
            Spacer(Modifier.height(24.dp))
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
            loading = st.loading, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        NexusButton(stringResource(R.string.create_account), onCreateAccount, tone = ButtonTone.Secondary, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(26.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(1.dp).background(c.line))
            Text("  " + stringResource(R.string.or) + "  ", style = NexusTheme.type.caption, color = c.inkFaint)
            Box(Modifier.weight(1f).height(1.dp).background(c.line))
        }
        Spacer(Modifier.height(18.dp))
        NexusButton(stringResource(R.string.continue_as_guest), vm::continueAsGuest, tone = ButtonTone.Ghost, modifier = Modifier.fillMaxWidth())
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
    val strength = passwordStrength(password)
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
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(4) { i ->
                Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(
                    if (i < strength) listOf(c.danger, c.warning, c.signal, c.success)[strength - 1] else c.line))
            }
        }
        Text(stringResource(R.string.password_rule), style = NexusTheme.type.caption, color = c.inkFaint, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(24.dp))
        NexusButton(stringResource(R.string.create_account), { vm.signUp(name, email, password) },
            enabled = name.isNotBlank() && EMAIL.matches(email.trim()) && password.length >= 8, loading = st.loading, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.terms_note), style = NexusTheme.type.caption, color = c.inkFaint)
    }
}

private fun passwordStrength(p: String): Int {
    if (p.isEmpty()) return 0
    var s = 0
    if (p.length >= 8) s++
    if (p.any { it.isUpperCase() } && p.any { it.isLowerCase() }) s++
    if (p.any { it.isDigit() }) s++
    if (p.any { !it.isLetterOrDigit() } || p.length >= 14) s++
    return s.coerceIn(1, 4)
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
        NexusButton(stringResource(R.string.verify_done), onBackToSignIn, modifier = Modifier.fillMaxWidth())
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
        NexusButton(stringResource(R.string.send_reset), { vm.sendReset(email) }, enabled = EMAIL.matches(email.trim()), loading = st.loading, modifier = Modifier.fillMaxWidth())
    }
}
