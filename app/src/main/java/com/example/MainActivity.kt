package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.CartScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CheckoutOverlay
import com.example.ui.screens.EditProfileOverlay
import com.example.ui.screens.FavoritesOverlay
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OrderSuccessOverlay
import com.example.ui.screens.OrdersHistoryOverlay
import com.example.ui.screens.ProductDetailOverlay
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RegionPickerOverlay
import com.example.ui.theme.AgroBozorTheme
import com.example.ui.viewmodel.AgroOverlay
import com.example.ui.viewmodel.AgroViewModel
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.ThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: AgroViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val useDarkTheme = when (uiState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            AgroBozorTheme(darkTheme = useDarkTheme) {
                AgroBozorApp(
                    viewModel = viewModel,
                    uiState = uiState
                )
            }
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
private fun AgroBozorApp(
    viewModel: AgroViewModel,
    uiState: com.example.ui.viewmodel.AgroUiState
) {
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
                                navItems.forEach { item ->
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
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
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
                        }
                    }

                    AnimatedContent(
                        targetState = uiState.activeTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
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
                                onSelectTheme = viewModel::setThemeMode
                            )
                        }
                    }
                }
            }
        }

        // Secondary Screen Overlays (each handles system Back via BackHandler)
        when (val overlay = uiState.overlay) {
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
                        onGoToCart = {
                            viewModel.selectTab(MainTab.CART)
                        }
                    )
                }
            }

            AgroOverlay.Checkout -> CheckoutOverlay(
                uiState = uiState,
                onBack = viewModel::closeOverlay,
                onSubmitOrder = viewModel::submitOrder
            )

            is AgroOverlay.OrderSuccess -> OrderSuccessOverlay(
                orderNumber = overlay.orderNumber,
                totalSum = overlay.totalSum,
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
