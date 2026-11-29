package com.example.data.model

import androidx.compose.ui.graphics.Color

enum class AgroCategory(
    val id: String,
    val title: String,
    val shortTitle: String,
    val accentColor: Color,
    val softColor: Color
) {
    ALL(
        id = "all",
        title = "Barcha mahsulotlar",
        shortTitle = "Hammasi",
        accentColor = Color(0xFF0E7C47),
        softColor = Color(0xFFE6F7EE)
    ),
    SEEDS(
        id = "seeds",
        title = "Elita urug'lar",
        shortTitle = "Urug'lar",
        accentColor = Color(0xFF16A34A),
        softColor = Color(0xFFDCFCE7)
    ),
    FERTILIZERS(
        id = "fertilizers",
        title = "Bio o'g'itlar",
        shortTitle = "O'g'itlar",
        accentColor = Color(0xFFD97706),
        softColor = Color(0xFFFEF3C7)
    ),
    SAPLINGS(
        id = "saplings",
        title = "Mevali ko'chatlar",
        shortTitle = "Ko'chatlar",
        accentColor = Color(0xFF059669),
        softColor = Color(0xFFD1FAE5)
    ),
    IRRIGATION(
        id = "irrigation",
        title = "Tomchilatib sug'orish",
        shortTitle = "Sug'orish",
        accentColor = Color(0xFF0284C7),
        softColor = Color(0xFFE0F2FE)
    ),
    TOOLS(
        id = "tools",
        title = "Agro texnika",
        shortTitle = "Texnika",
        accentColor = Color(0xFF4F46E5),
        softColor = Color(0xFFE0E7FF)
    ),
    HARVEST(
        id = "harvest",
        title = "Yangi hosil",
        shortTitle = "Hosil",
        accentColor = Color(0xFFDC2626),
        softColor = Color(0xFFFEE2E2)
    )
}

enum class ProductVisualStyle {
    SEEDS_PACK,
    FERTILIZER_BOTTLE,
    TOOLS_SHEARS,
    HERO_FARM_KIT,
    DRIP_IRRIGATION_3D,
    APPLE_SAPLING_3D,
    SOIL_SENSOR_3D,
    TOMATO_HARVEST_3D,
    STRAWBERRY_BOX_3D,
    NPK_GRANULES_3D,
    WATERMELON_SEEDS_3D,
    BRASS_SPRAYER_3D
}

data class AgroProduct(
    val id: String,
    val name: String,
    val shortSpec: String,
    val category: AgroCategory,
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
    val visualStyle: ProductVisualStyle,
    val isFlashDeal: Boolean = false,
    val flashSoldPercent: Float = 0.0f
) {
    val discountPercent: Int
        get() = if (oldPriceSum != null && oldPriceSum > priceSum) {
            (((oldPriceSum - priceSum).toFloat() / oldPriceSum) * 100f).toInt()
        } else 0

    val monthlyInstallmentSum: Long
        get() = (priceSum / 12L).coerceAtLeast(1000L)
}
