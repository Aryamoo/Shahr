package com.example

import com.example.data.model.CropType
import com.example.data.model.EventLogRecord
import com.example.data.model.Plot
import com.example.data.model.Village
import com.example.domain.DatasetExportFilter
import com.example.domain.DatasetExporter
import com.example.domain.EconomyValidator
import com.example.domain.EventReplayEngine
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class ShahryarCoreTest {

    @Test
    fun `plot purchase rejects already owned plot and insufficient coins`() {
        val owned = Plot(gridX = 0, gridY = 0, status = "owned", ownerId = "u1", priceCoins = 100)
        val empty = Plot(gridX = 1, gridY = 0, status = "empty_public", priceCoins = 120)

        assertTrue(EconomyValidator.canPurchasePlot(owned, listOf(owned, empty), 500).isFailure)
        assertTrue(EconomyValidator.canPurchasePlot(empty, listOf(owned, empty), 50).isFailure)
        assertTrue(EconomyValidator.canPurchasePlot(empty, listOf(owned, empty), 200).isSuccess)
    }

    @Test
    fun `public plot allocation respects quota`() {
        val empty = Plot(gridX = 2, gridY = 2, status = "empty_public", priceCoins = 120)
        assertTrue(EconomyValidator.canAllocatePublicPlot(empty, publicPlotsAllocated = 6, publicPlotQuota = 6).isFailure)
        assertTrue(EconomyValidator.canAllocatePublicPlot(empty, publicPlotsAllocated = 3, publicPlotQuota = 6).isSuccess)
    }

    @Test
    fun `planting validates coins energy and empty crop slot`() {
        val emptyPlot = Plot(gridX = 0, gridY = 0, status = "owned", cropType = "none")
        val busyPlot = Plot(gridX = 0, gridY = 0, status = "owned", cropType = "wheat")

        assertTrue(EconomyValidator.canPlant(CropType.SAFFRON, busyPlot, 500, 100).isFailure)
        assertTrue(EconomyValidator.canPlant(CropType.SAFFRON, emptyPlot, 10, 100).isFailure)
        assertTrue(EconomyValidator.canPlant(CropType.SAFFRON, emptyPlot, 100, 2).isFailure)
        assertTrue(EconomyValidator.canPlant(CropType.SAFFRON, emptyPlot, 100, 100).isSuccess)
    }

    @Test
    fun `auditable lottery winner index is deterministic and in range`() {
        val idx1 = EconomyValidator.pickAuditableWinnerIndex("seed_abc_123", 7)
        val idx2 = EconomyValidator.pickAuditableWinnerIndex("seed_abc_123", 7)
        assertEquals(idx1, idx2)
        assertTrue(idx1 in 0 until 7)
    }

    @Test
    fun `event replay reconstructs environment user deltas and parity`() {
        val t1 = Timestamp(Date(1000))
        val t2 = Timestamp(Date(2000))
        val t3 = Timestamp(Date(3000))

        val events = listOf(
            EventLogRecord(
                eventId = "ev_1",
                eventType = "village.created.v1",
                occurredAt = t1,
                actorId = "leader_1",
                actorRole = "leader",
                villageId = "v1",
                stateAfter = mapOf("biome" to "zagros", "season" to "spring", "weather" to "sunny"),
                rewards = mapOf("budget" to 100L),
                rewardSignal = 3.75
            ),
            EventLogRecord(
                eventId = "ev_2",
                eventType = "plot.harvested.v1",
                occurredAt = t2,
                actorId = "citizen_1",
                actorRole = "citizen",
                villageId = "v1",
                rewards = mapOf("coins" to 40L, "score" to 10L, "xp" to 12L),
                cost = mapOf("coins" to 15L),
                rewardSignal = 13.0
            ),
            EventLogRecord(
                eventId = "ev_3",
                eventType = "environment.changed.v1",
                occurredAt = t3,
                actorId = "leader_1",
                actorRole = "leader",
                villageId = "v1",
                stateAfter = mapOf("biome" to "khorasan_plain", "season" to "autumn", "weather" to "breezy"),
                rewardSignal = 2.5
            )
        )

        val liveVillage = Village(
            villageId = "v1",
            biome = "khorasan_plain",
            season = "autumn",
            weather = "breezy"
        )

        val report = EventReplayEngine.replay(events, liveVillage)
        assertTrue(report.parityVerified)
        assertEquals(3, report.eventsProcessed)
        assertEquals("autumn", report.reconstructedSeason)
        assertEquals("khorasan_plain", report.reconstructedBiome)
        assertEquals(25L, report.perUserSummary["citizen_1"]?.coinsDeltaSum)
        assertEquals(10L, report.perUserSummary["citizen_1"]?.scoreDeltaSum)
    }

    @Test
    fun `event replay detects duplicate event ids and compensating events`() {
        val t1 = Timestamp(Date(1000))
        val ev = EventLogRecord(eventId = "dup_1", eventType = "correction.compensated.v1", occurredAt = t1, actorId = "u1")
        val report = EventReplayEngine.replay(listOf(ev, ev), null)
        assertFalse(report.parityVerified)
        assertEquals(1, report.compensatingEventsCount)
    }

    @Test
    fun `dataset exporter strictly anonymizes PII and supports role and prefix filters`() {
        val ev1 = EventLogRecord(
            eventId = "ev_a",
            eventType = "plot.planted.v1",
            occurredAt = Timestamp(Date(1_700_000_000_000)),
            actorId = "secret_uid_alice_999",
            actorRole = "citizen",
            villageId = "secret_village_1",
            entityType = "plot",
            entityId = "plot_0_0",
            action = "plant",
            actionParams = mapOf("crop" to "saffron", "email" to "alice@secret.com", "fullName" to "Alice Secret"),
            deviceInfo = "Pixel8/API34/SERIAL_XYZ",
            sessionId = "sess_private_1",
            correlationId = "corr_1",
            semanticLabel = "farming_decision",
            rewardSignal = 4.2
        )
        val ev2 = EventLogRecord(
            eventId = "ev_b",
            eventType = "leader.grant.v1",
            occurredAt = Timestamp(Date(1_700_000_001_000)),
            actorId = "leader_uid_1",
            actorRole = "leader",
            villageId = "secret_village_1",
            entityType = "user",
            entityId = "secret_uid_alice_999",
            action = "grant",
            semanticLabel = "leader_intervention",
            rewardSignal = 6.0
        )

        val (jsonl, count) = DatasetExporter.exportJsonl(
            listOf(ev1, ev2),
            DatasetExportFilter(roleFilter = "citizen", eventTypePrefix = "plot.")
        )
        assertEquals(1, count)
        assertFalse(jsonl.contains("secret_uid_alice_999"))
        assertFalse(jsonl.contains("alice@secret.com"))
        assertFalse(jsonl.contains("Alice Secret"))
        assertFalse(jsonl.contains("SERIAL_XYZ"))
        assertTrue(jsonl.contains("anon_"))
        assertTrue(jsonl.contains("Android/API34"))

        val (csv, csvCount) = DatasetExporter.exportCsv(listOf(ev1, ev2))
        assertEquals(2, csvCount)
        assertFalse(csv.contains("secret_uid_alice_999"))
        assertFalse(csv.contains("alice@secret.com"))
        assertTrue(csv.contains("event_id,event_type"))
    }
}
