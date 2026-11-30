package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.CartItemEntity
import com.example.data.local.OrderEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.AgroProduct
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Avval Google hisobingiz orqali tizimga kiring.")
        }
        return uid
    }

    private fun isBootstrappedAdminUser(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email == BOOTSTRAPPED_ADMIN_EMAIL
    }

    suspend fun checkIsAdmin(userId: String): Boolean {
        if (userId.isBlank()) return false
        if (isBootstrappedAdminUser()) return true
        return try {
            db.collection("admins").document(userId).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$userId")
            false
        }
    }

    fun observeProducts(): Flow<List<AgroProduct>> = flow {
        val uid = requireUserId()
        val path = "products"
        emitAll(
            db.collection(path)
                .whereEqualTo("published", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ProductDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toAgroProduct() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserProfile(userId: String): Flow<UserProfileEntity?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfileDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.toUserProfileEntity()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCart(userId: String): Flow<List<CartItemEntity>> = flow {
        val path = "users/$userId/cart"
        emitAll(
            db.collection("users").document(userId).collection("cart")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CartDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toCartItemEntity() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFavorites(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/favorites"
        emitAll(
            db.collection("users").document(userId).collection("favorites")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FavoriteDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).mapNotNull { doc -> doc.productId.ifBlank { doc.id }.takeIf { it.isNotBlank() } }.toSet()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeOrders(userId: String): Flow<List<OrderEntity>> = flow {
        val path = "orders"
        val query = if (isBootstrappedAdminUser()) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("userId", userId)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OrderDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toOrderEntity() }
                        .sortedByDescending { it.createdAt }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMySellerRequest(userId: String): Flow<SellerRequest?> = flow {
        val path = "sellerRequests/$userId"
        emitAll(
            db.collection("sellerRequests").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        SellerRequestDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.toSellerRequest()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllSellerRequests(): Flow<List<SellerRequest>> = flow {
        val uid = requireUserId()
        val path = "sellerRequests"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SellerRequestDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toSellerRequest() }
                        .sortedWith(
                            compareBy<SellerRequest> {
                                when (it.status) {
                                    "Kutilmoqda" -> 0
                                    "Tasdiqlandi" -> 1
                                    else -> 2
                                }
                            }.thenByDescending { it.createdAtMillis }
                        )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitSellerRequest(
        ownerName: String,
        marketName: String,
        marketAddress: String,
        phone: String,
        shopImageBase64: String,
        acceptedFeeRule: Boolean
    ): Result<Unit> {
        var path = "sellerRequests/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "sellerRequests/$uid"
            val safeOwner = ownerName.trim().take(120)
            val safeMarket = marketName.trim().take(120)
            val safeAddress = marketAddress.trim().take(300)
            val safePhone = phone.trim().take(40)
            val safeImage = shopImageBase64.trim().take(159_000)

            require(safeOwner.length >= 2) { "Ism va familiyangizni to'liq kiriting" }
            require(safeMarket.length >= 2) { "Market nomini kiriting" }
            require(safeAddress.length >= 3) { "Do'kon manzilini kiriting" }
            require(safePhone.length >= 7) { "Bog'lanish uchun telefon raqamini to'g'ri kiriting" }
            require(acceptedFeeRule) { "5% komissiya qoidalariga rozilik bildirishingiz shart" }

            val docRef = db.collection("sellerRequests").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "ownerName" to safeOwner,
                        "marketName" to safeMarket,
                        "marketAddress" to safeAddress,
                        "phone" to safePhone,
                        "shopImageBase64" to safeImage,
                        "acceptedFeeRule" to true,
                        "status" to "Kutilmoqda",
                        "adminNote" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "ownerName" to safeOwner,
                        "marketName" to safeMarket,
                        "marketAddress" to safeAddress,
                        "phone" to safePhone,
                        "shopImageBase64" to safeImage,
                        "acceptedFeeRule" to true,
                        "status" to "Kutilmoqda",
                        "adminNote" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSellerRequestStatus(
        sellerUserId: String,
        status: String,
        adminNote: String = ""
    ): Result<Unit> {
        val safeUid = sanitizeId(sellerUserId)
        val path = "sellerRequests/$safeUid"
        return try {
            requireUserId()
            require(safeUid.isNotBlank()) { "Foydalanuvchi ID bo'sh" }
            require(status in ALLOWED_SELLER_STATUSES) { "Noto'g'ri sotuvchi holati" }
            db.collection("sellerRequests").document(safeUid).update(
                mapOf(
                    "status" to status,
                    "adminNote" to adminNote.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureUserProfile(
        user: FirebaseUser,
        preferredName: String? = null,
        preferredPhone: String? = null
    ): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = (
                    preferredName?.trim()?.takeIf { it.length >= 2 }
                        ?: user.displayName
                        ?: user.email?.substringBefore('@')
                        ?: "AgroVet Mijoz"
                    )
                    .trim()
                    .ifBlank { "AgroVet Mijoz" }
                    .take(120)
                val safePhone = preferredPhone?.trim()?.takeIf { it.length >= 7 }?.take(40)
                    ?: "+998 90 123 45 67"
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to safeName,
                    "phone" to safePhone,
                    "region" to "Farg'ona viloyati, Quvasoy shahri, Sufon qishlog'i krugi",
                    "address" to "Manzil kiritilmagan",
                    "farmType" to "Issiqxona va chorvachilik",
                    "bonusPoints" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        fullName: String,
        phone: String,
        region: String,
        address: String,
        farmType: String
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val safeName = fullName.trim().ifEmpty { "AgroVet Mijoz" }.take(120)
            val safePhone = phone.trim().ifEmpty { "+998 90 000 00 00" }.take(40)
            val safeRegion = region.trim().ifEmpty { "O'zbekiston" }.take(120)
            val safeAddress = address.trim().take(300)
            val safeFarm = farmType.trim().ifEmpty { "Tomorqa xo'jaligi" }.take(120)

            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "fullName" to safeName,
                        "phone" to safePhone,
                        "region" to safeRegion,
                        "address" to safeAddress,
                        "farmType" to safeFarm,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to safeName,
                        "phone" to safePhone,
                        "region" to safeRegion,
                        "address" to safeAddress,
                        "farmType" to safeFarm,
                        "bonusPoints" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRegionAndAddress(region: String, address: String? = null): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val updates = mutableMapOf<String, Any>(
                "region" to region.trim().ifEmpty { "O'zbekiston" }.take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (address != null) {
                updates["address"] = address.trim().take(300)
            }
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setCartQuantity(productId: String, quantity: Int): Result<Unit> {
        val safeId = sanitizeId(productId)
        var path = "users/unauthenticated/cart/$safeId"
        return try {
            val uid = requireUserId()
            require(safeId.isNotBlank()) { "Mahsulot identifikatori bo'sh" }
            path = "users/$uid/cart/$safeId"
            val docRef = db.collection("users").document(uid).collection("cart").document(safeId)
            if (quantity <= 0) {
                docRef.delete().await()
            } else {
                val safeQty = quantity.coerceIn(1, 999).toLong()
                val snap = docRef.get().await()
                if (snap.exists()) {
                    docRef.update(
                        mapOf(
                            "quantity" to safeQty,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "productId" to safeId,
                            "quantity" to safeQty,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearCart(): Result<Unit> {
        var path = "users/unauthenticated/cart"
        return try {
            val uid = requireUserId()
            path = "users/$uid/cart"
            val snap = db.collection("users").document(uid).collection("cart").get().await()
            if (!snap.isEmpty) {
                val batch = db.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(productId: String, currentlyFavorite: Boolean): Result<Unit> {
        val safeId = sanitizeId(productId)
        var path = "users/unauthenticated/favorites/$safeId"
        return try {
            val uid = requireUserId()
            require(safeId.isNotBlank()) { "Mahsulot identifikatori bo'sh" }
            path = "users/$uid/favorites/$safeId"
            val docRef = db.collection("users").document(uid).collection("favorites").document(safeId)
            if (currentlyFavorite) {
                docRef.delete().await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "productId" to safeId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun placeOrder(
        orderNumber: String,
        itemsSummary: String,
        itemCount: Int,
        totalSum: Long,
        deliveryAddress: String,
        paymentMethod: String,
        customerName: String,
        customerPhone: String,
        gpsLocation: String = "",
        nasiya: Boolean = false,
        nasiyaFullName: String = "",
        nasiyaPhone: String = "",
        platformFeeSum: Long = 0L,
        sellerIds: List<String> = emptyList()
    ): Result<String> {
        val orderDocId = "ord_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "orders/$orderDocId"
        return try {
            val uid = requireUserId()
            require(itemsSummary.isNotBlank()) { "Buyurtma tarkibi bo'sh" }
            require(totalSum > 0L) { "Buyurtma summasi noto'g'ri" }

            val safeAddress = deliveryAddress.trim().ifBlank { "Manzil ko'rsatilmagan" }.take(400)
            val safePayment = paymentMethod.trim().ifBlank { "Admin orqali" }.take(120)
            val safeGps = gpsLocation.trim().take(120)
            val safeNasiyaName = nasiyaFullName.trim().take(160)
            val safeNasiyaPhone = nasiyaPhone.trim().take(40)
            if (nasiya) {
                require(safeNasiyaName.length >= 5) { "Nasiya uchun F.I.Sh. ni to'liq kiriting" }
                require(safeNasiyaPhone.length >= 7) { "Nasiya uchun ishlaydigan telefon raqamni kiriting" }
            }
            val safeName = if (nasiya && safeNasiyaName.isNotBlank()) {
                safeNasiyaName.take(120)
            } else {
                customerName.trim().take(120)
            }
            val safePhone = if (nasiya && safeNasiyaPhone.isNotBlank()) {
                safeNasiyaPhone
            } else {
                customerPhone.trim().take(40)
            }
            val safeSummary = itemsSummary.trim().take(1000)
            val safeOrderNo = orderNumber.trim().take(40)
            val safeTotal = totalSum.coerceIn(1L, 2_000_000_000L)
            val safeFee = platformFeeSum.coerceIn(0L, safeTotal)
            val safeSellerIds = sellerIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(25)

            val payload = mapOf(
                "userId" to uid,
                "orderNumber" to safeOrderNo,
                "itemsSummary" to safeSummary,
                "itemCount" to itemCount.coerceIn(1, 10000).toLong(),
                "totalSum" to safeTotal,
                "platformFeeSum" to safeFee,
                "sellerIds" to safeSellerIds,
                "deliveryAddress" to safeAddress,
                "paymentMethod" to safePayment,
                "status" to "Yangi buyurtma",
                "customerName" to safeName,
                "customerPhone" to safePhone,
                "gpsLocation" to safeGps,
                "nasiya" to nasiya,
                "nasiyaFullName" to safeNasiyaName,
                "nasiyaPhone" to safeNasiyaPhone,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("orders").document(orderDocId).set(payload).await()

            clearCart()
            Result.success(orderDocId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProduct(product: AgroProduct): Result<Unit> {
        val docId = sanitizeId(product.id).ifBlank {
            "prod_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        }
        val path = "products/$docId"
        return try {
            val uid = requireUserId()
            val safeName = product.name.trim().take(160)
            require(safeName.length >= 2) { "Mahsulot nomi kamida 2 ta harf bo'lsin" }
            require(product.priceSum in 1L..1_000_000_000L) { "Narx noto'g'ri" }

            val docRef = db.collection("products").document(docId)
            val existingSnap = docRef.get().await()

            val validOldPrice = product.oldPriceSum?.takeIf { it > product.priceSum && it <= 1_000_000_000L }
            val validBadge = product.badge?.trim()?.takeIf { it.isNotEmpty() }?.take(30)
            val safeSellerId = product.sellerId.ifBlank { uid }.take(128)
            val safeImageBase64 = product.imageBase64.trim().take(159_000)

            if (!existingSnap.exists()) {
                val createPayload = mutableMapOf<String, Any?>(
                    "name" to safeName,
                    "shortSpec" to product.shortSpec.trim().ifBlank { product.unitLabel }.take(160),
                    "categoryId" to product.category.id,
                    "priceSum" to product.priceSum,
                    "oldPriceSum" to validOldPrice,
                    "rating" to product.rating.coerceIn(0.0, 5.0),
                    "reviewCount" to product.reviewCount.coerceIn(0, 1_000_000).toLong(),
                    "stockCount" to product.stockCount.coerceIn(0, 1_000_000).toLong(),
                    "sellerName" to product.sellerName.trim().ifBlank { "AligarAgroVet" }.take(100),
                    "sellerId" to safeSellerId,
                    "unitLabel" to product.unitLabel.trim().ifBlank { "1 dona" }.take(60),
                    "origin" to product.origin.trim().ifBlank { "O'zbekiston" }.take(100),
                    "season" to product.season.trim().ifBlank { "Yil davomida" }.take(100),
                    "description" to product.description.trim().ifBlank { safeName }.take(2000),
                    "usageTips" to product.usageTips.trim().ifBlank { "Yo'riqnoma asosida qo'llang." }.take(1000),
                    "badge" to validBadge,
                    "visualStyle" to product.visualStyle.name,
                    "imageBase64" to safeImageBase64,
                    "flashDeal" to product.isFlashDeal,
                    "published" to true,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                docRef.set(createPayload).await()
            } else {
                val existingCreatedBy = existingSnap.getString("createdBy").orEmpty()
                val preservedSellerId = product.sellerId
                    .ifBlank { existingSnap.getString("sellerId").orEmpty() }
                    .ifBlank { existingCreatedBy.ifBlank { uid } }
                    .take(128)
                val updatePayload = mutableMapOf<String, Any>(
                    "name" to safeName,
                    "shortSpec" to product.shortSpec.trim().ifBlank { product.unitLabel }.take(160),
                    "categoryId" to product.category.id,
                    "priceSum" to product.priceSum,
                    "oldPriceSum" to (validOldPrice ?: FieldValue.delete()),
                    "rating" to product.rating.coerceIn(0.0, 5.0),
                    "reviewCount" to product.reviewCount.coerceIn(0, 1_000_000).toLong(),
                    "stockCount" to product.stockCount.coerceIn(0, 1_000_000).toLong(),
                    "sellerName" to product.sellerName.trim().ifBlank { "AligarAgroVet" }.take(100),
                    "sellerId" to preservedSellerId,
                    "unitLabel" to product.unitLabel.trim().ifBlank { "1 dona" }.take(60),
                    "origin" to product.origin.trim().ifBlank { "O'zbekiston" }.take(100),
                    "season" to product.season.trim().ifBlank { "Yil davomida" }.take(100),
                    "description" to product.description.trim().ifBlank { safeName }.take(2000),
                    "usageTips" to product.usageTips.trim().ifBlank { "Yo'riqnoma asosida qo'llang." }.take(1000),
                    "badge" to (validBadge ?: FieldValue.delete()),
                    "visualStyle" to product.visualStyle.name,
                    "imageBase64" to safeImageBase64,
                    "flashDeal" to product.isFlashDeal,
                    "published" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        val docId = sanitizeId(productId)
        val path = "products/$docId"
        return try {
            requireUserId()
            require(docId.isNotBlank()) { "Mahsulot ID bo'sh" }
            db.collection("products").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedCatalogIfEmpty(defaultProducts: List<AgroProduct>): Result<Int> {
        return try {
            val uid = requireUserId()
            val existing = db.collection("products").whereEqualTo("published", true).get().await()
            if (!existing.isEmpty) {
                return Result.success(0)
            }
            var count = 0
            for (product in defaultProducts) {
                val docId = sanitizeId(product.id)
                if (docId.isBlank()) continue
                val validOldPrice = product.oldPriceSum?.takeIf { it > product.priceSum }
                val validBadge = product.badge?.trim()?.takeIf { it.isNotEmpty() }?.take(30)
                val payload = mutableMapOf<String, Any?>(
                    "name" to product.name.take(160),
                    "shortSpec" to product.shortSpec.take(160),
                    "categoryId" to product.category.id,
                    "priceSum" to product.priceSum,
                    "oldPriceSum" to validOldPrice,
                    "rating" to product.rating.coerceIn(0.0, 5.0),
                    "reviewCount" to product.reviewCount.toLong(),
                    "stockCount" to product.stockCount.toLong(),
                    "sellerName" to product.sellerName.take(100),
                    "sellerId" to uid,
                    "unitLabel" to product.unitLabel.take(60),
                    "origin" to product.origin.take(100),
                    "season" to product.season.take(100),
                    "description" to product.description.take(2000),
                    "usageTips" to product.usageTips.take(1000),
                    "badge" to validBadge,
                    "visualStyle" to product.visualStyle.name,
                    "imageBase64" to product.imageBase64.take(159_000),
                    "flashDeal" to product.isFlashDeal,
                    "published" to true,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                db.collection("products").document(docId).set(payload).await()
                count++
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "products")
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(orderDocId: String, status: String): Result<Unit> {
        val docId = sanitizeId(orderDocId)
        val path = "orders/$docId"
        return try {
            requireUserId()
            require(docId.isNotBlank()) { "Buyurtma hujjat ID topilmadi" }
            require(status in ALLOWED_ORDER_STATUSES) { "Noto'g'ri buyurtma holati" }
            db.collection("orders").document(docId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeId(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "sozdat488@gmail.com"
        val ALLOWED_ORDER_STATUSES = setOf(
            "Yangi buyurtma",
            "Tasdiqlandi",
            "Yo'lda",
            "Yetkazildi",
            "Bekor qilindi"
        )
        val ALLOWED_SELLER_STATUSES = setOf(
            "Kutilmoqda",
            "Tasdiqlandi",
            "Rad etildi"
        )
    }
}
