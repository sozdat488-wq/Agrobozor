package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.local.AppConfigEntity
import com.example.data.remote.TelegramVerifyResult
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.components.Tactile3DCard
import com.example.ui.theme.AgroCoral
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroEmeraldDark
import kotlinx.coroutines.launch

@Composable
fun GoogleAuthScreen(
    config: AppConfigEntity = AppConfigEntity(),
    onAuthSuccess: () -> Unit,
    onShowOnboarding: () -> Unit,
    onSaveTelegramDraft: (fullName: String, phone: String) -> Unit = { _, _ -> },
    onVerifyTelegramCode: suspend (code: String) -> Result<TelegramVerifyResult> = {
        Result.failure(IllegalStateException("Bot server manzili sozlanmagan"))
    },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Telegram (@agroroyxatbot) registration state
    var showTelegramSection by remember { mutableStateOf(false) }
    var tgFullName by remember { mutableStateOf("") }
    var tgPhone by remember { mutableStateOf("") }
    var tgCode by remember { mutableStateOf("") }
    var tgTopError by remember { mutableStateOf<String?>(null) }
    var tgSuccessNote by remember { mutableStateOf<String?>(null) }
    var isVerifyingTg by remember { mutableStateOf(false) }

    val botHandle = config.botUsername.trim().removePrefix("@").ifBlank { "agroroyxatbot" }
    val botLink = "https://t.me/$botHandle?start=login"

    fun validateTelegramInputs(): Boolean {
        val cleanName = tgFullName.trim()
        val cleanPhone = tgPhone.trim()
        return when {
            cleanName.isEmpty() || cleanPhone.isEmpty() -> {
                tgTopError = "Iltimos, barcha maydonlarni to'liq to'ldiring (Ism va telefon raqam majburiy)!"
                false
            }
            cleanName.length < 2 -> {
                tgTopError = "Iltimos, ismingizni to'liq yozing (kamida 2 ta harf)."
                false
            }
            !isValidUzbekPhone(cleanPhone) -> {
                tgTopError = "Telefon raqami formati noto'g'ri! Masalan: +998 90 123 45 67"
                false
            }
            else -> {
                tgTopError = null
                true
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

            // Red validation alert at the very top when Telegram fields are invalid
            AnimatedVisibility(visible = tgTopError != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AgroCoral.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AgroCoral.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .testTag("tg_top_error_banner")
                ) {
                    Text(
                        text = tgTopError.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = AgroCoral,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(96.dp)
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
                        .size(88.dp)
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
                text = "Onlayn katalog, buyurtmalar, sotuvchi do'konlari va Direktor paneli bulut bazasiga ulangan. Google yoki Telegram (@$botHandle) orqali kiring.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Tactile3DCard(cornerRadius = 24.dp, elevation = 8.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FeatureBullet(
                        icon = Icons.Filled.CloudDone,
                        title = "Real vaqtda Firebase sinxronizatsiya",
                        subtitle = "Mahsulotlar, savat va buyurtmalar bulutda saqlanadi"
                    )
                    FeatureBullet(
                        icon = Icons.Filled.VerifiedUser,
                        title = "Xavfsiz hisob bilan kirish",
                        subtitle = "Google va Telegram (@$botHandle) orqali tezkor tasdiqlash"
                    )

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

                    Button(
                        onClick = { launchGoogleFlow() },
                        enabled = !isLoading && !isVerifyingTg,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_btn")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Login,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Google orqali kirish",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    // Telegram option directly below Google Sign-In
                    OutlinedButton(
                        onClick = {
                            showTelegramSection = !showTelegramSection
                            tgTopError = null
                        },
                        enabled = !isLoading && !isVerifyingTg,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("open_telegram_auth_section_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Telegram (@$botHandle) orqali kirish",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0284C7)
                        )
                    }

                    AnimatedVisibility(visible = showTelegramSection) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider()
                            Text(
                                text = "1-qadam: Ism va telefon raqamingizni kiriting",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = tgFullName,
                                onValueChange = {
                                    tgFullName = it
                                    if (tgTopError != null) tgTopError = null
                                },
                                label = { Text("Ism va familiyangiz") },
                                placeholder = { Text("Masalan: Sardorbek Alimov") },
                                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tg_name_input")
                            )
                            OutlinedTextField(
                                value = tgPhone,
                                onValueChange = {
                                    tgPhone = it
                                    if (tgTopError != null) tgTopError = null
                                },
                                label = { Text("Telefon raqamingiz") },
                                placeholder = { Text("+998 90 123 45 67") },
                                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tg_phone_input")
                            )

                            Button(
                                onClick = {
                                    if (validateTelegramInputs()) {
                                        onSaveTelegramDraft(tgFullName.trim(), tgPhone.trim())
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(botLink))
                                            context.startActivity(intent)
                                        }.onFailure {
                                            tgTopError = "Telegram ilovasini ochib bo'lmadi."
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0284C7),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("go_telegram_bot_btn")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("@$botHandle botiga o'tish", fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Text(
                                text = "2-qadam: Bot bergan 6 xonali kodni kiriting",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )

                            TelegramCodeInputRow(
                                value = tgCode,
                                onValueChange = { raw ->
                                    tgCode = raw.filter { it.isDigit() }.take(6)
                                    if (tgTopError != null) tgTopError = null
                                }
                            )

                            OutlinedButton(
                                onClick = {
                                    val clipText = clipboard.getText()?.text.orEmpty()
                                    val digits = clipText.filter { it.isDigit() }.take(6)
                                    if (digits.isNotEmpty()) {
                                        tgCode = digits
                                        tgTopError = null
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Nusxalangan kodni qo'yish")
                            }

                            AnimatedVisibility(visible = tgSuccessNote != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = AgroEmerald.copy(alpha = 0.14f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = AgroEmerald)
                                        Text(
                                            text = tgSuccessNote.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = AgroEmeraldDark
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (!validateTelegramInputs()) return@Button
                                    if (tgCode.length != 6) {
                                        tgTopError = "Telegram botdan olingan 6 xonali kodni to'liq kiriting!"
                                        return@Button
                                    }
                                    onSaveTelegramDraft(tgFullName.trim(), tgPhone.trim())
                                    if (config.botApiUrl.isNotBlank()) {
                                        isVerifyingTg = true
                                        scope.launch {
                                            val res = onVerifyTelegramCode(tgCode)
                                            isVerifyingTg = false
                                            res.onSuccess {
                                                tgTopError = null
                                                tgSuccessNote = "Telegram tasdiqlandi! Bulutga kirish uchun Google hisobingizni tanlang."
                                                launchGoogleFlow()
                                            }.onFailure { err ->
                                                tgTopError = err.message ?: "Kod tasdiqlanmadi. Qayta tekshiring."
                                            }
                                        }
                                    } else {
                                        tgTopError = null
                                        tgSuccessNote = "Ma'lumotlar va 6 xonali kod qabul qilindi! Bulut bazasiga ulanish uchun Google hisobingizni tanlang."
                                        launchGoogleFlow()
                                    }
                                },
                                enabled = !isVerifyingTg && !isLoading,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AgroEmerald,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("verify_tg_code_btn")
                            ) {
                                if (isVerifyingTg) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Text(
                                        text = "Kodni tasdiqlash va kirish",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramCodeInputRow(
    value: String,
    onValueChange: (String) -> Unit
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tg_code_input"),
        decorationBox = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                repeat(6) { index ->
                    val char = value.getOrNull(index)?.toString() ?: ""
                    val isFocused = value.length == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .border(
                                width = if (isFocused) 2.dp else 1.dp,
                                color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = char,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    )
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
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AgroEmerald.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = AgroEmerald)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
