package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditScore
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AgroCatalogData
import com.example.ui.components.AgroProductCard
import com.example.ui.components.Tactile3DCard
import com.example.ui.components.formatOrderDate
import com.example.ui.components.formatSum
import com.example.ui.theme.AgroCoral
import com.example.ui.theme.AgroEmerald
import com.example.ui.theme.AgroGoldDark
import com.example.ui.theme.AgroGoldSoft
import com.example.ui.viewmodel.AgroUiState

@SuppressLint("MissingPermission")
private fun readCurrentOrLastLocation(
    context: Context,
    onCoordinates: (Double, Double) -> Unit
) {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
    val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
    var best: Location? = null
    for (provider in providers) {
        if (manager.isProviderEnabled(provider)) {
            val loc = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            if (loc != null && (best == null || loc.accuracy < best.accuracy)) {
                best = loc
            }
        }
    }
    if (best != null) {
        onCoordinates(best.latitude, best.longitude)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val activeProvider = providers.firstOrNull { manager.isProviderEnabled(it) } ?: return
        runCatching {
            manager.getCurrentLocation(
                activeProvider,
                CancellationSignal(),
                context.mainExecutor
            ) { loc ->
                if (loc != null) {
                    onCoordinates(loc.latitude, loc.longitude)
                }
            }
        }
    }
}

