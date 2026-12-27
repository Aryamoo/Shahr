package com.example

import com.example.data.model.AnimalKind
import com.example.data.model.FarmCatalog
import com.example.data.model.FarmDefaults
import com.example.data.model.FarmField
import com.example.data.model.FarmItem
import com.example.data.model.MachineKind
import com.example.data.model.MachineQueueItem
import com.example.data.model.ProductionMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FarmEngineTest {

    @Test
    fun starterFarm_hasTwelveFieldsThreePensThreeMachinesAndStarterOrders() {
        val now = 100_000L
        val farm = FarmDefaults.starterFarm("u1", "آریا", "v1", now)

        assertEquals(12, farm.fields.size)
        assertEquals(3, farm.pens.size)
        assertEquals(3, farm.machines.size)
        assertEquals(3, farm.orders.size)
        // First 3 wheat plots are ready immediately for instant swipe-harvest fun
        assertTrue(farm.fields.take(3).all { it.isReady(now) })
        // Chicken pen starts ready to collect
        assertEquals("ready", farm.pens.first { it.kind == AnimalKind.CHICKEN }.effectiveStatus(now))
        // Silo/Barn counts match starter inventory
        assertEquals(12L, farm.siloUsed)
        assertEquals(9L, farm.barnUsed)
    }

    @Test
    fun farmState_withUpdates_levelsUpAndRollsOverXp() {
        val farm = FarmDefaults.starterFarm("u1", "آریا", "v1", 10_000L)
        // Level 1 needs 60 XP, starter has 15 XP -> +115 XP = 130 total -> L1(60) + L2(120) -> Level 2 with 70 XP
        val leveled = farm.withUpdates(xpDelta = 115L)
        assertEquals(2L, leveled.farmLevel)
        assertEquals(70L, leveled.xp)
    }

    @Test
    fun farmField_progressAndReadinessClampedCorrectly() {
        val field = FarmField(
            id = "f_0_0",
            gridCol = 0,
            gridRow = 0,
            cropKey = FarmItem.WHEAT.key,
            plantedAtMs = 1_000L,
            readyAtMs = 11_000L
        )
        assertEquals(0f, field.progress(500L), 0.001f)
        assertEquals(0.5f, field.progress(6_000L), 0.001f)
        assertFalse(field.isReady(6_000L))
        assertEquals(1f, field.progress(15_000L), 0.001f)
        assertTrue(field.isReady(11_000L))
    }

    @Test
    fun productionMachine_countsReadyAndActiveQueueItems() {
        val now = 50_000L
        val m = ProductionMachine(
            id = "m_bakery",
            kind = MachineKind.BAKERY,
            queue = listOf(
                MachineQueueItem("rec_bread", 10_000L, 40_000L),
                MachineQueueItem("rec_saffron_cake", 40_000L, 75_000L)
            )
        )
        assertEquals(1, m.readyCount(now))
        assertEquals("rec_saffron_cake", m.activeItem(now)?.recipeId)
        assertTrue(FarmCatalog.recipesFor(MachineKind.BAKERY).any { it.output == FarmItem.BREAD })
    }

    @Test
    fun randomOrder_generatesPositiveRewardsAndKnownItem() {
        val order = FarmDefaults.randomOrder(42L)
        assertTrue(order.coinReward > 0L)
        assertTrue(order.xpReward > 0L)
        assertTrue(order.quantity >= 1L)
        assertTrue(order.item != null)
    }
}
