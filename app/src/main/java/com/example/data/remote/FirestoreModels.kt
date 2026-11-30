package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.local.CartItemEntity
import com.example.data.local.OrderEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.AgroCategory
import com.example.data.model.AgroProduct
import com.example.data.model.ProductVisualStyle
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ProductDoc(
    @DocumentId val id: String = "",
    val name: String = "",
    val shortSpec: String = "",
    val categoryId: String = "veterinary",
    val priceSum: Long = 0L,
    val oldPriceSum: Long? = null,
    val rating: Double = 5.0,
    val reviewCount: Long = 1L,
    val stockCount: Long = 10L,
    val sellerName: String = "AligarAgroVet Rasmiy",
    val sellerId: String = "",
    val unitLabel: String = "1 dona",
    val origin: String = "O'zbekiston",
    val season: String = "Yil davomida",
    val description: String = "",
    val usageTips: String = "",
    val badge: String? = null,
    val visualStyle: String = ProductVisualStyle.FERTILIZER_BOTTLE.name,
    val imageBase64: String = "",
    val flashDeal: Boolean = false,
    val published: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toAgroProduct(): AgroProduct = AgroProduct(
        id = id,
        name = name.ifBlank { "Mahsulot" },
        shortSpec = shortSpec.ifBlank { unitLabel },
        category = AgroCategory.fromId(categoryId),
        priceSum = priceSum.coerceAtLeast(1L),
        oldPriceSum = oldPriceSum?.takeIf { it > priceSum },
        rating = rating.coerceIn(0.0, 5.0),
        reviewCount = reviewCount.toInt().coerceAtLeast(0),
        stockCount = stockCount.toInt().coerceAtLeast(0),
        sellerName = sellerName.ifBlank { "AligarAgroVet" },
        unitLabel = unitLabel.ifBlank { "1 dona" },
        origin = origin.ifBlank { "O'zbekiston" },
        season = season.ifBlank { "Yil davomida" },
        description = description.ifBlank { name },
        usageTips = usageTips.ifBlank { "Mutaxassis tavsiyasi bilan qo'llang." },
        badge = badge?.takeIf { it.isNotBlank() },
        visualStyle = ProductVisualStyle.fromName(visualStyle),
        isFlashDeal = flashDeal,
        sellerId = sellerId.ifBlank { createdBy },
        createdBy = createdBy,
        imageBase64 = imageBase64
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "AligarAgroVet Mijoz",
    val phone: String = "+998 90 123 45 67",
    val region: String = "Farg'ona viloyati, Quvasoy shahri, Sufon qishlog'i krugi",
    val address: String = "Manzil kiritilmagan",
    val farmType: String = "Issiqxona va chorvachilik",
    val bonusPoints: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toUserProfileEntity(): UserProfileEntity = UserProfileEntity(
        id = 1,
        fullName = fullName.ifBlank { "AligarAgroVet Mijoz" },
        phone = phone.ifBlank { "+998 90 123 45 67" },
        region = region.ifBlank { "Farg'ona viloyati, Quvasoy shahri, Sufon qishlog'i krugi" },
        address = address,
        farmType = farmType.ifBlank { "Issiqxona va chorvachilik" },
        bonusPoints = bonusPoints.toInt().coerceAtLeast(0)
    )
}

@Keep
@IgnoreExtraProperties
data class CartDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val quantity: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCartItemEntity(): CartItemEntity = CartItemEntity(
        productId = productId.ifBlank { id },
        quantity = quantity.toInt().coerceAtLeast(1),
        addedAt = (updatedAt ?: createdAt)?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FavoriteDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderNumber: String = "",
    val itemsSummary: String = "",
    val itemCount: Long = 1L,
    val totalSum: Long = 0L,
    val platformFeeSum: Long = 0L,
    val sellerIds: List<String> = emptyList(),
    val deliveryAddress: String = "",
    val paymentMethod: String = "Admin orqali",
    val status: String = "Yangi buyurtma",
    val customerName: String = "",
    val customerPhone: String = "",
    val gpsLocation: String = "",
    val nasiya: Boolean = false,
    val nasiyaFullName: String = "",
    val nasiyaPhone: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toOrderEntity(): OrderEntity = OrderEntity(
        id = 0L,
        documentId = id,
        orderNumber = orderNumber.ifBlank { id },
        itemsSummary = itemsSummary,
        itemCount = itemCount.toInt().coerceAtLeast(1),
        totalSum = totalSum.coerceAtLeast(0L),
        deliveryAddress = deliveryAddress,
        paymentMethod = paymentMethod,
        status = status.ifBlank { "Yangi buyurtma" },
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        customerName = customerName,
        customerPhone = customerPhone,
        gpsLocation = gpsLocation,
        nasiya = nasiya,
        nasiyaFullName = nasiyaFullName,
        nasiyaPhone = nasiyaPhone,
        platformFeeSum = platformFeeSum.coerceAtLeast(0L),
        sellerIdsSummary = sellerIds.joinToString(",")
    )
}

data class SellerRequest(
    val userId: String = "",
    val ownerName: String = "",
    val marketName: String = "",
    val marketAddress: String = "",
    val phone: String = "",
    val shopImageBase64: String = "",
    val acceptedFeeRule: Boolean = false,
    val status: String = "Kutilmoqda",
    val adminNote: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val isApproved: Boolean get() = status == "Tasdiqlandi"
    val isPending: Boolean get() = status == "Kutilmoqda"
    val isRejected: Boolean get() = status == "Rad etildi"
}

@Keep
@IgnoreExtraProperties
data class SellerRequestDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ownerName: String = "",
    val marketName: String = "",
    val marketAddress: String = "",
    val phone: String = "",
    val shopImageBase64: String = "",
    val acceptedFeeRule: Boolean = false,
    val status: String = "Kutilmoqda",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toSellerRequest(): SellerRequest = SellerRequest(
        userId = userId.ifBlank { id },
        ownerName = ownerName,
        marketName = marketName,
        marketAddress = marketAddress,
        phone = phone,
        shopImageBase64 = shopImageBase64,
        acceptedFeeRule = acceptedFeeRule,
        status = status.ifBlank { "Kutilmoqda" },
        adminNote = adminNote,
        createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}
