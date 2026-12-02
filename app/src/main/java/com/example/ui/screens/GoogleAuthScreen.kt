package com.example.ui.screens

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.R
import com.example.data.local.AppConfigEntity
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.sendVerificationCode
import com.example.ui.auth.signInWithGoogleBrowserFlow
import com.example.ui.auth.signInWithPhoneAuthCredential
import com.example.ui.components.Tactile3DCard
import com.example.ui.theme.AgroCoral
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroEmeraldDark
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun GoogleAuthScreen(
    config: AppConfigEntity = AppConfigEntity(),
    isFirebaseAvailable: Boolean = true,
    onAuthSuccess: () -> Unit,
    onShowOnboarding: () -> Unit,
    onPhoneRegister: suspend (fullName: String, phone: String, secretAdminCode: String) -> Result<Boolean> = { _, _, _ ->
        Result.success(false)
    },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var isSubmittingPhone by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Foydalanuvchi ma'lumotlari
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var adminSecret by remember { mutableStateOf("") }
    var showSecretField by remember { mutableStateOf(false) }
    var secretVisible by remember { mutableStateOf(false) }
    var topValidationError by remember { mutableStateOf<String?>(null) }

    // SMS jarayoni uchun o'zgaruvchilar
    var showOtpScreen by remember { mutableStateOf(false) }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var otpCode by remember { mutableStateOf("") }

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(60)
        entered = true
    }

    val infiniteTransition = rememberInfiniteTransition(label = "auth_logo_pulse")
    val logoScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_scale"
    )

    fun formatPhoneNumber(input: String): String {
        val digits = input.filter { it.isDigit() }
        return if (digits.startsWith("998")) "+$digits" else "+998$digits"
    }

    fun validateAndSendSms() {
        val cleanName = fullName.trim()
        val cleanPhone = formatPhoneNumber(phone)
        val cleanSecret = adminSecret.trim()

        when {
            cleanName.isEmpty() || phone.trim().isEmpty() -> {
                topValidationError = "Iltimos, ism va telefon raqamingizni to'liq kiriting!"
            }
            cleanName.length < 2 -> {
                topValidationError = "Iltimos, ismingizni to'liq yozing (kamida 2 ta harf)."
            }
            cleanPhone.length < 13 -> {
                topValidationError = "Telefon raqami formati noto'g'ri! Masalan: 90 123 45 67"
            }
            else -> {
                topValidationError = null
                isLoading = true
                errorMessage = null

                if (activity == null) {
                    errorMessage = "Xatolik: Activity topilmadi."
                    isLoading = false
                    return
                }

                sendVerificationCode(
                    phoneNumber = cleanPhone,
                    activity = activity,
                    callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                            signInWithPhoneAuthCredential(credential) { success ->
                                isLoading = false
                                if (success) onAuthSuccess()
                                else errorMessage = "Tizimga kirishda xatolik."
                            }
                        }

                        override fun onVerificationFailed(e: com.google.firebase.FirebaseException) {
                            isLoading = false
                            errorMessage = "SMS yuborishda xatolik: ${e.message}"
                        }

                        override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) {
                            isLoading = false
                            verificationId = id
                            showOtpScreen = true
                        }
                    }
                )
            }
        }
    }

    fun verifyOtpCode() {
        val id = verificationId
        if (id == null) {
            errorMessage = "Xatolik: Tasdiqlash kodi topilmadi."
            return
        }
        if (otpCode.length < 6) {
            topValidationError = "Iltimos, 6 xonali kodni to'liq kiriting."
            return
        }

        isSubmittingPhone = true
        val credential = PhoneAuthProvider.getCredential(id, otpCode)
        signInWithPhoneAuthCredential(credential) { success ->
            isSubmittingPhone = false
            if (success) {
                scope.launch {
                    onPhoneRegister(fullName.trim(), formatPhoneNumber(phone), adminSecret.trim())
                    onAuthSuccess()
                }
            } else {
                topValidationError = "Kiritilgan kod noto'g'ri. Qaytadan urinib ko'ring."
            }
        }
    }

    fun launchGoogleFlow() {
        errorMessage = null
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
    }

    fun launchGoogleBrowserFlow() {
        errorMessage = null
        isLoading = true
        signInWithGoogleBrowserFlow(
            context = context,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                TextButton(onClick = onShowOnboarding) {
                    Text("Taqdimotni ko'rish")
                }
            }

            AnimatedVisibility(
                visible = topValidationError != null || errorMessage != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AgroCoral.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AgroCoral.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                ) {
                    Text(
                        text = topValidationError ?: errorMessage ?: "",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = AgroCoral,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(102.dp)
                    .graphicsLayer {
                        scaleX = logoScale
                        scaleY = logoScale
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(AgroEmeraldDark, AgroEmerald)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_agrobozor_logo),
                    contentDescription = "AligarAgroVet logotipi",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                )
            }

            Text(
                text = "AligarAgroVet",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )

            AnimatedVisibility(
                visible = entered,
                enter = fadeIn(tween(380)) + slideInVertically(initialOffsetY = { 32 })
            ) {
                Tactile3DCard(
                    cornerRadius = 26.dp,
                    elevation = 10.dp,
                    modifier = Modifier
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (showOtpScreen) {
                            // SMS KOD KIRITISH OYNASI
                            Text(
                                text = "SMS kodni kiriting",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Biz $phone raqamiga 6 xonali kod yubordik.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = otpCode,
                                onValueChange = { if (it.length <= 6) otpCode = it },
                                label = { Text("SMS kod") },
                                placeholder = { Text("123456") },
                                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = { verifyOtpCode() },
                                enabled = !isSubmittingPhone,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                            ) {
                                if (isSubmittingPhone) {
                                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                                } else {
                                    Text("Tasdiqlash", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                }
                            }

                            TextButton(
                                onClick = { showOtpScreen = false },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text("Orqaga qaytish")
                            }

                        } else {
                            // TELEFON RAQAM KIRITISH VA GOOGLE TUGMASI
                            Text(
                                text = "Tezkor ro'yxatdan o'tish",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            OutlinedTextField(
                                value = fullName,
                                onValueChange = {
                                    fullName = it
                                    topValidationError = null
                                },
                                label = { Text("Ism va familiyangiz") },
                                placeholder = { Text("Masalan: Sardorbek Alimov") },
                                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = phone,
                                onValueChange = {
                                    phone = it
                                    topValidationError = null
                                },
                                label = { Text("Telefon raqamingiz") },
                                placeholder = { Text("90 123 45 67") },
                                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            TextButton(
                                onClick = { showSecretField = !showSecretField },
                                modifier = Modifier.align(Alignment.Start)
                            ) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (showSecretField) "Admin maxfiy kodini yashirish" else "Direktor / Admin kodi bilan kirish",
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            AnimatedVisibility(visible = showSecretField) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = adminSecret,
                                        onValueChange = {
                                            adminSecret = it
                                            topValidationError = null
                                        },
                                        label = { Text("Maxfiy admin kodi (ixtiyoriy)") },
                                        leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                                        trailingIcon = {
                                            IconButton(onClick = { secretVisible = !secretVisible }) {
                                                Icon(
                                                    imageVector = if (secretVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                    contentDescription = "Kodni ko'rsatish"
                                                )
                                            }
                                        },
                                        visualTransformation = if (secretVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Button(
                                onClick = { validateAndSendSms() },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                                } else {
                                    Text("Kod yuborish", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                            // GOOGLE TUGMALARI
                            if (isFirebaseAvailable) {
                                AnimatedVisibility(visible = errorMessage != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = AgroCoral.copy(alpha = 0.12f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = errorMessage.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AgroCoral,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = { launchGoogleFlow() },
                                    enabled = !isLoading && !isSubmittingPhone,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.primary,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Google orqali kirish",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                TextButton(
                                    onClick = { launchGoogleBrowserFlow() },
                                    enabled = !isLoading && !isSubmittingPhone,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Brauzer orqali Google bilan kirish",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                            FeatureBullet(
                                icon = Icons.Filled.CameraAlt,
                                title = "AI O'simlik shifokori",
                                subtitle = "Rasmga oling — kasallik va parvarishni bir zumda aniqlaydi"
                            )
                            FeatureBullet(
                                icon = Icons.Filled.CloudDone,
                                title = "Onlayn katalog va buyurtmalar",
                                subtitle = "Buyurtmangiz ism va telefon raqamingiz bilan adminga boradi"
                            )
                            FeatureBullet(
                                icon = Icons.Filled.AdminPanelSettings,
                                title = "Direktor paneli (Maxfiy kod)",
                                subtitle = "Admin kodi kiritilganda mahsulot va buyurtmalar boshqaruvi ochiladi"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureBullet(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AgroEmerald.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = AgroEmerald, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
