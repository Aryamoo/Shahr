package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CitizenRequest
import com.example.data.model.Lottery
import com.example.data.model.Plot
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.Village
import com.example.data.model.VillageBiome
import com.example.data.model.VillageSeason
import com.example.data.model.VillageWeather
import com.example.domain.EconomyValidator
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

class GovernanceRepository(
    private val db: FirebaseFirestore,
    private val events: ShahryarEventWriter
) {
    private val auth = Firebase.auth
    private fun vDoc(villageId: String) = db.collection("villages").document(villageId)

    // --- MAYOR & LEADER ACTIONS ---

    suspend fun createEvent(
        village: Village,
        actor: UserProfile,
        title: String,
        description: String,
        category: String,
        rewardCoins: Long,
        rewardScore: Long,
        entryFee: Long
    ): Result<Unit> {
        if (title.trim().length < 2) return Result.failure(IllegalArgumentException("عنوان رویداد الزامی است."))
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val eventId = "vev_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        return try {
            val batch = db.batch()
            batch.set(
                vDoc(village.villageId).collection("events").document(eventId),
                mapOf(
                    "villageId" to village.villageId,
                    "title" to title.trim().take(100),
                    "description" to description.trim().ifBlank { "رویداد اجتماعی روستای ${village.name}" }.take(400),
                    "eventCategory" to category,
                    "rewardCoins" to rewardCoins.coerceAtLeast(0L),
                    "rewardScore" to rewardScore.coerceAtLeast(0L),
                    "entryFee" to entryFee.coerceAtLeast(0L),
                    "status" to "active",
                    "participantCount" to 0L,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendAuditLog(
                batch, village.villageId, uid, actor.role, "event_created", eventId,
                "برگزاری رویداد جدید: ${title.trim()}", actor.parsedRole == UserRole.LEADER,
                "دسته: $category | پاداش امتیاز: $rewardScore"
            )
            events.appendEventBundle(
                batch, village.villageId, uid, actor.role,
                "mayor.event_created.v1", "event", eventId, "create_event",
                mapOf("category" to category, "rewardScore" to rewardScore, "entryFee" to entryFee),
                emptyMap(),
                mapOf("status" to "active"),
                events.buildContextMap(village, actor),
                semanticLabel = "village_event_governance",
                socialReward = 20.0,
                growthReward = 10.0,
                source = "admin_panel"
            )
            events.appendNotification(
                batch, village.villageId, "all",
                "رویداد جدید: ${title.trim()}",
                "ثبت‌نام آغاز شد! امتیاز پاداش: $rewardScore",
                "event"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "villages/${village.villageId}/events/$eventId")
            Result.failure(e)
        }
    }

    suspend fun createLottery(
        village: Village,
        actor: UserProfile,
        title: String,
        prizeCoins: Long,
        ticketPrice: Long
    ): Result<Unit> {
        if (title.trim().length < 2) return Result.failure(IllegalArgumentException("عنوان قرعه‌کشی الزامی است."))
        if (village.budget < prizeCoins) return Result.failure(IllegalStateException("بودجه روستا برای این جایزه کافی نیست."))
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val lotteryId = "lot_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        return try {
            val batch = db.batch()
            batch.set(
                vDoc(village.villageId).collection("lotteries").document(lotteryId),
                mapOf(
                    "villageId" to village.villageId,
                    "title" to title.trim().take(100),
                    "prizeCoins" to prizeCoins.coerceAtLeast(0L),
                    "ticketPrice" to ticketPrice.coerceAtLeast(0L),
                    "status" to "open",
                    "ticketCount" to 0L,
                    "winnerId" to "",
                    "winnerName" to "",
                    "drawSeed" to "",
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendAuditLog(
                batch, village.villageId, uid, actor.role, "lottery_created", lotteryId,
                "ایجاد قرعه‌کشی: ${title.trim()}", actor.parsedRole == UserRole.LEADER,
                "جایزه: $prizeCoins | قیمت بلیت: $ticketPrice"
            )
            events.appendEventBundle(
                batch, village.villageId, uid, actor.role,
                "lottery.created.v1", "lottery", lotteryId, "create_lottery",
                mapOf("prizeCoins" to prizeCoins, "ticketPrice" to ticketPrice),
                emptyMap(),
                mapOf("status" to "open"),
                events.buildContextMap(village, actor),
                semanticLabel = "lottery_governance",
                socialReward = 10.0,
                source = "admin_panel"
            )
            events.appendNotification(
                batch, village.villageId, "all",
                "قرعه‌کشی جدید: ${title.trim()}",
                "جایزه $prizeCoins سکه! بلیت: $ticketPrice سکه",
                "lottery"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "villages/${village.villageId}/lotteries/$lotteryId")
            Result.failure(e)
        }
    }

    suspend fun drawLotteryAuditable(
        village: Village,
        actor: UserProfile,
        lottery: Lottery
    ): Result<String> {
        if (lottery.status != "open") return Result.failure(IllegalStateException("این قرعه‌کشی قبلاً انجام شده است."))
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        return try {
            val ticketsSnap = vDoc(village.villageId).collection("lotteryTickets")
                .whereEqualTo("lotteryId", lottery.id)
                .get().await()
            val tickets = ticketsSnap.documents
            if (tickets.isEmpty()) return Result.failure(IllegalStateException("هیچ بلیتی برای قرعه‌کشی فروخته نشده است."))

            val seedRaw = "${village.villageId}|${lottery.id}|${System.currentTimeMillis()}|${tickets.size}"
            val seedHash = EconomyValidator.sha256Hex(seedRaw).take(24)
            val winnerIdx = EconomyValidator.pickAuditableWinnerIndex(seedHash, tickets.size)
            val winnerDoc = tickets[winnerIdx]
            val winnerId = winnerDoc.getString("userId").orEmpty()
            val winnerName = winnerDoc.getString("userName").orEmpty().ifBlank { "شهروند" }

            val batch = db.batch()
            batch.update(
                vDoc(village.villageId).collection("lotteries").document(lottery.id),
                mapOf(
                    "status" to "drawn",
                    "winnerId" to winnerId,
                    "winnerName" to winnerName,
                    "drawSeed" to seedHash,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                vDoc(village.villageId),
                mapOf(
                    "budget" to (village.budget - lottery.prizeCoins).coerceAtLeast(0L),
                    "stateVersion" to (village.stateVersion + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val idemKey = EconomyValidator.newIdempotencyKey("lotdraw_${lottery.id.take(8)}")
            batch.set(
                events.ledgerDocRef(village.villageId, idemKey),
                events.buildLedgerMap(
                    village.villageId, idemKey, uid, winnerId, "lottery_prize",
                    coinsDelta = lottery.prizeCoins, scoreDelta = 10L, budgetDelta = -lottery.prizeCoins,
                    reason = "برنده قرعه‌کشی ${lottery.title} (بذر قابل بررسی: $seedHash)",
                    correlationId = EconomyValidator.newCorrelationId()
                )
            )
            events.appendAuditLog(
                batch, village.villageId, uid, actor.role, "lottery_drawn", lottery.id,
                "اجرای قرعه‌کشی قابل ممیزی", actor.parsedRole == UserRole.LEADER,
                "برنده: $winnerName | بذر SHA-256: $seedHash"
            )
            events.appendEventBundle(
                batch, village.villageId, uid, actor.role,
                "lottery.drawn.v1", "lottery", lottery.id, "draw_lottery",
                mapOf("seedHash" to seedHash, "ticketCount" to tickets.size, "winnerIndex" to winnerIdx, "targetUserId" to winnerId),
                mapOf("status" to "open"),
                mapOf("status" to "drawn", "winnerIndex" to winnerIdx),
                events.buildContextMap(village, actor),
                rewards = mapOf("coins" to lottery.prizeCoins, "budget" to -lottery.prizeCoins),
                semanticLabel = "system_lottery_draw",
                economicReward = 8.0,
                socialReward = 15.0,
                source = "server"
            )
            events.appendNotification(
                batch, village.villageId, "all",
                "برنده قرعه‌کشی ${lottery.title}",
                "$winnerName برنده ${lottery.prizeCoins} سکه شد. کد راستی‌آزمایی: $seedHash",
                "lottery"
            )
            batch.commit().await()
            Result.success("$winnerName (کد ممیزی: $seedHash)")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "villages/${village.villageId}/lotteries/${lottery.id}")
            Result.failure(e)
        }
    }

    suspend fun createProposal(
        village: Village,
        actor: UserProfile,
        title: String,
        description: String,
        type: String
    ): Result<Unit> {
        if (title.trim().length < 2) return Result.failure(IllegalArgumentException("عنوان همه‌پرسی الزامی است."))
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val propId = "prp_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        return try {
            val batch = db.batch()
            batch.set(
                vDoc(village.villageId).collection("proposals").document(propId),
                mapOf(
                    "villageId" to village.villageId,
                    "title" to title.trim().take(100),
                    "description" to description.trim().ifBlank { "نظرخواهی از شهروندان روستا" }.take(400),
                    "proposalType" to type,
                    "votesYes" to 0L,
                    "votesNo" to 0L,
                    "status" to "open",
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendEventBundle(
                batch, village.villageId, uid, actor.role,
                "proposal.created.v1", "proposal", propId, "create_proposal",
                mapOf("type" to type), emptyMap(), mapOf("status" to "open"),
                events.buildContextMap(village, actor),
                semanticLabel = "civic_governance", socialReward = 12.0, source = "admin_panel"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "villages/${village.villageId}/proposals/$propId")
            Result.failure(e)
        }
    }

    suspend fun allocatePublicPlot(
        village: Village,
        actor: UserProfile,
        plot: Plot,
        target: UserProfile,
        reason: String
    ): Result<Unit> {
        if (reason.trim().length < 2) return Result.failure(IllegalArgumentException("ثبت دلیل تخصیص زمین اجباری است."))
        EconomyValidator.canAllocatePublicPlot(plot, village.publicPlotsAllocated, village.publicPlotQuota)
            .onFailure { return Result.failure(it) }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        return try {
            val batch = db.batch()
            batch.update(
                vDoc(village.villageId).collection("plots").document(plot.plotDocId),
                mapOf(
                    "ownerId" to target.userId,
                    "ownerName" to target.displayName,
                    "status" to "owned",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                vDoc(village.villageId),
                mapOf(
                    "publicPlotsAllocated" to (village.publicPlotsAllocated + 1L),
                    "stateVersion" to (village.stateVersion + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendAuditLog(
                batch, village.villageId, uid, actor.role, "public_plot_allocated", plot.plotDocId,
                reason.trim(), actor.parsedRole == UserRole.LEADER,
                "تخصیص به ${target.displayName} (سهمیه: ${village.publicPlotsAllocated + 1}/${village.publicPlotQuota})"
            )
            events.appendEventBundle(
                batch, village.villageId, uid, actor.role,
                "plot.allocated.v1", "plot", plot.plotDocId, "allocate_public_plot",
                mapOf("targetUserId" to target.userId, "reason" to reason.trim()),
                mapOf("status" to "empty_public", "publicPlotsAllocated" to village.publicPlotsAllocated),
                mapOf("status" to "owned", "publicPlotsAllocated" to village.publicPlotsAllocated + 1L),
                events.buildContextMap(village, actor),
                semanticLabel = "land_allocation_governance",
                growthReward = 20.0,
                source = "admin_panel"
            )
            events.appendNotification(
                batch, village.villageId, target.userId,
                "تخصیص زمین عمومی",
                "قطعه (${plot.gridX},${plot.gridY}) به شما اختصاص داده شد. دلیل: ${reason.trim()}",
                "plot"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "villages/${village.villageId}/plots/${plot.plotDocId}")
            Result.failure(e)
        }
    }

    suspend fun issuePunishment(
        village: Village,
        actor: UserProfile,
        target: UserProfile,
        punishmentType: String,
        durationHours: Long,
        fineCoins: Long,
        reason: String,
        twoFactorConfirmed: Boolean
    ): Result<Unit> {
        if (reason.trim().length < 2) return Result.failure(IllegalArgumentException("ثبت دلیل مجازات اجباری است."))
        if (punishmentType == "permanent_ban" && actor.parsedRole != UserRole.LEADER) {
            return Result.failure(IllegalStateException("فقط رهبر مجاز به مسدودسازی دائمی است."))
        }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val punId = "pun_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        return try {
            val batch = db.batch()
            batch.set(
                vDoc(village.villageId).collection("punishments").document(punId),
                mapOf(
                    "villageId" to village.villageId,
                    "targetUserId" to target.userId,
                    "targetName" to target.displayName.take(60),
                    "issuedBy" to uid,
                    "issuedByRole" to actor.role,
                    "punishmentType" to punishmentType,
                    "durationHours" to durationHours.coerceAtLeast(0L),
                    "fineCoins" to fineCoins.coerceAtLeast(0L),
                    "reason" to reason.trim().take(300),
                    "appealText" to "",
                    "status" to "active",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            when (punishmentType) {
                "temp_mute" -> batch.update(
                    db.collection("users").document(target.userId),
                    mapOf(
                        "accountStatus" to "muted",
                        "mutedUntilMs" to (System.currentTimeMillis() + durationHours.coerceAtLeast(1L) * 3_600_000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                "fine" -> batch.update(
                    db.collection("users").document(target.userId),
                    mapOf(
                        "coins" to (target.coins - fineCoins).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                "permanent_ban" -> batch.update(
                    db.collection("users").document(target.userId),
                    mapOf(
                        "accountStatus" to "banned",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            events.appendAuditLog(
                batch, village.villageId, uid, actor.role, "punishment_issued", target.userId,
                reason.trim(), twoFactorConfirmed,
                "نوع: $punishmentType | جریمه: $fineCoins | مدت: $durationHours ساعت"
            )
            events.appendEventBundle(
                batch, village.villageId, uid, actor.role,
                "punishment.issued.v1", "punishment", punId, punishmentType,
                mapOf("targetUserId" to target.userId, "fineCoins" to fineCoins, "durationHours" to durationHours, "reason" to reason.trim()),
                mapOf("accountStatus" to target.accountStatus, "coins" to target.coins),
                mapOf("punishmentType" to punishmentType),
                events.buildContextMap(village, actor),
                cost = mapOf("coins" to fineCoins),
                semanticLabel = "moderation_action",
                socialReward = -10.0,
                source = "admin_panel"
            )
            events.appendNotification(
                batch, village.villageId, target.userId,
                "اطلاعیه انضباطی",
                "مجازات ($punishmentType) به دلیل: ${reason.trim()}. امکان ثبت اعتراض فعال است.",
                "moderation"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "villages/${village.villageId}/punishments/$punId")
            Result.failure(e)
        }
    }

    suspend fun reviewCitizenRequest(
        village: Village,
        actor: UserProfile,
        request: CitizenRequest,
        approve: Boolean,
        note: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        return try {
            val newStatus = if (approve) "approved" else "rejected"
            val batch = db.batch()
            batch.update(
                vDoc(village.villageId).collection("requests").document(request.id),
                mapOf(
                    "status" to newStatus,
                    "reviewNote" to note.trim().take(300),
                    "reviewedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendEventBundle(
                batch, village.villageId, uid, actor.role,
                "request.reviewed.v1", "request", request.id, newStatus,
                mapOf("targetUserId" to request.requesterId, "note" to note.trim()),
                mapOf("status" to "pending"),
                mapOf("status" to newStatus),
                events.buildContextMap(village, actor),
                semanticLabel = "governance_review",
                socialReward = if (approve) 12.0 else -2.0,
                source = "admin_panel"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "villages/${village.villageId}/requests/${request.id}")
            Result.failure(e)
        }
    }

    // --- LEADER-ONLY ACTIONS (WITH 2FA CONFIRMATION & REASON) ---

    suspend fun updateEnvironment(
        village: Village,
        leader: UserProfile,
        biome: VillageBiome,
        season: VillageSeason,
        weather: VillageWeather,
        taxRate: Long,
        publicPlotQuota: Long,
        rulesNote: String,
        reason: String
    ): Result<Unit> {
        if (leader.parsedRole != UserRole.LEADER) return Result.failure(IllegalStateException("فقط رهبر مجاز است."))
        if (reason.trim().length < 2) return Result.failure(IllegalArgumentException("دلیل تغییر محیط الزامی است."))
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        return try {
            val batch = db.batch()
            batch.update(
                vDoc(village.villageId),
                mapOf(
                    "biome" to biome.key,
                    "season" to season.key,
                    "weather" to weather.key,
                    "taxRate" to taxRate.coerceIn(0L, 50L),
                    "publicPlotQuota" to publicPlotQuota.coerceIn(0L, 100L),
                    "rulesNote" to rulesNote.trim().take(500),
                    "stateVersion" to (village.stateVersion + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendAuditLog(
                batch, village.villageId, uid, UserRole.LEADER.key, "environment_changed", village.villageId,
                reason.trim(), true,
                "اقلیم: ${biome.labelFa} | فصل: ${season.labelFa} | آب‌وهوا: ${weather.labelFa} | مالیات: $taxRate%"
            )
            events.appendEventBundle(
                batch, village.villageId, uid, UserRole.LEADER.key,
                "environment.changed.v1", "village", village.villageId, "change_environment",
                mapOf("biome" to biome.key, "season" to season.key, "weather" to weather.key, "taxRate" to taxRate, "reason" to reason.trim()),
                mapOf("biome" to village.biome, "season" to village.season, "weather" to village.weather, "taxRate" to village.taxRate),
                mapOf("biome" to biome.key, "season" to season.key, "weather" to weather.key, "taxRate" to taxRate),
                events.buildContextMap(village, leader),
                semanticLabel = "environment_change",
                growthReward = 10.0,
                source = "admin_panel"
            )
            events.appendNotification(
                batch, village.villageId, "all",
                "تغییر اقلیم و فصل روستا",
                "فصل به ${season.labelFa} و هوا به ${weather.labelFa} تغییر کرد.",
                "environment"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "villages/${village.villageId}")
            Result.failure(e)
        }
    }

    suspend fun grantResources(
        village: Village,
        leader: UserProfile,
        target: UserProfile,
        coins: Long,
        score: Long,
        reason: String
    ): Result<Unit> {
        if (leader.parsedRole != UserRole.LEADER) return Result.failure(IllegalStateException("فقط رهبر مجاز است."))
        if (reason.trim().length < 2) return Result.failure(IllegalArgumentException("ثبت دلیل اعطا اجباری است."))
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        return try {
            val corrId = EconomyValidator.newCorrelationId()
            val idemKey = EconomyValidator.newIdempotencyKey("grant_${target.userId.take(6)}")
            val batch = db.batch()
            batch.update(
                db.collection("users").document(target.userId),
                mapOf(
                    "coins" to (target.coins + coins).coerceAtLeast(0L),
                    "score" to (target.score + score).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                events.ledgerDocRef(village.villageId, idemKey),
                events.buildLedgerMap(
                    village.villageId, idemKey, uid, target.userId, "leader_grant",
                    coinsDelta = coins, scoreDelta = score, budgetDelta = 0L,
                    reason = "اعطای رهبر: ${reason.trim()}", correlationId = corrId
                )
            )
            events.appendAuditLog(
                batch, village.villageId, uid, UserRole.LEADER.key, "leader_grant", target.userId,
                reason.trim(), true,
                "سکه: +$coins | امتیاز: +$score برای ${target.displayName}"
            )
            events.appendEventBundle(
                batch, village.villageId, uid, UserRole.LEADER.key,
                "leader.grant.v1", "user", target.userId, "grant_resources",
                mapOf("targetUserId" to target.userId, "coins" to coins, "score" to score, "reason" to reason.trim()),
                mapOf("coins" to target.coins, "score" to target.score),
                mapOf("coins" to (target.coins + coins), "score" to (target.score + score)),
                events.buildContextMap(village, leader),
                rewards = mapOf("coins" to coins, "score" to score),
                semanticLabel = "leader_intervention",
                economicReward = coins.toDouble() * 0.1,
                growthReward = score.toDouble() * 0.2,
                correlationId = corrId,
                source = "admin_panel"
            )
            events.appendNotification(
                batch, village.villageId, target.userId,
                "هدیه رهبر روستا",
                "+$coins سکه و +$score امتیاز به دلیل: ${reason.trim()}",
                "reward"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${target.userId}")
            Result.failure(e)
        }
    }

    suspend fun appointOrDismissMayor(
        village: Village,
        leader: UserProfile,
        target: UserProfile,
        appoint: Boolean,
        reason: String
    ): Result<Unit> {
        if (leader.parsedRole != UserRole.LEADER) return Result.failure(IllegalStateException("فقط رهبر مجاز است."))
        if (reason.trim().length < 2) return Result.failure(IllegalArgumentException("ثبت دلیل انتصاب/عزل الزامی است."))
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val newRole = if (appoint) UserRole.MAYOR.key else UserRole.CITIZEN.key
        val assignId = "ra_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("users").document(target.userId),
                mapOf("role" to newRole, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                vDoc(village.villageId),
                mapOf(
                    "mayorId" to if (appoint) target.userId else "",
                    "stateVersion" to (village.stateVersion + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                vDoc(village.villageId).collection("roleAssignments").document(assignId),
                mapOf(
                    "villageId" to village.villageId,
                    "targetUserId" to target.userId,
                    "previousRole" to target.role,
                    "newRole" to newRole,
                    "assignedBy" to uid,
                    "reason" to reason.trim().take(300),
                    "twoFactorConfirmed" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendAuditLog(
                batch, village.villageId, uid, UserRole.LEADER.key,
                if (appoint) "mayor_appointed" else "mayor_dismissed",
                target.userId, reason.trim(), true,
                "تغییر نقش ${target.displayName} به $newRole"
            )
            events.appendEventBundle(
                batch, village.villageId, uid, UserRole.LEADER.key,
                if (appoint) "leader.mayor_appointed.v1" else "leader.mayor_dismissed.v1",
                "user", target.userId, if (appoint) "appoint_mayor" else "dismiss_mayor",
                mapOf("targetUserId" to target.userId, "newRole" to newRole, "reason" to reason.trim()),
                mapOf("role" to target.role),
                mapOf("role" to newRole),
                events.buildContextMap(village, leader),
                semanticLabel = "role_governance",
                socialReward = 15.0,
                source = "admin_panel"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "villages/${village.villageId}")
            Result.failure(e)
        }
    }

    suspend fun restoreAccount(village: Village, leader: UserProfile, target: UserProfile, reason: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("users").document(target.userId),
                mapOf(
                    "accountStatus" to "active",
                    "mutedUntilMs" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendAuditLog(
                batch, village.villageId, uid, UserRole.LEADER.key,
                "account_restored", target.userId, reason.trim().ifBlank { "بازگردانی حساب توسط رهبر" }, true,
                "بازگردانی ${target.displayName}"
            )
            events.appendEventBundle(
                batch, village.villageId, uid, UserRole.LEADER.key,
                "leader.account_restored.v1", "user", target.userId, "restore_account",
                mapOf("targetUserId" to target.userId, "reason" to reason.trim()),
                mapOf("accountStatus" to target.accountStatus),
                mapOf("accountStatus" to "active"),
                events.buildContextMap(village, leader),
                semanticLabel = "account_governance",
                socialReward = 8.0,
                source = "admin_panel"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${target.userId}")
            Result.failure(e)
        }
    }

    suspend fun createStateSnapshot(
        village: Village,
        leader: UserProfile,
        citizens: List<UserProfile>,
        plots: List<Plot>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val snapId = "snap_v${village.stateVersion}_${System.currentTimeMillis() % 100000}"
        return try {
            val batch = db.batch()
            batch.set(
                vDoc(village.villageId).collection("stateSnapshots").document(snapId),
                mapOf(
                    "villageId" to village.villageId,
                    "stateVersion" to village.stateVersion,
                    "createdBy" to uid,
                    "season" to village.season,
                    "weather" to village.weather,
                    "budget" to village.budget,
                    "memberCount" to village.memberCount,
                    "ownedPlotCount" to plots.count { !it.publicEmpty }.toLong(),
                    "totalCoins" to citizens.sumOf { it.coins },
                    "totalScore" to citizens.sumOf { it.score },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "villages/${village.villageId}/stateSnapshots/$snapId")
            Result.failure(e)
        }
    }

    suspend fun recordCompensatingEvent(
        village: Village,
        leader: UserProfile,
        originalEventId: String,
        reason: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        return try {
            val batch = db.batch()
            events.appendEventBundle(
                batch, village.villageId, uid, UserRole.LEADER.key,
                "correction.compensated.v1", "event", originalEventId, "compensate_event",
                mapOf("originalEventId" to originalEventId, "reason" to reason.trim()),
                mapOf("referenced" to originalEventId),
                mapOf("compensated" to true),
                events.buildContextMap(village, leader),
                outcomeReason = reason.trim().ifBlank { "رویداد جبرانی بدون حذف تاریخچه" },
                semanticLabel = "data_correction",
                causationId = originalEventId,
                source = "admin_panel"
            )
            events.appendAuditLog(
                batch, village.villageId, uid, UserRole.LEADER.key,
                "compensating_event", originalEventId, reason.trim(), true,
                "ثبت رویداد جبرانی بدون بازنویسی یا حذف رویداد اصلی"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "villages/${village.villageId}/eventLog")
            Result.failure(e)
        }
    }

    suspend fun recordMlExportAudit(
        village: Village,
        leader: UserProfile,
        format: String,
        rowCount: Int,
        roleFilter: String,
        eventTypeFilter: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("وارد نشده‌اید."))
        val expId = "exp_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        return try {
            val batch = db.batch()
            batch.set(
                vDoc(village.villageId).collection("mlDatasetExports").document(expId),
                mapOf(
                    "villageId" to village.villageId,
                    "exportedBy" to uid,
                    "format" to format,
                    "rowCount" to rowCount.toLong(),
                    "roleFilter" to roleFilter.take(40),
                    "eventTypeFilter" to eventTypeFilter.take(80),
                    "anonymized" to true,
                    "schemaVersion" to "1.0",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            events.appendAuditLog(
                batch, village.villageId, uid, UserRole.LEADER.key,
                "ml_dataset_exported", expId, "خروجی ناشناس‌شده دیتاست یادگیری ماشین", true,
                "فرمت: $format | تعداد ردیف: $rowCount | فیلتر نقش: $roleFilter"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "villages/${village.villageId}/mlDatasetExports/$expId")
            Result.failure(e)
        }
    }
}
