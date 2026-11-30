package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.Tactile3DCard
import com.example.ui.theme.AgroCoral
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroEmeraldDark
import com.example.ui.theme.AgroGold
import com.example.ui.viewmodel.AgroUiState
import com.example.ui.viewmodel.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    uiState: AgroUiState,
    onOpenOrders: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenRegionPicker: () -> Unit,
    onOpenDirectorPanel: () -> Unit,
    onOpenSellerRegistration: () -> Unit,
    onOpenSellerDashboard: () -> Unit,
    onSaveServerConfig: (url: String, username: String, phone: String) -> Unit,
    onTestServer: (String) -> Unit,
    onLinkGoogleAccount: () -> Unit = {},
    onUnlockAdminWithCode: suspend (String) -> Result<Boolean> = { Result.failure(IllegalStateException("Sozlanmagan")) },
    onLogout: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var showServerDialog by remember { mutableStateOf(false) }
    var showAdminUnlockDialog by remember { mutableStateOf(false) }
    var adminCodeInput by remember { mutableStateOf("") }
    var adminCodeError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Shaxsiy kabinet",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // 3D AgroBall Membership Card
            item {
                Tactile3DCard(
                    cornerRadius = 26.dp,
                    elevation = 12.dp,
                    borderColor = AgroGold.copy(alpha = 0.4f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        AgroEmeraldDark,
                                        AgroEmerald,
                                        Color(0xFF15803D)
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = uiState.profile.fullName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    val tgHandle = uiState.config.telegramUsername
                                    val contactLine = buildString {
                                        if (uiState.currentUserEmail.isNotBlank()) {
                                            append(uiState.currentUserEmail)
                                            append(" • ")
                                        }
                                        if (tgHandle.isNotBlank()) {
                                            append("@$tgHandle • ")
                                        }
                                        append(uiState.profile.phone)
                                    }
                                    Text(
                                        text = contactLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = uiState.profile.farmType,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFBBF7D0)
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.Black.copy(alpha = 0.24f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.LocationOn,
                                            contentDescription = null,
                                            tint = AgroGold
                                        )
                                        Column {
                                            Text(
                                                text = "Do'kon asosiy manzili",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.78f)
                                            )
                                            Text(
                                                text = "Farg'ona vil., Quvasoy sh., Sufon krugi",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = AgroGold
                                    ) {
                                        val roleBadge = when {
                                            uiState.isDirector -> "DIREKTOR"
                                            uiState.isApprovedSeller -> "SOTUVCHI"
                                            uiState.currentUserId.isNotBlank() -> "BULUT MIJOZ"
                                            else -> "MIJOZ"
                                        }
                                        Text(
                                            text = roleBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF281900),
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Direktor Paneli (Admin foydalanuvchi uchun ko'rinadi)
            if (uiState.isDirector) {
                item {
                    Tactile3DCard(
                        onClick = onOpenDirectorPanel,
                        cornerRadius = 20.dp,
                        elevation = 8.dp,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        borderColor = AgroGold,
                        modifier = Modifier.testTag("profile_director_panel_btn")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(AgroGold),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = Color(0xFF281900)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Direktor rejimi (Admin panel)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Mahsulot qo'shish, buyurtmalar va statistika",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // Quick Stats Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProfileStatCard(
                        title = "Buyurtmalar",
                        value = "${uiState.orders.size} ta",
                        onClick = onOpenOrders,
                        modifier = Modifier.weight(1f)
                    )
                    ProfileStatCard(
                        title = "Sevimlilar",
                        value = "${uiState.favoriteIds.size} ta",
                        onClick = onOpenFavorites,
                        modifier = Modifier.weight(1f)
                    )
                    ProfileStatCard(
                        title = "Savatda",
                        value = "${uiState.totalCartCount} ta",
                        onClick = null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Menu Options
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProfileMenuTile(
                        icon = Icons.Filled.ReceiptLong,
                        title = "Mening buyurtmalarim",
                        subtitle = if (uiState.orders.isEmpty()) "Hali buyurtmalar yo'q" else "Oxirgi buyurtma: ${uiState.orders.first().orderNumber}",
                        badgeText = if (uiState.orders.isNotEmpty()) "${uiState.orders.size}" else null,
                        onClick = onOpenOrders,
                        testTag = "profile_orders_btn"
                    )
                    ProfileMenuTile(
                        icon = Icons.Filled.Favorite,
                        title = "Sevimli mahsulotlar",
                        subtitle = "Saqlangan urug' va vet-dorilar",
                        badgeText = if (uiState.favoriteIds.isNotEmpty()) "${uiState.favoriteIds.size}" else null,
                        onClick = onOpenFavorites,
                        testTag = "profile_favorites_btn"
                    )
                    ProfileMenuTile(
                        icon = Icons.Filled.Edit,
                        title = "Profil va manzilni tahrirlash",
                        subtitle = uiState.profile.address,
                        badgeText = null,
                        onClick = onOpenEditProfile,
                        testTag = "profile_edit_btn"
                    )
                    ProfileMenuTile(
                        icon = Icons.Filled.LocationOn,
                        title = "Yetkazib berish hududi",
                        subtitle = uiState.profile.region,
                        badgeText = null,
                        onClick = onOpenRegionPicker,
                        testTag = "profile_region_btn"
                    )
                    if (uiState.isApprovedSeller) {
                        ProfileMenuTile(
                            icon = Icons.Filled.Storefront,
                            title = "Mening do'konim (${uiState.mySellerRequest?.marketName ?: "Sotuvchi"})",
                            subtitle = "Mahsulot qo'shish, tahrirlash va o'chirish (${uiState.mySellerProducts.size} ta)",
                            badgeText = "${uiState.mySellerProducts.size}",
                            onClick = onOpenSellerDashboard,
                            tintColor = AgroEmerald,
                            testTag = "profile_my_shop_btn"
                        )
                    } else {
                        val sellerSubtitle = when {
                            uiState.mySellerRequest?.isPending == true ->
                                "Arizangiz Direktor ko'rib chiqishida (Kutilmoqda)"
                            uiState.mySellerRequest?.isRejected == true ->
                                "Ariza rad etildi — qayta yuborish uchun bosing"
                            else -> "O'z do'koningizni oching va mahsulot soting (5% ulush)"
                        }
                        ProfileMenuTile(
                            icon = Icons.Filled.Storefront,
                            title = "Sotuvchi bo'limi (Do'kon ochish)",
                            subtitle = sellerSubtitle,
                            badgeText = uiState.mySellerRequest?.status,
                            onClick = onOpenSellerRegistration,
                            tintColor = AgroGoldDarkCompat,
                            testTag = "profile_seller_btn"
                        )
                    }
                    if (!uiState.isDirector) {
                        ProfileMenuTile(
                            icon = Icons.Filled.Key,
                            title = "Direktor panelini ochish",
                            subtitle = "Maxfiy admin kodi orqali boshqaruvga kirish",
                            badgeText = null,
                            onClick = {
                                adminCodeInput = ""
                                adminCodeError = null
                                showAdminUnlockDialog = true
                            },
                            tintColor = AgroGoldDarkCompat,
                            testTag = "profile_unlock_admin_btn"
                        )
                    }
                    if (uiState.currentUserId.isBlank()) {
                        ProfileMenuTile(
                            icon = Icons.Filled.CloudDone,
                            title = "Google hisobni ulash (Ixtiyoriy)",
                            subtitle = "Bulut sinxronizatsiyasi va sotuvchi kabineti uchun",
                            badgeText = null,
                            onClick = onLinkGoogleAccount,
                            tintColor = AgroEmerald,
                            testTag = "profile_link_google_btn"
                        )
                    }
                    ProfileMenuTile(
                        icon = Icons.Filled.Settings,
                        title = "Bot va Server sozlamalari",
                        subtitle = uiState.config.botApiUrl.ifBlank { "Server URL kiritish" },
                        badgeText = null,
                        onClick = { showServerDialog = true },
                        testTag = "profile_server_btn"
                    )
                    ProfileMenuTile(
                        icon = Icons.AutoMirrored.Filled.Logout,
                        title = "Hisobdan chiqish",
                        subtitle = "Tizimdan chiqish va ma'lumotlarni almashtirish",
                        badgeText = null,
                        onClick = onLogout,
                        tintColor = AgroCoral,
                        testTag = "profile_logout_btn"
                    )
                }
            }

            // Theme Switcher Card
            item {
                Tactile3DCard(cornerRadius = 20.dp, elevation = 4.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Ilova mavzusi",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = uiState.themeMode == mode,
                                    onClick = { onSelectTheme(mode) },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showServerDialog) {
        ServerConfigDialog(
            config = uiState.config,
            serverTestMessage = uiState.serverTestMessage,
            onDismiss = { showServerDialog = false },
            onTest = onTestServer,
            onSave = { url, user, phone ->
                onSaveServerConfig(url, user, phone)
                showServerDialog = false
            }
        )
    }

    if (showAdminUnlockDialog) {
        AlertDialog(
            onDismissRequest = { showAdminUnlockDialog = false },
            title = { Text("Direktor paneliga kirish", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Admin panelini ochish uchun maxfiy kodingizni kiriting.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = adminCodeInput,
                        onValueChange = {
                            adminCodeInput = it
                            adminCodeError = null
                        },
                        label = { Text("Maxfiy admin kodi") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_admin_code_input")
                    )
                    if (adminCodeError != null) {
                        Text(
                            text = adminCodeError.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = AgroCoral,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val res = onUnlockAdminWithCode(adminCodeInput)
                            res.onSuccess {
                                showAdminUnlockDialog = false
                            }.onFailure { err ->
                                adminCodeError = err.message ?: "Kod noto'g'ri!"
                            }
                        }
                    }
                ) {
                    Text("Ochish")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdminUnlockDialog = false }) {
                    Text("Bekor qilish")
                }
            }
        )
    }
}

@Composable
private fun ProfileStatCard(
    title: String,
    value: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Tactile3DCard(
        onClick = onClick,
        cornerRadius = 18.dp,
        elevation = 4.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProfileMenuTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String?,
    onClick: () -> Unit,
    tintColor: Color = MaterialTheme.colorScheme.primary,
    testTag: String
) {
    Tactile3DCard(
        onClick = onClick,
        cornerRadius = 18.dp,
        elevation = 4.dp,
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tintColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tintColor
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (badgeText != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private val AgroGoldDarkCompat = Color(0xFFD97706)
