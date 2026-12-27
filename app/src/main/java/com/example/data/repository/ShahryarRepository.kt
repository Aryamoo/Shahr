package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AuditLog
import com.example.data.model.ChatMessage
import com.example.data.model.CitizenRequest
import com.example.data.model.CropType
import com.example.data.model.EventLogRecord
import com.example.data.model.LedgerEntry
import com.example.data.model.Lottery
import com.example.data.model.MlDatasetExportRecord
import com.example.data.model.Plot
import com.example.data.model.Proposal
import com.example.data.model.Punishment
import com.example.data.model.StateSnapshotRecord
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.Village
import com.example.data.model.VillageBiome
import com.example.data.model.VillageEvent
import com.example.data.model.VillageNotification
import com.example.domain.EconomyValidator
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ShahryarRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth
    val events = ShahryarEventWriter(db)

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("ابتدا باید با حساب گوگل وارد شوید.")

    private fun villageDoc(villageId: String) = db.collection("villages").document(villageId)

    private fun <T : Any> observeCollection(
        uid: String,
        path: String,
        query: Query,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- REALTIME STREAMS ---

    fun observeCurrentUser(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid).snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeVillage(uid: String, villageId: String): Flow<Village?> = flow {
        val path = "villages/$villageId"
        emitAll(
            villageDoc(villageId).snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(Village::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCitizens(uid: String, villageId: String): Flow<List<UserProfile>> =
        observeCollection(
            uid,
            "users",
            db.collection("users").whereEqualTo("villageId", villageId),
            UserProfile::class.java
        )

    fun observePlots(uid: String, villageId: String): Flow<List<Plot>> =
        observeCollection(
            uid,
            "villages/$villageId/plots",
            villageDoc(villageId).collection("plots"),
            Plot::class.java
        )

    fun observeEvents(uid: String, villageId: String): Flow<List<VillageEvent>> =
        observeCollection(
            uid,
            "villages/$villageId/events",
            villageDoc(villageId).collection("events").limit(30),
            VillageEvent::class.java
        )

    fun observeLotteries(uid: String, villageId: String): Flow<List<Lottery>> =
        observeCollection(
            uid,
            "villages/$villageId/lotteries",
            villageDoc(villageId).collection("lotteries").limit(20),
            Lottery::class.java
        )

    fun observeProposals(uid: String, villageId: String): Flow<List<Proposal>> =
        observeCollection(
            uid,
            "villages/$villageId/proposals",
            villageDoc(villageId).collection("proposals").limit(25),
            Proposal::class.java
        )

    fun observeChat(uid: String, villageId: String): Flow<List<ChatMessage>> =
        observeCollection(
            uid,
            "villages/$villageId/chatMessages",
            villageDoc(villageId).collection("chatMessages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60),
            ChatMessage::class.java
        )

    fun observeNotifications(uid: String, villageId: String, isPrivileged: Boolean): Flow<List<VillageNotification>> {
        val col = villageDoc(villageId).collection("notifications")
        val q = if (isPrivileged) {
            col.limit(40)
        } else {
            col.whereIn("recipientId", listOf("all", uid)).limit(40)
        }
        return observeCollection(uid, "villages/$villageId/notifications", q, VillageNotification::class.java)
    }

    fun observeLedger(uid: String, villageId: String, isPrivileged: Boolean): Flow<List<LedgerEntry>> {
        val col = villageDoc(villageId).collection("ledgerEntries")
        val q = if (isPrivileged) col.limit(80) else col.whereEqualTo("targetUserId", uid).limit(50)
        return observeCollection(uid, "villages/$villageId/ledgerEntries", q, LedgerEntry::class.java)
    }

    fun observePunishments(uid: String, villageId: String, isPrivileged: Boolean): Flow<List<Punishment>> {
        val col = villageDoc(villageId).collection("punishments")
        val q = if (isPrivileged) col.limit(50) else col.whereEqualTo("targetUserId", uid).limit(30)
        return observeCollection(uid, "villages/$villageId/punishments", q, Punishment::class.java)
    }

    fun observeRequests(uid: String, villageId: String, isPrivileged: Boolean): Flow<List<CitizenRequest>> {
        val col = villageDoc(villageId).collection("requests")
        val q = if (isPrivileged) col.limit(50) else col.whereEqualTo("requesterId", uid).limit(30)
        return observeCollection(uid, "villages/$villageId/requests", q, CitizenRequest::class.java)
    }

    fun observeAuditLogs(uid: String, villageId: String): Flow<List<AuditLog>> =
        observeCollection(
            uid,
            "villages/$villageId/auditLogs",
            villageDoc(villageId).collection("auditLogs").limit(80),
            AuditLog::class.java
        )

    fun observeEventLog(uid: String, villageId: String, isLeader: Boolean): Flow<List<EventLogRecord>> {
        val col = villageDoc(villageId).collection("eventLog")
        val q = if (isLeader) col.limit(200) else col.whereEqualTo("actorId", uid).limit(60)
        return observeCollection(uid, "villages/$villageId/eventLog", q, EventLogRecord::class.java)
    }

    fun observeSnapshots(uid: String, villageId: String): Flow<List<StateSnapshotRecord>> =
        observeCollection(
            uid,
            "villages/$villageId/stateSnapshots",
            villageDoc(villageId).collection("stateSnapshots").limit(20),
            StateSnapshotRecord::class.java
        )

    fun observeMlExports(uid: String, villageId: String): Flow<List<MlDatasetExportRecord>> =
        observeCollection(
            uid,
            "villages/$villageId/mlDatasetExports",
            villageDoc(villageId).collection("mlDatasetExports").limit(30),
            MlDatasetExportRecord::class.java
        )

    // --- ONBOARDING & PROFILE ---

    suspend fun ensureUserProfile(): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("کاربر وارد نشده است."))
        val userRef = db.collection("users").document(uid)
        val piiRef = db.collection("userProfilesPrivate").document(uid)
        return try {
            val snap = userRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                return Result.success(existing ?: UserProfile(userId = uid))
            }
            val fbUser = auth.currentUser!!
            val safeName = (fbUser.displayName ?: "شهروند تازه").trim().take(50).ifBlank { "شهروند تازه" }
            val safeEmail = (fbUser.email ?: "no-email@example.com").take(180)
            val batch = db.batch()
            batch.set(
                piiRef,
                mapOf(
                    "userId" to uid,
                    "email" to safeEmail,
                    "fullName" to safeName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                userRef,
                mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "role" to UserRole.CITIZEN.key,
                    "villageId" to "",
                    "coins" to 250L,
                    "score" to 0L,
                    "xp" to 0L,
                    "energy" to 100L,
                    "wheat" to 0L,
                    "saffron" to 0L,
                    "olive" to 0L,
                    "pomegranate" to 0L,
                    "houseLevel" to 1L,
                    "accountStatus" to "active",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            val created = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(created ?: UserProfile(userId = uid, displayName = safeName))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun foundVillage(
        user: UserProfile,
        villageName: String,
        biome: VillageBiome
    ): Result<String> {
        val cleanName = villageName.trim()
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("نام روستا حداقل ۲ حرف باشد."))
        val path = "villages"
        return try {
            val uid = requireUserId()
            val villageId = "vil_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val code = EconomyValidator.generateVillageCode()

            // Step 1: Atomically create village + promote founder to leader (verified by isLeaderAfter rule)
            val initBatch = db.batch()
            initBatch.set(
                villageDoc(villageId),
                mapOf(
                    "villageId" to villageId,
                    "name" to cleanName.take(80),
                    "code" to code,
                    "leaderId" to uid,
                    "mayorId" to "",
                    "biome" to biome.key,
                    "season" to "spring",
                    "weather" to "sunny",
                    "budget" to 1500L,
                    "publicPlotQuota" to 6L,
                    "publicPlotsAllocated" to 0L,
                    "taxRate" to 5L,
                    "rulesNote" to "کمک به همسایه و آبیاری مزرعه امتیاز اجتماعی دارد.",
                    "stateVersion" to 1L,
                    "memberCount" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            initBatch.update(
                db.collection("users").document(uid),
                mapOf(
                    "role" to UserRole.LEADER.key,
                    "villageId" to villageId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            initBatch.commit().await()

            // Step 2: Seed 4x4 grid with deterministic plot_X_Y keys (zero overlap!) + initial EventLog + Snapshot
            val seedBatch = db.batch()
            val gridSize = EconomyValidator.PLOT_GRID_SIZE
            for (y in 0 until gridSize) {
                for (x in 0 until gridSize) {
                    val plotId = EconomyValidator.plotDocId(x.toLong(), y.toLong())
                    val isStarterHome = (x == 0 && y == 0)
                    seedBatch.set(
                        villageDoc(villageId).collection("plots").document(plotId),
                        mapOf(
                            "villageId" to villageId,
                            "gridX" to x.toLong(),
                            "gridY" to y.toLong(),
                            "ownerId" to if (isStarterHome) uid else "",
                            "ownerName" to if (isStarterHome) user.displayName else "",
                            "status" to if (isStarterHome) "owned" else "empty_public",
                            "landLevel" to 1L,
                            "cropType" to "none",
                            "plantedAtMs" to 0L,
                            "readyAtMs" to 0L,
                            "watered" to false,
                            "houseLevel" to if (isStarterHome) 1L else 0L,
                            "priceCoins" to (100L + (x + y) * 15L),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            val eventId = events.appendEventBundle(
                batch = seedBatch,
                villageId = villageId,
                actorId = uid,
                actorRole = UserRole.LEADER.key,
                eventType = "village.created.v1",
                entityType = "village",
                entityId = villageId,
                action = "found_village",
                actionParams = mapOf("name" to cleanName, "biome" to biome.key, "code" to code),
                stateBefore = emptyMap(),
                stateAfter = mapOf("biome" to biome.key, "season" to "spring", "weather" to "sunny", "budget" to 1500L),
                context = mapOf("gridSize" to 16),
                semanticLabel = "village_governance",
                growthReward = 15.0,
                source = "admin_panel"
            )
            seedBatch.set(
                villageDoc(villageId).collection("stateSnapshots").document("snap_v1"),
                mapOf(
                    "villageId" to villageId,
                    "stateVersion" to 1L,
                    "createdBy" to uid,
                    "season" to "spring",
                    "weather" to "sunny",
                    "budget" to 1500L,
                    "memberCount" to 1L,
                    "ownedPlotCount" to 1L,
                    "totalCoins" to user.coins,
                    "totalScore" to user.score,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendAuditLog(
                batch = seedBatch,
                villageId = villageId,
                actorId = uid,
                actorRole = UserRole.LEADER.key,
                action = "village_created",
                targetId = villageId,
                reason = "بنیان‌گذاری روستای جدید",
                twoFactorConfirmed = true,
                details = "کد روستا: $code | اقلیم: ${biome.labelFa} | رویداد: $eventId"
            )
            events.appendNotification(
                batch = seedBatch,
                villageId = villageId,
                recipientId = "all",
                title = "خوش آمدید به $cleanName",
                body = "روستا با کد دعوت $code تأسیس شد. قطعه اول زمین شما آماده کاشت است.",
                category = "welcome"
            )
            seedBatch.commit().await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun joinVillageByCode(user: UserProfile, rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase()
        if (code.length < 4) return Result.failure(IllegalArgumentException("کد روستا حداقل ۴ کاراکتر است."))
        return try {
            val uid = requireUserId()
            val query = db.collection("villages").whereEqualTo("code", code).limit(1).get().await()
            val doc = query.documents.firstOrNull()
                ?: return Result.failure(IllegalStateException("روستایی با کد $code یافت نشد."))
            val village = doc.toObject(Village::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("اطلاعات روستا نامعتبر است."))

            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "villageId" to village.villageId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                villageDoc(village.villageId),
                mapOf(
                    "memberCount" to village.memberCount + 1L,
                    "stateVersion" to village.stateVersion + 1L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            val postBatch = db.batch()
            events.appendEventBundle(
                batch = postBatch,
                villageId = village.villageId,
                actorId = uid,
                actorRole = UserRole.CITIZEN.key,
                eventType = "citizen.joined.v1",
                entityType = "village",
                entityId = village.villageId,
                action = "join_village",
                actionParams = mapOf("code" to code),
                stateBefore = mapOf("memberCount" to village.memberCount),
                stateAfter = mapOf("memberCount" to village.memberCount + 1L),
                context = events.buildContextMap(village, user),
                semanticLabel = "social_participation",
                socialReward = 8.0
            )
            postBatch.commit().await()
            Result.success(village.name)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "villages?code=$code")
            Result.failure(e)
        }
    }

    suspend fun deletePrivatePii(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        return try {
            db.collection("userProfilesPrivate").document(uid).delete().await()
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to "شهروند ناشناس",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "userProfilesPrivate/$uid")
            Result.failure(e)
        }
    }
}
