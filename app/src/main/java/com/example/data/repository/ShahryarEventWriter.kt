package com.example.data.repository

import android.os.Build
import com.example.data.model.UserProfile
import com.example.data.model.Village
import com.example.domain.EconomyValidator
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.WriteBatch
import java.util.UUID

/**
 * Helper to construct and append immutable Event-Sourced ML records,
 * RewardLedger entries, DecisionTraces, and Economy LedgerEntries inside
 * atomic batches/transactions without blocking core gameplay.
 */
class ShahryarEventWriter(
    private val db: FirebaseFirestore
) {
    private val sessionId: String = "sess_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    private val deviceClass: String = "Android/API${Build.VERSION.SDK_INT}"

    private fun villageCol(villageId: String, name: String) =
        db.collection("villages").document(villageId).collection(name)

    fun eventDocRef(villageId: String, eventId: String): DocumentReference =
        villageCol(villageId, "eventLog").document(eventId)

    fun ledgerDocRef(villageId: String, idempotencyKey: String): DocumentReference =
        villageCol(villageId, "ledgerEntries").document(idempotencyKey)

    fun buildContextMap(village: Village?, user: UserProfile?): Map<String, Any> = buildMap {
        if (village != null) {
            put("biome", village.biome)
            put("season", village.season)
            put("weather", village.weather)
            put("budget", village.budget)
            put("taxRate", village.taxRate)
            put("memberCount", village.memberCount)
            put("stateVersion", village.stateVersion)
        }
        if (user != null) {
            put("userCoins", user.coins)
            put("userScore", user.score)
            put("userXp", user.xp)
            put("userEnergy", user.energy)
            put("userHouseLevel", user.houseLevel)
        }
    }

    fun buildLedgerMap(
        villageId: String,
        idempotencyKey: String,
        actorId: String,
        targetUserId: String,
        entryType: String,
        coinsDelta: Long,
        scoreDelta: Long,
        budgetDelta: Long,
        reason: String,
        correlationId: String
    ): Map<String, Any> = mapOf(
        "villageId" to villageId,
        "idempotencyKey" to idempotencyKey,
        "actorId" to actorId,
        "targetUserId" to targetUserId,
        "entryType" to entryType,
        "coinsDelta" to coinsDelta,
        "scoreDelta" to scoreDelta,
        "budgetDelta" to budgetDelta,
        "reason" to reason.take(300),
        "correlationId" to correlationId,
        "createdAt" to FieldValue.serverTimestamp()
    )

    fun appendEventBundle(
        batch: WriteBatch,
        villageId: String,
        actorId: String,
        actorRole: String,
        eventType: String,
        entityType: String,
        entityId: String,
        action: String,
        actionParams: Map<String, Any>,
        stateBefore: Map<String, Any>,
        stateAfter: Map<String, Any>,
        context: Map<String, Any>,
        outcome: String = "success",
        outcomeReason: String = "ok",
        rewards: Map<String, Any> = emptyMap(),
        cost: Map<String, Any> = emptyMap(),
        semanticLabel: String,
        economicReward: Double = 0.0,
        socialReward: Double = 0.0,
        growthReward: Double = 0.0,
        correlationId: String = EconomyValidator.newCorrelationId(),
        causationId: String = "",
        source: String = "client"
    ): String {
        val eventId = EconomyValidator.newEventId()
        val (ecoR, socR, grwR) = EconomyValidator.computeRewardSignal(economicReward, socialReward, growthReward)
        val totalReward = ecoR + socR + grwR

        val eventPayload = mapOf(
            "eventId" to eventId,
            "eventType" to eventType,
            "occurredAt" to FieldValue.serverTimestamp(),
            "actorId" to actorId,
            "actorRole" to actorRole,
            "villageId" to villageId,
            "entityType" to entityType,
            "entityId" to entityId,
            "action" to action,
            "actionParams" to actionParams,
            "stateBefore" to stateBefore,
            "stateAfter" to stateAfter,
            "context" to context,
            "outcome" to outcome,
            "outcomeReason" to outcomeReason.take(300),
            "rewards" to rewards,
            "cost" to cost,
            "sessionId" to sessionId,
            "deviceInfo" to deviceClass,
            "correlationId" to correlationId,
            "causationId" to causationId,
            "schemaVersion" to "1.0",
            "source" to source,
            "semanticLabel" to semanticLabel,
            "rewardSignal" to totalReward
        )
        batch.set(eventDocRef(villageId, eventId), eventPayload)

        val rewardId = "rw_${eventId.removePrefix("ev_")}"
        val rewardPayload = mapOf(
            "eventId" to eventId,
            "villageId" to villageId,
            "actorId" to actorId,
            "economicReward" to ecoR,
            "socialReward" to socR,
            "growthReward" to grwR,
            "totalReward" to totalReward,
            "createdAt" to FieldValue.serverTimestamp()
        )
        batch.set(villageCol(villageId, "rewardLedger").document(rewardId), rewardPayload)

        val traceId = "tr_${eventId.removePrefix("ev_")}"
        val tracePayload = mapOf(
            "correlationId" to correlationId,
            "causationId" to causationId,
            "eventId" to eventId,
            "villageId" to villageId,
            "actorId" to actorId,
            "eventType" to eventType,
            "createdAt" to FieldValue.serverTimestamp()
        )
        batch.set(villageCol(villageId, "decisionTraces").document(traceId), tracePayload)

        return eventId
    }

    fun appendAuditLog(
        batch: WriteBatch,
        villageId: String,
        actorId: String,
        actorRole: String,
        action: String,
        targetId: String,
        reason: String,
        twoFactorConfirmed: Boolean,
        details: String
    ) {
        val auditId = "aud_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        batch.set(
            villageCol(villageId, "auditLogs").document(auditId),
            mapOf(
                "villageId" to villageId,
                "actorId" to actorId,
                "actorRole" to actorRole,
                "action" to action,
                "targetId" to targetId,
                "reason" to reason.take(300),
                "twoFactorConfirmed" to twoFactorConfirmed,
                "details" to details.take(600),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
    }

    fun appendNotification(
        batch: WriteBatch,
        villageId: String,
        recipientId: String,
        title: String,
        body: String,
        category: String = "info"
    ) {
        val notifId = "ntf_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        batch.set(
            villageCol(villageId, "notifications").document(notifId),
            mapOf(
                "villageId" to villageId,
                "recipientId" to recipientId,
                "title" to title.take(100),
                "body" to body.take(300),
                "category" to category,
                "readFlag" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
    }
}