private fun hasGpsPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutOverlay(
    uiState: AgroUiState,
    onBack: () -> Unit,
    onLocationResolved: (Double, Double) -> Unit,
    onSubmitOrder: (
        deliveryAddress: String,
        paymentMethod: String,
        gpsLocation: String,
        isNasiya: Boolean,
        nasiyaFullName: String,
        nasiyaPhone: String
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val adminPhone = uiState.config.adminPhone.ifBlank { "+998 90 123 45 67" }
    var gpsGranted by remember { mutableStateOf(hasGpsPermission(context)) }
    var address by remember(uiState.profile.region, uiState.profile.address) {
        mutableStateOf(
            if (uiState.profile.address.isNotBlank() &&
                uiState.profile.address != "Manzil kiritilmagan" &&
                uiState.profile.address != "Manzil aniqlanmoqda..."
            ) {
                uiState.profile.address
            } else {
                uiState.profile.region
            }
        )
    }
    val nasiyaOption = "Nasiya (0% foizsiz)"
    var paymentMethod by remember(adminPhone) {
        mutableStateOf("Admin orqali to'lash ($adminPhone)")
    }
    var nasiyaFullName by remember(uiState.profile.fullName) {
        mutableStateOf(
            uiState.profile.fullName.takeIf { it.isNotBlank() && it != "AgroVet Mijoz" }.orEmpty()
        )
    }
    var nasiyaPhone by remember(uiState.profile.phone) {
        mutableStateOf(uiState.profile.phone)
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val gpsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        gpsGranted = granted
        if (granted) {
            readCurrentOrLastLocation(context, onLocationResolved)
        }
    }

    LaunchedEffect(Unit) {
        gpsGranted = hasGpsPermission(context)
        if (gpsGranted) {
            readCurrentOrLastLocation(context, onLocationResolved)
        }
    }

    val isNasiyaSelected = paymentMethod == nasiyaOption
    val activePaymentOptions = listOf(
        "Admin orqali to'lash ($adminPhone)",
        "Qabul qilishda naqd pul",
        nasiyaOption
    )
    val comingSoonPayments = listOf("Click", "Payme", "Uzcard / Humo")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Buyurtmani rasmiylashtirish", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                shadowElevation = 12.dp
            ) {
                Button(
                    onClick = {
                        if (isNasiyaSelected) {
                            val trimmedName = nasiyaFullName.trim()
                            val phoneDigits = nasiyaPhone.filter { it.isDigit() }
                            if (trimmedName.length < 5) {
                                validationError = "Nasiya uchun familiya, ism va otasining ismini to'liq yozing."
                                return@Button
                            }
                            if (phoneDigits.length < 7) {
                                validationError = "Nasiya uchun ishlaydigan telefon raqamingizni to'g'ri kiriting."
                                return@Button
                            }
                        }
                        validationError = null
                        onSubmitOrder(
                            address.ifBlank { uiState.profile.region },
                            paymentMethod,
                            if (gpsGranted) uiState.gpsCoordinates else "",
                            isNasiyaSelected,
                            if (isNasiyaSelected) nasiyaFullName.trim() else "",
                            if (isNasiyaSelected) nasiyaPhone.trim() else ""
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp)
                        .height(54.dp)
                        .testTag("confirm_order_btn")
                ) {
                    Text(
                        text = "Tasdiqlash • ${formatSum(uiState.finalTotalSum)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Yetkazib berish + GPS Card (Topshirish punktlari olib tashlangan)
                Tactile3DCard(cornerRadius = 20.dp, elevation = 5.dp) {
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
                            Icon(Icons.Filled.LocalShipping, contentDescription = null, tint = AgroEmerald)
                            Text("Yetkazib berish va aniq manzil", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        if (gpsGranted) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.MyLocation,
                                            contentDescription = null,
                                            tint = AgroEmerald,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "GPS dan foydalanilmoqda",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Text(
                                        text = if (uiState.gpsCoordinates.isNotBlank()) {
                                            "Aniq koordinatalar (${uiState.gpsCoordinates}) adminlarga yuboriladi. Buyurtmadan so'ng adminlar siz bilan aloqaga chiqishadi."
                                        } else {
                                            "Joylashuvingiz aniqlanmoqda. Aniq manzil adminlarga yuboriladi va ular siz bilan bog'lanishadi."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    OutlinedButton(
                                        onClick = { readCurrentOrLastLocation(context, onLocationResolved) },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("GPS manzilni yangilash")
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = AgroGoldSoft.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Aniq manzil uchun GPS ruxsatini yoqing — shunda manzilingiz to'g'ridan-to'g'ri adminlarga boradi.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AgroGoldDark
                                    )
                                    Button(
                                        onClick = {
                                            gpsLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("GPS ruxsatini berish")
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Yetkazib berish manzili / Mo'ljal") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "Do'konimiz manzili: ${AgroCatalogData.STORE_BASE_ADDRESS}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // To'lov usuli + Nasiya (0% foizsiz)
                Tactile3DCard(cornerRadius = 20.dp, elevation = 5.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Payments, contentDescription = null, tint = AgroEmerald)
                            Text("To'lov usuli", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        activePaymentOptions.forEach { option ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        paymentMethod = option
                                        validationError = null
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = paymentMethod == option,
                                    onClick = {
                                        paymentMethod = option
                                        validationError = null
                                    }
                                )
                                Text(option, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        AnimatedVisibility(visible = isNasiyaSelected) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = AgroGoldSoft.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.CreditScore, contentDescription = null, tint = AgroGoldDark)
                                        Text(
                                            text = "Nasiya ma'lumotlari (0% foizsiz)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = AgroGoldDark
                                        )
                                    }
                                    Text(
                                        text = "Hech qanday foiz qo'shilmaydi. Buyurtma adminlarga yuboriladi va adminlar qo'ng'iroq qilib kelishadi. Qo'ng'iroqqa javob berilmasa buyurtma bekor qilinadi.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedTextField(
                                        value = nasiyaFullName,
                                        onValueChange = {
                                            nasiyaFullName = it
                                            validationError = null
                                        },
                                        label = { Text("Familiya, Ism va Otasining ismi (F.I.Sh.)") },
                                        placeholder = { Text("Masalan: Karimov Azizbek Valiyevich") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("nasiya_fullname_input")
                                    )
                                    OutlinedTextField(
                                        value = nasiyaPhone,
                                        onValueChange = {
                                            nasiyaPhone = it
                                            validationError = null
                                        },
                                        label = { Text("Ishlaydigan telefon raqamingiz") },
                                        placeholder = { Text("+998 90 123 45 67") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("nasiya_phone_input")
                                    )
                                    if (validationError != null) {
                                        Text(
                                            text = validationError.orEmpty(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AgroCoral,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        // Admin raqamiga tezkor qo'ng'iroq tugmasi
                        OutlinedButton(
                            onClick = {
                                val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$adminPhone"))
                                context.startActivity(dial)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Admin bilan bog'lanish: $adminPhone")
                        }

                        // Click / Payme — Tez kunda
                        comingSoonPayments.forEach { upcoming ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = upcoming,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = AgroGoldSoft
                                ) {
                                    Text(
                                        text = "Tez kunda",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AgroGoldDark,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Tactile3DCard(cornerRadius = 20.dp, elevation = 4.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Buyurtma tarkibi (${uiState.totalCartCount} dona)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        uiState.cartLines.forEach { line ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${line.product.name.take(28)} × ${line.quantity}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatSum(line.lineTotalSum),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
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
fun OrderSuccessOverlay(
    orderNumber: String,
    totalSum: Long,
    adminBotUsername: String = "AgroVetBozorbot",
    adminPhone: String = "+998 90 123 45 67",
    customerName: String = "",
    customerPhone: String = "",
    deliveryAddress: String = "",
    itemsSummary: String = "",
    paymentMethod: String = "",
    isCloudSynced: Boolean = true,
    onViewOrders: () -> Unit,
    onContinueShopping: () -> Unit
) {
    BackHandler(onBack = onContinueShopping)
    val context = LocalContext.current
    val botHandle = adminBotUsername.trim().removePrefix("@").ifBlank { "AgroVetBozorbot" }

    var animateBadge by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateBadge = true }
    val badgeScale by animateFloatAsState(
        targetValue = if (animateBadge) 1f else 0.3f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "order_check_scale"
    )

    val orderText = buildString {
        appendLine("🛒 Yangi buyurtma: $orderNumber")
        if (customerName.isNotBlank()) appendLine("👤 Mijoz: $customerName")
        if (customerPhone.isNotBlank()) appendLine("📞 Telefon: $customerPhone")
        if (itemsSummary.isNotBlank()) appendLine("📦 Tarkibi: $itemsSummary")
        if (deliveryAddress.isNotBlank()) appendLine("📍 Manzil: $deliveryAddress")
        if (paymentMethod.isNotBlank()) appendLine("💳 To'lov: $paymentMethod")
        append("💰 Jami: ${formatSum(totalSum)}")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Tactile3DCard(
            cornerRadius = 28.dp,
            elevation = 14.dp,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .graphicsLayer {
                            scaleX = badgeScale
                            scaleY = badgeScale
                        }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = AgroEmerald,
                        modifier = Modifier.size(54.dp)
                    )
                }

                Text(
                    text = "Buyurtmangiz qabul qilindi!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Buyurtma № $orderNumber",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                if (customerName.isNotBlank() || customerPhone.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (customerName.isNotBlank()) {
                                Text(
                                    text = "Mijoz: $customerName",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (customerPhone.isNotBlank()) {
                                Text(
                                    text = "Telefon: $customerPhone",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Text(
                    text = if (isCloudSynced) {
                        "Jami to'lov: ${formatSum(totalSum)}. Ma'lumotlaringiz adminga onlayn yuborildi."
                    } else {
                        "Jami to'lov: ${formatSum(totalSum)}. Adminga tezroq yetib borishi uchun quyidagi tugma orqali @$botHandle ga yuboring."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = {
                        val tgUri = Uri.parse("https://t.me/$botHandle?text=${Uri.encode(orderText)}")
                        val tgIntent = Intent(Intent.ACTION_VIEW, tgUri)
                        runCatching { context.startActivity(tgIntent) }.onFailure {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, orderText)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(share, "Buyurtmani adminga yuborish"))
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AgroEmerald,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("send_order_admin_bot_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Adminga yuborish (@$botHandle)", fontWeight = FontWeight.ExtraBold)
                }

                OutlinedButton(
                    onClick = {
                        val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$adminPhone"))
                        runCatching { context.startActivity(dial) }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Adminga qo'ng'iroq: $adminPhone")
                }

                Button(
                    onClick = onViewOrders,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("Buyurtmalarimni ko'rish")
                }

                Surface(
                    onClick = onContinueShopping,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Xaridni davom ettirish",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersHistoryOverlay(
    uiState: AgroUiState,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mening buyurtmalarim", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
            if (uiState.orders.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Hozircha buyurtmalar yo'q", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Savatdan birinchi buyurtmangizni rasmiylashtiring.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.orders, key = { "${it.orderNumber}_${it.documentId}_${it.id}" }) { order ->
                        val isCancelled = order.status == "Bekor qilindi"
                        Tactile3DCard(cornerRadius = 20.dp, elevation = 5.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = order.orderNumber,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isCancelled) AgroCoral.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = order.status,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isCancelled) AgroCoral else MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = order.itemsSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Manzil: ${order.deliveryAddress}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (order.gpsLocation.isNotBlank()) {
                                    Text(
                                        text = "GPS: ${order.gpsLocation}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AgroEmerald
                                    )
                                }
                                if (order.nasiya) {
                                    Text(
                                        text = "Nasiya (0% foizsiz) • ${order.nasiyaFullName} • ${order.nasiyaPhone}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AgroGoldDark,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${order.paymentMethod} • ${formatOrderDate(order.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = formatSum(order.totalSum),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesOverlay(
    uiState: AgroUiState,
    onBack: () -> Unit,
    onProductClick: (String) -> Unit,
    onAddToCart: (String) -> Unit,
    onIncrementCart: (String) -> Unit,
    onDecrementCart: (String) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sevimli mahsulotlar", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga")
                    }
                }
            )
        }
    ) { innerPadding ->
        val favs = uiState.favoriteProducts
        if (favs.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.FavoriteBorder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text("Sevimlilar ro'yxati bo'sh", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Yoqqan mahsulot kartochkasidagi yurakcha belgisini bosing.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val columns = when {
                    maxWidth >= 900.dp -> 4
                    maxWidth >= 600.dp -> 3
                    else -> 2
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(favs, key = { it.id }) { product ->
                        AgroProductCard(
                            product = product,
                            cartQuantity = uiState.cartQuantityMap[product.id] ?: 0,
                            isFavorite = true,
                            onProductClick = { onProductClick(product.id) },
                            onAddToCart = { onAddToCart(product.id) },
                            onIncrement = { onIncrementCart(product.id) },
                            onDecrement = { onDecrementCart(product.id) },
                            onToggleFavorite = { onToggleFavorite(product.id) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileOverlay(
    uiState: AgroUiState,
    onBack: () -> Unit,
    onSave: (fullName: String, phone: String, region: String, address: String, farmType: String) -> Unit
) {
    BackHandler(onBack = onBack)

    var fullName by remember(uiState.profile.fullName) { mutableStateOf(uiState.profile.fullName) }
    var phone by remember(uiState.profile.phone) { mutableStateOf(uiState.profile.phone) }
    var address by remember(uiState.profile.address) { mutableStateOf(uiState.profile.address) }
    var farmType by remember(uiState.profile.farmType) { mutableStateOf(uiState.profile.farmType) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profilni tahrirlash", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Ism va familiya") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Telefon raqam") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Yetkazib berish manzili") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = farmType,
                    onValueChange = { farmType = it },
                    label = { Text("Xo'jalik turi (masalan: Issiqxona, Bog')") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { onSave(fullName, phone, uiState.profile.region, address, farmType) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text("Saqlash", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegionPickerOverlay(
    currentRegion: String,
    onBack: () -> Unit,
    onSelectRegion: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hududni tanlang", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Tactile3DCard(
                        cornerRadius = 18.dp,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        elevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Do'kon asosiy manzili",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = AgroCatalogData.STORE_BASE_ADDRESS,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
                items(AgroCatalogData.regions) { region ->
                    val selected = region == currentRegion
                    Tactile3DCard(
                        onClick = { onSelectRegion(region) },
                        cornerRadius = 18.dp,
                        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        elevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = region,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Tanlangan",
                                    tint = AgroEmerald
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
