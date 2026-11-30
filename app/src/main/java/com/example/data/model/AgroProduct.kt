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
    VETERINARY(
        id = "veterinary",
        title = "Veterinariya dorilari",
        shortTitle = "Vet dori",
        accentColor = Color(0xFF0D9488),
        softColor = Color(0xFFCCFBF1)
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
    );

    companion object {
        fun fromId(id: String): AgroCategory =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: VETERINARY
    }
}

enum class ProductVisualStyle(val title: String) {
    SEEDS_PACK("Urug' paketi 3D"),
    FERTILIZER_BOTTLE("Flakon / Eliksir 3D"),
    TOOLS_SHEARS("Agro texnika 3D"),
    HERO_FARM_KIT("Kombo to'plam 3D"),
    DRIP_IRRIGATION_3D("Tomchilatib sug'orish 3D"),
    APPLE_SAPLING_3D("Mevali ko'chat 3D"),
    SOIL_SENSOR_3D("Aqlli datchik 3D"),
    TOMATO_HARVEST_3D("Yangi hosil qutisi 3D"),
    STRAWBERRY_BOX_3D("Qulupnay qutisi 3D"),
    NPK_GRANULES_3D("Qopdagi o'g'it 3D"),
    WATERMELON_SEEDS_3D("Poliz mevasi 3D"),
    BRASS_SPRAYER_3D("Purkagich 3D");

    companion object {
        fun fromName(name: String): ProductVisualStyle =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: FERTILIZER_BOTTLE
    }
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
    val flashSoldPercent: Float = 0.72f,
    val sellerId: String = "",
    val createdBy: String = "",
    val imageBase64: String = ""
) {
    val discountPercent: Int
        get() = if (oldPriceSum != null && oldPriceSum > priceSum) {
            (((oldPriceSum - priceSum).toFloat() / oldPriceSum) * 100f).toInt()
        } else 0

    val monthlyInstallmentSum: Long
        get() = (priceSum / 12L).coerceAtLeast(1000L)
}
