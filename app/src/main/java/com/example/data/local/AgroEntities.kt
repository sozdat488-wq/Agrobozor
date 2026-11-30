package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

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
    val phoneRegistered: Boolean = false
)
