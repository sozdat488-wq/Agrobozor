package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AgroDatabase
import com.example.data.local.AgroRepository
import com.example.data.local.OrderEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.AgroCategory
import com.example.data.model.AgroProduct
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab {
    HOME,
    CATALOG,
    CART,
    PROFILE
}

enum class SortOption(val label: String) {
    POPULAR("Ommabop"),
    PRICE_LOW("Arzonroq"),
    PRICE_HIGH("Qimmatroq"),
    TOP_RATED("Yuqori reyting"),
    BIGGEST_DISCOUNT("Chegirmalar")
}

enum class ThemeMode(val label: String) {
    SYSTEM("Tizim"),
    LIGHT("Yorug'"),
    DARK("Qorong'u")
}

data class CartLineItem(
    val product: AgroProduct,
    val quantity: Int
) {
    val lineTotalSum: Long get() = product.priceSum * quantity
    val lineOldTotalSum: Long get() = (product.oldPriceSum ?: product.priceSum) * quantity
}

sealed interface AgroOverlay {
    data object None : AgroOverlay
    data class ProductDetail(val productId: String) : AgroOverlay
    data object Checkout : AgroOverlay
    data class OrderSuccess(val orderNumber: String, val totalSum: Long) : AgroOverlay
    data object OrdersHistory : AgroOverlay
    data object Favorites : AgroOverlay
    data object EditProfile : AgroOverlay
    data object RegionPicker : AgroOverlay
}

data class AgroUiState(
    val activeTab: MainTab = MainTab.HOME,
    val selectedCategory: AgroCategory = AgroCategory.ALL,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.POPULAR,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val overlay: AgroOverlay = AgroOverlay.None,
    val allProducts: List<AgroProduct> = emptyList(),
    val filteredProducts: List<AgroProduct> = emptyList(),
    val flashDeals: List<AgroProduct> = emptyList(),
    val cartLines: List<CartLineItem> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val orders: List<OrderEntity> = emptyList(),
    val profile: UserProfileEntity = UserProfileEntity(
        id = 1,
        fullName = "Azizbek Karimov",
        phone = "+998 90 123 45 67",
        region = "Toshkent sh., Chilonzor",
        address = "Bunyodkor shoh ko'chasi, 14-uy",
        farmType = "Issiqxona va bog'dorchilik",
        bonusPoints = 12_500
    ),
    val promoCodeInput: String = "",
    val appliedPromoCode: String? = null,
    val promoMessage: String? = null,
    val promoIsError: Boolean = false
) {
    val totalCartCount: Int get() = cartLines.sumOf { it.quantity }
    val cartSubtotalSum: Long get() = cartLines.sumOf { it.lineTotalSum }
    val cartSavingsFromDiscounts: Long get() = cartLines.sumOf { (it.lineOldTotalSum - it.lineTotalSum).coerceAtLeast(0L) }
    val promoDiscountPercent: Int
        get() = when (appliedPromoCode?.uppercase()) {
            "AGRO10" -> 10
            "BAHOR15" -> 15
            else -> 0
        }
    val promoDiscountSum: Long get() = (cartSubtotalSum * promoDiscountPercent) / 100L
    val freeDeliveryThreshold: Long = 500_000L
    val deliveryFeeSum: Long
        get() = if (cartLines.isEmpty() || cartSubtotalSum >= freeDeliveryThreshold) 0L else 25_000L
    val finalTotalSum: Long
        get() = (cartSubtotalSum - promoDiscountSum + deliveryFeeSum).coerceAtLeast(0L)

    val cartQuantityMap: Map<String, Int>
        get() = cartLines.associate { it.product.id to it.quantity }

    val favoriteProducts: List<AgroProduct>
        get() = allProducts.filter { it.id in favoriteIds }
}

private data class FilterState(
    val activeTab: MainTab = MainTab.HOME,
    val selectedCategory: AgroCategory = AgroCategory.ALL,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.POPULAR,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val overlay: AgroOverlay = AgroOverlay.None,
    val promoCodeInput: String = "",
    val appliedPromoCode: String? = null,
    val promoMessage: String? = null,
    val promoIsError: Boolean = false
)

class AgroViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: AgroRepository = AgroRepository(
        AgroDatabase.getInstance(application).agroDao()
    )

    private val filterState = MutableStateFlow(FilterState())

    init {
        viewModelScope.launch {
            repository.ensureDefaultProfile()
        }
    }

    val uiState: StateFlow<AgroUiState> = combine(
        filterState,
        repository.observeCart(),
        repository.observeFavoriteIds(),
        repository.observeOrders(),
        repository.observeProfile()
    ) { filter, cartEntities, favList, orders, profile ->
        val products = repository.catalogProducts
        val productMap = products.associateBy { it.id }
        val cartLines = cartEntities.mapNotNull { entity ->
            productMap[entity.productId]?.let { product ->
                CartLineItem(product = product, quantity = entity.quantity)
            }
        }
        val query = filter.searchQuery.trim().lowercase()
        val matching = products.filter { product ->
            val matchesCat = filter.selectedCategory == AgroCategory.ALL || product.category == filter.selectedCategory
            val matchesQuery = query.isEmpty() ||
                product.name.lowercase().contains(query) ||
                product.shortSpec.lowercase().contains(query) ||
                product.category.title.lowercase().contains(query) ||
                product.sellerName.lowercase().contains(query)
            matchesCat && matchesQuery
        }
        val sorted = when (filter.sortOption) {
            SortOption.POPULAR -> matching
            SortOption.PRICE_LOW -> matching.sortedBy { it.priceSum }
            SortOption.PRICE_HIGH -> matching.sortedByDescending { it.priceSum }
            SortOption.TOP_RATED -> matching.sortedByDescending { it.rating * 100 + it.reviewCount }
            SortOption.BIGGEST_DISCOUNT -> matching.sortedByDescending { it.discountPercent }
        }

        AgroUiState(
            activeTab = filter.activeTab,
            selectedCategory = filter.selectedCategory,
            searchQuery = filter.searchQuery,
            sortOption = filter.sortOption,
            themeMode = filter.themeMode,
            overlay = filter.overlay,
            allProducts = products,
            filteredProducts = sorted,
            flashDeals = products.filter { it.isFlashDeal },
            cartLines = cartLines,
            favoriteIds = favList.toSet(),
            orders = orders,
            profile = profile ?: AgroUiState().profile,
            promoCodeInput = filter.promoCodeInput,
            appliedPromoCode = filter.appliedPromoCode,
            promoMessage = filter.promoMessage,
            promoIsError = filter.promoIsError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AgroUiState(
            allProducts = repository.catalogProducts,
            filteredProducts = repository.catalogProducts,
            flashDeals = repository.catalogProducts.filter { it.isFlashDeal }
        )
    )

    fun selectTab(tab: MainTab) {
        filterState.value = filterState.value.copy(activeTab = tab, overlay = AgroOverlay.None)
    }

    fun selectCategory(category: AgroCategory, openCatalog: Boolean = false) {
        filterState.value = filterState.value.copy(
            selectedCategory = category,
            activeTab = if (openCatalog) MainTab.CATALOG else filterState.value.activeTab
        )
    }

    fun updateSearchQuery(query: String) {
        filterState.value = filterState.value.copy(searchQuery = query)
    }

    fun openCatalogSearch() {
        filterState.value = filterState.value.copy(activeTab = MainTab.CATALOG, overlay = AgroOverlay.None)
    }

    fun selectSortOption(option: SortOption) {
        filterState.value = filterState.value.copy(sortOption = option)
    }

    fun setThemeMode(mode: ThemeMode) {
        filterState.value = filterState.value.copy(themeMode = mode)
    }

    fun openProductDetail(productId: String) {
        filterState.value = filterState.value.copy(overlay = AgroOverlay.ProductDetail(productId))
    }

    fun openCheckout() {
        filterState.value = filterState.value.copy(overlay = AgroOverlay.Checkout)
    }

    fun openOrdersHistory() {
        filterState.value = filterState.value.copy(overlay = AgroOverlay.OrdersHistory)
    }

    fun openFavorites() {
        filterState.value = filterState.value.copy(overlay = AgroOverlay.Favorites)
    }

    fun openEditProfile() {
        filterState.value = filterState.value.copy(overlay = AgroOverlay.EditProfile)
    }

    fun openRegionPicker() {
        filterState.value = filterState.value.copy(overlay = AgroOverlay.RegionPicker)
    }

    fun closeOverlay() {
        filterState.value = filterState.value.copy(overlay = AgroOverlay.None)
    }

    fun addToCart(productId: String, delta: Int = 1) {
        viewModelScope.launch {
            repository.addToCart(productId, delta)
        }
    }

    fun setCartQuantity(productId: String, quantity: Int) {
        viewModelScope.launch {
            repository.setCartQuantity(productId, quantity)
        }
    }

    fun removeFromCart(productId: String) {
        viewModelScope.launch {
            repository.removeFromCart(productId)
        }
    }

    fun clearCart() {
        viewModelScope.launch {
            repository.clearCart()
        }
    }

    fun toggleFavorite(productId: String) {
        viewModelScope.launch {
            repository.toggleFavorite(productId)
        }
    }

    fun updatePromoInput(input: String) {
        filterState.value = filterState.value.copy(
            promoCodeInput = input,
            promoMessage = null,
            promoIsError = false
        )
    }

    fun applyPromoCode() {
        val code = filterState.value.promoCodeInput.trim().uppercase()
        when (code) {
            "AGRO10" -> filterState.value = filterState.value.copy(
                appliedPromoCode = "AGRO10",
                promoMessage = "AGRO10 promokodi qo'llandi (-10%)",
                promoIsError = false
            )
            "BAHOR15" -> filterState.value = filterState.value.copy(
                appliedPromoCode = "BAHOR15",
                promoMessage = "BAHOR15 promokodi qo'llandi (-15%)",
                promoIsError = false
            )
            "" -> filterState.value = filterState.value.copy(
                appliedPromoCode = null,
                promoMessage = "Promokodni kiriting (masalan: AGRO10)",
                promoIsError = true
            )
            else -> filterState.value = filterState.value.copy(
                appliedPromoCode = null,
                promoMessage = "Bunday promokod topilmadi. AGRO10 ni sinab ko'ring",
                promoIsError = true
            )
        }
    }

    fun clearPromoCode() {
        filterState.value = filterState.value.copy(
            promoCodeInput = "",
            appliedPromoCode = null,
            promoMessage = null,
            promoIsError = false
        )
    }

    fun selectRegion(region: String) {
        viewModelScope.launch {
            repository.updateRegion(region)
            closeOverlay()
        }
    }

    fun saveProfile(
        fullName: String,
        phone: String,
        region: String,
        address: String,
        farmType: String
    ) {
        viewModelScope.launch {
            repository.updateProfile(fullName, phone, region, address, farmType)
            closeOverlay()
        }
    }

    fun submitOrder(deliveryAddress: String, paymentMethod: String) {
        val snapshot = uiState.value
        if (snapshot.cartLines.isEmpty()) return

        val summary = snapshot.cartLines.joinToString(", ") { "${it.product.name.take(26)} × ${it.quantity}" }
        val totalCount = snapshot.totalCartCount
        val totalSum = snapshot.finalTotalSum

        viewModelScope.launch {
            val orderNo = repository.placeOrder(
                itemsSummary = summary,
                itemCount = totalCount,
                totalSum = totalSum,
                deliveryAddress = deliveryAddress,
                paymentMethod = paymentMethod
            )
            filterState.value = filterState.value.copy(
                appliedPromoCode = null,
                promoCodeInput = "",
                promoMessage = null,
                overlay = AgroOverlay.OrderSuccess(orderNo, totalSum)
            )
        }
    }
}
