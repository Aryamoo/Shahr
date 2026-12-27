package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class EventLogRecord(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val eventType: String = "",
    @ServerTimestamp val occurredAt: Timestamp? = null,
    val actorId: String = "",
    val actorRole: String = UserRole.CITIZEN.key,
    val villageId: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val action: String = "",
    val actionParams: Map<String, Any> = emptyMap(),
    val stateBefore: Map<String, Any> = emptyMap(),
    val stateAfter: Map<String, Any> = emptyMap(),
    val context: Map<String, Any> = emptyMap(),
    val outcome: String = "success",
    val outcomeReason: String = "",
    val rewards: Map<String, Any> = emptyMap(),
    val cost: Map<String, Any> = emptyMap(),
    val sessionId: String = "",
    val deviceInfo: String = "",
    val correlationId: String = "",
    val causationId: String = "",
    val schemaVersion: String = "1.0",
    val source: String = "client",
    val semanticLabel: String = "game_action",
    val rewardSignal: Double = 0.0
)

@Keep
@IgnoreExtraProperties
data class RewardLedgerEntry(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val villageId: String = "",
    val actorId: String = "",
    val economicReward: Double = 0.0,
    val socialReward: Double = 0.0,
    val growthReward: Double = 0.0,
    val totalReward: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StateSnapshotRecord(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val stateVersion: Long = 1L,
    val createdBy: String = "",
    val season: String = "spring",
    val weather: String = "sunny",
    val budget: Long = 0L,
    val memberCount: Long = 0L,
    val ownedPlotCount: Long = 0L,
    val totalCoins: Long = 0L,
    val totalScore: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DecisionTraceRecord(
    @DocumentId val id: String = "",
    val correlationId: String = "",
    val causationId: String = "",
    val eventId: String = "",
    val villageId: String = "",
    val actorId: String = "",
    val eventType: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MlDatasetExportRecord(
    @DocumentId val id: String = "",
    val villageId: String = "",
    val exportedBy: String = "",
    val format: String = "jsonl",
    val rowCount: Long = 0L,
    val roleFilter: String = "all",
    val eventTypeFilter: String = "",
    val anonymized: Boolean = true,
    val schemaVersion: String = "1.0",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class ReplayUserSummary(
    val userId: String,
    val coinsDeltaSum: Long = 0L,
    val scoreDeltaSum: Long = 0L,
    val xpDeltaSum: Long = 0L,
    val eventCount: Int = 0
)

data class ReplayReport(
    val eventsProcessed: Int,
    val compensatingEventsCount: Int,
    val reconstructedSeason: String,
    val reconstructedWeather: String,
    val reconstructedBiome: String,
    val reconstructedBudgetDelta: Long,
    val totalRewardSignal: Double,
    val perUserSummary: Map<String, ReplayUserSummary>,
    val mismatches: List<String>,
    val eventTypeCounts: Map<String, Int>
) {
    val parityVerified: Boolean get() = mismatches.isEmpty()
}
