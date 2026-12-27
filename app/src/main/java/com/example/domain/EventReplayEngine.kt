package com.example.domain

import com.example.data.model.EventLogRecord
import com.example.data.model.ReplayReport
import com.example.data.model.ReplayUserSummary
import com.example.data.model.Village

object EventReplayEngine {

    private fun Map<String, Any>.asLong(key: String): Long =
        (this[key] as? Number)?.toLong() ?: 0L

    private fun Map<String, Any>.asString(key: String): String =
        this[key]?.toString().orEmpty()

    /**
     * Reconstructs village environment, budget deltas, per-user deltas, and reward signals
     * purely from ordered append-only EventLog records (including compensating events).
     */
    fun replay(
        events: List<EventLogRecord>,
        currentVillage: Village? = null
    ): ReplayReport {
        val ordered = events.sortedWith(
            compareBy<EventLogRecord> { it.occurredAt?.toDate()?.time ?: 0L }
                .thenBy { it.eventId }
        )

        var season = currentVillage?.season ?: "spring"
        var weather = currentVillage?.weather ?: "sunny"
        var biome = currentVillage?.biome ?: "zagros"
        var budgetDelta = 0L
        var totalReward = 0.0
        var compensatingCount = 0

        val userSummaries = mutableMapOf<String, ReplayUserSummary>()
        val eventCounts = mutableMapOf<String, Int>()
        val seenEventIds = mutableSetOf<String>()
        val mismatches = mutableListOf<String>()

        for (ev in ordered) {
            if (!seenEventIds.add(ev.eventId)) {
                mismatches.add("رویداد تکراری شناسایی شد: ${ev.eventId}")
                continue
            }
            if (ev.eventType.contains("compensated")) {
                compensatingCount++
            }
            eventCounts[ev.eventType] = (eventCounts[ev.eventType] ?: 0) + 1
            totalReward += ev.rewardSignal

            val targetUid = ev.actionParams.asString("targetUserId")
                .ifBlank { ev.actorId }

            val coinsGain = ev.rewards.asLong("coins") - ev.cost.asLong("coins")
            val scoreGain = ev.rewards.asLong("score") - ev.cost.asLong("score")
            val xpGain = ev.rewards.asLong("xp")

            val prev = userSummaries[targetUid] ?: ReplayUserSummary(targetUid)
            userSummaries[targetUid] = prev.copy(
                coinsDeltaSum = prev.coinsDeltaSum + coinsGain,
                scoreDeltaSum = prev.scoreDeltaSum + scoreGain,
                xpDeltaSum = prev.xpDeltaSum + xpGain,
                eventCount = prev.eventCount + 1
            )

            budgetDelta += ev.rewards.asLong("budget") - ev.cost.asLong("budget")

            if (ev.eventType.startsWith("environment.changed")) {
                ev.stateAfter.asString("season").takeIf { it.isNotBlank() }?.let { season = it }
                ev.stateAfter.asString("weather").takeIf { it.isNotBlank() }?.let { weather = it }
                ev.stateAfter.asString("biome").takeIf { it.isNotBlank() }?.let { biome = it }
            }
            if (ev.eventType.startsWith("village.created")) {
                ev.stateAfter.asString("season").takeIf { it.isNotBlank() }?.let { season = it }
                ev.stateAfter.asString("weather").takeIf { it.isNotBlank() }?.let { weather = it }
                ev.stateAfter.asString("biome").takeIf { it.isNotBlank() }?.let { biome = it }
            }

            if (ev.outcome == "success" && ev.schemaVersion.isBlank()) {
                mismatches.add("نسخه اسکیما خالی است: ${ev.eventId}")
            }
        }

        if (currentVillage != null && ordered.any { it.eventType.startsWith("environment.changed") || it.eventType.startsWith("village.created") }) {
            if (season != currentVillage.season) {
                mismatches.add("مغایرت فصل بازسازی‌شده ($season) با وضعیت فعلی (${currentVillage.season})")
            }
            if (weather != currentVillage.weather) {
                mismatches.add("مغایرت آب‌وهوای بازسازی‌شده ($weather) با وضعیت فعلی (${currentVillage.weather})")
            }
            if (biome != currentVillage.biome) {
                mismatches.add("مغایرت اقلیم بازسازی‌شده ($biome) با وضعیت فعلی (${currentVillage.biome})")
            }
        }

        return ReplayReport(
            eventsProcessed = ordered.size,
            compensatingEventsCount = compensatingCount,
            reconstructedSeason = season,
            reconstructedWeather = weather,
            reconstructedBiome = biome,
            reconstructedBudgetDelta = budgetDelta,
            totalRewardSignal = totalReward,
            perUserSummary = userSummaries,
            mismatches = mismatches,
            eventTypeCounts = eventCounts
        )
    }
}
