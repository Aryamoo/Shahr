package com.example.domain

import kotlin.math.floor

/**
 * Pure Kotlin isometric projection & hit-testing math for the 4x4 (or NxN) village grid.
 * Using a standard 2:1 diamond projection so tiles look crisp and classic.
 */
object IsometricMath {

    data class Point2D(val x: Float, val y: Float)
    data class GridCoord(val gx: Int, val gy: Int)

    /**
     * Converts integer grid coordinates (gx, gy) into the center point of its top diamond
     * relative to the map origin (center of grid tile (0,0) top face).
     */
    fun gridToIso(gx: Float, gy: Float, tileHalfWidth: Float, tileHalfHeight: Float): Point2D {
        val sx = (gx - gy) * tileHalfWidth
        val sy = (gx + gy) * tileHalfHeight
        return Point2D(sx, sy)
    }

    /**
     * Converts a local screen coordinate (already untransformed by pan/zoom and centered around
     * tile (0,0)'s diamond center) back into integer grid coordinates (gx, gy), or null if
     * outside [0, gridSize).
     */
    fun isoToGrid(
        localX: Float,
        localY: Float,
        tileHalfWidth: Float,
        tileHalfHeight: Float,
        gridSize: Int = EconomyValidator.PLOT_GRID_SIZE
    ): GridCoord? {
        if (tileHalfWidth <= 0f || tileHalfHeight <= 0f) return null
        val fx = (localX / tileHalfWidth + localY / tileHalfHeight) * 0.5f + 0.5f
        val fy = (localY / tileHalfHeight - localX / tileHalfWidth) * 0.5f + 0.5f
        val gx = floor(fx).toInt()
        val gy = floor(fy).toInt()
        return if (gx in 0 until gridSize && gy in 0 until gridSize) {
            GridCoord(gx, gy)
        } else {
            null
        }
    }

    /**
     * Screen-space helper that accounts for camera origin, pan offset, and zoom scale.
     */
    fun screenToGrid(
        touchX: Float,
        touchY: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        panX: Float,
        panY: Float,
        zoom: Float,
        tileHalfWidth: Float,
        tileHalfHeight: Float,
        gridSize: Int = EconomyValidator.PLOT_GRID_SIZE
    ): GridCoord? {
        if (zoom <= 0f) return null
        val gridCenterYOffset = (gridSize - 1) * tileHalfHeight
        val originX = canvasWidth * 0.5f + panX
        val originY = canvasHeight * 0.5f + panY - gridCenterYOffset * zoom
        val localX = (touchX - originX) / zoom
        val localY = (touchY - originY) / zoom
        return isoToGrid(localX, localY, tileHalfWidth, tileHalfHeight, gridSize)
    }

    /**
     * Returns painter's-algorithm depth key so back tiles draw before front tiles.
     */
    fun depthOrder(gx: Int, gy: Int): Int = (gx + gy) * 100 + gx
}
