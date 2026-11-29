package com.example.data.remote

import com.example.data.local.OrderEntity
import com.example.data.model.AgroCategory
import com.example.data.model.AgroProduct
import com.example.data.model.ProductVisualStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class TelegramVerifyResult(
    val token: String,
    val telegramId: String,
    val fullName: String,
    val username: String,
    val isAdmin: Boolean
)

data class BotStats(
    val dailyEntered: Int = 0,
    val dailyLeft: Int = 0,
    val weeklyEntered: Int = 0,
    val weeklyLeft: Int = 0,
    val monthlyEntered: Int = 0,
    val monthlyLeft: Int = 0,
    val totalUsers: Int = 0,
    val activeUsers: Int = 0,
    val leftUsers: Int = 0,
    val productsCount: Int = 0,
    val ordersCount: Int = 0
)

class AgroApiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun buildActionUrl(baseUrl: String, action: String): String {
        val clean = baseUrl.trim().trimEnd('/')
        val sep = if (clean.contains('?')) '&' else '?'
        return "$clean${sep}action=$action"
    }

    suspend fun ping(baseUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(buildActionUrl(baseUrl, "ping"))
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    throw IllegalStateException(json.optString("error", "Server javob bermadi (${resp.code})"))
                }
                "Ulandi • PHP ${json.optString("php", "")}"
            }
        }
    }

    suspend fun verifyCode(baseUrl: String, code: String): Result<TelegramVerifyResult> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("code", code.trim()).toString()
            val req = Request.Builder()
                .url(buildActionUrl(baseUrl, "verify_code"))
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    throw IllegalStateException(json.optString("error", "Kod tasdiqlanmadi"))
                }
                val user = json.getJSONObject("user")
                TelegramVerifyResult(
                    token = json.getString("token"),
                    telegramId = user.optString("telegramId"),
                    fullName = user.optString("fullName", "AgroVet Mijoz"),
                    username = user.optString("username", ""),
                    isAdmin = user.optBoolean("isAdmin", false)
                )
            }
        }
    }

    suspend fun fetchProducts(baseUrl: String): Result<List<AgroProduct>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(buildActionUrl(baseUrl, "products"))
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    throw IllegalStateException(json.optString("error", "Katalog yuklanmadi"))
                }
                val arr = json.optJSONArray("products") ?: return@use emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val oldP = if (obj.isNull("oldPriceSum")) null else obj.optLong("oldPriceSum", 0L).takeIf { it > 0L }
                        add(
                            AgroProduct(
                                id = obj.optString("id"),
                                name = obj.optString("name"),
                                shortSpec = obj.optString("shortSpec"),
                                category = AgroCategory.fromId(obj.optString("categoryId")),
                                priceSum = obj.optLong("priceSum"),
                                oldPriceSum = oldP,
                                rating = obj.optDouble("rating", 4.9),
                                reviewCount = obj.optInt("reviewCount", 12),
                                stockCount = obj.optInt("stockCount", 10),
                                sellerName = obj.optString("sellerName", "AgroVetBozor"),
                                unitLabel = obj.optString("unitLabel", "1 dona"),
                                origin = obj.optString("origin", "O'zbekiston"),
                                season = obj.optString("season", "Yil davomida"),
                                description = obj.optString("description"),
                                usageTips = obj.optString("usageTips"),
                                badge = obj.optString("badge").takeIf { it.isNotBlank() && it != "null" },
                                visualStyle = ProductVisualStyle.fromName(obj.optString("visualStyle")),
                                isFlashDeal = obj.optBoolean("isFlashDeal", false)
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun adminSaveProduct(baseUrl: String, token: String, product: AgroProduct): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("id", product.id)
                put("name", product.name)
                put("shortSpec", product.shortSpec)
                put("categoryId", product.category.id)
                put("priceSum", product.priceSum)
                if (product.oldPriceSum != null) put("oldPriceSum", product.oldPriceSum)
                put("rating", product.rating)
                put("reviewCount", product.reviewCount)
                put("stockCount", product.stockCount)
                put("sellerName", product.sellerName)
                put("unitLabel", product.unitLabel)
                put("origin", product.origin)
                put("season", product.season)
                put("description", product.description)
                put("usageTips", product.usageTips)
                put("badge", product.badge ?: "YANGI")
                put("visualStyle", product.visualStyle.name)
                put("isFlashDeal", product.isFlashDeal)
            }.toString()

            val req = Request.Builder()
                .url(buildActionUrl(baseUrl, "admin_save_product"))
                .header("Authorization", "Bearer $token")
                .header("X-Session-Token", token)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string().orEmpty())
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    throw IllegalStateException(json.optString("error", "Saqlashda xato"))
                }
            }
        }
    }

    suspend fun adminDeleteProduct(baseUrl: String, token: String, productId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("id", productId).toString()
            val req = Request.Builder()
                .url(buildActionUrl(baseUrl, "admin_delete_product"))
                .header("Authorization", "Bearer $token")
                .header("X-Session-Token", token)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string().orEmpty())
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    throw IllegalStateException(json.optString("error", "O'chirishda xato"))
                }
            }
        }
    }

    suspend fun createOrder(
        baseUrl: String,
        token: String,
        itemsSummary: String,
        itemCount: Int,
        totalSum: Long,
        deliveryAddress: String,
        paymentMethod: String,
        customerPhone: String
    ): Result<OrderEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("itemsSummary", itemsSummary)
                put("itemCount", itemCount)
                put("totalSum", totalSum)
                put("deliveryAddress", deliveryAddress)
                put("paymentMethod", paymentMethod)
                put("customerPhone", customerPhone)
            }.toString()

            val req = Request.Builder()
                .url(buildActionUrl(baseUrl, "create_order"))
                .header("Authorization", "Bearer $token")
                .header("X-Session-Token", token)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string().orEmpty())
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    throw IllegalStateException(json.optString("error", "Buyurtma yuborilmadi"))
                }
                val o = json.getJSONObject("order")
                OrderEntity(
                    orderNumber = o.optString("orderNumber"),
                    itemsSummary = o.optString("itemsSummary"),
                    itemCount = o.optInt("itemCount", itemCount),
                    totalSum = o.optLong("totalSum", totalSum),
                    deliveryAddress = o.optString("deliveryAddress", deliveryAddress),
                    paymentMethod = o.optString("paymentMethod", paymentMethod),
                    status = o.optString("status", "Yangi buyurtma"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    customerName = o.optString("customerName", ""),
                    customerPhone = o.optString("customerPhone", customerPhone)
                )
            }
        }
    }

    suspend fun fetchOrders(baseUrl: String, token: String): Result<List<OrderEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(buildActionUrl(baseUrl, "orders"))
                .header("Authorization", "Bearer $token")
                .header("X-Session-Token", token)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string().orEmpty())
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    throw IllegalStateException(json.optString("error", "Buyurtmalar yuklanmadi"))
                }
                val arr = json.optJSONArray("orders") ?: return@use emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(
                            OrderEntity(
                                id = (i + 1).toLong(),
                                orderNumber = o.optString("orderNumber"),
                                itemsSummary = o.optString("itemsSummary"),
                                itemCount = o.optInt("itemCount", 1),
                                totalSum = o.optLong("totalSum", 0L),
                                deliveryAddress = o.optString("deliveryAddress"),
                                paymentMethod = o.optString("paymentMethod"),
                                status = o.optString("status"),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                                customerName = o.optString("customerName", ""),
                                customerPhone = o.optString("customerPhone", "")
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun adminUpdateOrderStatus(
        baseUrl: String,
        token: String,
        orderNumber: String,
        status: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("orderNumber", orderNumber)
                put("status", status)
            }.toString()
            val req = Request.Builder()
                .url(buildActionUrl(baseUrl, "admin_update_order"))
                .header("Authorization", "Bearer $token")
                .header("X-Session-Token", token)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string().orEmpty())
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    throw IllegalStateException(json.optString("error", "Status yangilanmadi"))
                }
            }
        }
    }

    suspend fun fetchAdminStats(baseUrl: String, token: String): Result<BotStats> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(buildActionUrl(baseUrl, "admin_stats"))
                .header("Authorization", "Bearer $token")
                .header("X-Session-Token", token)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string().orEmpty())
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    throw IllegalStateException(json.optString("error", "Statistika yuklanmadi"))
                }
                val s = json.getJSONObject("stats")
                BotStats(
                    dailyEntered = s.optInt("daily_entered"),
                    dailyLeft = s.optInt("daily_left"),
                    weeklyEntered = s.optInt("weekly_entered"),
                    weeklyLeft = s.optInt("weekly_left"),
                    monthlyEntered = s.optInt("monthly_entered"),
                    monthlyLeft = s.optInt("monthly_left"),
                    totalUsers = s.optInt("total_users"),
                    activeUsers = s.optInt("active_users"),
                    leftUsers = s.optInt("left_users"),
                    productsCount = s.optInt("products_count"),
                    ordersCount = s.optInt("orders_count")
                )
            }
        }
    }
}
