package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.AgroDatabase
import com.example.data.local.AgroRepository
import com.example.data.local.AppConfigEntity
import com.example.data.remote.FirestoreRepository
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.configureAppCheck
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutFirebase
import com.example.ui.screens.CartScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CheckoutOverlay
import com.example.ui.screens.DirectorPanelOverlay
import com.example.ui.screens.EditProfileOverlay
import com.example.ui.screens.FavoritesOverlay
import com.example.ui.screens.GoogleAuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OrderSuccessOverlay
import com.example.ui.screens.OrdersHistoryOverlay
import com.example.ui.screens.PlantScannerOverlay
import com.example.ui.screens.ProductDetailOverlay
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RegionPickerOverlay
import com.example.ui.screens.SellerDashboardOverlay
import com.example.ui.screens.SellerRegistrationOverlay
import com.example.ui.screens.TelegramStyleOnboardingScreen
import com.example.ui.theme.AgroBozorTheme
import com.example.ui.viewmodel.AgroOverlay
import com.example.ui.viewmodel.AgroUiState
import com.example.ui.viewmodel.AgroViewModel
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.ThemeMode
import com.example.util.AgroNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val isFirebaseReady = configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            if (!isFirebaseReady) {
                AgroBozorTheme(darkTheme = isSystemInDarkTheme()) {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "AligarAgroVet",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = "Firebase sozlanmagan (google-services.json fayli APK ichida topilmadi). GitHub Repository Secrets bo'limida GOOGLE_SERVICES_JSON to'g'ri saqlanganini tekshirib, APK'ni qayta yig'ing.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
                return@setContent
            }
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val dao = remember(context) { AgroDatabase.getInstance(context.applicationContext).agroDao() }
            val localRepo = remember(dao) { AgroRepository(dao) }
            val config by localRepo.observeConfig().collectAsStateWithLifecycle(initialValue = null)
            val currentUser by remember { Firebase.auth.authStateFlow() }
                .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

            val credentialManager = remember(context) { CredentialManager.create(context) }

            LaunchedEffect(Unit) {
                localRepo.ensureDefaults()
                if (Firebase.auth.currentUser == null) {
                    attemptAutoSignIn(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {},
                        onUnauthenticated = {},
                        scope = scope
                    )
                }
            }

            AgroBozorTheme(darkTheme = isSystemInDarkTheme()) {
                val loadedConfig = config
                when {
                    loadedConfig == null -> {
                        Box(modifier = Modifier.fillMaxSize())
                    }

                    !loadedConfig.onboardingDone -> {
                        TelegramStyleOnboardingScreen(
                            onFinish = {
                                scope.launch { localRepo.markOnboardingDone() }
                            }
                        )
                    }

                    currentUser == null && !loadedConfig.phoneRegistered -> {
                        GoogleAuthScreen(
                            config = loadedConfig,
                            onAuthSuccess = {},
                            onShowOnboarding = {
                                scope.launch {
                                    val cur = localRepo.getConfig()
                                    dao.upsertConfig(cur.copy(onboardingDone = false))
                                }
                            },
                            onPhoneRegister = { fullName, phone ->
                                scope.launch {
                                    localRepo.completePhoneRegistration(fullName, phone)
                                }
                            }
                        )
                    }

                    else -> {
                        val userSnapshot = currentUser
                        val sessionKey = userSnapshot?.uid ?: "phone_local"
                        key(sessionKey) {
                            val appContext = context.applicationContext
                            val viewModel: AgroViewModel = viewModel(
                                key = sessionKey,
                                factory = viewModelFactory {
                                    initializer {
                                        val app = checkNotNull(this[APPLICATION_KEY]) {
                                            "APPLICATION_KEY missing from CreationExtras"
                                        }
                                        val databaseId = app.getString(R.string.firestore_database_id)
                                        val db = FirebaseFirestore.getInstance(databaseId)
                                        val fsRepo = FirestoreRepository(db)
                                        val resolver: suspend (Double, Double) -> Pair<String, String> = { lat, lon ->
                                            resolveCoordinatesToAddress(appContext, lat, lon)
                                        }
                                        AgroViewModel(
                                            repository = localRepo,
                                            firestoreRepository = fsRepo,
                                            addressResolver = resolver,
                                            currentUser = userSnapshot,
                                            orderStatusNotifier = { uid, orders ->
                                                AgroNotificationHelper.processOrderStatusChanges(appContext, uid, orders)
                                            }
                                        )
                                    }
                                }
                            )
                            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                            val useDarkTheme = when (uiState.themeMode) {
                                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                                ThemeMode.LIGHT -> false
                                ThemeMode.DARK -> true
                            }

                            AgroBozorTheme(darkTheme = useDarkTheme) {
                                LocationAndNotificationPermissionGate(
                                    alreadyAsked = uiState.config.locationPermissionAsked,
                                    onAsked = viewModel::markLocationPermissionAsked,
                                    onLocationResolved = viewModel::updateLocationFromCoordinates
                                )
                                AgroVetBozorApp(
                                    viewModel = viewModel,
                                    uiState = uiState,
                                    onLinkGoogleAccount = {
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            onAuthSuccess = {
                                                Toast.makeText(
                                                    context,
                                                    "Google hisob muvaffaqiyatli ulandi!",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            onAuthError = { msg ->
                                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                            },
                                            scope = scope
                                        )
                                    },
                                    onLogout = {
                                        scope.launch { localRepo.logoutPhoneSession() }
                                        signOutFirebase(
                                            credentialManager = credentialManager,
                                            scope = scope
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private suspend fun resolveCoordinatesToAddress(
    context: Context,
    latitude: Double,
    longitude: Double
): Pair<String, String> = withContext(Dispatchers.IO) {
    runCatching {
        val geocoder = Geocoder(context, Locale("uz"))
        @Suppress("DEPRECATION")
        val list = geocoder.getFromLocation(latitude, longitude, 1)
        val addr = list?.firstOrNull()
        if (addr != null) {
            val city = addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: "O'zbekiston"
            val street = addr.getAddressLine(0)
                ?: "$city (${String.format(Locale.US, "%.4f, %.4f", latitude, longitude)})"
            city to street
        } else {
            val coords = String.format(Locale.US, "%.4f, %.4f", latitude, longitude)
            "GPS aniqlandi" to "Koordinatalar: $coords"
        }
    }.getOrElse {
        val coords = String.format(Locale.US, "%.4f, %.4f", latitude, longitude)
        "GPS aniqlandi" to "Koordinatalar: $coords"
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun LocationAndNotificationPermissionGate(
    alreadyAsked: Boolean,
    onAsked: () -> Unit,
    onLocationResolved: (Double, Double) -> Unit
) {
    val context = LocalContext.current

    fun readBestLastLocation() {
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
            onLocationResolved(best.latitude, best.longitude)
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
                        onLocationResolved(loc.latitude, loc.longitude)
                    }
                }
            }
        }
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        onAsked()
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            readBestLastLocation()
        }
    }

    LaunchedEffect(alreadyAsked) {
        AgroNotificationHelper.ensureChannel(context)
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasNotif = AgroNotificationHelper.hasNotificationPermission(context)

        if (hasFine || hasCoarse) {
            readBestLastLocation()
        }

        val prefs = context.getSharedPreferences("agro_perm_prefs", Context.MODE_PRIVATE)
        val notifAsked = prefs.getBoolean("notif_perm_asked", false)

        val toRequest = buildList {
            if (!hasFine && !hasCoarse && !alreadyAsked) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
            if (!hasNotif && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifAsked) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (toRequest.isNotEmpty()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                Manifest.permission.POST_NOTIFICATIONS in toRequest
            ) {
                prefs.edit().putBoolean("notif_perm_asked", true).apply()
            }
            launcher.launch(toRequest.toTypedArray())
        }
    }
}

private data class NavTabItem(
    val tab: MainTab,
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
    val testTag: String
)

private val navItems = listOf(
    NavTabItem(MainTab.HOME, "Bosh sahifa", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavTabItem(MainTab.CATALOG, "Katalog", Icons.Filled.GridView, Icons.Outlined.GridView, "nav_catalog"),
    NavTabItem(MainTab.CART, "Savat", Icons.Filled.ShoppingBag, Icons.Outlined.ShoppingBag, "nav_cart"),
    NavTabItem(MainTab.PROFILE, "Profil", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
)

@Composable
private fun AgroVetBozorApp(
    viewModel: AgroViewModel,
    uiState: AgroUiState,
    onLinkGoogleAccount: () -> Unit,
    onLogout: () -> Unit
) {
    val scannerPulse = rememberInfiniteTransition(label = "scanner_pulse")
    val scannerScale by scannerPulse.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanner_scale"
    )
    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useNavigationRail && uiState.overlay == AgroOverlay.None) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                            shadowElevation = 12.dp,
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                navItems.take(2).forEach { item ->
                                    val selected = uiState.activeTab == item.tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(item.tab) },
                                        icon = {
                                            NavIconWithBadge(
                                                item = item,
                                                selected = selected,
                                                cartCount = uiState.totalCartCount
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = item.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                                NavigationBarItem(
                                    selected = uiState.overlay == AgroOverlay.PlantScanner,
                                    onClick = viewModel::openPlantScanner,
                                    icon = {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                            shadowElevation = 6.dp,
                                            modifier = Modifier.graphicsLayer {
                                                scaleX = scannerScale
                                                scaleY = scannerScale
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CameraAlt,
                                                contentDescription = "Rasm orqali tashxis",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = "Skaner",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_scanner")
                                )
                                navItems.drop(2).forEach { item ->
                                    val selected = uiState.activeTab == item.tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(item.tab) },
                                        icon = {
                                            NavIconWithBadge(
                                                item = item,
                                                selected = selected,
                                                cartCount = uiState.totalCartCount
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = item.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (uiState.orderCancelledBanner != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = uiState.orderCancelledBanner,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = viewModel::dismissOrderCancelledBanner) {
                                    Text("Tushunarli")
                                }
                            }
                        }
                    }

                    if (uiState.firestoreError != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = uiState.firestoreError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = viewModel::dismissFirestoreError) {
                                    Text("Yopish")
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.weight(1f)) {
                        if (useNavigationRail && uiState.overlay == AgroOverlay.None) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                navItems.forEach { item ->
                                    val selected = uiState.activeTab == item.tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(item.tab) },
                                        icon = {
                                            NavIconWithBadge(
                                                item = item,
                                                selected = selected,
                                                cartCount = uiState.totalCartCount
                                            )
                                        },
                                        label = { Text(item.label) },
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                                NavigationRailItem(
                                    selected = uiState.overlay == AgroOverlay.PlantScanner,
                                    onClick = viewModel::openPlantScanner,
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Filled.CameraAlt,
                                            contentDescription = "Rasm orqali tashxis",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    label = { Text("Skaner") },
                                    modifier = Modifier.testTag("rail_scanner")
                                )
                            }
                        }

                        AnimatedContent(
                            targetState = uiState.activeTab,
                            transitionSpec = {
                                (fadeIn(tween(220)) + scaleIn(initialScale = 0.985f, animationSpec = tween(220))) togetherWith
                                    fadeOut(tween(150))
                            },
                            label = "main_tab_content",
                            modifier = Modifier.weight(1f)
                        ) { tab ->
                            when (tab) {
                                MainTab.HOME -> HomeScreen(
                                    uiState = uiState,
                                    onRegionClick = viewModel::openRegionPicker,
                                    onSearchClick = viewModel::openCatalogSearch,
                                    onSelectCategory = { viewModel.selectCategory(it) },
                                    onOpenCatalogWithCategory = { viewModel.selectCategory(it, openCatalog = true) },
                                    onProductClick = viewModel::openProductDetail,
                                    onAddToCart = { viewModel.addToCart(it, 1) },
                                    onIncrementCart = { viewModel.addToCart(it, 1) },
                                    onDecrementCart = { viewModel.addToCart(it, -1) },
                                    onToggleFavorite = viewModel::toggleFavorite
                                )

                                MainTab.CATALOG -> CatalogScreen(
                                    uiState = uiState,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onSelectCategory = { viewModel.selectCategory(it) },
                                    onSelectSort = viewModel::selectSortOption,
                                    onProductClick = viewModel::openProductDetail,
                                    onAddToCart = { viewModel.addToCart(it, 1) },
                                    onIncrementCart = { viewModel.addToCart(it, 1) },
                                    onDecrementCart = { viewModel.addToCart(it, -1) },
                                    onToggleFavorite = viewModel::toggleFavorite
                                )

                                MainTab.CART -> CartScreen(
                                    uiState = uiState,
                                    onProductClick = viewModel::openProductDetail,
                                    onIncrement = { viewModel.addToCart(it, 1) },
                                    onDecrement = { viewModel.addToCart(it, -1) },
                                    onRemove = viewModel::removeFromCart,
                                    onClearCart = viewModel::clearCart,
                                    onPromoInputChange = viewModel::updatePromoInput,
                                    onApplyPromo = viewModel::applyPromoCode,
                                    onClearPromo = viewModel::clearPromoCode,
                                    onGoToCatalog = { viewModel.selectTab(MainTab.CATALOG) },
                                    onCheckoutClick = viewModel::openCheckout
                                )

                                MainTab.PROFILE -> ProfileScreen(
                                    uiState = uiState,
                                    onOpenOrders = viewModel::openOrdersHistory,
                                    onOpenFavorites = viewModel::openFavorites,
                                    onOpenEditProfile = viewModel::openEditProfile,
                                    onOpenRegionPicker = viewModel::openRegionPicker,
                                    onOpenDirectorPanel = viewModel::openDirectorPanel,
                                    onOpenSellerRegistration = viewModel::openSellerRegistration,
                                    onOpenSellerDashboard = viewModel::openSellerDashboard,
                                    onSaveServerConfig = viewModel::saveServerConfig,
                                    onTestServer = viewModel::testServerConnection,
                                    onLinkGoogleAccount = onLinkGoogleAccount,
                                    onLogout = onLogout,
                                    onSelectTheme = viewModel::setThemeMode
                                )
                            }
                        }
                    }
                }
            }
        }

        // Secondary Screen Overlays (each handles system Back via BackHandler)
        AnimatedContent(
            targetState = uiState.overlay,
            transitionSpec = {
                if (targetState == AgroOverlay.None) {
                    fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                } else {
                    (slideInVertically(tween(240)) { it / 14 } + fadeIn(tween(220))) togetherWith
                        fadeOut(tween(150))
                }
            },
            label = "overlay_transition"
        ) { overlay ->
            when (overlay) {
                AgroOverlay.None -> Unit
                is AgroOverlay.ProductDetail -> {
                    val product = uiState.allProducts.firstOrNull { it.id == overlay.productId }
                    if (product != null) {
                        ProductDetailOverlay(
                            product = product,
                            cartQuantity = uiState.cartQuantityMap[product.id] ?: 0,
                            isFavorite = product.id in uiState.favoriteIds,
                            onBack = viewModel::closeOverlay,
                            onAddToCart = { viewModel.addToCart(product.id, 1) },
                            onIncrementCart = { viewModel.addToCart(product.id, 1) },
                            onDecrementCart = { viewModel.addToCart(product.id, -1) },
                            onToggleFavorite = { viewModel.toggleFavorite(product.id) },
                            onGoToCart = { viewModel.selectTab(MainTab.CART) }
                        )
                    }
                }

                AgroOverlay.Checkout -> CheckoutOverlay(
                    uiState = uiState,
                    onBack = viewModel::closeOverlay,
                    onLocationResolved = viewModel::updateLocationFromCoordinates,
                    onSubmitOrder = viewModel::submitOrder
                )

                is AgroOverlay.OrderSuccess -> OrderSuccessOverlay(
                    orderNumber = overlay.orderNumber,
                    totalSum = overlay.totalSum,
                    adminBotUsername = uiState.config.botUsername,
                    adminPhone = uiState.config.adminPhone,
                    customerName = overlay.customerName,
                    customerPhone = overlay.customerPhone,
                    deliveryAddress = overlay.deliveryAddress,
                    itemsSummary = overlay.itemsSummary,
                    paymentMethod = overlay.paymentMethod,
                    isCloudSynced = overlay.isCloudSynced,
                    onViewOrders = viewModel::openOrdersHistory,
                    onContinueShopping = { viewModel.selectTab(MainTab.HOME) }
                )

                AgroOverlay.OrdersHistory -> OrdersHistoryOverlay(
                    uiState = uiState,
                    onBack = viewModel::closeOverlay
                )

                AgroOverlay.Favorites -> FavoritesOverlay(
                    uiState = uiState,
                    onBack = viewModel::closeOverlay,
                    onProductClick = viewModel::openProductDetail,
                    onAddToCart = { viewModel.addToCart(it, 1) },
                    onIncrementCart = { viewModel.addToCart(it, 1) },
                    onDecrementCart = { viewModel.addToCart(it, -1) },
                    onToggleFavorite = viewModel::toggleFavorite
                )

                AgroOverlay.EditProfile -> EditProfileOverlay(
                    uiState = uiState,
                    onBack = viewModel::closeOverlay,
                    onSave = viewModel::saveProfile
                )

                AgroOverlay.RegionPicker -> RegionPickerOverlay(
                    currentRegion = uiState.profile.region,
                    onBack = viewModel::closeOverlay,
                    onSelectRegion = viewModel::selectRegion
                )

                AgroOverlay.DirectorPanel -> DirectorPanelOverlay(
                    uiState = uiState,
                    onBack = viewModel::closeOverlay,
                    onRefresh = viewModel::refreshOnlineData,
                    onSaveProduct = viewModel::adminSaveProduct,
                    onDeleteProduct = viewModel::adminDeleteProduct,
                    onUpdateOrderStatus = viewModel::adminUpdateOrderStatus,
                    onUpdateSellerStatus = viewModel::adminUpdateSellerStatus,
                    onSeedCatalog = viewModel::adminSeedCatalog,
                    onSaveServerConfig = viewModel::saveServerConfig
                )

                AgroOverlay.PlantScanner -> PlantScannerOverlay(
                    onBack = viewModel::closeOverlay,
                    onSelectCategory = { cat -> viewModel.selectCategory(cat, openCatalog = true) }
                )

                AgroOverlay.SellerRegistration -> SellerRegistrationOverlay(
                    uiState = uiState,
                    onBack = viewModel::closeOverlay,
                    onSubmit = viewModel::submitSellerRequest
                )

                AgroOverlay.SellerDashboard -> SellerDashboardOverlay(
                    uiState = uiState,
                    onBack = viewModel::closeOverlay,
                    onSaveProduct = viewModel::sellerSaveProduct,
                    onDeleteProduct = viewModel::sellerDeleteProduct
                )
            }
        }
    }
}

@Composable
private fun NavIconWithBadge(
    item: NavTabItem,
    selected: Boolean,
    cartCount: Int
) {
    val icon = if (selected) item.activeIcon else item.inactiveIcon
    if (item.tab == MainTab.CART && cartCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ) {
                    Text(if (cartCount > 99) "99+" else "$cartCount")
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = item.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = item.label)
    }
}
