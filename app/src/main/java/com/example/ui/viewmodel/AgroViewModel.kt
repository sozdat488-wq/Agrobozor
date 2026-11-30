package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AgroRepository
import com.example.data.local.AppConfigEntity
import com.example.data.local.CartItemEntity
import com.example.data.local.OrderEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.AgroCategory
import com.example.data.model.AgroProduct
import com.example.data.payment.PlatformCommissionPolicy
import com.example.data.remote.BotStats
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.SellerRequest
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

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
    data class OrderSuccess(
        val orderNumber: String,
        val totalSum: Long,
        val customerName: String = "",
        val customerPhone: String = "",
        val deliveryAddress: String = "",
        val itemsSummary: String = "",
        val paymentMethod: String = "",
        val isCloudSynced: Boolean = true
    ) : AgroOverlay
    data object OrdersHistory : AgroOverlay
    data object Favorites : AgroOverlay
    data object EditProfile : AgroOverlay
    data object RegionPicker : AgroOverlay
    data object DirectorPanel : AgroOverlay
    data object PlantScanner : AgroOverlay
    data object SellerRegistration : AgroOverlay
    data object SellerDashboard : AgroOverlay
}

data class AgroUiState(
    val currentUserId: String = "",
    val currentUserEmail: String = "",
    val isFirebaseAdmin: Boolean = false,
    val config: AppConfigEntity = AppConfigEntity(),
    val activeTab: MainTab = MainTab.HOME,
    val selectedCategory: AgroCategory = AgroCategory.ALL,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.POPULAR,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val overlay: AgroOverlay = AgroOverlay.None,
    val allProducts: List<AgroProduct> = emptyList(),
    val filteredProducts: List<AgroProduct> = emptyList(),
    val flashDeals: List<AgroProduct> = emptyList(),
    val isOnlineSynced: Boolean = false,
    val onlineProductsCount: Int = 0,
    val isRefreshing: Boolean = false,
    val cartLines: List<CartLineItem> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val orders: List<OrderEntity> = emptyList(),
    val botStats: BotStats? = null,
    val profile: UserProfileEntity = UserProfileEntity(
        id = 1,
        fullName = "AgroVet Mijoz",
        phone = "+998 90 123 45 67",
        region = "Farg'ona viloyati, Quvasoy shahri, Sufon qishlog'i krugi",
        address = "Farg'ona viloyati, Quvasoy shahri, Sufon qishlog'i krugi",
        farmType = "Issiqxona va chorvachilik",
        bonusPoints = 0
    ),
    val gpsCoordinates: String = "",
    val promoCodeInput: String = "",
    val appliedPromoCode: String? = null,
    val promoMessage: String? = null,
    val promoIsError: Boolean = false,
    val serverTestMessage: String? = null,
    val directorMessage: String? = null,
    val sellerMessage: String? = null,
    val firestoreError: String? = null,
    val orderCancelledBanner: String? = null,
    val mySellerRequest: SellerRequest? = null,
    val allSellerRequests: List<SellerRequest> = emptyList()
) {
    val isDirector: Boolean get() = isFirebaseAdmin || config.isAdmin
    val isApprovedSeller: Boolean get() = mySellerRequest?.isApproved == true
    val mySellerProducts: List<AgroProduct>
        get() = allProducts.filter {
            (currentUserId.isNotBlank()) &&
                (it.sellerId == currentUserId || it.createdBy == currentUserId)
        }
    val pendingSellerRequestsCount: Int
        get() = allSellerRequests.count { it.isPending }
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

private data class TransientUiState(
    val isFirebaseAdmin: Boolean = false,
    val activeTab: MainTab = MainTab.HOME,
    val selectedCategory: AgroCategory = AgroCategory.ALL,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.POPULAR,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val overlay: AgroOverlay = AgroOverlay.None,
    val isRefreshing: Boolean = false,
    val botStats: BotStats? = null,
    val gpsCoordinates: String = "",
    val promoCodeInput: String = "",
    val appliedPromoCode: String? = null,
    val promoMessage: String? = null,
    val promoIsError: Boolean = false,
    val serverTestMessage: String? = null,
    val directorMessage: String? = null,
    val sellerMessage: String? = null,
    val firestoreError: String? = null,
    val orderCancelledBanner: String? = null
)

class AgroViewModel(
    private val repository: AgroRepository,
    private val firestoreRepository: FirestoreRepository?,
    private val addressResolver: suspend (Double, Double) -> Pair<String, String>,
    private val currentUser: FirebaseUser?,
    private val orderStatusNotifier: (String, List<OrderEntity>) -> String? = { _, _ -> null }
) : ViewModel() {

    private val currentUserId: String = currentUser?.uid.orEmpty()
    private val cloudCatalogLoaded = MutableStateFlow(false)
    private val localCatalogFlow = MutableStateFlow(repository.fallbackCatalog)
    private val allSellerRequestsFlow = MutableStateFlow<List<SellerRequest>>(emptyList())
    private val transientState = MutableStateFlow(
        TransientUiState(
            isFirebaseAdmin = currentUser != null &&
                currentUser.isEmailVerified &&
                currentUser.email == FirestoreRepository.BOOTSTRAPPED_ADMIN_EMAIL
        )
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaults()
            val user = currentUser
            val fsRepo = firestoreRepository
            if (user != null && fsRepo != null) {
                val localDraft = repository.getProfileOnce()
                val customName = localDraft?.fullName?.takeIf {
                    it != "Azizbek Karimov" && it != "AligarAgroVet Mijoz" && it != "AgroVet Mijoz"
                }
                val customPhone = localDraft?.phone?.takeIf { it != "+998 90 123 45 67" }
                fsRepo.ensureUserProfile(
                    user = user,
                    preferredName = customName,
                    preferredPhone = customPhone
                )
                val cfg = repository.getConfig()
                val admin = fsRepo.checkIsAdmin(currentUserId)
                transientState.value = transientState.value.copy(isFirebaseAdmin = admin)
                if (admin) {
                    if (!cfg.catalogSeededOnce) {
                        fsRepo.seedCatalogIfEmpty(repository.fallbackCatalog)
                        repository.markCatalogSeededOnce()
                    }
                    launch {
                        fsRepo.observeAllSellerRequests()
                            .unwrapFirestoreErrors(emptyList())
                            .collect { list -> allSellerRequestsFlow.value = list }
                    }
                }
            } else {
                refreshLocalRemoteProducts()
            }
            refreshTelegramBotStats()
        }
        val fsRepo = firestoreRepository
        if (currentUser != null && fsRepo != null) {
            viewModelScope.launch {
                fsRepo.observeOrders(currentUserId)
                    .unwrapFirestoreErrors(emptyList())
                    .collect { orders ->
                        val cancelledAlert = orderStatusNotifier(currentUserId, orders)
                        if (!cancelledAlert.isNullOrBlank()) {
                            transientState.value = transientState.value.copy(
                                orderCancelledBanner = cancelledAlert
                            )
                        }
                    }
            }
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreErrors(fallback: T): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            transientState.value = transientState.value.copy(
                firestoreError = rootError.localizedMessage ?: "Firebase bilan ulanishda xato"
            )
            emit(fallback)
        }

    private val productsSourceFlow: Flow<List<AgroProduct>> =
        if (currentUser != null && firestoreRepository != null) {
            firestoreRepository.observeProducts()
                .onEach { cloudCatalogLoaded.value = true }
                .unwrapFirestoreErrors(emptyList())
        } else {
            repository.observeLocalProducts()
        }

    private val cartSourceFlow: Flow<List<CartItemEntity>> =
        if (currentUser != null && firestoreRepository != null) {
            firestoreRepository.observeCart(currentUserId).unwrapFirestoreErrors(emptyList())
        } else {
            repository.observeCart()
        }

    private val favoritesSourceFlow: Flow<Set<String>> =
        if (currentUser != null && firestoreRepository != null) {
            firestoreRepository.observeFavorites(currentUserId).unwrapFirestoreErrors(emptySet())
        } else {
            repository.observeFavoriteIds().map { it.toSet() }
        }

    private val ordersSourceFlow: Flow<List<OrderEntity>> =
        if (currentUser != null && firestoreRepository != null) {
            firestoreRepository.observeOrders(currentUserId).unwrapFirestoreErrors(emptyList())
        } else {
            repository.observeOrders()
        }

    private val profileSourceFlow: Flow<UserProfileEntity?> =
        if (currentUser != null && firestoreRepository != null) {
            firestoreRepository.observeUserProfile(currentUserId).unwrapFirestoreErrors(null)
        } else {
            repository.observeProfile()
        }

    private val sellerRequestSourceFlow: Flow<SellerRequest?> =
        if (currentUser != null && firestoreRepository != null) {
            firestoreRepository.observeMySellerRequest(currentUserId).unwrapFirestoreErrors(null)
        } else {
            flowOf(null)
        }

    val uiState: StateFlow<AgroUiState> = combine(
        transientState,
        repository.observeConfig(),
        productsSourceFlow,
        cartSourceFlow,
        favoritesSourceFlow,
        ordersSourceFlow,
        profileSourceFlow,
        sellerRequestSourceFlow,
        allSellerRequestsFlow,
        cloudCatalogLoaded
    ) { values ->
        val ui = values[0] as TransientUiState
        val config = (values[1] as AppConfigEntity?) ?: AppConfigEntity()
        @Suppress("UNCHECKED_CAST")
        val sourceProducts = values[2] as List<AgroProduct>
        @Suppress("UNCHECKED_CAST")
        val cartEntities = values[3] as List<CartItemEntity>
        @Suppress("UNCHECKED_CAST")
        val favSet = values[4] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val resolvedOrders = values[5] as List<OrderEntity>
        val sourceProfile = values[6] as UserProfileEntity?
        val mySellerReq = values[7] as SellerRequest?
        @Suppress("UNCHECKED_CAST")
        val allSellerReqs = values[8] as List<SellerRequest>
        val isCloudLoaded = values[9] as Boolean

        val products = when {
            currentUser != null && firestoreRepository != null ->
                if (isCloudLoaded) sourceProducts else repository.fallbackCatalog
            else -> sourceProducts
        }
        val productMap = products.associateBy { it.id }
        val cartLines = cartEntities.mapNotNull { entity ->
            productMap[entity.productId]?.let { product ->
                CartLineItem(product = product, quantity = entity.quantity)
            }
        }

        val query = ui.searchQuery.trim().lowercase()
        val matching = products.filter { product ->
            val matchesCat = ui.selectedCategory == AgroCategory.ALL || product.category == ui.selectedCategory
            val matchesQuery = query.isEmpty() ||
                product.name.lowercase().contains(query) ||
                product.shortSpec.lowercase().contains(query) ||
                product.category.title.lowercase().contains(query) ||
                product.sellerName.lowercase().contains(query)
            matchesCat && matchesQuery
        }
        val sorted = when (ui.sortOption) {
            SortOption.POPULAR -> matching
            SortOption.PRICE_LOW -> matching.sortedBy { it.priceSum }
            SortOption.PRICE_HIGH -> matching.sortedByDescending { it.priceSum }
            SortOption.TOP_RATED -> matching.sortedByDescending { it.rating * 100 + it.reviewCount }
            SortOption.BIGGEST_DISCOUNT -> matching.sortedByDescending { it.discountPercent }
        }

        val resolvedProfile = sourceProfile ?: UserProfileEntity(
            id = 1,
            fullName = currentUser?.displayName?.ifBlank { "AligarAgroVet Mijoz" } ?: "AligarAgroVet Mijoz",
            phone = "+998 90 123 45 67",
            region = "Farg'ona viloyati, Quvasoy shahri, Sufon qishlog'i krugi",
            address = "Farg'ona viloyati, Quvasoy shahri, Sufon qishlog'i krugi",
            farmType = "Issiqxona va chorvachilik",
            bonusPoints = 0
        )

        AgroUiState(
            currentUserId = currentUserId,
            currentUserEmail = currentUser?.email.orEmpty(),
            isFirebaseAdmin = ui.isFirebaseAdmin,
            config = config,
            activeTab = ui.activeTab,
            selectedCategory = ui.selectedCategory,
            searchQuery = ui.searchQuery,
            sortOption = ui.sortOption,
            themeMode = ui.themeMode,
            overlay = ui.overlay,
            allProducts = products,
            filteredProducts = sorted,
            flashDeals = products.filter { it.isFlashDeal },
            isOnlineSynced = isCloudLoaded,
            onlineProductsCount = if (isCloudLoaded) sourceProducts.size else 0,
            isRefreshing = ui.isRefreshing,
            cartLines = cartLines,
            favoriteIds = favSet,
            orders = resolvedOrders,
            botStats = ui.botStats,
            profile = resolvedProfile,
            gpsCoordinates = ui.gpsCoordinates,
            promoCodeInput = ui.promoCodeInput,
            appliedPromoCode = ui.appliedPromoCode,
            promoMessage = ui.promoMessage,
            promoIsError = ui.promoIsError,
            serverTestMessage = ui.serverTestMessage,
            directorMessage = ui.directorMessage,
            sellerMessage = ui.sellerMessage,
            firestoreError = ui.firestoreError,
            orderCancelledBanner = ui.orderCancelledBanner,
            mySellerRequest = mySellerReq,
            allSellerRequests = allSellerReqs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AgroUiState(
            currentUserId = currentUserId,
            currentUserEmail = currentUser?.email.orEmpty(),
            isFirebaseAdmin = currentUser != null &&
                currentUser.isEmailVerified &&
                currentUser.email == FirestoreRepository.BOOTSTRAPPED_ADMIN_EMAIL,
            allProducts = repository.fallbackCatalog,
            filteredProducts = repository.fallbackCatalog,
            flashDeals = repository.fallbackCatalog.filter { it.isFlashDeal }
        )
    )

    private suspend fun refreshLocalRemoteProducts() {
        repository.fetchRemoteProducts().onSuccess { remote ->
            if (remote.isNotEmpty()) {
                localCatalogFlow.value = remote
                cloudCatalogLoaded.value = true
            }
        }
    }

    fun saveServerConfig(botApiUrl: String, botUsername: String, adminPhone: String) {
        viewModelScope.launch {
            repository.saveServerConfig(botApiUrl, botUsername, adminPhone)
            transientState.value = transientState.value.copy(
                serverTestMessage = "Sozlamalar saqlandi"
            )
            refreshTelegramBotStats()
        }
    }

    fun testServerConnection(url: String) {
        viewModelScope.launch {
            transientState.value = transientState.value.copy(serverTestMessage = "Tekshirilmoqda...")
            val res = repository.pingServer(url)
            transientState.value = transientState.value.copy(
                serverTestMessage = res.fold(
                    onSuccess = { "✅ $it" },
                    onFailure = { "❌ ${it.message ?: "Ulanib bo'lmadi"}" }
                )
            )
        }
    }

    fun refreshOnlineData() {
        viewModelScope.launch {
            transientState.value = transientState.value.copy(isRefreshing = true, firestoreError = null)
            val fsRepo = firestoreRepository
            if (currentUser != null && fsRepo != null) {
                val admin = fsRepo.checkIsAdmin(currentUserId)
                val statsRes = if (admin) repository.fetchAdminStats() else Result.failure(Exception())
                transientState.value = transientState.value.copy(
                    isFirebaseAdmin = admin,
                    botStats = statsRes.getOrNull() ?: transientState.value.botStats,
                    isRefreshing = false
                )
            } else {
                refreshLocalRemoteProducts()
                refreshTelegramBotStats()
                transientState.value = transientState.value.copy(isRefreshing = false)
            }
        }
    }

    private suspend fun refreshTelegramBotStats() {
        val cfg = repository.getConfig()
        if (cfg.botApiUrl.isNotBlank() && cfg.sessionToken.isNotBlank()) {
            repository.fetchAdminStats().onSuccess { stats ->
                transientState.value = transientState.value.copy(botStats = stats)
            }
        }
    }

    fun markLocationPermissionAsked() {
        viewModelScope.launch {
            repository.markLocationPermissionAsked()
        }
    }

    fun updateLocationFromCoordinates(latitude: Double, longitude: Double) {
        val coords = String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
        transientState.value = transientState.value.copy(gpsCoordinates = coords)
        viewModelScope.launch {
            val resolved = addressResolver(latitude, longitude)
            val fsRepo = firestoreRepository
            if (currentUser != null && fsRepo != null) {
                fsRepo.updateRegionAndAddress(resolved.first, resolved.second)
            } else {
                repository.updateRegionAndAddress(resolved.first, resolved.second)
            }
        }
    }

    fun selectTab(tab: MainTab) {
        transientState.value = transientState.value.copy(activeTab = tab, overlay = AgroOverlay.None)
    }

    fun selectCategory(category: AgroCategory, openCatalog: Boolean = false) {
        transientState.value = transientState.value.copy(
            selectedCategory = category,
            activeTab = if (openCatalog) MainTab.CATALOG else transientState.value.activeTab
        )
    }

    fun updateSearchQuery(query: String) {
        transientState.value = transientState.value.copy(searchQuery = query)
    }

    fun openCatalogSearch() {
        transientState.value = transientState.value.copy(activeTab = MainTab.CATALOG, overlay = AgroOverlay.None)
    }

    fun selectSortOption(option: SortOption) {
        transientState.value = transientState.value.copy(sortOption = option)
    }

    fun setThemeMode(mode: ThemeMode) {
        transientState.value = transientState.value.copy(themeMode = mode)
    }

    fun openProductDetail(productId: String) {
        transientState.value = transientState.value.copy(overlay = AgroOverlay.ProductDetail(productId))
    }

    fun openCheckout() {
        transientState.value = transientState.value.copy(overlay = AgroOverlay.Checkout)
    }

    fun openOrdersHistory() {
        transientState.value = transientState.value.copy(overlay = AgroOverlay.OrdersHistory)
    }

    fun openFavorites() {
        transientState.value = transientState.value.copy(overlay = AgroOverlay.Favorites)
    }

    fun openEditProfile() {
        transientState.value = transientState.value.copy(overlay = AgroOverlay.EditProfile)
    }

    fun openRegionPicker() {
        transientState.value = transientState.value.copy(overlay = AgroOverlay.RegionPicker)
    }

    fun openDirectorPanel() {
        refreshOnlineData()
        transientState.value = transientState.value.copy(
            overlay = AgroOverlay.DirectorPanel,
            directorMessage = null
        )
    }

    fun openPlantScanner() {
        transientState.value = transientState.value.copy(overlay = AgroOverlay.PlantScanner)
    }

    fun openSellerRegistration() {
        transientState.value = transientState.value.copy(
            overlay = AgroOverlay.SellerRegistration,
            sellerMessage = null
        )
    }

    fun openSellerDashboard() {
        transientState.value = transientState.value.copy(
            overlay = AgroOverlay.SellerDashboard,
            sellerMessage = null
        )
    }

    fun closeOverlay() {
        transientState.value = transientState.value.copy(overlay = AgroOverlay.None)
    }

    fun dismissFirestoreError() {
        transientState.value = transientState.value.copy(firestoreError = null)
    }

    fun dismissOrderCancelledBanner() {
        transientState.value = transientState.value.copy(orderCancelledBanner = null)
    }

    fun addToCart(productId: String, delta: Int = 1) {
        val currentQty = uiState.value.cartQuantityMap[productId] ?: 0
        val newQty = currentQty + delta
        viewModelScope.launch {
            val fsRepo = firestoreRepository
            if (currentUser != null && fsRepo != null) {
                fsRepo.setCartQuantity(productId, newQty)
            } else {
                repository.setCartQuantity(productId, newQty)
            }
        }
    }

    fun removeFromCart(productId: String) {
        viewModelScope.launch {
            val fsRepo = firestoreRepository
            if (currentUser != null && fsRepo != null) {
                fsRepo.setCartQuantity(productId, 0)
            } else {
                repository.removeFromCart(productId)
            }
        }
    }

    fun clearCart() {
        viewModelScope.launch {
            val fsRepo = firestoreRepository
            if (currentUser != null && fsRepo != null) {
                fsRepo.clearCart()
            } else {
                repository.clearCart()
            }
        }
    }

    fun toggleFavorite(productId: String) {
        val isFav = productId in uiState.value.favoriteIds
        viewModelScope.launch {
            val fsRepo = firestoreRepository
            if (currentUser != null && fsRepo != null) {
                fsRepo.toggleFavorite(productId, isFav)
            } else {
                repository.toggleFavorite(productId)
            }
        }
    }

    fun updatePromoInput(input: String) {
        transientState.value = transientState.value.copy(
            promoCodeInput = input,
            promoMessage = null,
            promoIsError = false
        )
    }

    fun applyPromoCode() {
        val code = transientState.value.promoCodeInput.trim().uppercase()
        when (code) {
            "AGRO10" -> transientState.value = transientState.value.copy(
                appliedPromoCode = "AGRO10",
                promoMessage = "AGRO10 promokodi qo'llandi (-10%)",
                promoIsError = false
            )
            "BAHOR15" -> transientState.value = transientState.value.copy(
                appliedPromoCode = "BAHOR15",
                promoMessage = "BAHOR15 promokodi qo'llandi (-15%)",
                promoIsError = false
            )
            else -> transientState.value = transientState.value.copy(
                appliedPromoCode = null,
                promoMessage = "Promokod topilmadi (AGRO10 ni sinab ko'ring)",
                promoIsError = true
            )
        }
    }

    fun clearPromoCode() {
        transientState.value = transientState.value.copy(
            promoCodeInput = "",
            appliedPromoCode = null,
            promoMessage = null,
            promoIsError = false
        )
    }

    fun selectRegion(region: String) {
        viewModelScope.launch {
            val fsRepo = firestoreRepository
            if (currentUser != null && fsRepo != null) {
                fsRepo.updateRegionAndAddress(region)
            } else {
                repository.updateRegionAndAddress(region)
            }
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
            val fsRepo = firestoreRepository
            if (currentUser != null && fsRepo != null) {
                val res = fsRepo.updateProfile(fullName, phone, region, address, farmType)
                res.onFailure {
                    transientState.value = transientState.value.copy(
                        firestoreError = it.localizedMessage ?: "Profil saqlanmadi"
                    )
                }
            }
            repository.updateProfile(fullName, phone, region, address, farmType)
            closeOverlay()
        }
    }

    fun submitOrder(
        deliveryAddress: String,
        paymentMethod: String,
        gpsLocation: String = "",
        isNasiya: Boolean = false,
        nasiyaFullName: String = "",
        nasiyaPhone: String = ""
    ) {
        val snapshot = uiState.value
        if (snapshot.cartLines.isEmpty()) return

        val summary = snapshot.cartLines.joinToString(", ") { "${it.product.name.take(26)} × ${it.quantity}" }
        val totalCount = snapshot.totalCartCount
        val totalSum = snapshot.finalTotalSum
        val platformFeeSum = PlatformCommissionPolicy.calculatePlatformFeeSum(totalSum)
        val sellerIds = snapshot.cartLines
            .map { it.product.sellerId.ifBlank { it.product.createdBy } }
            .filter { it.isNotBlank() }
            .distinct()
            .take(25)
        val orderNo = "AV-${(100000..999999).random()}"
        val effectiveCustomerName = snapshot.profile.fullName
        val effectiveCustomerPhone = snapshot.profile.phone
        val fullAddrWithGps = if (gpsLocation.isNotBlank()) {
            "$deliveryAddress (GPS: $gpsLocation)"
        } else {
            deliveryAddress
        }

        viewModelScope.launch {
            val fsRepo = firestoreRepository
            if (currentUser != null && fsRepo != null) {
                val res = fsRepo.placeOrder(
                    orderNumber = orderNo,
                    itemsSummary = summary,
                    itemCount = totalCount,
                    totalSum = totalSum,
                    deliveryAddress = deliveryAddress,
                    paymentMethod = paymentMethod,
                    customerName = effectiveCustomerName,
                    customerPhone = effectiveCustomerPhone,
                    gpsLocation = gpsLocation,
                    nasiya = isNasiya,
                    nasiyaFullName = nasiyaFullName,
                    nasiyaPhone = nasiyaPhone,
                    platformFeeSum = platformFeeSum,
                    sellerIds = sellerIds
                )
                if (res.isSuccess) {
                    repository.placeOrder(
                        itemsSummary = summary,
                        itemCount = totalCount,
                        totalSum = totalSum,
                        deliveryAddress = fullAddrWithGps,
                        paymentMethod = paymentMethod,
                        orderNumber = orderNo,
                        gpsLocation = gpsLocation,
                        nasiya = isNasiya,
                        nasiyaFullName = nasiyaFullName,
                        nasiyaPhone = nasiyaPhone,
                        platformFeeSum = platformFeeSum
                    )
                    transientState.value = transientState.value.copy(
                        appliedPromoCode = null,
                        promoCodeInput = "",
                        promoMessage = null,
                        overlay = AgroOverlay.OrderSuccess(
                            orderNumber = orderNo,
                            totalSum = totalSum,
                            customerName = effectiveCustomerName,
                            customerPhone = effectiveCustomerPhone,
                            deliveryAddress = fullAddrWithGps,
                            itemsSummary = summary,
                            paymentMethod = paymentMethod,
                            isCloudSynced = true
                        )
                    )
                } else {
                    transientState.value = transientState.value.copy(
                        firestoreError = res.exceptionOrNull()?.localizedMessage ?: "Buyurtma yuborilmadi"
                    )
                }
            } else {
                repository.placeOrder(
                    itemsSummary = summary,
                    itemCount = totalCount,
                    totalSum = totalSum,
                    deliveryAddress = fullAddrWithGps,
                    paymentMethod = paymentMethod,
                    orderNumber = orderNo,
                    gpsLocation = gpsLocation,
                    nasiya = isNasiya,
                    nasiyaFullName = nasiyaFullName,
                    nasiyaPhone = nasiyaPhone,
                    platformFeeSum = platformFeeSum
                )
                transientState.value = transientState.value.copy(
                    appliedPromoCode = null,
                    promoCodeInput = "",
                    promoMessage = null,
                    overlay = AgroOverlay.OrderSuccess(
                        orderNumber = orderNo,
                        totalSum = totalSum,
                        customerName = effectiveCustomerName,
                        customerPhone = effectiveCustomerPhone,
                        deliveryAddress = fullAddrWithGps,
                        itemsSummary = summary,
                        paymentMethod = paymentMethod,
                        isCloudSynced = false
                    )
                )
            }
        }
    }

    suspend fun unlockAdminWithSecret(secretCode: String): Result<Boolean> {
        val res = repository.verifyOrClaimAdminSecret(secretCode)
        res.onSuccess {
            transientState.value = transientState.value.copy(
                overlay = AgroOverlay.DirectorPanel,
                directorMessage = "✅ Direktor paneli muvaffaqiyatli ochildi!"
            )
        }
        return res
    }

    fun adminSeedCatalog() {
        viewModelScope.launch {
            val fsRepo = firestoreRepository
            if (currentUser == null || fsRepo == null) {
                val added = repository.seedLocalCatalogIfEmpty()
                transientState.value = transientState.value.copy(
                    directorMessage = if (added > 0) "✅ $added ta standart mahsulot qo'shildi" else "ℹ️ Katalogda mahsulotlar mavjud"
                )
                return@launch
            }
            val res = fsRepo.seedCatalogIfEmpty(repository.fallbackCatalog)
            repository.markCatalogSeededOnce()
            transientState.value = transientState.value.copy(
                directorMessage = res.fold(
                    onSuccess = { added ->
                        if (added > 0) "✅ $added ta mahsulot Firebase bazasiga yuklandi"
                        else "ℹ️ Bazada mahsulotlar allaqachon mavjud"
                    },
                    onFailure = { "❌ ${it.message}" }
                )
            )
        }
    }

    fun adminSaveProduct(product: AgroProduct) {
        viewModelScope.launch {
            val fsRepo = firestoreRepository
            if (currentUser == null || fsRepo == null) {
                val res = repository.saveLocalProduct(product)
                transientState.value = transientState.value.copy(
                    directorMessage = res.fold(
                        onSuccess = { "✅ Mahsulot katalogga saqlandi" },
                        onFailure = { "❌ ${it.message}" }
                    )
                )
                return@launch
            }
            val res = fsRepo.saveProduct(product)
            transientState.value = transientState.value.copy(
                directorMessage = res.fold(
                    onSuccess = { "✅ Mahsulot Firebase bazasiga saqlandi" },
                    onFailure = { "❌ ${it.message}" }
                )
            )
        }
    }

    fun adminDeleteProduct(productId: String) {
        viewModelScope.launch {
            val fsRepo = firestoreRepository
            if (currentUser == null || fsRepo == null) {
                val res = repository.deleteLocalProduct(productId)
                transientState.value = transientState.value.copy(
                    directorMessage = res.fold(
                        onSuccess = { "🗑 Mahsulot katalogdan o'chirildi" },
                        onFailure = { "❌ ${it.message}" }
                    )
                )
                return@launch
            }
            repository.markCatalogSeededOnce()
            val res = fsRepo.deleteProduct(productId)
            transientState.value = transientState.value.copy(
                directorMessage = res.fold(
                    onSuccess = { "🗑 Mahsulot katalogdan o'chirildi" },
                    onFailure = { "❌ ${it.message}" }
                )
            )
        }
    }

    fun adminUpdateOrderStatus(orderDocId: String, status: String) {
        viewModelScope.launch {
            val fsRepo = firestoreRepository
            if (currentUser == null || fsRepo == null) {
                val res = repository.updateLocalOrderStatus(orderDocId, status)
                transientState.value = transientState.value.copy(
                    directorMessage = res.fold(
                        onSuccess = { "✅ Buyurtma holati yangilandi ($status)" },
                        onFailure = { "❌ ${it.message}" }
                    )
                )
                return@launch
            }
            val res = fsRepo.updateOrderStatus(orderDocId, status)
            transientState.value = transientState.value.copy(
                directorMessage = res.fold(
                    onSuccess = { "✅ Buyurtma holati yangilandi" },
                    onFailure = { "❌ ${it.message}" }
                )
            )
        }
    }

    fun submitSellerRequest(
        ownerName: String,
        marketName: String,
        marketAddress: String,
        phone: String,
        shopImageBase64: String,
        acceptedFeeRule: Boolean
    ) {
        val fsRepo = firestoreRepository
        if (currentUser == null || fsRepo == null) {
            transientState.value = transientState.value.copy(
                sellerMessage = "❌ Onlayn sotuvchi arizasini yuborish uchun Profilda \"Google hisobni ulash\" tugmasini bosing."
            )
            return
        }
        viewModelScope.launch {
            val res = fsRepo.submitSellerRequest(
                ownerName = ownerName,
                marketName = marketName,
                marketAddress = marketAddress,
                phone = phone,
                shopImageBase64 = shopImageBase64,
                acceptedFeeRule = acceptedFeeRule
            )
            transientState.value = transientState.value.copy(
                sellerMessage = res.fold(
                    onSuccess = { "✅ So'rovnomangiz Direktorga yuborildi. Aloqaga chiqishlarini kuting." },
                    onFailure = { "❌ ${it.message}" }
                )
            )
        }
    }

    fun adminUpdateSellerStatus(sellerUserId: String, status: String, adminNote: String = "") {
        val fsRepo = firestoreRepository
        if (currentUser == null || fsRepo == null) {
            transientState.value = transientState.value.copy(
                directorMessage = "ℹ️ Sotuvchi arizalarini bulutda tasdiqlash uchun Google hisobni ulang."
            )
            return
        }
        viewModelScope.launch {
            val res = fsRepo.updateSellerRequestStatus(sellerUserId, status, adminNote)
            transientState.value = transientState.value.copy(
                directorMessage = res.fold(
                    onSuccess = { "✅ Sotuvchi holati yangilandi ($status)" },
                    onFailure = { "❌ ${it.message}" }
                )
            )
        }
    }

    fun sellerSaveProduct(product: AgroProduct) {
        val fsRepo = firestoreRepository
        if (currentUser == null || fsRepo == null) {
            transientState.value = transientState.value.copy(
                sellerMessage = "❌ Mahsulot joylash uchun Profilda Google hisobni ulang."
            )
            return
        }
        val snapshot = uiState.value
        val marketTitle = snapshot.mySellerRequest?.marketName?.ifBlank { snapshot.profile.fullName }
            ?: snapshot.profile.fullName
        val ownProduct = product.copy(
            sellerId = currentUserId,
            sellerName = marketTitle
        )
        viewModelScope.launch {
            val res = fsRepo.saveProduct(ownProduct)
            transientState.value = transientState.value.copy(
                sellerMessage = res.fold(
                    onSuccess = { "✅ Mahsulotingiz katalogga joylandi" },
                    onFailure = { "❌ ${it.message}" }
                )
            )
        }
    }

    fun sellerDeleteProduct(productId: String) {
        val fsRepo = firestoreRepository
        if (currentUser == null || fsRepo == null) {
            transientState.value = transientState.value.copy(
                sellerMessage = "❌ Bulut bazasi uchun Profilda Google hisobni ulang."
            )
            return
        }
        val owned = uiState.value.mySellerProducts.any { it.id == productId }
        if (!owned) {
            transientState.value = transientState.value.copy(
                sellerMessage = "❌ Faqat o'zingiz qo'shgan mahsulotni o'chira olasiz"
            )
            return
        }
        viewModelScope.launch {
            val res = fsRepo.deleteProduct(productId)
            transientState.value = transientState.value.copy(
                sellerMessage = res.fold(
                    onSuccess = { "🗑 Mahsulotingiz katalogdan o'chirildi" },
                    onFailure = { "❌ ${it.message}" }
                )
            )
        }
    }
}
