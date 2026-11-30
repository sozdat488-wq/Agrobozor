package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditScore
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.OrderEntity
import com.example.data.model.AgroCatalogData
import com.example.data.model.AgroCategory
import com.example.data.model.AgroProduct
import com.example.data.model.ProductVisualStyle
import com.example.data.remote.SellerRequest
import com.example.ui.components.Product3DVisual
import com.example.ui.components.Tactile3DCard
import com.example.ui.components.formatSum
import com.example.ui.theme.AgroCoral
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroGoldDark
import com.example.ui.theme.AgroGoldSoft
import com.example.ui.viewmodel.AgroUiState
import com.example.util.ImageCodec
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectorPanelOverlay(
    uiState: AgroUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSaveProduct: (AgroProduct) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onUpdateOrderStatus: (orderDocId: String, status: String) -> Unit,
    onUpdateSellerStatus: (sellerUserId: String, status: String, adminNote: String) -> Unit,
    onSeedCatalog: () -> Unit,
    onSaveServerConfig: (url: String, username: String, phone: String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingProduct by remember { mutableStateOf<AgroProduct?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val nasiyaOrders = remember(uiState.orders) {
        uiState.orders.filter { it.nasiya || it.paymentMethod.contains("Nasiya", ignoreCase = true) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Direktor paneli", fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga")
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Yangilash")
                    }
                }
            )
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = {
                        editingProduct = null
                        showAddDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("director_add_product_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Yangi mahsulot qo'shish")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Mahsulotlar") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Buyurtmalar (${uiState.orders.size})") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Nasiya (${nasiyaOrders.size})") },
                    modifier = Modifier.testTag("director_nasiya_tab")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Sotuvchilar (${uiState.allSellerRequests.size})") },
                    modifier = Modifier.testTag("director_sellers_tab")
                )
                Tab(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    text = { Text("Statistika") }
                )
            }

            if (uiState.directorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.directorMessage,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                when (selectedTab) {
                    0 -> LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (uiState.currentUserId.isNotBlank() && uiState.onlineProductsCount == 0) {
                            item {
                                Tactile3DCard(cornerRadius = 18.dp, elevation = 4.dp) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Firebase bazasi hozircha bo'sh",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Boshlang'ich AgroVet mahsulotlarni barcha mijozlar ko'rishi uchun bazaga yuklang.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Button(
                                            onClick = onSeedCatalog,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Standart katalogni Firebase'ga yuklash")
                                        }
                                    }
                                }
                            }
                        }
                        items(uiState.allProducts, key = { it.id }) { product ->
                            Tactile3DCard(cornerRadius = 18.dp, elevation = 4.dp) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val thumbBmp = remember(product.imageBase64) {
                                        ImageCodec.decodeDataUriToImageBitmap(product.imageBase64)
                                    }
                                    if (thumbBmp != null) {
                                        Image(
                                            bitmap = thumbBmp,
                                            contentDescription = product.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    } else {
                                        Product3DVisual(
                                            visualStyle = product.visualStyle,
                                            accentColor = product.category.accentColor,
                                            softColor = product.category.softColor,
                                            contentDescription = product.name,
                                            modifier = Modifier.size(64.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = product.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2
                                        )
                                        Text(
                                            text = "${formatSum(product.priceSum)} • Ombor: ${product.stockCount} ta",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AgroEmerald
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            editingProduct = product
                                            showAddDialog = true
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Tahrirlash")
                                    }
                                    IconButton(
                                        onClick = { onDeleteProduct(product.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "O'chirish", tint = AgroCoral)
                                    }
                                }
                            }
                        }
                    }

                    1 -> LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (uiState.orders.isEmpty()) {
                            item {
                                Text(
                                    text = "Hozircha buyurtmalar yo'q.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            items(uiState.orders, key = { "${it.orderNumber}_${it.documentId}_${it.id}" }) { order ->
                                AdminOrderCard(
                                    order = order,
                                    onUpdateOrderStatus = onUpdateOrderStatus
                                )
                            }
                        }
                    }

                    2 -> LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Tactile3DCard(
                                cornerRadius = 18.dp,
                                containerColor = AgroGoldSoft.copy(alpha = 0.55f),
                                elevation = 3.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "0% foizsiz Nasiya buyurtmalar ro'yxati",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = AgroGoldDark
                                    )
                                    Text(
                                        text = "Mijozga qo'ng'iroq qiling va kelishib oling. Agar qo'ng'iroqqa javob bermasa \"Bekor qilindi\" tugmasini bosing — mijozga xabar boradi.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (nasiyaOrders.isEmpty()) {
                            item {
                                Text(
                                    text = "Hozircha nasiya buyurtmalari yo'q.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            items(nasiyaOrders, key = { "nasiya_${it.orderNumber}_${it.documentId}_${it.id}" }) { order ->
                                AdminOrderCard(
                                    order = order,
                                    onUpdateOrderStatus = onUpdateOrderStatus
                                )
                            }
                        }
                    }

                    3 -> LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Tactile3DCard(
                                cornerRadius = 18.dp,
                                containerColor = AgroGoldSoft.copy(alpha = 0.55f),
                                elevation = 3.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Sotuvchi do'kon so'rovlari (5% ulush)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = AgroGoldDark
                                    )
                                    Text(
                                        text = "Ariza beruvchiga qo'ng'iroq qilib har bir mahsulotdan 5% olib qolinishini tushuntiring va tasdiqlang. Tasdiqlangach uning profilida sotuvchi paneli ochiladi.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (uiState.allSellerRequests.isEmpty()) {
                            item {
                                Text(
                                    text = "Hozircha sotuvchi bo'lish uchun so'rovlar yo'q.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            items(uiState.allSellerRequests, key = { it.userId }) { req ->
                                SellerRequestAdminCard(
                                    request = req,
                                    onApprove = {
                                        onUpdateSellerStatus(
                                            req.userId,
                                            "Tasdiqlandi",
                                            "Tasdiqlandi (5% platforma komissiyasi kelishildi)"
                                        )
                                    },
                                    onReject = {
                                        onUpdateSellerStatus(
                                            req.userId,
                                            "Rad etildi",
                                            "Ma'lumotlar yetarli emas yoki bog'lanib bo'lmadi"
                                        )
                                    }
                                )
                            }
                        }
                    }

                    else -> DirectorStatsAndSettingsTab(
                        uiState = uiState,
                        onSaveServerConfig = onSaveServerConfig
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        ProductEditorDialog(
            initial = editingProduct,
            defaultSellerName = "AligarAgroVet Rasmiy",
            defaultSellerId = uiState.currentUserId,
            onDismiss = { showAddDialog = false },
            onSave = { prod ->
                onSaveProduct(prod)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun DirectorStatsAndSettingsTab(
    uiState: AgroUiState,
    onSaveServerConfig: (url: String, username: String, phone: String) -> Unit
) {
    val s = uiState.botStats
    var adminPhone by remember(uiState.config.adminPhone) { mutableStateOf(uiState.config.adminPhone) }
    var botUrl by remember(uiState.config.botApiUrl) { mutableStateOf(uiState.config.botApiUrl) }
    var botUsername by remember(uiState.config.botUsername) { mutableStateOf(uiState.config.botUsername) }

    Column(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Tactile3DCard(cornerRadius = 20.dp, elevation = 5.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Telegram Bot Statistikasi",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                if (s == null) {
                    Text(
                        text = "Statistikani ko'rish uchun PHP bot serveriga ulaning.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    StatLine("Bugun kirgan / chiqqan", "${s.dailyEntered} ta / ${s.dailyLeft} ta")
                    StatLine("Haftalik kirgan / chiqqan", "${s.weeklyEntered} ta / ${s.weeklyLeft} ta")
                    StatLine("Oylik kirgan / chiqqan", "${s.monthlyEntered} ta / ${s.monthlyLeft} ta")
                    StatLine("Jami faol a'zolar", "${s.activeUsers} ta (Jami: ${s.totalUsers})")
                }
            }
        }

        Tactile3DCard(cornerRadius = 20.dp, elevation = 5.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Do'kon va To'lov telefoni",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Asosiy manzil: ${AgroCatalogData.STORE_BASE_ADDRESS}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = adminPhone,
                    onValueChange = { adminPhone = it },
                    label = { Text("Buyurtmada ko'rinadigan Admin telefoni") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = botUrl,
                    onValueChange = { botUrl = it },
                    label = { Text("bot.php manzili") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = botUsername,
                    onValueChange = { botUsername = it },
                    label = { Text("Telegram bot username") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onSaveServerConfig(botUrl, botUsername, adminPhone) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sozlamalarni saqlash")
                }
            }
        }
    }
}

@Composable
private fun AdminOrderCard(
    order: OrderEntity,
    onUpdateOrderStatus: (orderDocId: String, status: String) -> Unit
) {
    val context = LocalContext.current
    val isNasiya = order.nasiya || order.paymentMethod.contains("Nasiya", ignoreCase = true)
    val dialPhone = order.nasiyaPhone.ifBlank { order.customerPhone }

    Tactile3DCard(cornerRadius = 18.dp, elevation = 4.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${order.orderNumber} • ${order.customerName.ifBlank { "Mijoz" }}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatSum(order.totalSum),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = AgroEmerald
                )
            }

            if (isNasiya) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AgroGoldSoft.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CreditScore,
                                contentDescription = null,
                                tint = AgroGoldDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "NASIYA (0% FOIZSIZ)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = AgroGoldDark
                            )
                        }
                        if (order.nasiyaFullName.isNotBlank()) {
                            Text(
                                text = "F.I.Sh.: ${order.nasiyaFullName}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (order.nasiyaPhone.isNotBlank()) {
                            Text(
                                text = "Ishlaydigan tel: ${order.nasiyaPhone}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Text(
                text = order.itemsSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Manzil: ${order.deliveryAddress} | To'lov: ${order.paymentMethod}",
                style = MaterialTheme.typography.labelSmall
            )
            if (order.platformFeeSum > 0L) {
                Text(
                    text = "Platforma 5% ulushi: ${formatSum(order.platformFeeSum)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AgroGoldDark,
                    fontWeight = FontWeight.Bold
                )
            }
            if (order.gpsLocation.isNotBlank()) {
                Text(
                    text = "Aniq GPS: ${order.gpsLocation}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AgroEmerald,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (dialPhone.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dialPhone")))
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Qo'ng'iroq")
                    }
                }
                if (order.gpsLocation.contains(",")) {
                    OutlinedButton(
                        onClick = {
                            val coords = order.gpsLocation.replace(" ", "")
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("geo:$coords?q=$coords"))
                                )
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Xarita (GPS)")
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(
                    listOf("Tasdiqlandi", "Yo'lda", "Yetkazildi", "Bekor qilindi")
                ) { status ->
                    FilterChip(
                        selected = order.status == status,
                        onClick = {
                            val docId = order.documentId.ifBlank { order.orderNumber }
                            onUpdateOrderStatus(docId, status)
                        },
                        label = { Text(status) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SellerRequestAdminCard(
    request: SellerRequest,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val context = LocalContext.current
    val statusColor = when {
        request.isApproved -> AgroEmerald
        request.isRejected -> AgroCoral
        else -> AgroGoldDark
    }
    val shopBitmap = remember(request.shopImageBase64) {
        ImageCodec.decodeDataUriToImageBitmap(request.shopImageBase64)
    }

    Tactile3DCard(cornerRadius = 18.dp, elevation = 5.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Storefront, contentDescription = null, tint = AgroEmerald)
                    Text(
                        text = request.marketName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = request.status,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (shopBitmap != null) {
                Image(
                    bitmap = shopBitmap,
                    contentDescription = "${request.marketName} rasmi",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }

            Text("Egasi: ${request.ownerName}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            Text("Manzil: ${request.marketAddress}", style = MaterialTheme.typography.bodySmall)
            Text("Telefon: ${request.phone}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            Text(
                text = "5% komissiya qoidasi: Rozilik berilgan",
                style = MaterialTheme.typography.labelSmall,
                color = AgroGoldDark,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${request.phone}")))
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Qo'ng'iroq")
                }
                Button(
                    onClick = onApprove,
                    enabled = !request.isApproved,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tasdiqlash")
                }
                OutlinedButton(
                    onClick = onReject,
                    enabled = !request.isRejected,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AgroCoral),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Rad etish", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
internal fun ProductEditorDialog(
    initial: AgroProduct?,
    defaultSellerName: String = "AligarAgroVet Rasmiy",
    defaultSellerId: String = "",
    onDismiss: () -> Unit,
    onSave: (AgroProduct) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var shortSpec by remember { mutableStateOf(initial?.shortSpec ?: "") }
    var priceText by remember { mutableStateOf(initial?.priceSum?.toString() ?: "") }
    var oldPriceText by remember { mutableStateOf(initial?.oldPriceSum?.toString() ?: "") }
    var stockText by remember { mutableStateOf((initial?.stockCount ?: 20).toString()) }
    var unitLabel by remember { mutableStateOf(initial?.unitLabel ?: "1 dona") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: AgroCategory.VETERINARY) }
    var visualStyle by remember { mutableStateOf(initial?.visualStyle ?: ProductVisualStyle.FERTILIZER_BOTTLE) }
    var imageBase64 by remember { mutableStateOf(initial?.imageBase64 ?: "") }
    var photoError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = ImageCodec.compressUriToDataUri(context, uri, maxDim = 480)
                if (compressed != null) {
                    imageBase64 = compressed
                    photoError = null
                } else {
                    photoError = "Rasmni siqib bo'lmadi, boshqa rasm tanlang."
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "Yangi mahsulot qo'shish" else "Mahsulotni tahrirlash",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val previewBitmap = remember(imageBase64) {
                    ImageCodec.decodeDataUriToImageBitmap(imageBase64)
                }
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = "Mahsulot rasmi",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_pick_photo_btn")
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (previewBitmap == null) "Rasm yuklash" else "Almashtirish")
                    }
                    if (previewBitmap != null) {
                        TextButton(onClick = { imageBase64 = "" }) {
                            Text("Tozalash", color = AgroCoral)
                        }
                    }
                }
                if (photoError != null) {
                    Text(
                        text = photoError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = AgroCoral
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Mahsulot nomi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = shortSpec,
                    onValueChange = { shortSpec = it },
                    label = { Text("Qisqa tavsif (masalan: 100 ml flakon)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { c -> c.isDigit() } },
                        label = { Text("Narxi (so'm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = oldPriceText,
                        onValueChange = { oldPriceText = it.filter { c -> c.isDigit() } },
                        label = { Text("Eski narx") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it.filter { c -> c.isDigit() } },
                        label = { Text("Omborda (ta)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unitLabel,
                        onValueChange = { unitLabel = it },
                        label = { Text("O'lchov") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Bo'lim:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AgroCategory.entries.filter { it != AgroCategory.ALL }) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortTitle) }
                        )
                    }
                }
                Text("3D ko'rinish (agar rasm yuklanmasa):", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ProductVisualStyle.entries) { style ->
                        FilterChip(
                            selected = visualStyle == style,
                            onClick = { visualStyle = style },
                            label = { Text(style.title) }
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Batafsil ma'lumot") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = priceText.toLongOrNull() ?: 0L
                    if (name.isNotBlank() && price > 0L) {
                        onSave(
                            AgroProduct(
                                id = initial?.id ?: "",
                                name = name.trim(),
                                shortSpec = shortSpec.trim().ifBlank { unitLabel },
                                category = category,
                                priceSum = price,
                                oldPriceSum = oldPriceText.toLongOrNull()?.takeIf { it > price },
                                rating = initial?.rating ?: 5.0,
                                reviewCount = initial?.reviewCount ?: 1,
                                stockCount = stockText.toIntOrNull() ?: 20,
                                sellerName = initial?.sellerName ?: defaultSellerName,
                                unitLabel = unitLabel.trim().ifBlank { "1 dona" },
                                origin = initial?.origin ?: "O'zbekiston",
                                season = initial?.season ?: "Yil davomida",
                                description = description.trim().ifBlank { name.trim() },
                                usageTips = initial?.usageTips ?: "Mutaxassis tavsiyasi bilan qo'llang.",
                                badge = initial?.badge ?: "YANGI",
                                visualStyle = visualStyle,
                                isFlashDeal = initial?.isFlashDeal ?: false,
                                sellerId = initial?.sellerId?.ifBlank { defaultSellerId } ?: defaultSellerId,
                                createdBy = initial?.createdBy.orEmpty(),
                                imageBase64 = imageBase64
                            )
                        )
                    }
                }
            ) {
                Text("Saqlash")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Bekor")
            }
        }
    )
}
