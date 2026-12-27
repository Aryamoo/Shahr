package com.example

import com.example.data.model.BuildingType
import com.example.domain.IsometricMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IsometricMathTest {

    @Test
    fun gridToIso_and_isoToGrid_roundTripAll16Tiles() {
        val hw = 80f
        val hh = 40f
        for (gy in 0 until 4) {
            for (gx in 0 until 4) {
                val pt = IsometricMath.gridToIso(gx.toFloat(), gy.toFloat(), hw, hh)
                val recovered = IsometricMath.isoToGrid(pt.x, pt.y, hw, hh, gridSize = 4)
                assertNotNull("Tile ($gx,$gy) must recover", recovered)
                assertEquals(gx, recovered!!.gx)
                assertEquals(gy, recovered.gy)
            }
        }
    }

    @Test
    fun isoToGrid_outOfBoundsReturnsNull() {
        val hw = 80f
        val hh = 40f
        assertNull(IsometricMath.isoToGrid(0f, -100f, hw, hh, gridSize = 4))
        assertNull(IsometricMath.isoToGrid(900f, 100f, hw, hh, gridSize = 4))
        assertNull(IsometricMath.isoToGrid(-900f, 100f, hw, hh, gridSize = 4))
        assertNull(IsometricMath.isoToGrid(0f, 900f, hw, hh, gridSize = 4))
    }

    @Test
    fun screenToGrid_respectsPanAndZoom() {
        val canvasW = 1080f
        val canvasH = 1920f
        val hw = 90f
        val hh = 45f
        val panX = 120f
        val panY = -65f
        val zoom = 1.45f
        val gridSize = 4
        val gridCenterYOffset = (gridSize - 1) * hh
        val originX = canvasW * 0.5f + panX
        val originY = canvasH * 0.5f + panY - gridCenterYOffset * zoom

        for (gy in 0 until gridSize) {
            for (gx in 0 until gridSize) {
                val local = IsometricMath.gridToIso(gx.toFloat(), gy.toFloat(), hw, hh)
                val screenX = originX + local.x * zoom
                val screenY = originY + local.y * zoom
                val hit = IsometricMath.screenToGrid(
                    touchX = screenX,
                    touchY = screenY,
                    canvasWidth = canvasW,
                    canvasHeight = canvasH,
                    panX = panX,
                    panY = panY,
                    zoom = zoom,
                    tileHalfWidth = hw,
                    tileHalfHeight = hh,
                    gridSize = gridSize
                )
                assertEquals(IsometricMath.GridCoord(gx, gy), hit)
            }
        }
    }

    @Test
    fun depthOrder_sortsBackToFront() {
        assertTrue(IsometricMath.depthOrder(0, 0) < IsometricMath.depthOrder(1, 0))
        assertTrue(IsometricMath.depthOrder(0, 0) < IsometricMath.depthOrder(0, 1))
        assertTrue(IsometricMath.depthOrder(2, 1) < IsometricMath.depthOrder(3, 3))
    }

    @Test
    fun buildingType_upgradeCostScalesMonotonically() {
        for (building in BuildingType.buildable) {
            val c1 = building.upgradeCost(1L)
            val c2 = building.upgradeCost(2L)
            val c3 = building.upgradeCost(3L)
            assertTrue("${building.key} level 1 cost > 0", c1 > 0L)
            assertTrue("${building.key} cost increases", c2 > c1 && c3 > c2)
        }
    }
}
