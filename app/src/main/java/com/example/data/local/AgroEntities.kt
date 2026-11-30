package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AgroCategory
import com.example.data.model.AgroProduct
import com.example.data.model.ProductVisualStyle

@Entity(tableName = "cart_items")
data class CartItemEntity(
    @PrimaryKey val productId: String,
    val quantity: Int,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val productId: String,
    val savedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderNumber: String,
    val itemsSummary: String,
    val itemCount: Int,
    val totalSum: Long,
    val deliveryAddress: String,
    val paymentMethod: String,
    val status: String,
    val createdAt: Long = System.currentTimeMillis(),
    val customerName: String = "",
    val customerPhone: String = "",
    val documentId: String = "",
    val gpsLocation: String = "",
    val nasiya: Boolean = false,
    val nasiyaFullName: String = "",
    val nasiyaPhone: String = "",
    val platformFeeSum: Long = 0L,
    val sellerIdsSummary: String = ""
)

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val fullName: String,
    val phone: String,
    val region: String,
    val address: String,
    val farmType: String,
    val bonusPoints: Int
)

@Entity(tableName = "app_config")
data class AppConfigEntity(
    @PrimaryKey val id: Int = 1,
    val onboardingDone: Boolean = false,
    val botApiUrl: String = "",
    val botUsername: String = "AgroVetBozorbot",
    val adminPhone: String = "+998 90 123 45 67",
    val sessionToken: String = "",
    val telegramId: String = "",
    val telegramUsername: String = "",
    val isAdmin: Boolean = false,
    val locationPermissionAsked: Boolean = false,
    val catalogSeededOnce: Boolean = false,
    val phoneRegistered: Boolean = false,
    val adminPasscodeHash: String = ""
)

@Entity(tableName = "local_products")
data class LocalProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val shortSpec: String,
    val categoryId: String,
    val priceSum: Long,
    val oldPriceSum: Long? = null,
    val rating: Double,
    val reviewCount: Int,
    val stockCount: Int,
    val sellerName: String,
    val unitLabel: String,
    val origin: String,
    val season: String,
    val description: String,
    val usageTips: String,
    val badge: String? = null,
    val visualStyleName: String,
    val isFlashDeal: Boolean = false,
    val flashSoldPercent: Float = 0.72f,
    val sellerId: String = "",
    val createdBy: String = "",
    val imageBase64: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toAgroProduct(): AgroProduct = AgroProduct(
        id = id,
        name = name,
        shortSpec = shortSpec,
        category = AgroCategory.fromId(categoryId),
        priceSum = priceSum,
        oldPriceSum = oldPriceSum,
        rating = rating,
        reviewCount = reviewCount,
        stockCount = stockCount,
        sellerName = sellerName,
        unitLabel = unitLabel,
        origin = origin,
        season = season,
        description = description,
        usageTips = usageTips,
        badge = badge,
        visualStyle = ProductVisualStyle.fromName(visualStyleName),
        isFlashDeal = isFlashDeal,
        flashSoldPercent = flashSoldPercent,
        sellerId = sellerId,
        createdBy = createdBy,
        imageBase64 = imageBase64
    )
}

fun AgroProduct.toLocalEntity(): LocalProductEntity = LocalProductEntity(
    id = id,
    name = name,
    shortSpec = shortSpec,
    categoryId = category.id,
    priceSum = priceSum,
    oldPriceSum = oldPriceSum,
    rating = rating,
    reviewCount = reviewCount,
    stockCount = stockCount,
    sellerName = sellerName,
    unitLabel = unitLabel,
    origin = origin,
    season = season,
    description = description,
    usageTips = usageTips,
    badge = badge,
    visualStyleName = visualStyle.name,
    isFlashDeal = isFlashDeal,
    flashSoldPercent = flashSoldPercent,
    sellerId = sellerId,
    createdBy = createdBy,
    imageBase64 = imageBase64
)
