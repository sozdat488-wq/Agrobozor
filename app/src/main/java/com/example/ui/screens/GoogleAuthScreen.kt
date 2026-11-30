package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import com.example.ui.auth.signInWithGoogleBrowserFlow
import com.example.ui.components.Tactile3DCard
import com.example.ui.theme.AgroCoral
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroEmeraldDark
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
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var isSubmittingPhone by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var adminSecret by remember { mutableStateOf("") }
    var showSecretField by remember { mutableStateOf(false) }
    var secretVisible by remember { mutableStateOf(false) }
    var topValidationError by remember { mutableStateOf<String?>(null) }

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
    val cardAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(420),
        label = "card_alpha"
    )
    val cardOffsetY by animateFloatAsState(
        targetValue = if (entered) 0f else 28f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "card_offset"
    )

    fun validateAndEnter() {
        val cleanName = fullName.trim()
        val cleanPhone = phone.trim()
        val cleanSecret = adminSecret.trim()
        when {
            cleanName.isEmpty() || cleanPhone.isEmpty() -> {
                topValidationError = "Iltimos, ism va telefon raqamingizni to'liq kiriting!"
            }
            cleanName.length < 2 -> {
                topValidationError = "Iltimos, ismingizni to'liq yozing (kamida 2 ta harf)."
            }
            !isValidUzbekPhone(cleanPhone) -> {
                topValidationError = "Telefon raqami formati noto'g'ri! Masalan: +998 90 123 45 67"
            }
            else -> {
                topValidationError = null
                isSubmittingPhone = true
                scope.launch {
                    val res = onPhoneRegister(cleanName, cleanPhone, cleanSecret)
                    isSubmittingPhone = false
                    res.onSuccess {
                        onAuthSuccess()
                    }.onFailure { err ->
                        topValidationError = err.message ?: "Maxfiy admin kodi noto'g'ri!"
                    }
                }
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
                visible = topValidationError != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AgroCoral.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AgroCoral.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .testTag("auth_top_error_banner")
                ) {
                    Text(
                        text = topValidationError.orEmpty(),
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

            Text(
                text = "Tezkor kirish uchun ismingiz va telefon raqamingizni yozing. Buyurtmalaringizda bu ma'lumotlar adminga darhol boradi.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            AnimatedVisibility(
                visible = entered,
                enter = fadeIn(tween(380)) + slideInVertically(initialOffsetY = { 32 })
            ) {
                Tactile3DCard(
                    cornerRadius = 26.dp,
                    elevation = 10.dp,
                    modifier = Modifier.graphicsLayer {
                        alpha = cardAlpha
                        translationY = cardOffsetY
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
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
                                if (topValidationError != null) topValidationError = null
                            },
                            label = { Text("Ism va familiyangiz") },
                            placeholder = { Text("Masalan: Sardorbek Alimov") },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_name_input")
                        )

                        OutlinedTextField(
                            value = phone,
                            onValueChange = {
                                phone = it
                                if (topValidationError != null) topValidationError = null
                            },
                            label = { Text("Telefon raqamingiz") },
                            placeholder = { Text("+998 90 123 45 67") },
                            leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_phone_input")
                        )

                        TextButton(
                            onClick = { showSecretField = !showSecretField },
                            modifier = Modifier
                                .align(Alignment.Start)
                                .testTag("toggle_admin_secret_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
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
                                        if (topValidationError != null) topValidationError = null
                                    },
                                    label = { Text("Maxfiy admin kodi (ixtiyoriy)") },
                                    placeholder = { Text("Direktor maxfiy kodi") },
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
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_admin_secret_input")
                                )
                                val hasEnvAdminCode = BuildConfig.ADMIN_ACCESS_CODE.isNotBlank() &&
                                    BuildConfig.ADMIN_ACCESS_CODE.trim() != "ADMIN_ACCESS_CODE_DEFAULT_VALUE"
                                if (!hasEnvAdminCode && config.adminPasscodeHash.isBlank()) {
                                    Text(
                                        text = "Birinchi marta kirishda bu maydonga o'zingiz xohlagan kamida 4 belgili maxfiy admin kodini o'rnatishingiz mumkin.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { validateAndEnter() },
                            enabled = !isLoading && !isSubmittingPhone,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("phone_register_enter_btn")
                        ) {
                            if (isSubmittingPhone) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Text(
                                    text = "Ilovaga kirish",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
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
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .testTag("google_sign_in_btn")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Login,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("google_browser_sign_in_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInBrowser,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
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
