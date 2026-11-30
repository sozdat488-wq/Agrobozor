package com.example.data.local

import com.example.BuildConfig
import com.example.data.model.AgroCatalogData
import com.example.data.model.AgroProduct
import com.example.data.remote.AgroApiClient
import com.example.data.remote.BotStats
import com.example.data.remote.TelegramVerifyResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom

class AgroRepository(
    private val dao: AgroDao,
    private val api: AgroApiClient = AgroApiClient()
) {

    val fallbackCatalog: List<AgroProduct> = AgroCatalogData.products

    fun observeCart(): Flow<List<CartItemEntity>> = dao.observeCartItems()

    fun observeFavoriteIds(): Flow<List<String>> = dao.observeFavoriteIds()

    fun observeOrders(): Flow<List<OrderEntity>> = dao.observeOrders()

    fun observeProfile(): Flow<UserProfileEntity?> = dao.observeProfile()

    fun observeConfig(): Flow<AppConfigEntity?> = dao.observeConfig()

    fun observeLocalProducts(): Flow<List<AgroProduct>> =
        dao.observeLocalProducts().map { entities -> entities.map { it.toAgroProduct() } }

    suspend fun ensureDefaults() {
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(
                UserProfileEntity(
                    id = 1,
                    fullName = "AligarAgroVet Mijoz",
                    phone = "+998 90 123 45 67",
                    region = AgroCatalogData.regions.first(),
                    address = AgroCatalogData.STORE_BASE_ADDRESS,
                    farmType = "Issiqxona va chorvachilik",
                    bonusPoints = 0
                )
            )
        }
        val existingConfig = dao.getConfigOnce() ?: AppConfigEntity().also { dao.upsertConfig(it) }
        if (!existingConfig.catalogSeededOnce && dao.countLocalProducts() == 0) {
            dao.upsertLocalProducts(fallbackCatalog.map { it.toLocalEntity() })
            dao.upsertConfig(existingConfig.copy(catalogSeededOnce = true))
        }
    }

    suspend fun getConfig(): AppConfigEntity {
        ensureDefaults()
        return dao.getConfigOnce() ?: AppConfigEntity()
    }

    suspend fun markOnboardingDone() {
        val current = getConfig()
        dao.upsertConfig(current.copy(onboardingDone = true))
    }

    suspend fun saveServerConfig(botApiUrl: String, botUsername: String, adminPhone: String) {
        val current = getConfig()
        dao.upsertConfig(
            current.copy(
                botApiUrl = botApiUrl.trim(),
                botUsername = botUsername.trim().removePrefix("@").ifBlank { "AgroVetBozorbot" },
                adminPhone = adminPhone.trim().ifBlank { "+998 90 123 45 67" }
            )
        )
    }

    suspend fun markLocationPermissionAsked() {
        val current = getConfig()
        dao.upsertConfig(current.copy(locationPermissionAsked = true))
    }

    suspend fun markCatalogSeededOnce() {
        val current = getConfig()
        if (!current.catalogSeededOnce) {
            dao.upsertConfig(current.copy(catalogSeededOnce = true))
        }
    }

    suspend fun saveTelegramRegistrationDraft(fullName: String, phone: String) {
        ensureDefaults()
        val existingProfile = dao.getProfileOnce() ?: return
        dao.upsertProfile(
            existingProfile.copy(
                fullName = fullName.trim().ifBlank { existingProfile.fullName },
                phone = phone.trim().ifBlank { existingProfile.phone }
            )
        )
    }

    suspend fun completePhoneRegistration(
        fullName: String,
        phone: String,
        secretAdminCode: String = ""
    ): Result<Boolean> {
        val cleanSecret = secretAdminCode.trim()
        if (cleanSecret.isNotEmpty()) {
            val verifyRes = verifyOrClaimAdminSecret(cleanSecret)
            if (verifyRes.isFailure) {
                return verifyRes
            }
        }
        saveTelegramRegistrationDraft(fullName, phone)
        val cfg = getConfig()
        dao.upsertConfig(cfg.copy(phoneRegistered = true))
        return Result.success(cleanSecret.isNotEmpty())
    }

    suspend fun verifyOrClaimAdminSecret(secretInput: String): Result<Boolean> {
        val candidate = secretInput.trim()
        if (candidate.length < 4) {
            return Result.failure(IllegalArgumentException("Maxfiy admin kodi kamida 4 ta belgidan iborat bo'lishi kerak."))
        }
        val cfg = getConfig()
        val envSecret = BuildConfig.ADMIN_ACCESS_CODE.trim()
            .takeUnless { it == "ADMIN_ACCESS_CODE_DEFAULT_VALUE" }
            .orEmpty()
        if (envSecret.isNotEmpty()) {
            val matches = MessageDigest.isEqual(
                candidate.toByteArray(StandardCharsets.UTF_8),
                envSecret.toByteArray(StandardCharsets.UTF_8)
            )
            return if (matches) {
                dao.upsertConfig(cfg.copy(isAdmin = true))
                Result.success(true)
            } else {
                Result.failure(IllegalArgumentException("Maxfiy admin kodi noto'g'ri!"))
            }
        }

        val storedHash = cfg.adminPasscodeHash
        if (storedHash.isBlank()) {
            val salt = generateHexSalt()
            val digest = sha256Hex("$salt:$candidate")
            dao.upsertConfig(
                cfg.copy(
                    adminPasscodeHash = "$salt:$digest",
                    isAdmin = true
                )
            )
            return Result.success(true)
        }

        val parts = storedHash.split(":", limit = 2)
        if (parts.size != 2) {
            return Result.failure(IllegalStateException("Admin kodi sozlamasini qayta o'rnatish kerak."))
        }
        val expectedHex = parts[1]
        val actualHex = sha256Hex("${parts[0]}:$candidate")
        val matches = MessageDigest.isEqual(
            actualHex.toByteArray(StandardCharsets.UTF_8),
            expectedHex.toByteArray(StandardCharsets.UTF_8)
        )
        return if (matches) {
            dao.upsertConfig(cfg.copy(isAdmin = true))
            Result.success(true)
        } else {
            Result.failure(IllegalArgumentException("Maxfiy admin kodi noto'g'ri!"))
        }
    }

    suspend fun logoutPhoneSession() {
        val cfg = getConfig()
        dao.upsertConfig(cfg.copy(phoneRegistered = false, isAdmin = false))
    }

    suspend fun getProfileOnce(): UserProfileEntity? = dao.getProfileOnce()

    suspend fun pingServer(url: String): Result<String> = api.ping(url)

    suspend fun verifyTelegramCode(code: String): Result<TelegramVerifyResult> {
        val cfg = getConfig()
        if (cfg.botApiUrl.isBlank()) {
            return Result.failure(IllegalStateException("Avval Bot / Server manzilini (URL) kiriting"))
        }
        val res = api.verifyCode(cfg.botApiUrl, code)
        res.onSuccess { auth ->
            dao.upsertConfig(
                cfg.copy(
                    sessionToken = auth.token,
                    telegramId = auth.telegramId,
                    telegramUsername = auth.username,
                    isAdmin = auth.isAdmin
                )
            )
            val existingProfile = dao.getProfileOnce()
            if (existingProfile != null) {
                dao.upsertProfile(existingProfile.copy(fullName = auth.fullName))
            }
        }
        return res
    }

    suspend fun logoutTelegram() {
        val cfg = getConfig()
        dao.upsertConfig(
            cfg.copy(
                sessionToken = "",
                telegramId = "",
                telegramUsername = "",
                isAdmin = false
            )
        )
    }

    suspend fun fetchRemoteProducts(): Result<List<AgroProduct>> {
        val cfg = getConfig()
        if (cfg.botApiUrl.isBlank()) {
            return Result.failure(IllegalStateException("Server URL kiritilmagan"))
        }
        val res = api.fetchProducts(cfg.botApiUrl)
        res.onSuccess { list ->
            if (list.isNotEmpty()) {
                dao.upsertLocalProducts(list.map { it.toLocalEntity() })
            }
        }
        return res
    }

    suspend fun saveLocalProduct(product: AgroProduct): Result<Unit> {
        val fixed = if (product.id.isBlank()) {
            product.copy(id = "local_${System.currentTimeMillis()}")
        } else {
            product
        }
        dao.upsertLocalProduct(fixed.toLocalEntity())
        markCatalogSeededOnce()
        val cfg = getConfig()
        if (cfg.botApiUrl.isNotBlank() && cfg.sessionToken.isNotBlank()) {
            api.adminSaveProduct(cfg.botApiUrl, cfg.sessionToken, fixed)
        }
        return Result.success(Unit)
    }

    suspend fun deleteLocalProduct(productId: String): Result<Unit> {
        markCatalogSeededOnce()
        dao.deleteLocalProduct(productId)
        val cfg = getConfig()
        if (cfg.botApiUrl.isNotBlank() && cfg.sessionToken.isNotBlank()) {
            api.adminDeleteProduct(cfg.botApiUrl, cfg.sessionToken, productId)
        }
        return Result.success(Unit)
    }

    suspend fun seedLocalCatalogIfEmpty(): Int {
        val count = dao.countLocalProducts()
        if (count > 0) return 0
        dao.upsertLocalProducts(fallbackCatalog.map { it.toLocalEntity() })
        markCatalogSeededOnce()
        return fallbackCatalog.size
    }

    suspend fun updateLocalOrderStatus(orderKey: String, status: String): Result<Unit> {
        dao.updateOrderStatusByNumber(orderKey, status)
        orderKey.toLongOrNull()?.let { id ->
            dao.updateOrderStatusById(id, status)
        }
        val cfg = getConfig()
        if (cfg.botApiUrl.isNotBlank() && cfg.sessionToken.isNotBlank()) {
            api.adminUpdateOrderStatus(cfg.botApiUrl, cfg.sessionToken, orderKey, status)
        }
        return Result.success(Unit)
    }

    suspend fun adminSaveProduct(product: AgroProduct): Result<Unit> = saveLocalProduct(product)

    suspend fun adminDeleteProduct(productId: String): Result<Unit> = deleteLocalProduct(productId)

    suspend fun fetchRemoteOrders(): Result<List<OrderEntity>> {
        val cfg = getConfig()
        if (cfg.botApiUrl.isBlank() || cfg.sessionToken.isBlank()) {
            return Result.failure(IllegalStateException("Server URL kiritilmagan"))
        }
        return api.fetchOrders(cfg.botApiUrl, cfg.sessionToken)
    }

    suspend fun adminUpdateOrderStatus(orderNumber: String, status: String): Result<Unit> =
        updateLocalOrderStatus(orderNumber, status)

    suspend fun fetchAdminStats(): Result<BotStats> {
        val cfg = getConfig()
        if (cfg.botApiUrl.isBlank() || cfg.sessionToken.isBlank()) {
            return Result.failure(IllegalStateException("Avval serverga kiring"))
        }
        return api.fetchAdminStats(cfg.botApiUrl, cfg.sessionToken)
    }

    suspend fun addToCart(productId: String, delta: Int = 1) {
        val current = dao.getCartItem(productId)
        val newQty = (current?.quantity ?: 0) + delta
        if (newQty <= 0) {
            dao.deleteCartItem(productId)
        } else {
            dao.upsertCartItem(CartItemEntity(productId = productId, quantity = newQty))
        }
    }

    suspend fun setCartQuantity(productId: String, quantity: Int) {
        if (quantity <= 0) {
            dao.deleteCartItem(productId)
        } else {
            dao.upsertCartItem(CartItemEntity(productId = productId, quantity = quantity))
        }
    }

    suspend fun removeFromCart(productId: String) {
        dao.deleteCartItem(productId)
    }

    suspend fun clearCart() {
        dao.clearCart()
    }

    suspend fun toggleFavorite(productId: String) {
        if (dao.isFavorite(productId)) {
            dao.deleteFavorite(productId)
        } else {
            dao.insertFavorite(FavoriteEntity(productId = productId))
        }
    }

    suspend fun updateProfile(
        fullName: String,
        phone: String,
        region: String,
        address: String,
        farmType: String
    ) {
        dao.upsertProfile(
            UserProfileEntity(
                id = 1,
                fullName = fullName.trim().ifEmpty { "Foydalanuvchi" },
                phone = phone.trim().ifEmpty { "+998 90 000 00 00" },
                region = region,
                address = address.trim(),
                farmType = farmType.trim().ifEmpty { "Tomorqa xo'jaligi" },
                bonusPoints = 0
            )
        )
    }

    suspend fun updateRegionAndAddress(region: String, address: String? = null) {
        ensureDefaults()
        val existing = dao.getProfileOnce() ?: return
        dao.upsertProfile(
            existing.copy(
                region = region,
                address = address ?: existing.address
            )
        )
    }

    suspend fun placeOrder(
        itemsSummary: String,
        itemCount: Int,
        totalSum: Long,
        deliveryAddress: String,
        paymentMethod: String,
        orderNumber: String = "AV-${(100000..999999).random()}",
        gpsLocation: String = "",
        nasiya: Boolean = false,
        nasiyaFullName: String = "",
        nasiyaPhone: String = "",
        platformFeeSum: Long = 0L
    ): Result<String> {
        val cfg = getConfig()
        val profile = dao.getProfileOnce()
        val phone = profile?.phone.orEmpty()

        val remoteResult = if (cfg.botApiUrl.isNotBlank() && cfg.sessionToken.isNotBlank()) {
            api.createOrder(
                baseUrl = cfg.botApiUrl,
                token = cfg.sessionToken,
                itemsSummary = itemsSummary,
                itemCount = itemCount,
                totalSum = totalSum,
                deliveryAddress = deliveryAddress,
                paymentMethod = paymentMethod,
                customerPhone = phone
            )
        } else {
            Result.failure(IllegalStateException("Onlayn server ulanmagan"))
        }

        val orderEntity = remoteResult.getOrElse {
            OrderEntity(
                orderNumber = orderNumber,
                itemsSummary = itemsSummary,
                itemCount = itemCount,
                totalSum = totalSum,
                deliveryAddress = deliveryAddress,
                paymentMethod = paymentMethod,
                status = "Yangi buyurtma",
                customerName = profile?.fullName.orEmpty(),
                customerPhone = phone,
                gpsLocation = gpsLocation,
                nasiya = nasiya,
                nasiyaFullName = nasiyaFullName,
                nasiyaPhone = nasiyaPhone,
                platformFeeSum = platformFeeSum
            )
        }

        dao.insertOrder(orderEntity)
        dao.clearCart()
        return Result.success(orderEntity.orderNumber)
    }

    private fun generateHexSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
