package com.example.data.local

import com.example.data.model.AgroCatalogData
import com.example.data.model.AgroProduct
import kotlinx.coroutines.flow.Flow

class AgroRepository(private val dao: AgroDao) {

    val catalogProducts: List<AgroProduct> = AgroCatalogData.products

    fun observeCart(): Flow<List<CartItemEntity>> = dao.observeCartItems()

    fun observeFavoriteIds(): Flow<List<String>> = dao.observeFavoriteIds()

    fun observeOrders(): Flow<List<OrderEntity>> = dao.observeOrders()

    fun observeProfile(): Flow<UserProfileEntity?> = dao.observeProfile()

    suspend fun ensureDefaultProfile() {
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(
                UserProfileEntity(
                    id = 1,
                    fullName = "Azizbek Karimov",
                    phone = "+998 90 123 45 67",
                    region = AgroCatalogData.regions.first(),
                    address = "Bunyodkor shoh ko'chasi, 14-uy",
                    farmType = "Issiqxona va bog'dorchilik",
                    bonusPoints = 12_500
                )
            )
        }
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
        val existing = dao.getProfileOnce()
        dao.upsertProfile(
            UserProfileEntity(
                id = 1,
                fullName = fullName.trim().ifEmpty { "Foydalanuvchi" },
                phone = phone.trim().ifEmpty { "+998 90 000 00 00" },
                region = region,
                address = address.trim(),
                farmType = farmType.trim().ifEmpty { "Tomorqa xo'jaligi" },
                bonusPoints = existing?.bonusPoints ?: 12_500
            )
        )
    }

    suspend fun updateRegion(region: String) {
        ensureDefaultProfile()
        val existing = dao.getProfileOnce() ?: return
        dao.upsertProfile(existing.copy(region = region))
    }

    suspend fun placeOrder(
        itemsSummary: String,
        itemCount: Int,
        totalSum: Long,
        deliveryAddress: String,
        paymentMethod: String
    ): String {
        val orderNumber = "AG-${(100000..999999).random()}"
        dao.insertOrder(
            OrderEntity(
                orderNumber = orderNumber,
                itemsSummary = itemsSummary,
                itemCount = itemCount,
                totalSum = totalSum,
                deliveryAddress = deliveryAddress,
                paymentMethod = paymentMethod,
                status = "Tasdiqlandi • Tayyorlanmoqda"
            )
        )
        dao.clearCart()
        val existing = dao.getProfileOnce()
        if (existing != null) {
            val earnedBonus = (totalSum / 500L).toInt().coerceAtLeast(250)
            dao.upsertProfile(existing.copy(bonusPoints = existing.bonusPoints + earnedBonus))
        }
        return orderNumber
    }
}
