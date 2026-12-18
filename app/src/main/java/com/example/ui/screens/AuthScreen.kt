package com.example.ui.screens

import android.util.Patterns
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.BlueChatStrings
import com.example.core.CountryCodeDirectory
import com.example.core.attemptAutoSignIn
import com.example.core.buildPhoneOtpCredential
import com.example.core.findActivity
import com.example.core.onGoogleSignInClicked
import com.example.core.sendPasswordReset
import com.example.core.signInWithEmail
import com.example.core.signInWithPhoneAuthCredential
import com.example.core.signUpWithEmail
import com.example.core.startPhoneNumberVerification
import com.example.ui.components.AnimatedBlueChatLogo
import com.example.ui.components.BlueChatBackdrop
import com.example.ui.components.CountryCodeChip
import com.example.ui.components.CountryPickerDialog
import com.example.ui.components.GlassCard
import com.example.ui.components.GlowingActionButton
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MonoLabelStyle
import com.example.ui.theme.NeonMint
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    language: String = "en",
    onChangeLanguage: (String) -> Unit = {},
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val strings = remember(language) { BlueChatStrings.get(language) }

    var selectedMethodTab by remember { mutableIntStateOf(0) } // 0 = Google, 1 = Email, 2 = Phone OTP
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    // Email auth states
    var isSignUpMode by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }

    // Phone OTP states
    var selectedCountry by remember { mutableStateOf(CountryCodeDirectory.sriLanka) }
    var showCountryPicker by remember { mutableStateOf(false) }
    var localPhoneInput by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var otpCode by remember { mutableStateOf("") }
    var resendCountdown by remember { mutableIntStateOf(0) }
    var sentPhonePreview by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    LaunchedEffect(resendCountdown) {
        if (resendCountdown > 0) {
            delay(1000L)
            resendCountdown -= 1
        }
    }

    BlueChatBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Bilingual language toggle bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = language != "si",
                        onClick = { onChangeLanguage("en") },
                        label = { Text("English") },
                        modifier = Modifier.testTag("lang_en_chip")
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = language == "si",
                        onClick = { onChangeLanguage("si") },
                        label = { Text("සිංහල") },
                        modifier = Modifier.testTag("lang_si_chip")
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Hero Banner & Logo
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp)
                            .clip(RoundedCornerShape(28.dp))
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_blue_hero_banner),
                            contentDescription = "Blue Chat futuristic banner",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.background.copy(alpha = 0.88f)
                                        )
                                    )
                                )
                        )
                        AnimatedBlueChatLogo(
                            size = 88.dp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "BLUE CHAT",
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = strings.tagline,
                        style = MonoLabelStyle.copy(color = CyanGlow, fontWeight = FontWeight.Bold)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = strings.heroSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(14.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FeatureChip(Icons.Filled.Lock, "E2EE")
                    FeatureChip(Icons.Filled.AutoAwesome, "Blue AI")
                    FeatureChip(Icons.Filled.Translate, "EN / සිංහල")
                    FeatureChip(Icons.Filled.VerifiedUser, "3-Way Auth")
                }

                Spacer(Modifier.height(18.dp))

                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        TabRow(
                            selectedTabIndex = selectedMethodTab,
                            containerColor = Color.Transparent,
                            contentColor = CyanGlow
                        ) {
                            Tab(
                                selected = selectedMethodTab == 0,
                                onClick = {
                                    selectedMethodTab = 0
                                    errorMessage = null
                                    statusBanner = null
                                },
                                icon = { Icon(Icons.Filled.AccountCircle, null, modifier = Modifier.size(18.dp)) },
                                text = { Text(strings.tabGoogle) },
                                modifier = Modifier.testTag("auth_tab_google")
                            )
                            Tab(
                                selected = selectedMethodTab == 1,
                                onClick = {
                                    selectedMethodTab = 1
                                    errorMessage = null
                                    statusBanner = null
                                },
                                icon = { Icon(Icons.Filled.Email, null, modifier = Modifier.size(18.dp)) },
                                text = { Text(strings.tabEmail) },
                                modifier = Modifier.testTag("auth_tab_email")
                            )
                            Tab(
                                selected = selectedMethodTab == 2,
                                onClick = {
                                    selectedMethodTab = 2
                                    errorMessage = null
                                    statusBanner = null
                                },
                                icon = { Icon(Icons.Filled.PhoneAndroid, null, modifier = Modifier.size(18.dp)) },
                                text = { Text(strings.tabPhone) },
                                modifier = Modifier.testTag("auth_tab_phone")
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        AnimatedContent(
                            targetState = selectedMethodTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "auth_method_content"
                        ) { tab ->
                            when (tab) {
                                0 -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = strings.googleHeading,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = strings.googleSubtitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(Modifier.height(18.dp))
                                        GlowingActionButton(
                                            text = if (isLoading) strings.signingIn else strings.signInWithGoogle,
                                            enabled = !isLoading,
                                            onClick = {
                                                errorMessage = null
                                                statusBanner = null
                                                isLoading = true
                                                onGoogleSignInClicked(
                                                    context = context,
                                                    credentialManager = credentialManager,
                                                    onAuthSuccess = {
                                                        isLoading = false
                                                        onAuthSuccess()
                                                    },
                                                    onAuthError = { msg ->
                                                        isLoading = false
                                                        errorMessage = msg
                                                    },
                                                    scope = scope,
                                                    onAuthCancelled = {
                                                        isLoading = false
                                                    }
                                                )
                                            },
                                            leadingContent = if (isLoading) {
                                                {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(20.dp),
                                                        color = Color(0xFF001124),
                                                        strokeWidth = 2.5.dp
                                                    )
                                                }
                                            } else null,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("google_sign_in_button")
                                        )
                                    }
                                }

                                1 -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = if (isSignUpMode) strings.emailSignUpTitle else strings.emailLoginTitle,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                        )

                                        if (isSignUpMode) {
                                            OutlinedTextField(
                                                value = fullName,
                                                onValueChange = { fullName = it },
                                                label = { Text(strings.fullNameLabel) },
                                                leadingIcon = { Icon(Icons.Filled.Person, null) },
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("email_full_name_input")
                                            )
                                        }

                                        OutlinedTextField(
                                            value = email,
                                            onValueChange = { email = it },
                                            label = { Text(strings.emailLabel) },
                                            leadingIcon = { Icon(Icons.Filled.Email, null) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("email_address_input")
                                        )

                                        OutlinedTextField(
                                            value = password,
                                            onValueChange = { password = it },
                                            label = { Text(strings.passwordLabel) },
                                            leadingIcon = { Icon(Icons.Filled.Lock, null) },
                                            trailingIcon = {
                                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                                    Icon(
                                                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                        contentDescription = "Toggle password visibility"
                                                    )
                                                }
                                            },
                                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("email_password_input")
                                        )

                                        if (isSignUpMode) {
                                            OutlinedTextField(
                                                value = confirmPassword,
                                                onValueChange = { confirmPassword = it },
                                                label = { Text(strings.confirmPasswordLabel) },
                                                leadingIcon = { Icon(Icons.Filled.Lock, null) },
                                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("email_confirm_password_input")
                                            )
                                        } else {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End
                                            ) {
                                                TextButton(
                                                    onClick = { showForgotDialog = true },
                                                    modifier = Modifier.testTag("forgot_password_button")
                                                ) {
                                                    Text(strings.forgotPassword, color = CyanGlow)
                                                }
                                            }
                                        }

                                        GlowingActionButton(
                                            text = when {
                                                isLoading -> strings.signingIn
                                                isSignUpMode -> strings.createAccountButton
                                                else -> strings.loginButton
                                            },
                                            enabled = !isLoading,
                                            onClick = {
                                                errorMessage = null
                                                statusBanner = null
                                                val cleanEmail = email.trim()
                                                if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                                                    errorMessage = if (language == "si") "වලංගු විද්‍යුත් තැපෑලක් ඇතුළත් කරන්න." else "Please enter a valid email address."
                                                    return@GlowingActionButton
                                                }
                                                if (isSignUpMode) {
                                                    if (fullName.trim().length < 2) {
                                                        errorMessage = if (language == "si") "කරුණාකර ඔබේ නම ඇතුළත් කරන්න." else "Please enter your full name."
                                                        return@GlowingActionButton
                                                    }
                                                    if (password.length < 8) {
                                                        errorMessage = if (language == "si") "මුරපදය අවම අක්ෂර 8ක් විය යුතුය." else "Password must be at least 8 characters."
                                                        return@GlowingActionButton
                                                    }
                                                    if (password != confirmPassword) {
                                                        errorMessage = if (language == "si") "මුරපද දෙක නොගැලපේ." else "Passwords do not match."
                                                        return@GlowingActionButton
                                                    }
                                                } else if (password.isEmpty()) {
                                                    errorMessage = if (language == "si") "මුරපදය ඇතුළත් කරන්න." else "Please enter your password."
                                                    return@GlowingActionButton
                                                }

                                                isLoading = true
                                                scope.launch {
                                                    val res = if (isSignUpMode) {
                                                        signUpWithEmail(fullName, cleanEmail, password)
                                                    } else {
                                                        signInWithEmail(cleanEmail, password)
                                                    }
                                                    isLoading = false
                                                    res.onSuccess {
                                                        onAuthSuccess()
                                                    }.onFailure { err ->
                                                        errorMessage = BlueChatStrings.mapAuthError(err, language)
                                                    }
                                                }
                                            },
                                            leadingContent = if (isLoading) {
                                                {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(20.dp),
                                                        color = Color(0xFF001124),
                                                        strokeWidth = 2.5.dp
                                                    )
                                                }
                                            } else null,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("email_submit_button")
                                        )

                                        TextButton(
                                            onClick = {
                                                isSignUpMode = !isSignUpMode
                                                errorMessage = null
                                            },
                                            modifier = Modifier
                                                .align(Alignment.CenterHorizontally)
                                                .testTag("toggle_email_mode_button")
                                        ) {
                                            Text(
                                                text = if (isSignUpMode) strings.switchToLogin else strings.switchToSignUp,
                                                color = CyanGlow
                                            )
                                        }
                                    }
                                }

                                else -> {
                                    val e164Preview = CountryCodeDirectory.normalizeInternational(selectedCountry, localPhoneInput)
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = if (verificationId == null) strings.phoneHeading else strings.enterOtpTitle,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                        )
                                        Text(
                                            text = if (verificationId == null) strings.phoneSubtitle else sentPhonePreview,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (verificationId == null) MaterialTheme.colorScheme.onSurfaceVariant else CyanGlow,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        if (verificationId == null) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                CountryCodeChip(
                                                    country = selectedCountry,
                                                    onClick = { showCountryPicker = true },
                                                    enabled = !isLoading
                                                )
                                                OutlinedTextField(
                                                    value = localPhoneInput,
                                                    onValueChange = { input ->
                                                        localPhoneInput = input.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }
                                                    },
                                                    label = { Text(strings.phoneNumberLabel) },
                                                    placeholder = { Text(if (selectedCountry.iso2 == "LK") "77 123 4567" else "Phone number") },
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("phone_number_input")
                                                )
                                            }
                                            if (e164Preview != null) {
                                                Text(
                                                    text = "E.164: $e164Preview",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = CyanGlow
                                                )
                                            }

                                            GlowingActionButton(
                                                text = if (isLoading) strings.sendingOtp else strings.sendOtpButton,
                                                enabled = !isLoading,
                                                onClick = {
                                                    errorMessage = null
                                                    statusBanner = null
                                                    val e164 = e164Preview
                                                    val activity = context.findActivity()
                                                    if (e164 == null) {
                                                        errorMessage = if (language == "si") "වලංගු ජංගම දුරකථන අංකයක් ඇතුළත් කරන්න." else "Please enter a valid phone number."
                                                        return@GlowingActionButton
                                                    }
                                                    if (activity == null) {
                                                        errorMessage = "Activity context unavailable."
                                                        return@GlowingActionButton
                                                    }
                                                    isLoading = true
                                                    startPhoneNumberVerification(
                                                        activity = activity,
                                                        phoneE164 = e164,
                                                        resendToken = null,
                                                        onCodeSent = { vId, token ->
                                                            isLoading = false
                                                            verificationId = vId
                                                            resendToken = token
                                                            sentPhonePreview = e164
                                                            resendCountdown = 60
                                                        },
                                                        onAutoVerified = { credential ->
                                                            scope.launch {
                                                                val res = signInWithPhoneAuthCredential(credential)
                                                                isLoading = false
                                                                res.onSuccess { onAuthSuccess() }
                                                                    .onFailure { err ->
                                                                        errorMessage = BlueChatStrings.mapAuthError(err, language)
                                                                    }
                                                            }
                                                        },
                                                        onFailed = { ex ->
                                                            isLoading = false
                                                            errorMessage = BlueChatStrings.mapAuthError(ex, language)
                                                        }
                                                    )
                                                },
                                                leadingContent = if (isLoading) {
                                                    {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(20.dp),
                                                            color = Color(0xFF001124),
                                                            strokeWidth = 2.5.dp
                                                        )
                                                    }
                                                } else null,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("send_otp_button")
                                            )
                                        } else {
                                            OutlinedTextField(
                                                value = otpCode,
                                                onValueChange = { input ->
                                                    if (input.length <= 6) {
                                                        otpCode = input.filter { it.isDigit() }
                                                    }
                                                },
                                                label = { Text(strings.otpLabel) },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("otp_code_input")
                                            )

                                            GlowingActionButton(
                                                text = if (isLoading) strings.verifyingOtp else strings.verifyOtpButton,
                                                enabled = !isLoading && otpCode.length == 6,
                                                onClick = {
                                                    val vId = verificationId ?: return@GlowingActionButton
                                                    errorMessage = null
                                                    isLoading = true
                                                    scope.launch {
                                                        val cred = buildPhoneOtpCredential(vId, otpCode)
                                                        val res = signInWithPhoneAuthCredential(cred)
                                                        isLoading = false
                                                        res.onSuccess { onAuthSuccess() }
                                                            .onFailure { err ->
                                                                errorMessage = BlueChatStrings.mapAuthError(err, language)
                                                            }
                                                    }
                                                },
                                                leadingContent = if (isLoading) {
                                                    {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(20.dp),
                                                            color = Color(0xFF001124),
                                                            strokeWidth = 2.5.dp
                                                        )
                                                    }
                                                } else null,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("verify_otp_button")
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                TextButton(
                                                    onClick = {
                                                        verificationId = null
                                                        otpCode = ""
                                                        resendCountdown = 0
                                                        errorMessage = null
                                                    }
                                                ) {
                                                    Text(strings.changeNumber, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                OutlinedButton(
                                                    enabled = resendCountdown == 0 && !isLoading,
                                                    onClick = {
                                                        val activity = context.findActivity() ?: return@OutlinedButton
                                                        val e164 = sentPhonePreview.ifBlank { return@OutlinedButton }
                                                        errorMessage = null
                                                        isLoading = true
                                                        startPhoneNumberVerification(
                                                            activity = activity,
                                                            phoneE164 = e164,
                                                            resendToken = resendToken,
                                                            onCodeSent = { vId, token ->
                                                                isLoading = false
                                                                verificationId = vId
                                                                resendToken = token
                                                                resendCountdown = 60
                                                            },
                                                            onAutoVerified = { credential ->
                                                                scope.launch {
                                                                    val res = signInWithPhoneAuthCredential(credential)
                                                                    isLoading = false
                                                                    res.onSuccess { onAuthSuccess() }
                                                                        .onFailure { err ->
                                                                            errorMessage = BlueChatStrings.mapAuthError(err, language)
                                                                        }
                                                                }
                                                            },
                                                            onFailed = { ex ->
                                                                isLoading = false
                                                                errorMessage = BlueChatStrings.mapAuthError(ex, language)
                                                            }
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("resend_otp_button")
                                                ) {
                                                    Text(
                                                        if (resendCountdown > 0) strings.resendInSeconds(resendCountdown)
                                                        else strings.resendOtp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (statusBanner != null) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = statusBanner ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NeonMint,
                                textAlign = TextAlign.Center
                            )
                        }

                        if (errorMessage != null) {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorMessage ?: "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCountryPicker) {
        CountryPickerDialog(
            selectedCountry = selectedCountry,
            title = strings.selectCountry,
            searchPlaceholder = strings.searchCountry,
            closeLabel = strings.close,
            onSelect = {
                selectedCountry = it
                showCountryPicker = false
            },
            onDismiss = { showCountryPicker = false }
        )
    }

    if (showForgotDialog) {
        var resetEmail by remember { mutableStateOf(email) }
        var resetLoading by remember { mutableStateOf(false) }
        var resetError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!resetLoading) showForgotDialog = false },
            title = { Text(strings.resetPasswordTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.resetPasswordDesc, style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it },
                        label = { Text(strings.emailLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (resetError != null) {
                        Text(resetError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !resetLoading,
                    onClick = {
                        val clean = resetEmail.trim()
                        if (!Patterns.EMAIL_ADDRESS.matcher(clean).matches()) {
                            resetError = if (language == "si") "වලංගු විද්‍යුත් තැපෑලක් ඇතුළත් කරන්න." else "Please enter a valid email."
                            return@TextButton
                        }
                        resetLoading = true
                        resetError = null
                        scope.launch {
                            val res = sendPasswordReset(clean)
                            resetLoading = false
                            res.onSuccess {
                                showForgotDialog = false
                                statusBanner = strings.resetEmailSent
                                errorMessage = null
                            }.onFailure { err ->
                                resetError = BlueChatStrings.mapAuthError(err, language)
                            }
                        }
                    }
                ) {
                    Text(strings.sendResetEmail)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !resetLoading,
                    onClick = { showForgotDialog = false }
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun FeatureChip(icon: ImageVector, label: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
        border = BorderStroke(
            1.dp,
            ElectricBlue.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(15.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
