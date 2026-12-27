package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Grass
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AnimalKind
import com.example.data.model.AnimalPen
import com.example.data.model.FarmField
import com.example.data.model.FarmItem
import com.example.data.model.FarmState
import com.example.data.model.MachineKind
import com.example.data.model.ProductionMachine
import com.example.ui.theme.OliveGreen
import com.example.ui.theme.PomegranateRed
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.TerracottaSecondary
import com.example.ui.theme.TurquoisePrimary
import com.example.ui.theme.WarmCharcoal
import com.example.ui.theme.WarmParchment
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

sealed interface SwipeTool {
    data class Plant(val crop: FarmItem) : SwipeTool
    data object Harvest : SwipeTool
}

private data class FloatingPop(
    val id: Long,
    val worldPos: Offset,
    val text: String,
    val color: Color,
    val bornAtMs: Long
)

private data class RadialPopup(
    val fieldId: String,
    val worldPos: Offset,
    val mode: Mode
) {
    enum class Mode { SEED, HARVEST }
}

private data class BounceState(val key: String, val anim: Animatable<Float, *>)

@Composable
fun HayDayWorldCanvas(
    farm: FarmState,
    isVisiting: Boolean,
    openListingsCount: Int,
    truckDispatchSeq: Int,
    onPlantBatch: (List<String>, FarmItem) -> Unit,
    onHarvestBatch: (List<String>) -> Unit,
    onWaterField: (String) -> Unit,
    onPenClick: (AnimalPen) -> Unit,
    onBuildingClick: (FarmInteractiveKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val sprites = rememberHayDaySprites()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(250L)
        }
    }

    val infinite = rememberInfiniteTransition(label = "hayday_world")
    val ambientPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "ambient"
    )
    val sailAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(11000, easing = LinearEasing), RepeatMode.Restart),
        label = "windmill_sail"
    )
    val bobPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "animal_bob"
    )

    // Truck delivery animation
    val truckOffsetX = remember { Animatable(0f) }
    LaunchedEffect(truckDispatchSeq) {
        if (truckDispatchSeq > 0) {
            truckOffsetX.snapTo(0f)
            truckOffsetX.animateTo(740f, tween(1800, easing = FastOutSlowInEasing))
            delay(350L)
            truckOffsetX.snapTo(-1180f)
            truckOffsetX.animateTo(0f, tween(2100, easing = FastOutSlowInEasing))
        }
    }

    // Bounce tap feedback
    var bounceKey by remember { mutableStateOf("") }
    val bounceScale = remember { Animatable(1f) }
    fun triggerBounce(key: String) {
        bounceKey = key
        scope.launch {
            bounceScale.snapTo(0.86f)
            bounceScale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 520f))
        }
    }

    // Floating "+XP" / crop popups
    val pops = remember { mutableStateListOf<FloatingPop>() }
    var popSeq by remember { mutableLongStateOf(0L) }
    fun spawnPop(worldPos: Offset, text: String, color: Color) {
        val id = ++popSeq
        pops.add(FloatingPop(id, worldPos, text, color, System.currentTimeMillis()))
        if (pops.size > 16) pops.removeAt(0)
    }
    LaunchedEffect(nowMs) {
        pops.removeAll { nowMs - it.bornAtMs > 1300L }
    }

    // Active swipe tool & radial menu
    var activeTool by remember(isVisiting, farm.ownerId) { mutableStateOf<SwipeTool?>(null) }
    var radialPopup by remember(isVisiting, farm.ownerId) { mutableStateOf<RadialPopup?>(null) }
    val pendingSwipeIds = remember { mutableStateListOf<String>() }

    // Camera state
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(Color(0xFF8CC446))) {
        val viewW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val viewH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        // Base scale fills the screen cleanly in landscape ("cover") so no ugly bars appear
        val baseScale = maxOf(viewW / FarmWorldLayout.WORLD_W, viewH / FarmWorldLayout.WORLD_H)
        val minZoom = 0.96f
        val maxZoom = 2.15f

        fun clampPan(nx: Float, ny: Float, z: Float): Offset {
            val scaledW = FarmWorldLayout.WORLD_W * baseScale * z
            val scaledH = FarmWorldLayout.WORLD_H * baseScale * z
            val maxOx = ((scaledW - viewW) / 2f).coerceAtLeast(0f) + 60f * z
            val maxOy = ((scaledH - viewH) / 2f).coerceAtLeast(0f) + 45f * z
            return Offset(nx.coerceIn(-maxOx, maxOx), ny.coerceIn(-maxOy, maxOy))
        }

        fun screenToWorld(screenPt: Offset): Offset {
            val eff = baseScale * zoom
            val worldCx = FarmWorldLayout.WORLD_W / 2f
            val worldCy = FarmWorldLayout.WORLD_H / 2f
            val wx = (screenPt.x - viewW / 2f - panX) / eff + worldCx
            val wy = (screenPt.y - viewH / 2f - panY) / eff + worldCy
            return Offset(wx, wy)
        }

        fun worldToScreen(worldPt: Offset): Offset {
            val eff = baseScale * zoom
            val worldCx = FarmWorldLayout.WORLD_W / 2f
            val worldCy = FarmWorldLayout.WORLD_H / 2f
            val sx = (worldPt.x - worldCx) * eff + viewW / 2f + panX
            val sy = (worldPt.y - worldCy) * eff + viewH / 2f + panY
            return Offset(sx, sy)
        }

        fun commitSwipeBatch(tool: SwipeTool) {
            if (pendingSwipeIds.isEmpty()) return
            val ids = pendingSwipeIds.toList()
            pendingSwipeIds.clear()
            when (tool) {
                is SwipeTool.Plant -> onPlantBatch(ids, tool.crop)
                is SwipeTool.Harvest -> onHarvestBatch(ids)
            }
        }

        val effScale = baseScale * zoom
        val fields = remember(farm.fieldsRaw) { farm.fields }
        val pens = remember(farm.pensRaw) { farm.pens }
        val machines = remember(farm.machinesRaw) { farm.machines }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("hayday_world_canvas")
                .pointerInput(activeTool, farm.ownerId, isVisiting) {
                    if (activeTool == null) {
                        detectTransformGestures { centroid, pan, gestureZoom, _ ->
                            val oldZ = zoom
                            val newZ = (zoom * gestureZoom).coerceIn(minZoom, maxZoom)
                            val zRatio = newZ / oldZ
                            val cRelX = centroid.x - viewW / 2f
                            val cRelY = centroid.y - viewH / 2f
                            val nextX = (panX - cRelX) * zRatio + cRelX + pan.x
                            val nextY = (panY - cRelY) * zRatio + cRelY + pan.y
                            val clamped = clampPan(nextX, nextY, newZ)
                            zoom = newZ
                            panX = clamped.x
                            panY = clamped.y
                            if (gestureZoom != 1f || pan.getDistance() > 4f) radialPopup = null
                        }
                    }
                }
                .pointerInput(activeTool, fields, farm.ownerId, isVisiting) {
                    val tool = activeTool
                    if (tool != null && !isVisiting) {
                        detectDragGestures(
                            onDragStart = { startPt ->
                                pendingSwipeIds.clear()
                                val wp = screenToWorld(startPt)
                                val hit = FarmWorldLayout.findFieldAt(wp, fields)
                                if (hit != null) {
                                    when (tool) {
                                        is SwipeTool.Plant -> if (hit.isEmpty && hit.id !in pendingSwipeIds) {
                                            pendingSwipeIds.add(hit.id)
                                            spawnPop(FarmWorldLayout.fieldCenter(hit.gridCol, hit.gridRow), "کاشت ${tool.crop.labelFa}", OliveGreen)
                                        }
                                        is SwipeTool.Harvest -> if (hit.isReady(nowMs) && hit.id !in pendingSwipeIds) {
                                            pendingSwipeIds.add(hit.id)
                                            spawnPop(FarmWorldLayout.fieldCenter(hit.gridCol, hit.gridRow), "+${hit.crop?.xpReward ?: 5} XP", SaffronGold)
                                        }
                                    }
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val wp = screenToWorld(change.position)
                                val hit = FarmWorldLayout.findFieldAt(wp, fields)
                                if (hit != null && hit.id !in pendingSwipeIds) {
                                    when (tool) {
                                        is SwipeTool.Plant -> if (hit.isEmpty) {
                                            pendingSwipeIds.add(hit.id)
                                            spawnPop(FarmWorldLayout.fieldCenter(hit.gridCol, hit.gridRow), "کاشت ${tool.crop.labelFa}", OliveGreen)
                                        }
                                        is SwipeTool.Harvest -> if (hit.isReady(nowMs)) {
                                            pendingSwipeIds.add(hit.id)
                                            spawnPop(FarmWorldLayout.fieldCenter(hit.gridCol, hit.gridRow), "+${hit.crop?.xpReward ?: 5} XP", SaffronGold)
                                        }
                                    }
                                }
                            },
                            onDragEnd = { commitSwipeBatch(tool) },
                            onDragCancel = { pendingSwipeIds.clear() }
                        )
                    }
                }
                .pointerInput(fields, pens, machines, isVisiting, activeTool) {
                    detectTapGestures { tapPt ->
                        val wp = screenToWorld(tapPt)
                        // Check field hit first
                        val hitField = FarmWorldLayout.findFieldAt(wp, fields)
                        if (hitField != null) {
                            val center = FarmWorldLayout.fieldCenter(hitField.gridCol, hitField.gridRow)
                            if (isVisiting) {
                                if (!hitField.isEmpty && !hitField.watered && !hitField.isReady(nowMs)) {
                                    onWaterField(hitField.id)
                                    spawnPop(center, "+۱۵ سکه", TurquoisePrimary)
                                } else {
                                    spawnPop(center, if (hitField.watered) "آبیاری شده" else "در حال رشد", Color.White)
                                }
                                return@detectTapGestures
                            }
                            // Active swipe tool allows quick tap-planting/harvesting too
                            val tool = activeTool
                            if (tool is SwipeTool.Plant && hitField.isEmpty) {
                                onPlantBatch(listOf(hitField.id), tool.crop)
                                spawnPop(center, "کاشت ${tool.crop.labelFa}", OliveGreen)
                                return@detectTapGestures
                            }
                            if (tool is SwipeTool.Harvest && hitField.isReady(nowMs)) {
                                onHarvestBatch(listOf(hitField.id))
                                spawnPop(center, "+${hitField.crop?.xpReward ?: 5} XP", SaffronGold)
                                return@detectTapGestures
                            }
                            radialPopup = when {
                                hitField.isEmpty -> RadialPopup(hitField.id, center, RadialPopup.Mode.SEED)
                                hitField.isReady(nowMs) -> RadialPopup(hitField.id, center, RadialPopup.Mode.HARVEST)
                                else -> {
                                    val secs = ((hitField.readyAtMs - nowMs).coerceAtLeast(0L) / 1000L)
                                    spawnPop(center, "${secs}ث باقی‌مانده", Color.White)
                                    null
                                }
                            }
                            return@detectTapGestures
                        }

                        // Animal pen hit
                        val hitPenSpot = FarmWorldLayout.findPenAt(wp)
                        if (hitPenSpot != null) {
                            radialPopup = null
                            if (!isVisiting) {
                                val pen = pens.firstOrNull { it.kind == hitPenSpot.kind }
                                if (pen != null) {
                                    triggerBounce("pen_${pen.kind.key}")
                                    onPenClick(pen)
                                    val label = if (pen.effectiveStatus(nowMs) == "ready") "+${pen.kind.productItem.labelFa}" else pen.kind.labelFa
                                    spawnPop(hitPenSpot.rect.topCenter, label, SaffronGold)
                                }
                            }
                            return@detectTapGestures
                        }

                        // Building hit
                        val hitBuilding = FarmWorldLayout.findBuildingAt(wp, truckOffsetX.value)
                        if (hitBuilding != null) {
                            radialPopup = null
                            triggerBounce("bld_${hitBuilding.kind.name}")
                            if (!isVisiting || hitBuilding.kind == FarmInteractiveKind.SHOP) {
                                onBuildingClick(hitBuilding.kind)
                            } else {
                                spawnPop(hitBuilding.rect.topCenter, hitBuilding.labelFa, Color.White)
                            }
                            return@detectTapGestures
                        }

                        radialPopup = null
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val tx = viewW / 2f + panX - (FarmWorldLayout.WORLD_W / 2f) * effScale
                val ty = viewH / 2f + panY - (FarmWorldLayout.WORLD_H / 2f) * effScale

                withTransform({
                    translate(tx, ty)
                    scale(effScale, effScale, Offset.Zero)
                }) {
                    // 1. Hand-painted meadow backdrop
                    drawImage(
                        image = sprites.meadow,
                        dstSize = IntSize(FarmWorldLayout.WORLD_W.toInt(), FarmWorldLayout.WORLD_H.toInt())
                    )

                    // 2. Animated water shimmer along the upper-left river
                    drawRiverShimmers(ambientPhase)

                    // 3. Soft drifting cloud shadows
                    val cloudShift = ((ambientPhase / (2f * PI.toFloat())) * 1800f) % 1900f - 250f
                    drawOval(
                        color = Color(0x140E2A1A),
                        topLeft = Offset(cloudShift, 190f),
                        size = Size(340f, 110f)
                    )
                    drawOval(
                        color = Color(0x120E2A1A),
                        topLeft = Offset((cloudShift + 820f) % 1900f - 250f, 380f),
                        size = Size(290f, 92f)
                    )

                    // 4. Upper farm buildings (Farmhouse, Barn, Silo) + Right Machines
                    for (spot in FarmWorldLayout.buildings) {
                        val bScale = if (bounceKey == "bld_${spot.kind.name}") bounceScale.value else 1f
                        if (spot.kind == FarmInteractiveKind.ORDER_BOARD || spot.kind == FarmInteractiveKind.SHOP) continue
                        drawBuildingWithShadow(spot, sprites, bScale, machines, nowMs, ambientPhase, sailAngle, openListingsCount)
                    }

                    // 5. Perspective 4×3 tilled crop beds
                    for (field in fields) {
                        val pending = field.id in pendingSwipeIds
                        drawCropField(field, nowMs, ambientPhase, pending, isVisiting)
                    }

                    // 6. Livestock pens with fences & hopping animals
                    for (penSpot in FarmWorldLayout.animalPens) {
                        val pen = pens.firstOrNull { it.kind == penSpot.kind }
                        val bScale = if (bounceKey == "pen_${penSpot.kind.key}") bounceScale.value else 1f
                        drawAnimalPen(penSpot, pen, sprites, bScale, bobPhase, nowMs)
                    }

                    // 7. Foreground Order Board, Animated Delivery Truck, and Roadside Shop
                    FarmWorldLayout.buildings.filter {
                        it.kind == FarmInteractiveKind.ORDER_BOARD || it.kind == FarmInteractiveKind.SHOP
                    }.forEach { spot ->
                        val bScale = if (bounceKey == "bld_${spot.kind.name}") bounceScale.value else 1f
                        drawBuildingWithShadow(spot, sprites, bScale, machines, nowMs, ambientPhase, sailAngle, openListingsCount)
                    }

                    // Animated pickup truck along the golden dirt road
                    val truckX = FarmWorldLayout.truckParkRect.left + truckOffsetX.value
                    val truckY = FarmWorldLayout.truckParkRect.top + FarmWorldLayout.roadYOffset(truckX + 89f)
                    val tRect = Rect(
                        truckX,
                        truckY,
                        truckX + FarmWorldLayout.truckParkRect.width,
                        truckY + FarmWorldLayout.truckParkRect.height
                    )
                    drawOval(
                        color = Color(0x45000000),
                        topLeft = Offset(tRect.left + 12f, tRect.bottom - 28f),
                        size = Size(tRect.width - 24f, 28f)
                    )
                    val tBounce = if (bounceKey == "bld_TRUCK") bounceScale.value else 1f
                    val chug = if (truckOffsetX.value != 0f) sin(ambientPhase * 16f) * 3f else 0f
                    withTransform({
                        translate(0f, chug)
                        scale(tBounce, 2f - tBounce, tRect.bottomCenter)
                    }) {
                        drawImage(
                            image = sprites.truck,
                            dstOffset = IntOffset(tRect.left.roundToInt(), tRect.top.roundToInt()),
                            dstSize = IntSize(tRect.width.roundToInt(), tRect.height.roundToInt())
                        )
                    }

                    // 8. Soft floating birds across the sunlit valley sky
                    drawAmbientBirds(ambientPhase)

                    // 9. Floating "+XP" / harvest feedback popups
                    drawFloatingPops(pops, nowMs)
                }
            }

            // Floating radial seed/sickle bubble right above the tapped plot
            radialPopup?.let { popup ->
                val sp = worldToScreen(popup.worldPos)
                val xPx = (sp.x - with(density) { 108.dp.toPx() }).roundToInt().coerceIn(12, (viewW - with(density) { 216.dp.toPx() }).roundToInt().coerceAtLeast(12))
                val yPx = (sp.y - with(density) { 78.dp.toPx() }).roundToInt().coerceAtLeast(64)

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = WarmParchment.copy(alpha = 0.96f),
                    shadowElevation = 10.dp,
                    border = BorderStroke(2.dp, SaffronGold),
                    modifier = Modifier.offset { IntOffset(xPx, yPx) }
                ) {
                    if (popup.mode == RadialPopup.Mode.SEED) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FarmItem.crops.forEach { crop ->
                                val tint = cropColor(crop)
                                Surface(
                                    onClick = {
                                        activeTool = SwipeTool.Plant(crop)
                                        radialPopup = null
                                        // Also immediately plant the tapped field for instant satisfaction
                                        onPlantBatch(listOf(popup.fieldId), crop)
                                        spawnPop(popup.worldPos, "کاشت ${crop.labelFa}", tint)
                                    },
                                    shape = CircleShape,
                                    color = tint.copy(alpha = 0.16f),
                                    modifier = Modifier.minimumInteractiveComponentSize().size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(cropIcon(crop), contentDescription = crop.labelFa, tint = tint, modifier = Modifier.size(18.dp))
                                            Text(crop.labelFa, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = WarmCharcoal, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .clickable {
                                    activeTool = SwipeTool.Harvest
                                    radialPopup = null
                                    onHarvestBatch(listOf(popup.fieldId))
                                    spawnPop(popup.worldPos, "درو شد!", SaffronGold)
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Agriculture, contentDescription = "داس برداشت", tint = SaffronGold, modifier = Modifier.size(24.dp))
                            Text("برداشت با داس (بکشید)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = WarmCharcoal)
                        }
                    }
                }
            }

            // Active swipe tool banner at top center
            activeTool?.let { tool ->
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (tool is SwipeTool.Harvest) SaffronGold else OliveGreen,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .testTag("active_swipe_tool_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (tool is SwipeTool.Harvest) Icons.Rounded.Agriculture else Icons.Rounded.Grass,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when (tool) {
                                is SwipeTool.Plant -> "انگشت را روی زمین‌های خالی بکشید (${tool.crop.labelFa})"
                                is SwipeTool.Harvest -> "داس را روی محصولات طلایی بکشید"
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(2.dp))
                        Surface(
                            onClick = { activeTool = null },
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier.minimumInteractiveComponentSize().size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Close, contentDescription = "خروج از حالت کشیدن", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawRiverShimmers(phase: Float) {
    val glints = listOf(
        Offset(150f, 368f), Offset(270f, 318f), Offset(435f, 222f), Offset(520f, 152f)
    )
    glints.forEachIndexed { idx, base ->
        val wave = sin(phase * 2.5f + idx * 1.4f)
        drawLine(
            color = Color.White.copy(alpha = 0.45f + wave * 0.2f),
            start = Offset(base.x - 16f + wave * 8f, base.y),
            end = Offset(base.x + 18f + wave * 8f, base.y - 6f),
            strokeWidth = 4f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawBuildingWithShadow(
    spot: FarmBuildingSpot,
    sprites: HayDaySpriteAtlas,
    bounceScale: Float,
    machines: List<ProductionMachine>,
    nowMs: Long,
    ambientPhase: Float,
    sailAngle: Float,
    openListingsCount: Int
) {
    val r = spot.rect
    // Soft grounded oval contact shadow
    drawOval(
        color = Color(0x3D1B2A0F),
        topLeft = Offset(r.left + r.width * 0.08f, r.bottom - 26f),
        size = Size(r.width * 0.84f, 32f)
    )
    val sprite = when (spot.kind) {
        FarmInteractiveKind.FARMHOUSE -> sprites.farmhouse
        FarmInteractiveKind.BARN -> sprites.barn
        FarmInteractiveKind.SILO -> sprites.silo
        FarmInteractiveKind.MILL -> sprites.mill
        FarmInteractiveKind.BAKERY -> sprites.bakery
        FarmInteractiveKind.DAIRY -> sprites.dairy
        FarmInteractiveKind.ORDER_BOARD -> sprites.orderBoard
        FarmInteractiveKind.SHOP -> sprites.shop
        FarmInteractiveKind.TRUCK -> sprites.truck
    }
    withTransform({
        scale(bounceScale, 2f - bounceScale, r.bottomCenter)
    }) {
        drawImage(
            image = sprite,
            dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()),
            dstSize = IntSize(r.width.roundToInt(), r.height.roundToInt())
        )
    }

    // Machine-specific life animations & badges
    val machineKind = when (spot.kind) {
        FarmInteractiveKind.MILL -> MachineKind.MILL
        FarmInteractiveKind.BAKERY -> MachineKind.BAKERY
        FarmInteractiveKind.DAIRY -> MachineKind.DAIRY
        else -> null
    }
    if (machineKind != null) {
        val m = machines.firstOrNull { it.kind == machineKind }
        val active = m?.activeItem(nowMs)
        val readyCount = m?.readyCount(nowMs) ?: 0
        if (machineKind == MachineKind.MILL && active != null) {
            // Subtle spinning wind shimmer ring on the windmill
            val hub = Offset(r.left + r.width * 0.49f, r.top + r.height * 0.36f)
            withTransform({ rotate(sailAngle, hub) }) {
                drawLine(Color(0x88FFF6DC), Offset(hub.x - 42f, hub.y), Offset(hub.x + 42f, hub.y), 4f, StrokeCap.Round)
                drawLine(Color(0x88FFF6DC), Offset(hub.x, hub.y - 42f), Offset(hub.x, hub.y + 42f), 4f, StrokeCap.Round)
            }
        }
        if ((machineKind == MachineKind.BAKERY || machineKind == MachineKind.DAIRY) && active != null) {
            // Cozy rising oven smoke / steam puffs
            repeat(3) { i ->
                val p = ((ambientPhase * 0.7f + i * 2.1f) % (2f * PI.toFloat())) / (2f * PI.toFloat())
                drawCircle(
                    color = Color.White.copy(alpha = (1f - p) * 0.55f),
                    radius = 7f + p * 12f,
                    center = Offset(r.center.x + sin(p * 8f + i) * 10f, r.top + 8f - p * 46f)
                )
            }
        }
        if (readyCount > 0) {
            drawStatusBubble(Offset(r.center.x, r.top - 10f + sin(ambientPhase * 4f) * 4f), SaffronGold, "$readyCount")
        } else if (active != null) {
            // Progress arc
            val p = active.progress(nowMs)
            val c = Offset(r.center.x, r.top + 4f)
            drawCircle(Color(0xCC2B2118), 16f, c)
            drawArc(
                color = TurquoisePrimary,
                startAngle = -90f,
                sweepAngle = 360f * p,
                useCenter = false,
                topLeft = Offset(c.x - 13f, c.y - 13f),
                size = Size(26f, 26f),
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )
        }
    }

    if (spot.kind == FarmInteractiveKind.SHOP && openListingsCount > 0) {
        drawStatusBubble(Offset(r.right - 22f, r.top + 12f + sin(ambientPhase * 4f) * 3f), PomegranateRed, "$openListingsCount")
    }
}

private fun DrawScope.drawCropField(
    field: FarmField,
    nowMs: Long,
    ambientPhase: Float,
    isPendingSwipe: Boolean,
    isVisiting: Boolean
) {
    val r = FarmWorldLayout.fieldRect(field.gridCol, field.gridRow)
    val shear = 11f
    val path = Path().apply {
        moveTo(r.left + shear, r.top)
        lineTo(r.right + shear, r.top)
        lineTo(r.right - shear, r.bottom)
        lineTo(r.left - shear, r.bottom)
        close()
    }
    // Rich soil bed base
    val soilColor = when {
        field.watered -> Color(0xFF5D3A21)
        field.isEmpty -> Color(0xFF9C6941)
        else -> Color(0xFF7D4E2B)
    }
    drawPath(path, color = Color(0x451D2C10))
    drawPath(path, color = soilColor)
    drawPath(path, color = if (isPendingSwipe) SaffronGold else Color(0xFF5B371B), style = Stroke(width = if (isPendingSwipe) 4f else 2.5f))

    // Furrow stripes inside tilled plot
    for (row in 1..3) {
        val fy = r.top + (r.height / 4f) * row
        val sx = shear * (1f - 2f * (row / 4f))
        drawLine(
            color = Color(0x382F1909),
            start = Offset(r.left + 8f + sx, fy),
            end = Offset(r.right - 8f + sx, fy),
            strokeWidth = 2.5f,
            cap = StrokeCap.Round
        )
    }

    val crop = field.crop ?: return
    val prog = field.progress(nowMs)
    val ready = field.isReady(nowMs)
    val sway = sin(ambientPhase * 3f + field.gridCol + field.gridRow * 0.7f) * 3f
    val tint = cropColor(crop)

    when {
        prog < 0.45f -> {
            // Stage 1: Cute fresh sprouts
            for (c in 0..3) {
                for (rr in 0..1) {
                    val cx = r.left + 20f + c * 22f
                    val cy = r.top + 17f + rr * 21f
                    drawCircle(Color(0xFF5BB247), 6.5f, Offset(cx + sway * 0.3f, cy))
                    drawCircle(Color(0xFF8BE05F), 3.2f, Offset(cx - 2f + sway * 0.3f, cy - 2f))
                }
            }
        }
        !ready -> {
            // Stage 2: Leafy growing rows
            for (c in 0..3) {
                for (rr in 0..1) {
                    val cx = r.left + 19f + c * 22f
                    val cy = r.top + 16f + rr * 20f
                    drawOval(Color(0xFF3E8E3A), Offset(cx - 10f + sway * 0.6f, cy - 8f), Size(20f, 15f))
                    drawCircle(tint.copy(alpha = 0.75f), 4.5f, Offset(cx + sway, cy - 6f))
                }
            }
        }
        else -> {
            // Stage 3: Full shimmering ripe harvest!
            val glow = 0.25f + (sin(ambientPhase * 5f + field.gridCol) + 1f) * 0.14f
            drawPath(path, color = SaffronGold.copy(alpha = glow))
            for (c in 0..4) {
                for (rr in 0..2) {
                    val cx = r.left + 14f + c * 19f
                    val cy = r.top + 11f + rr * 15f
                    drawCircle(tint, 8.5f, Offset(cx + sway, cy - 4f))
                    drawCircle(Color(0x88FFF8D6), 3.5f, Offset(cx - 2f + sway, cy - 6f))
                }
            }
        }
    }

    // Watered droplet or thirsty neighbor help badge
    if (field.watered) {
        drawCircle(TurquoisePrimary, 8f, Offset(r.right - 6f, r.top + 6f))
    } else if (isVisiting && !ready) {
        val pulse = 10f + sin(ambientPhase * 5f) * 2.5f
        drawCircle(Color(0xFF29B6F6), pulse, Offset(r.center.x, r.top - 4f))
        drawCircle(Color.White, 4f, Offset(r.center.x - 2f, r.top - 6f))
    }
}

private fun DrawScope.drawAnimalPen(
    spot: AnimalPenSpot,
    pen: AnimalPen?,
    sprites: HayDaySpriteAtlas,
    bounceScale: Float,
    bobPhase: Float,
    nowMs: Long
) {
    val r = spot.rect
    // Soft enclosed meadow tint & back fence rails
    drawRoundRect(
        color = Color(0x284D7E28),
        topLeft = r.topLeft,
        size = r.size,
        cornerRadius = CornerRadius(24f, 24f)
    )
    drawFenceRect(r, backOnly = true)

    val sprite = sprites.spriteForAnimal(spot.kind)
    val count = pen?.count ?: 2
    val aSize = when (spot.kind) {
        AnimalKind.CHICKEN -> 54f
        AnimalKind.COW -> 84f
        AnimalKind.SHEEP -> 70f
    }

    withTransform({
        scale(bounceScale, 2f - bounceScale, r.center)
    }) {
        repeat(count.coerceAtMost(3)) { idx ->
            val fx = when (count) {
                1 -> 0.5f
                2 -> if (idx == 0) 0.3f else 0.7f
                else -> 0.22f + idx * 0.28f
            }
            val fy = if (idx % 2 == 0) 0.52f else 0.66f
            val hop = kotlin.math.abs(sin(bobPhase + idx * 1.3f + spot.kind.ordinal)) * 6f
            val cx = r.left + r.width * fx + sin(bobPhase * 0.6f + idx) * 6f
            val cy = r.top + r.height * fy - hop
            drawOval(Color(0x351B2A0F), Offset(cx - aSize * 0.32f, cy + aSize * 0.22f), Size(aSize * 0.64f, 12f))
            drawImage(
                image = sprite,
                dstOffset = IntOffset((cx - aSize / 2f).roundToInt(), (cy - aSize / 2f).roundToInt()),
                dstSize = IntSize(aSize.roundToInt(), aSize.roundToInt())
            )
        }
    }

    // Front fence rails
    drawFenceRect(r, backOnly = false)

    // Pen status bubble (Hungry or Product Ready!)
    when (pen?.effectiveStatus(nowMs)) {
        "ready" -> drawStatusBubble(Offset(r.center.x, r.top - 8f - kotlin.math.abs(sin(bobPhase)) * 5f), SaffronGold, "★")
        "hungry" -> drawStatusBubble(Offset(r.center.x, r.top - 6f), TerracottaSecondary, "!")
        "producing" -> {
            val leftSecs = ((pen.readyAtMs - nowMs).coerceAtLeast(0L) / 1000L).toInt()
            drawStatusBubble(Offset(r.center.x, r.top - 6f), TurquoisePrimary, "${leftSecs}s")
        }
    }
}

private fun DrawScope.drawFenceRect(r: Rect, backOnly: Boolean) {
    val wood = Color(0xFF8C5A32)
    val woodLight = Color(0xFFB57C4B)
    val y = if (backOnly) r.top + 8f else r.bottom - 10f
    drawLine(wood, Offset(r.left + 8f, y), Offset(r.right - 8f, y), 6f, StrokeCap.Round)
    drawLine(woodLight, Offset(r.left + 8f, y + 10f), Offset(r.right - 8f, y + 10f), 4.5f, StrokeCap.Round)
    val posts = 5
    for (i in 0..posts) {
        val px = r.left + 8f + (r.width - 16f) * (i.toFloat() / posts)
        drawLine(wood, Offset(px, y - 10f), Offset(px, y + 18f), 7f, StrokeCap.Round)
    }
}

private fun DrawScope.drawStatusBubble(center: Offset, accent: Color, badgeText: String) {
    drawCircle(Color(0xF5FFFDF9), 20f, center)
    drawCircle(accent, 20f, center, style = Stroke(width = 3.5f))
    drawContext.canvas.nativeCanvas.apply {
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(43, 33, 24)
            textSize = 20f
            textAlign = android.graphics.Paint.Align.CENTER
            isFakeBoldText = true
        }
        drawText(badgeText, center.x, center.y + 7f, paint)
    }
}

private fun DrawScope.drawAmbientBirds(phase: Float) {
    val t = phase / (2f * PI.toFloat())
    val bx = (t * 1750f - 100f)
    repeat(2) { i ->
        val x = bx - i * 48f
        val y = 92f + i * 24f + sin(phase * 3f + i) * 14f
        val wing = sin(phase * 10f + i) * 6f
        val path = Path().apply {
            moveTo(x - 10f, y - wing)
            quadraticTo(x - 4f, y - 6f, x, y)
            quadraticTo(x + 4f, y - 6f, x + 10f, y - wing)
        }
        drawPath(path, Color(0x88332B24), style = Stroke(width = 2.5f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawFloatingPops(pops: List<FloatingPop>, nowMs: Long) {
    val paint = android.graphics.Paint().apply {
        isAntiAlias = true
        textSize = 22f
        textAlign = android.graphics.Paint.Align.CENTER
        isFakeBoldText = true
    }
    pops.forEach { pop ->
        val age = ((nowMs - pop.bornAtMs).toFloat() / 1300f).coerceIn(0f, 1f)
        val alpha = ((1f - age) * 255f).roundToInt().coerceIn(0, 255)
        val py = pop.worldPos.y - 26f - age * 54f
        drawContext.canvas.nativeCanvas.apply {
            paint.color = android.graphics.Color.argb(alpha, 35, 25, 18)
            drawText(pop.text, pop.worldPos.x + 1.5f, py + 1.5f, paint)
            paint.color = android.graphics.Color.argb(
                alpha,
                (pop.color.red * 255f).roundToInt(),
                (pop.color.green * 255f).roundToInt(),
                (pop.color.blue * 255f).roundToInt()
            )
            drawText(pop.text, pop.worldPos.x, py, paint)
        }
    }
}

private fun cropColor(crop: FarmItem): Color = when (crop) {
    FarmItem.WHEAT -> SaffronGold
    FarmItem.SAFFRON -> Color(0xFF9C27B0)
    FarmItem.OLIVE -> OliveGreen
    FarmItem.POMEGRANATE -> PomegranateRed
    else -> OliveGreen
}

private fun cropIcon(crop: FarmItem) = when (crop) {
    FarmItem.WHEAT -> Icons.Rounded.Grass
    FarmItem.SAFFRON -> Icons.Rounded.LocalFlorist
    FarmItem.OLIVE -> Icons.Rounded.Park
    FarmItem.POMEGRANATE -> Icons.Rounded.Spa
    else -> Icons.Rounded.WaterDrop
}
