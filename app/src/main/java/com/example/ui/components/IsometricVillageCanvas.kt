package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntSize
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Plot
import com.example.data.model.Village
import com.example.domain.EconomyValidator
import com.example.domain.IsometricMath
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class IsometricCameraController {
    val panX = Animatable(0f)
    val panY = Animatable(0f)
    val zoom = Animatable(1.0f)

    suspend fun recenter() {
        zoom.animateTo(1.0f, spring(stiffness = Spring.StiffnessMediumLow))
        panX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
        panY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
    }

    suspend fun zoomBy(factor: Float) {
        val target = (zoom.value * factor).coerceIn(0.65f, 2.2f)
        zoom.animateTo(target, spring(stiffness = Spring.StiffnessMedium))
    }

    suspend fun panClamp(dx: Float, dy: Float, dz: Float, maxPan: Float) {
        val nextZoom = (zoom.value * dz).coerceIn(0.65f, 2.2f)
        zoom.snapTo(nextZoom)
        val limit = maxPan * nextZoom
        panX.snapTo((panX.value + dx).coerceIn(-limit, limit))
        panY.snapTo((panY.value + dy).coerceIn(-limit, limit))
    }
}

@Composable
fun rememberIsometricCamera(): IsometricCameraController = remember { IsometricCameraController() }

/**
 * Interactive Clash-of-Clans–style 2.5D Isometric Village Map with pinch-to-zoom,
 * pan/drag, long-press to move, animated atmosphere, and accurate diamond hit-testing.
 */
@Composable
fun IsometricVillageCanvas(
    village: Village,
    plots: List<Plot>,
    currentUserId: String,
    selectedPlotId: String?,
    moveSourcePlotId: String?,
    highlightPredicate: (Plot) -> Boolean,
    camera: IsometricCameraController,
    onPlotTap: (Plot) -> Unit,
    onPlotLongPress: (Plot) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var animSec by remember { mutableFloatStateOf(0f) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val gridSize = EconomyValidator.PLOT_GRID_SIZE
    val tileHalfWidth = remember(canvasSize) {
        val minDim = minOf(canvasSize.width, canvasSize.height).toFloat().coerceAtLeast(360f)
        (minDim / (gridSize * 2.15f)).coerceIn(48f, 118f)
    }
    val tileHalfHeight = tileHalfWidth * 0.5f

    val plotMap = remember(plots) {
        plots.associateBy { "${it.gridX}_${it.gridY}" }
    }
    val sortedPlots = remember(plots) { sortPlotsByDepth(plots) }
    val palette = remember(village.biome, village.season) {
        paletteFor(village.parsedBiome, village.parsedSeason)
    }

    LaunchedEffect(Unit) {
        val startNanos = withFrameNanos { it }
        var lastClock = 0L
        while (isActive) {
            withFrameNanos { frame ->
                animSec = ((frame - startNanos) / 1_000_000_000f)
                val now = System.currentTimeMillis()
                if (now - lastClock > 500L) {
                    nowMs = now
                    lastClock = now
                }
            }
        }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_valley_backdrop)
    } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFDFC8A4))
            .onSizeChanged { canvasSize = it }
            .pointerInput(gridSize, tileHalfWidth) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    scope.launch {
                        val maxPan = tileHalfWidth * gridSize * 0.72f
                        camera.panClamp(pan.x, pan.y, gestureZoom, maxPan)
                    }
                }
            }
            .pointerInput(plotMap, tileHalfWidth, tileHalfHeight) {
                detectTapGestures(
                    onTap = { pos ->
                        val coord = IsometricMath.screenToGrid(
                            touchX = pos.x,
                            touchY = pos.y,
                            canvasWidth = canvasSize.width.toFloat(),
                            canvasHeight = canvasSize.height.toFloat(),
                            panX = camera.panX.value,
                            panY = camera.panY.value,
                            zoom = camera.zoom.value,
                            tileHalfWidth = tileHalfWidth,
                            tileHalfHeight = tileHalfHeight,
                            gridSize = gridSize
                        )
                        if (coord != null) {
                            plotMap["${coord.gx}_${coord.gy}"]?.let(onPlotTap)
                        }
                    },
                    onLongPress = { pos ->
                        val coord = IsometricMath.screenToGrid(
                            touchX = pos.x,
                            touchY = pos.y,
                            canvasWidth = canvasSize.width.toFloat(),
                            canvasHeight = canvasSize.height.toFloat(),
                            panX = camera.panX.value,
                            panY = camera.panY.value,
                            zoom = camera.zoom.value,
                            tileHalfWidth = tileHalfWidth,
                            tileHalfHeight = tileHalfHeight,
                            gridSize = gridSize
                        )
                        if (coord != null) {
                            plotMap["${coord.gx}_${coord.gy}"]?.let(onPlotLongPress)
                        }
                    }
                )
            }
            .testTag("isometric_village_map")
    ) {
        // Painted traditional Iranian valley backdrop tinted for atmosphere
        AsyncImage(
            model = R.drawable.img_valley_backdrop,
            contentDescription = "دشت و کوهستان سنتی روستای شهریار",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Soft warm vignette overlay so the raised isometric village island pops unmistakably
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x66F3E2C5),
                            Color(0x45DCC29B),
                            Color(0x70C6A578)
                        )
                    )
                )
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val z = camera.zoom.value
            val gridCenterYOffset = (gridSize - 1) * tileHalfHeight
            val originX = w * 0.5f + camera.panX.value
            val originY = h * 0.5f + camera.panY.value - gridCenterYOffset * z

            withTransform({
                translate(left = originX, top = originY)
                scale(scaleX = z, scaleY = z, pivot = androidx.compose.ui.geometry.Offset.Zero)
            }) {
                drawIslandPlatform(
                    hw = tileHalfWidth,
                    hh = tileHalfHeight,
                    gridSize = gridSize,
                    palette = palette,
                    animSec = animSec
                )

                for (plot in sortedPlots) {
                    val pt = IsometricMath.gridToIso(
                        gx = plot.gridX.toFloat(),
                        gy = plot.gridY.toFloat(),
                        tileHalfWidth = tileHalfWidth,
                        tileHalfHeight = tileHalfHeight
                    )
                    drawPlotTile(
                        plot = plot,
                        currentUserId = currentUserId,
                        cx = pt.x,
                        cy = pt.y,
                        hw = tileHalfWidth,
                        hh = tileHalfHeight,
                        palette = palette,
                        isSelected = selectedPlotId == plot.plotDocId,
                        isMoveSource = moveSourcePlotId == plot.plotDocId,
                        isHighlightedTarget = highlightPredicate(plot),
                        animSec = animSec,
                        nowMs = nowMs
                    )
                }
            }

            // Screen-space atmospheric particles (rain, snow, dust, golden pollen)
            drawWeatherParticles(village.parsedWeather, animSec)
        }
    }
}
