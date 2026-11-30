package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.AgroProduct
import com.example.data.payment.PlatformCommissionPolicy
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

internal fun isValidUzbekPhone(raw: String): Boolean {
    val digits = raw.filter { it.isDigit() }
    return (digits.length == 12 && digits.startsWith("998")) || digits.length == 9
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SellerRegistrationOverlay(
    uiState: AgroUiState,
    onBack: () -> Unit,
    onSubmit: (
        ownerName: String,
        marketName: String,
        marketAddress: String,
        phone: String,
        shopImageBase64: String,
        acceptedFeeRule: Boolean
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val existing = uiState.mySellerRequest

    var ownerName by remember(existing) {
        mutableStateOf(existing?.ownerName ?: uiState.profile.fullName)
    }
    var marketName by remember(existing) { mutableStateOf(existing?.marketName ?: "") }
    var marketAddress by remember(existing) {
        mutableStateOf(existing?.marketAddress ?: uiState.profile.address)
    }
    var phone by remember(existing) { mutableStateOf(existing?.phone ?: uiState.profile.phone) }
    var shopImageBase64 by remember(existing) { mutableStateOf(existing?.shopImageBase64 ?: "") }
    var acceptedRule by remember(existing) { mutableStateOf(existing?.acceptedFeeRule ?: false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = ImageCodec.compressUriToDataUri(context, uri, maxDim = 480)
                if (compressed != null) {
                    shopImageBase64 = compressed
                    validationError = null
                } else {
                    validationError = "Rasmni siqishda xatolik yuz berdi, boshqa rasm tanlang."
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sotuvchi bo'lish (Do'kon)", fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("seller_reg_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (existing != null) {
                    val statusColor = when {
                        existing.isApproved -> AgroEmerald
                        existing.isRejected -> AgroCoral
                        else -> AgroGoldDark
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = statusColor.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (existing.isApproved) Icons.Filled.CheckCircle else Icons.Filled.HourglassTop,
                                contentDescription = null,
                                tint = statusColor
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Ariza holati: ${existing.status}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = statusColor
                                )
                                val noteText = existing.adminNote.ifBlank {
                                    when {
                                        existing.isApproved -> "Tabriklaymiz! Endi Profildan 'Mening mahsulotlarim' orqali savdo qiling."
                                        existing.isRejected -> "Ma'lumotlarni to'g'rilab qayta yuborishingiz mumkin."
                                        else -> "Direktor tez orada qo'ng'iroq qilib 5% shartlarni tushuntiradi va tasdiqlaydi."
                                    }
                                }
                                Text(
                                    text = noteText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (uiState.sellerMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.sellerMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (validationError != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AgroCoral.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = AgroCoral,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(12.dp)
                        )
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
                            text = "Do'kon va sotuvchi ma'lumotlari",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = ownerName,
                            onValueChange = { ownerName = it },
                            label = { Text("Ism va familiyangiz") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = marketName,
                            onValueChange = { marketName = it },
                            label = { Text("Market (do'kon) nomi") },
                            placeholder = { Text("Masalan: Quvasoy Agro Market") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = marketAddress,
                            onValueChange = { marketAddress = it },
                            label = { Text("Sotadigan joy manzili") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Bog'lanish uchun telefon raqam") },
                            placeholder = { Text("+998 90 123 45 67") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "Sotuv marketi rasmi:",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        val shopBitmap = remember(shopImageBase64) {
                            ImageCodec.decodeDataUriToImageBitmap(shopImageBase64)
                        }
                        if (shopBitmap != null) {
                            Image(
                                bitmap = shopBitmap,
                                contentDescription = "Do'kon rasmi",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                imagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("seller_pick_shop_photo_btn")
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (shopBitmap == null) "Do'kon rasmini yuklash" else "Do'kon rasmini almashtirish")
                        }
                    }
                }

                // 5% Commission Agreement Card
                Tactile3DCard(
                    cornerRadius = 20.dp,
                    containerColor = AgroGoldSoft.copy(alpha = 0.6f),
                    elevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Platforma qoidalari (${PlatformCommissionPolicy.PLATFORM_FEE_PERCENT}% ulush)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = AgroGoldDark
                        )
                        Text(
                            text = "• AligarAgroVet orqali sotilgan har bir mahsulotdan ilova egasi foydasiga ${PlatformCommissionPolicy.PLATFORM_FEE_PERCENT}% komissiya olib qolinadi.\n• Direktor arizangizni ko'rib siz bilan bog'lanadi va shartlarni kelishgach sotuvchi panelini ochib beradi.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { acceptedRule = !acceptedRule }
                        ) {
                            Checkbox(
                                checked = acceptedRule,
                                onCheckedChange = { acceptedRule = it },
                                modifier = Modifier.testTag("seller_fee_checkbox")
                            )
                            Text(
                                text = "5% komissiya va savdo qoidalariga roziman",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        when {
                            ownerName.trim().length < 2 -> {
                                validationError = "Iltimos, ism va familiyangizni kiriting."
                            }
                            marketName.trim().length < 2 -> {
                                validationError = "Iltimos, market (do'kon) nomini kiriting."
                            }
                            marketAddress.trim().length < 3 -> {
                                validationError = "Iltimos, sotadigan joy manzilini kiriting."
                            }
                            !isValidUzbekPhone(phone) -> {
                                validationError = "Telefon raqami formati noto'g'ri! Masalan: +998 90 123 45 67"
                            }
                            shopImageBase64.isBlank() -> {
                                validationError = "Iltimos, do'kon (market) rasmini yuklang."
                            }
                            !acceptedRule -> {
                                validationError = "Davom etish uchun 5% komissiya qoidalariga rozilik bering."
                            }
                            else -> {
                                validationError = null
                                onSubmit(ownerName, marketName, marketAddress, phone, shopImageBase64, true)
                            }
                        }
                    },
                    enabled = existing?.isApproved != true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("seller_submit_request_btn")
                ) {
                    Text(
                        text = if (existing == null) "So'rovnoma yuborish" else "Arizani qayta yuborish",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SellerDashboardOverlay(
    uiState: AgroUiState,
    onBack: () -> Unit,
    onSaveProduct: (AgroProduct) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var editingProduct by remember { mutableStateOf<AgroProduct?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val marketTitle = uiState.mySellerRequest?.marketName?.ifBlank { "Mening do'konim" } ?: "Mening do'konim"

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(marketTitle, fontWeight = FontWeight.ExtraBold)
                        Text(
                            text = "Sotuvchi paneli • 5% ulush kelishilgan",
                            style = MaterialTheme.typography.labelSmall,
                            color = AgroEmerald
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("seller_dash_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProduct = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("seller_add_product_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Mahsulot qo'shish")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (uiState.sellerMessage != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = uiState.sellerMessage,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                item {
                    Tactile3DCard(
                        cornerRadius = 18.dp,
                        containerColor = AgroGoldSoft.copy(alpha = 0.5f),
                        elevation = 3.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Storefront, contentDescription = null, tint = AgroGoldDark)
                            Text(
                                text = "Bu bo'limda faqat o'zingiz joylagan mahsulotlarni qo'shish, tahrirlash va o'chirishingiz mumkin. Har bir sotuvdan 5% komissiya olinadi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (uiState.mySellerProducts.isEmpty()) {
                    item {
                        Text(
                            text = "Hali o'z mahsulotingiz yo'q. Pastdagi + tugmasi orqali rasm bilan yangi mahsulot qo'shing.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    items(uiState.mySellerProducts, key = { it.id }) { product ->
                        Tactile3DCard(cornerRadius = 18.dp, elevation = 4.dp) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val bmp = remember(product.imageBase64) {
                                    ImageCodec.decodeDataUriToImageBitmap(product.imageBase64)
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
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
                                        showEditor = true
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
            }
        }
    }

    if (showEditor) {
        ProductEditorDialog(
            initial = editingProduct,
            defaultSellerName = marketTitle,
            defaultSellerId = uiState.currentUserId,
            onDismiss = { showEditor = false },
            onSave = { prod ->
                onSaveProduct(prod)
                showEditor = false
            }
        )
    }
}
