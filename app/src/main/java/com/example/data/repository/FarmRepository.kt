package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.FarmDefaults
import com.example.data.model.FarmItem
import com.example.data.model.FarmState
import com.example.data.model.RoadsideListing
import com.example.data.model.UserProfile
import com.example.data.model.Village
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FarmRepository(
    private val db: FirebaseFirestore,
    private val events: ShahryarEventWriter
) {
    private fun farmsCol(villageId: String) =
        db.collection("villages").document(villageId).collection("farms")

    private fun listingsCol(villageId: String) =
        db.collection("villages").document(villageId).collection("roadsideListings")

    fun observeVillageFarms(villageId: String): Flow<List<FarmState>> = callbackFlow {
        val path = "villages/$villageId/farms"
        val sub = farmsCol(villageId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, path)
                close(err)
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { it.toObject(FarmState::class.java) } ?: emptyList()
            trySend(list)
        }
        awaitClose { sub.remove() }
    }

    fun observeRoadsideListings(villageId: String): Flow<List<RoadsideListing>> = callbackFlow {
        val path = "villages/$villageId/roadsideListings"
        val sub = listingsCol(villageId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(RoadsideListing::class.java) } ?: emptyList()
                trySend(list)
            }
        awaitClose { sub.remove() }
    }

    suspend fun ensureMyFarm(village: Village, user: UserProfile): Result<FarmState> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val path = "villages/${village.villageId}/farms/$uid"
        return try {
            val docRef = farmsCol(village.villageId).document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(FarmState::class.java)
                if (existing != null) {
                    // Refresh presence heartbeat quietly
                    docRef.update(
                        mapOf(
                            "ownerName" to user.displayName.take(60),
                            "lastActiveMs" to System.currentTimeMillis(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    return Result.success(existing)
                }
            }
            val starter = FarmDefaults.starterFarm(uid, user.displayName.ifBlank { "کشاورز" }, village.villageId)
            docRef.set(starter.toFirestoreMap(includeCreatedAt = true)).await()
            Result.success(starter)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveFarm(
        village: Village,
        user: UserProfile,
        farm: FarmState,
        coinsDelta: Long = 0L,
        scoreDelta: Long = 0L,
        xpDelta: Long = 0L,
        reason: String = ""
    ): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        if (farm.ownerId != uid) return Result.failure(IllegalStateException("فقط مالک مزرعه می‌تواند آن را تغییر دهد."))
        val path = "villages/${village.villageId}/farms/$uid"
        return try {
            val batch = db.batch()
            batch.set(farmsCol(village.villageId).document(uid), farm.toFirestoreMap(includeCreatedAt = false), com.google.firebase.firestore.SetOptions.merge())
            if (coinsDelta != 0L || scoreDelta != 0L || xpDelta != 0L) {
                val nextCoins = (user.coins + coinsDelta).coerceAtLeast(0L)
                val nextScore = (user.score + scoreDelta).coerceAtLeast(0L)
                val nextXp = (user.xp + xpDelta).coerceAtLeast(0L)
                batch.update(
                    db.collection("users").document(uid),
                    mapOf(
                        "coins" to nextCoins,
                        "score" to nextScore,
                        "xp" to nextXp,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun waterNeighborField(
        village: Village,
        user: UserProfile,
        neighborFarm: FarmState,
        fieldId: String
    ): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        if (neighborFarm.ownerId == uid) return Result.failure(IllegalStateException("این زمین متعلق به خودتان است."))
        val targetField = neighborFarm.fields.firstOrNull { it.id == fieldId }
            ?: return Result.failure(IllegalStateException("زمین پیدا نشد."))
        if (targetField.watered || targetField.isEmpty) {
            return Result.failure(IllegalStateException("این زمین نیاز به آبیاری ندارد."))
        }
        val path = "villages/${village.villageId}/farms/${neighborFarm.ownerId}"
        return try {
            val updatedFields = neighborFarm.fields.map {
                if (it.id == fieldId) it.copy(watered = true, wateredBy = uid) else it
            }.map { it.toMap() }
            val batch = db.batch()
            batch.update(
                farmsCol(village.villageId).document(neighborFarm.ownerId),
                mapOf(
                    "fieldsRaw" to updatedFields,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coins" to (user.coins + 15L),
                    "score" to (user.score + 8L),
                    "xp" to (user.xp + 10L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendNotification(
                batch = batch,
                villageId = village.villageId,
                recipientId = neighborFarm.ownerId,
                title = "کمک همسایه",
                body = "${user.displayName} زمین شما را آبیاری کرد (+۲۵٪ محصول بیشتر)!",
                category = "social"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun likeNeighborFarm(
        village: Village,
        user: UserProfile,
        neighborFarm: FarmState
    ): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        if (neighborFarm.ownerId == uid) return Result.failure(IllegalStateException("نمی‌توانید به مزرعه خودتان لایک دهید."))
        val path = "villages/${village.villageId}/farms/${neighborFarm.ownerId}"
        return try {
            farmsCol(village.villageId).document(neighborFarm.ownerId).update(
                mapOf(
                    "likes" to (neighborFarm.likes + 1L),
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

    suspend fun createRoadsideListing(
        village: Village,
        user: UserProfile,
        myFarm: FarmState,
        item: FarmItem,
        quantity: Long,
        priceCoins: Long
    ): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val owned = myFarm.countOf(item)
        if (quantity !in 1L..50L) return Result.failure(IllegalArgumentException("تعداد باید بین ۱ تا ۵۰ باشد."))
        if (owned < quantity) return Result.failure(IllegalStateException("موجودی ${item.labelFa} کافی نیست."))
        if (priceCoins !in 1L..50_000L) return Result.failure(IllegalArgumentException("قیمت نامعتبر است."))
        val listingId = "rs_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "villages/${village.villageId}/roadsideListings/$listingId"
        return try {
            val nextInv = myFarm.inventory.toMutableMap()
            nextInv[item.key] = (owned - quantity).coerceAtLeast(0L)
            val updatedFarm = myFarm.withUpdates(inventory = nextInv)
            val batch = db.batch()
            batch.set(
                farmsCol(village.villageId).document(uid),
                updatedFarm.toFirestoreMap(includeCreatedAt = false),
                com.google.firebase.firestore.SetOptions.merge()
            )
            batch.set(
                listingsCol(village.villageId).document(listingId),
                mapOf(
                    "villageId" to village.villageId,
                    "sellerId" to uid,
                    "sellerName" to user.displayName.take(60),
                    "itemKey" to item.key,
                    "quantity" to quantity,
                    "priceCoins" to priceCoins,
                    "status" to "open",
                    "buyerId" to "",
                    "buyerName" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun buyRoadsideListing(
        village: Village,
        user: UserProfile,
        myFarm: FarmState,
        listing: RoadsideListing
    ): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        if (listing.sellerId == uid) return Result.failure(IllegalStateException("نمی‌توانید کالای خودتان را بخرید."))
        if (listing.status != "open") return Result.failure(IllegalStateException("این کالا قبلاً فروخته شده است."))
        if (user.coins < listing.priceCoins) return Result.failure(IllegalStateException("سکه کافی ندارید."))
        val item = listing.item ?: return Result.failure(IllegalStateException("نوع کالا معتبر نیست."))
        val path = "villages/${village.villageId}/roadsideListings/${listing.id}"
        return try {
            val nextInv = myFarm.inventory.toMutableMap()
            nextInv[item.key] = (nextInv[item.key] ?: 0L) + listing.quantity
            val updatedFarm = myFarm.withUpdates(inventory = nextInv, xpDelta = 5L)
            val batch = db.batch()
            batch.update(
                listingsCol(village.villageId).document(listing.id),
                mapOf(
                    "status" to "sold",
                    "buyerId" to uid,
                    "buyerName" to user.displayName.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coins" to (user.coins - listing.priceCoins),
                    "score" to (user.score + 5L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                farmsCol(village.villageId).document(uid),
                updatedFarm.toFirestoreMap(includeCreatedAt = false),
                com.google.firebase.firestore.SetOptions.merge()
            )
            events.appendNotification(
                batch = batch,
                villageId = village.villageId,
                recipientId = listing.sellerId,
                title = "فروش موفق در غرفه!",
                body = "${user.displayName}، ${listing.quantity} عدد ${item.labelFa} به قیمت ${listing.priceCoins} سکه خرید.",
                category = "trade"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
