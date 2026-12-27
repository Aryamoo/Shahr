package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.model.BuildingType
import com.example.data.model.CropType
import com.example.data.model.Plot
import com.example.data.model.VillageBiome
import com.example.data.model.VillageSeason
import com.example.data.model.VillageWeather
import com.example.domain.EconomyValidator
import com.example.domain.IsometricMath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal data class BiomePalette(
    val grassTop: Color,
    val grassAlt: Color,
    val ownedTop: Color,
    val soilTop: Color,
    val slabLeft: Color,
    val slabRight: Color,
    val islandEdgeLeft: Color,
    val islandEdgeRight: Color,
    val wallTop: Color,
    val treeDark: Color,
    val treeLight: Color
)

internal fun paletteFor(biome: VillageBiome, season: VillageSeason): BiomePalette {
    val base = when (biome) {
        VillageBiome.ZAGROS -> BiomePalette(
            grassTop = Color(0xFF9EA668),
            grassAlt = Color(0xFF929B5F),
            ownedTop = Color(0xFFBCAA7E),
            soilTop = Color(0xFF8B6342),
            slabLeft = Color(0xFF8D6E52),
            slabRight = Color(0xFF6B5039),
            islandEdgeLeft = Color(0xFF9E7B58),
            islandEdgeRight = Color(0xFF70533A),
            wallTop = Color(0xFFDDC5A2),
            treeDark = Color(0xFF2E5434),
            treeLight = Color(0xFF4F7C4D)
        )
        VillageBiome.DESERT_OASIS -> BiomePalette(
            grassTop = Color(0xFFD2B882),
            grassAlt = Color(0xFFC8AC75),
            ownedTop = Color(0xFFD9C398),
            soilTop = Color(0xFF946941),
            slabLeft = Color(0xFFA07C56),
            slabRight = Color(0xFF785A3B),
            islandEdgeLeft = Color(0xFFB58E62),
            islandEdgeRight = Color(0xFF85623F),
            wallTop = Color(0xFFE7D3B0),
            treeDark = Color(0xFF335E3A),
            treeLight = Color(0xFF5D8953)
        )
        VillageBiome.CASPIAN_GROVE -> BiomePalette(
            grassTop = Color(0xFF749E62),
            grassAlt = Color(0xFF699357),
            ownedTop = Color(0xFFABA77A),
            soilTop = Color(0xFF6D4C35),
            slabLeft = Color(0xFF7D624B),
            slabRight = Color(0xFF5A4534),
            islandEdgeLeft = Color(0xFF8B6E52),
            islandEdgeRight = Color(0xFF614A36),
            wallTop = Color(0xFFD4C1A3),
            treeDark = Color(0xFF214B2D),
            treeLight = Color(0xFF437D49)
        )
        VillageBiome.KHORASAN_PLAIN -> BiomePalette(
            grassTop = Color(0xFFC3AE6D),
            grassAlt = Color(0xFFB9A260),
            ownedTop = Color(0xFFD1BB8B),
            soilTop = Color(0xFF8E5D3B),
            slabLeft = Color(0xFF9C7654),
            slabRight = Color(0xFF735339),
            islandEdgeLeft = Color(0xFFAD825B),
            islandEdgeRight = Color(0xFF7C593C),
            wallTop = Color(0xFFE3CFA9),
            treeDark = Color(0xFF355635),
            treeLight = Color(0xFF5E7E4B)
        )
    }
    return when (season) {
        VillageSeason.WINTER -> base.copy(
            grassTop = blendColor(base.grassTop, Color(0xFFE3EAEF), 0.55f),
            grassAlt = blendColor(base.grassAlt, Color(0xFFD5E0E8), 0.55f),
            ownedTop = blendColor(base.ownedTop, Color(0xFFE0E5E8), 0.42f),
            wallTop = blendColor(base.wallTop, Color(0xFFF0F4F7), 0.45f),
            treeDark = Color(0xFF3E5248),
            treeLight = Color(0xFF728A80)
        )
        VillageSeason.AUTUMN -> base.copy(
            grassTop = blendColor(base.grassTop, Color(0xFFC8934A), 0.32f),
            grassAlt = blendColor(base.grassAlt, Color(0xFFBA823F), 0.32f),
            treeDark = Color(0xFF6B4223),
            treeLight = Color(0xFFC97834)
        )
        VillageSeason.SUMMER -> base.copy(
            grassTop = blendColor(base.grassTop, Color(0xFFD8B974), 0.18f)
        )
        VillageSeason.SPRING -> base
    }
}

private fun blendColor(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f
)

private val AdobeLight = Color(0xFFE7CEAA)
private val AdobeMid = Color(0xFFCFA97A)
private val AdobeShadow = Color(0xFF9F784E)
private val AdobeDeep = Color(0xFF765535)
private val TurquoiseTile = Color(0xFF147A7E)
private val TurquoiseBright = Color(0xFF37B1B5)
private val TurquoiseDark = Color(0xFF0B4E52)
private val TerracottaRoof = Color(0xFFB85D3B)
private val SaffronAccent = Color(0xFFE0A42A)
private val PomegranateAccent = Color(0xFFC03838)
private val TimberDark = Color(0xFF4D3422)
private val StoneLight = Color(0xFFCEC2B0)
private val StoneShadow = Color(0xFF948573)

internal fun diamondPath(cx: Float, cy: Float, hw: Float, hh: Float): Path = Path().apply {
    moveTo(cx, cy - hh)
    lineTo(cx + hw, cy)
    lineTo(cx, cy + hh)
    lineTo(cx - hw, cy)
    close()
}

internal fun DrawScope.drawIsoBox(
    cx: Float,
    baseCy: Float,
    hw: Float,
    hh: Float,
    height: Float,
    topColor: Color,
    leftColor: Color,
    rightColor: Color,
    strokeColor: Color? = null
) {
    val topCy = baseCy - height
    // Left face
    val leftFace = Path().apply {
        moveTo(cx - hw, topCy)
        lineTo(cx, topCy + hh)
        lineTo(cx, baseCy + hh)
        lineTo(cx - hw, baseCy)
        close()
    }
    drawPath(leftFace, leftColor)

    // Right face
    val rightFace = Path().apply {
        moveTo(cx + hw, topCy)
        lineTo(cx, topCy + hh)
        lineTo(cx, baseCy + hh)
        lineTo(cx + hw, baseCy)
        close()
    }
    drawPath(rightFace, rightColor)

    // Top face
    val topFace = diamondPath(cx, topCy, hw, hh)
    drawPath(topFace, topColor)

    if (strokeColor != null) {
        drawPath(topFace, strokeColor, style = Stroke(width = 1.2f))
        drawPath(leftFace, strokeColor.copy(alpha = 0.4f), style = Stroke(width = 0.9f))
        drawPath(rightFace, strokeColor.copy(alpha = 0.4f), style = Stroke(width = 0.9f))
    }
}

internal fun DrawScope.drawIslandPlatform(
    hw: Float,
    hh: Float,
    gridSize: Int,
    palette: BiomePalette,
    animSec: Float
) {
    val pad = 0.48f
    val topPt = IsometricMath.gridToIso(-pad, -pad, hw, hh)
    val rightPt = IsometricMath.gridToIso(gridSize - 1f + pad, -pad, hw, hh)
    val bottomPt = IsometricMath.gridToIso(gridSize - 1f + pad, gridSize - 1f + pad, hw, hh)
    val leftPt = IsometricMath.gridToIso(-pad, gridSize - 1f + pad, hw, hh)

    val depth = hh * 1.15f

    // Ground contact shadow beneath entire raised village plateau
    val shadowPath = Path().apply {
        moveTo(topPt.x, topPt.y + depth + hh * 0.45f)
        lineTo(rightPt.x + hw * 0.16f, rightPt.y + depth + hh * 0.55f)
        lineTo(bottomPt.x, bottomPt.y + depth + hh * 0.65f)
        lineTo(leftPt.x - hw * 0.16f, leftPt.y + depth + hh * 0.55f)
        close()
    }
    drawPath(shadowPath, Color(0x452A1B0E))

    // Left cliff edge
    drawPath(
        Path().apply {
            moveTo(leftPt.x, leftPt.y)
            lineTo(bottomPt.x, bottomPt.y)
            lineTo(bottomPt.x, bottomPt.y + depth)
            lineTo(leftPt.x, leftPt.y + depth)
            close()
        },
        Brush.verticalGradient(listOf(palette.islandEdgeLeft, Color(0xFF513B28)))
    )
    // Right cliff edge
    drawPath(
        Path().apply {
            moveTo(rightPt.x, rightPt.y)
            lineTo(bottomPt.x, bottomPt.y)
            lineTo(bottomPt.x, bottomPt.y + depth)
            lineTo(rightPt.x, rightPt.y + depth)
            close()
        },
        Brush.verticalGradient(listOf(palette.islandEdgeRight, Color(0xFF3E2D1E)))
    )

    // Plateau terrace top surface
    val plateauPath = Path().apply {
        moveTo(topPt.x, topPt.y)
        lineTo(rightPt.x, rightPt.y)
        lineTo(bottomPt.x, bottomPt.y)
        lineTo(leftPt.x, leftPt.y)
        close()
    }
    drawPath(
        plateauPath,
        Brush.linearGradient(
            colors = listOf(palette.wallTop.copy(alpha = 0.92f), blendColor(palette.wallTop, palette.slabLeft, 0.35f)),
            start = Offset(topPt.x, topPt.y),
            end = Offset(bottomPt.x, bottomPt.y)
        )
    )
    drawPath(plateauPath, Color(0x66785A3B), style = Stroke(width = 2f))

    // Low mudbrick parapet corner turrets at back corners for authentic Iranian fortress silhouette
    val cornerPositions = listOf(
        IsometricMath.gridToIso(-0.62f, -0.62f, hw, hh),
        IsometricMath.gridToIso(gridSize - 0.38f, -0.62f, hw, hh),
        IsometricMath.gridToIso(-0.62f, gridSize - 0.38f, hw, hh)
    )
    for (pt in cornerPositions) {
        drawIsoBox(pt.x, pt.y + hh * 0.1f, hw * 0.2f, hh * 0.2f, hh * 0.72f, AdobeLight, AdobeMid, AdobeShadow, AdobeDeep.copy(alpha = 0.3f))
        drawIsoBox(pt.x, pt.y - hh * 0.62f, hw * 0.23f, hh * 0.23f, hh * 0.14f, palette.wallTop, AdobeMid, AdobeShadow)
    }

    // Back border swaying cypress & olive trees
    val sway = sin(animSec * 1.4f) * hw * 0.025f
    val borderTrees = listOf(-0.2f to -0.58f, 1.2f to -0.58f, 2.7f to -0.58f, -0.58f to 0.9f, -0.58f to 2.4f)
    for ((tx, ty) in borderTrees) {
        val pt = IsometricMath.gridToIso(tx, ty, hw, hh)
        drawCypressTree(pt.x, pt.y, hw * 0.16f, hh * 0.85f, palette.treeDark, palette.treeLight, sway)
    }
}

private fun DrawScope.drawCypressTree(
    cx: Float,
    baseY: Float,
    radius: Float,
    height: Float,
    dark: Color,
    light: Color,
    sway: Float
) {
    drawOval(Color(0x3824170B), Offset(cx - radius * 0.9f, baseY - radius * 0.3f), Size(radius * 1.9f, radius * 0.7f))
    drawRect(TimberDark, Offset(cx - radius * 0.16f, baseY - height * 0.25f), Size(radius * 0.32f, height * 0.28f))
    val crown = Path().apply {
        moveTo(cx + sway, baseY - height)
        quadraticTo(cx + radius * 1.15f + sway * 0.5f, baseY - height * 0.45f, cx + radius * 0.72f, baseY - height * 0.18f)
        quadraticTo(cx, baseY - height * 0.05f, cx - radius * 0.72f, baseY - height * 0.18f)
        quadraticTo(cx - radius * 1.15f + sway * 0.5f, baseY - height * 0.45f, cx + sway, baseY - height)
        close()
    }
    drawPath(crown, dark)
    val lit = Path().apply {
        moveTo(cx + sway, baseY - height * 0.97f)
        quadraticTo(cx - radius * 0.9f + sway * 0.4f, baseY - height * 0.45f, cx - radius * 0.45f, baseY - height * 0.22f)
        quadraticTo(cx - radius * 0.05f, baseY - height * 0.42f, cx + sway, baseY - height * 0.97f)
        close()
    }
    drawPath(lit, light)
}

internal fun DrawScope.drawPlotTile(
    plot: Plot,
    currentUserId: String,
    cx: Float,
    cy: Float,
    hw: Float,
    hh: Float,
    palette: BiomePalette,
    isSelected: Boolean,
    isMoveSource: Boolean,
    isHighlightedTarget: Boolean,
    animSec: Float,
    nowMs: Long
) {
    val isOwned = !plot.publicEmpty
    val isMine = isOwned && plot.ownerId == currentUserId
    val isChecker = ((plot.gridX + plot.gridY) % 2L == 0L)

    val topCol = when {
        plot.hasCrop -> palette.soilTop
        isMine -> if (isChecker) palette.ownedTop else blendColor(palette.ownedTop, Color(0xFFAFA077), 0.35f)
        isOwned -> blendColor(palette.ownedTop, StoneLight, 0.35f)
        else -> if (isChecker) palette.grassTop else palette.grassAlt
    }
    val tileHw = hw * 0.92f
    val tileHh = hh * 0.92f
    val slabH = hh * 0.26f

    // Individual earthen plot slab
    drawIsoBox(
        cx = cx,
        baseCy = cy + slabH * 0.35f,
        hw = tileHw,
        hh = tileHh,
        height = slabH,
        topColor = topCol,
        leftColor = if (isMine) AdobeShadow else palette.slabLeft,
        rightColor = if (isMine) AdobeDeep else palette.slabRight,
        strokeColor = Color(0x40543B24)
    )

    val surfaceCy = cy - slabH * 0.65f

    // Subtle stone courtyard border for player's own plots
    if (isMine && !plot.hasCrop) {
        drawPath(diamondPath(cx, surfaceCy, tileHw * 0.9f, tileHh * 0.9f), TurquoiseTile.copy(alpha = 0.28f), style = Stroke(width = 1.6f))
    }

    // Pulsing turquoise highlight when picking a plot for Build or Move target
    if (isHighlightedTarget) {
        val pulse = 0.38f + 0.28f * sin(animSec * 5f)
        drawPath(diamondPath(cx, surfaceCy, tileHw * 0.96f, tileHh * 0.96f), TurquoiseBright.copy(alpha = pulse))
        drawPath(diamondPath(cx, surfaceCy, tileHw * 0.96f, tileHh * 0.96f), TurquoiseTile, style = Stroke(width = 2.6f))
    }

    // Selection diamond ring (golden saffron)
    if (isSelected) {
        val glow = 0.65f + 0.3f * sin(animSec * 4.5f)
        drawPath(diamondPath(cx, surfaceCy, tileHw * 1.0f, tileHh * 1.0f), SaffronAccent.copy(alpha = glow), style = Stroke(width = 3.2f))
    }

    // Plot contents (skip full opaque draw if lifted as Move source; draw faded footprint)
    val liftY = if (isMoveSource) hh * 0.62f + sin(animSec * 5.2f) * hh * 0.08f else 0f
    if (isMoveSource) {
        drawOval(Color(0x5522140A), Offset(cx - hw * 0.45f, surfaceCy - hh * 0.22f), Size(hw * 0.9f, hh * 0.48f))
    }

    val drawCy = surfaceCy - liftY

    when {
        plot.hasBuilding -> {
            drawIranianBuilding(
                type = plot.effectiveBuilding,
                level = plot.effectiveBuildingLevel.coerceAtLeast(1L),
                cx = cx,
                cy = drawCy,
                hw = tileHw,
                hh = tileHh,
                animSec = animSec
            )
        }
        plot.hasCrop -> {
            drawCropField(
                plot = plot,
                cx = cx,
                cy = drawCy,
                hw = tileHw,
                hh = tileHh,
                animSec = animSec,
                nowMs = nowMs
            )
        }
        plot.publicEmpty -> {
            // Subtle wooden for-sale stake sign on empty public plots
            drawLine(TimberDark, Offset(cx, drawCy + hh * 0.05f), Offset(cx, drawCy - hh * 0.42f), strokeWidth = 3f)
            drawRoundRect(
                color = AdobeLight,
                topLeft = Offset(cx - hw * 0.22f, drawCy - hh * 0.54f),
                size = Size(hw * 0.44f, hh * 0.26f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = SaffronAccent,
                topLeft = Offset(cx - hw * 0.22f, drawCy - hh * 0.54f),
                size = Size(hw * 0.44f, hh * 0.26f),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = 1.6f)
            )
        }
    }

    // Small neighbor ownership crest if owned by someone else
    if (isOwned && !isMine) {
        drawCircle(TurquoiseTile, radius = hw * 0.09f, center = Offset(cx - hw * 0.46f, surfaceCy - hh * 0.1f))
        drawCircle(Color(0xFFFAF4EA), radius = hw * 0.045f, center = Offset(cx - hw * 0.46f, surfaceCy - hh * 0.1f))
    }

    // Floating harvest ready shimmer OR thirsty water droplet
    if (plot.hasCrop) {
        val ready = plot.readyForHarvest(nowMs)
        val bob = sin(animSec * 4.2f + plot.gridX + plot.gridY) * hh * 0.09f
        if (ready) {
            val badgeY = drawCy - hh * 1.12f + bob
            drawCircle(Color(0x55E0A42A), radius = hw * 0.22f, center = Offset(cx, badgeY))
            drawCircle(SaffronAccent, radius = hw * 0.15f, center = Offset(cx, badgeY))
            drawCircle(Color(0xFFFFF5D4), radius = hw * 0.08f, center = Offset(cx, badgeY))
        } else if (!plot.watered && !isMine) {
            val badgeY = drawCy - hh * 0.95f + bob
            drawCircle(Color(0xFFFAF4EA), radius = hw * 0.14f, center = Offset(cx, badgeY))
            val drop = Path().apply {
                moveTo(cx, badgeY - hw * 0.09f)
                quadraticTo(cx + hw * 0.09f, badgeY + hw * 0.02f, cx, badgeY + hw * 0.09f)
                quadraticTo(cx - hw * 0.09f, badgeY + hw * 0.02f, cx, badgeY - hw * 0.09f)
                close()
            }
            drawPath(drop, TurquoiseBright)
        }
    }
}

private fun DrawScope.drawCropField(
    plot: Plot,
    cx: Float,
    cy: Float,
    hw: Float,
    hh: Float,
    animSec: Float,
    nowMs: Long
) {
    val crop = plot.parsedCrop
    val progress = if (plot.readyAtMs > plot.plantedAtMs) {
        ((nowMs - plot.plantedAtMs).toFloat() / (plot.readyAtMs - plot.plantedAtMs).toFloat()).coerceIn(0f, 1f)
    } else 1f

    // Plowed soil furrows
    val furrowColor = if (plot.watered) Color(0xFF513420) else Color(0xFF6B472B)
    for (i in -2..2) {
        val t = i * 0.22f
        val start = Offset(cx - hw * 0.56f + t * hw * 0.5f, cy + t * hh * 0.72f)
        val end = Offset(cx + hw * 0.12f + t * hw * 0.5f, cy - hh * 0.34f + t * hh * 0.72f)
        drawLine(furrowColor, start, end, strokeWidth = 3.2f)
    }

    val cropColor = when (crop) {
        CropType.WHEAT -> blendColor(Color(0xFF5D9445), Color(0xFFE3B63D), progress)
        CropType.SAFFRON -> blendColor(Color(0xFF4D8A46), Color(0xFF9E56B0), progress)
        CropType.OLIVE -> Color(0xFF4D7743)
        CropType.POMEGRANATE -> Color(0xFF3E6C3B)
        CropType.NONE -> return
    }
    val sway = sin(animSec * 2.8f + plot.gridX) * hw * 0.02f
    val stalkH = hh * (0.28f + progress * 0.55f)

    // Draw rows of plants in isometric cluster
    val offsets = listOf(
        -0.32f to -0.1f, -0.08f to -0.22f, 0.18f to -0.12f,
        -0.22f to 0.1f, 0.03f to 0f, 0.28f to 0.08f,
        -0.02f to 0.22f
    )
    for ((ox, oy) in offsets) {
        val px = cx + ox * hw
        val py = cy + oy * hh
        drawOval(Color(0x281D120A), Offset(px - hw * 0.08f, py - hh * 0.05f), Size(hw * 0.16f, hh * 0.1f))
        if (crop == CropType.WHEAT || crop == CropType.SAFFRON) {
            drawLine(cropColor, Offset(px, py), Offset(px + sway, py - stalkH), strokeWidth = 4f)
            drawCircle(
                if (crop == CropType.SAFFRON && progress > 0.65f) Color(0xFFD64550) else cropColor,
                radius = hw * (0.045f + progress * 0.03f),
                center = Offset(px + sway, py - stalkH)
            )
        } else {
            drawLine(TimberDark, Offset(px, py), Offset(px, py - stalkH * 0.5f), strokeWidth = 3.5f)
            drawCircle(cropColor, radius = hw * (0.09f + progress * 0.05f), center = Offset(px + sway * 0.5f, py - stalkH * 0.72f))
            if (progress > 0.5f) {
                val fruitCol = if (crop == CropType.POMEGRANATE) PomegranateAccent else Color(0xFFB3BA50)
                drawCircle(fruitCol, radius = hw * 0.032f, center = Offset(px + hw * 0.04f, py - stalkH * 0.65f))
                drawCircle(fruitCol, radius = hw * 0.028f, center = Offset(px - hw * 0.045f, py - stalkH * 0.78f))
            }
        }
    }
}

private fun DrawScope.drawIranianBuilding(
    type: BuildingType,
    level: Long,
    cx: Float,
    cy: Float,
    hw: Float,
    hh: Float,
    animSec: Float
) {
    // Soft ground contact shadow
    drawOval(Color(0x4026180B), Offset(cx - hw * 0.62f, cy - hh * 0.34f), Size(hw * 1.24f, hh * 0.72f))

    when (type) {
        BuildingType.HOUSE -> {
            val h = hh * (0.95f + (level.coerceAtMost(6L) * 0.12f))
            // Stone plinth
            drawIsoBox(cx, cy + hh * 0.05f, hw * 0.62f, hh * 0.62f, hh * 0.18f, StoneLight, StoneShadow, Color(0xFF706354))
            // Main adobe house body
            drawIsoBox(cx, cy - hh * 0.12f, hw * 0.56f, hh * 0.56f, h, AdobeLight, AdobeMid, AdobeShadow, AdobeDeep.copy(alpha = 0.35f))
            // Roof parapet rim
            drawIsoBox(cx, cy - hh * 0.12f - h, hw * 0.59f, hh * 0.59f, hh * 0.12f, AdobeLight, TerracottaRoof, Color(0xFF8C4126))
            // Persian arched wooden doorway on right face
            val doorX = cx + hw * 0.24f
            val doorY = cy - hh * 0.12f
            drawPath(
                Path().apply {
                    moveTo(doorX - hw * 0.1f, doorY)
                    lineTo(doorX - hw * 0.1f, doorY - hh * 0.4f)
                    quadraticTo(doorX, doorY - hh * 0.56f, doorX + hw * 0.1f, doorY - hh * 0.36f)
                    lineTo(doorX + hw * 0.1f, doorY + hh * 0.04f)
                    close()
                },
                TimberDark
            )
            // Warm glowing stained lattice window on left face
            val winX = cx - hw * 0.28f
            val winY = cy - h * 0.56f
            drawRoundRect(Color(0xFF422C1A), Offset(winX - hw * 0.1f, winY - hh * 0.22f), Size(hw * 0.2f, hh * 0.3f), CornerRadius(6f, 6f))
            drawRoundRect(SaffronAccent.copy(alpha = 0.72f), Offset(winX - hw * 0.07f, winY - hh * 0.18f), Size(hw * 0.14f, hh * 0.22f), CornerRadius(4f, 4f))
            // Turquoise Persian dome unlocks at level >= 2!
            if (level >= 2L) {
                val domeCy = cy - hh * 0.26f - h
                val domeR = hw * (0.28f + (level.coerceAtMost(6L) * 0.02f))
                drawCircle(TurquoiseDark, radius = domeR, center = Offset(cx + domeR * 0.1f, domeCy - domeR * 0.35f))
                drawCircle(
                    Brush.radialGradient(
                        listOf(TurquoiseBright, TurquoiseTile, TurquoiseDark),
                        center = Offset(cx - domeR * 0.22f, domeCy - domeR * 0.65f),
                        radius = domeR * 1.4f
                    ),
                    radius = domeR * 0.96f,
                    center = Offset(cx, domeCy - domeR * 0.38f)
                )
                // Gold finial spire
                drawLine(SaffronAccent, Offset(cx, domeCy - domeR * 1.32f), Offset(cx, domeCy - domeR * 1.65f), strokeWidth = 3f)
                drawCircle(SaffronAccent, radius = 3.5f, center = Offset(cx, domeCy - domeR * 1.68f))
            }
        }
        BuildingType.WINDCATCHER -> {
            // Base courtyard room
            drawIsoBox(cx, cy, hw * 0.56f, hh * 0.56f, hh * 0.58f, AdobeLight, AdobeMid, AdobeShadow)
            // Tall Yazd badgir tower
            val towerH = hh * (1.75f + (level.coerceAtMost(5L) * 0.14f))
            drawIsoBox(cx, cy - hh * 0.52f, hw * 0.32f, hh * 0.32f, towerH, AdobeLight, AdobeMid, AdobeShadow, AdobeDeep.copy(alpha = 0.4f))
            // Iconic vertical air-vent slits on left & right faces
            for (k in -1..1) {
                val lx = cx - hw * 0.16f + k * hw * 0.075f
                drawLine(TimberDark, Offset(lx, cy - hh * 0.8f - towerH * 0.48f), Offset(lx, cy - hh * 0.55f - towerH * 0.9f), strokeWidth = 3f)
                val rx = cx + hw * 0.16f + k * hw * 0.075f
                drawLine(Color(0xFF3A2416), Offset(rx, cy - hh * 0.8f - towerH * 0.48f), Offset(rx, cy - hh * 0.55f - towerH * 0.9f), strokeWidth = 3f)
            }
            // Terracotta windcatcher crown
            drawIsoBox(cx, cy - hh * 0.52f - towerH, hw * 0.37f, hh * 0.37f, hh * 0.14f, TerracottaRoof, Color(0xFF9C472B), Color(0xFF75311B))
        }
        BuildingType.GRANARY -> {
            drawIsoBox(cx, cy, hw * 0.58f, hh * 0.58f, hh * 0.32f, StoneLight, StoneShadow, Color(0xFF6B5E4F))
            // Twin rounded earthen grain domes
            val domeCenters = listOf(cx - hw * 0.2f to cy - hh * 0.36f, cx + hw * 0.18f to cy - hh * 0.28f)
            for ((dx, dy) in domeCenters) {
                drawRoundRect(AdobeMid, Offset(dx - hw * 0.2f, dy - hh * 0.65f), Size(hw * 0.4f, hh * 0.7f), CornerRadius(hw * 0.18f, hw * 0.18f))
                drawCircle(
                    Brush.radialGradient(listOf(AdobeLight, AdobeMid, AdobeShadow)),
                    radius = hw * 0.2f,
                    center = Offset(dx, dy - hh * 0.58f)
                )
            }
            // Golden wheat sacks in front
            drawCircle(SaffronAccent, radius = hw * 0.1f, center = Offset(cx - hw * 0.05f, cy - hh * 0.04f))
            drawCircle(Color(0xFFCFA043), radius = hw * 0.085f, center = Offset(cx + hw * 0.08f, cy + hh * 0.04f))
        }
        BuildingType.BAZAAR -> {
            drawIsoBox(cx, cy, hw * 0.66f, hh * 0.66f, hh * 0.75f, AdobeLight, AdobeMid, AdobeShadow)
            // Striped traditional canopy awning
            val stripeLeft = Path().apply {
                moveTo(cx - hw * 0.68f, cy - hh * 0.52f)
                lineTo(cx, cy - hh * 0.16f)
                lineTo(cx, cy - hh * 0.64f)
                lineTo(cx - hw * 0.56f, cy - hh * 0.9f)
                close()
            }
            drawPath(stripeLeft, TerracottaRoof)
            val stripeRight = Path().apply {
                moveTo(cx + hw * 0.68f, cy - hh * 0.52f)
                lineTo(cx, cy - hh * 0.16f)
                lineTo(cx, cy - hh * 0.64f)
                lineTo(cx + hw * 0.56f, cy - hh * 0.9f)
                close()
            }
            drawPath(stripeRight, SaffronAccent)
            // Miniature woven carpet & spice bowls
            drawRoundRect(PomegranateAccent, Offset(cx - hw * 0.36f, cy - hh * 0.45f), Size(hw * 0.18f, hh * 0.34f), CornerRadius(3f, 3f))
            drawCircle(SaffronAccent, radius = hw * 0.06f, center = Offset(cx + hw * 0.24f, cy - hh * 0.14f))
            drawCircle(TurquoiseBright, radius = hw * 0.055f, center = Offset(cx + hw * 0.38f, cy - hh * 0.2f))
        }
        BuildingType.FOUNTAIN -> {
            // Stone octagonal pool rim
            drawIsoBox(cx, cy, hw * 0.6f, hh * 0.6f, hh * 0.22f, StoneLight, StoneShadow, Color(0xFF706354))
            // Turquoise water basin
            drawPath(diamondPath(cx, cy - hh * 0.24f, hw * 0.48f, hh * 0.46f), TurquoiseTile)
            // Animated concentric water ripple
            val r = (animSec * 0.65f) % 1f
            drawPath(
                diamondPath(cx, cy - hh * 0.24f, hw * (0.1f + r * 0.34f), hh * (0.1f + r * 0.32f)),
                TurquoiseBright.copy(alpha = (1f - r) * 0.85f),
                style = Stroke(width = 2.2f)
            )
            // Center spout jetting droplets
            drawCircle(StoneLight, radius = hw * 0.1f, center = Offset(cx, cy - hh * 0.28f))
            val jetH = hh * (0.38f + sin(animSec * 7f) * 0.08f)
            drawLine(Color(0xFFD9F7F8), Offset(cx, cy - hh * 0.34f), Offset(cx, cy - hh * 0.34f - jetH), strokeWidth = 3f)
            drawCircle(Color(0xFFFFFFFF), radius = 3.5f, center = Offset(cx, cy - hh * 0.34f - jetH))
        }
        BuildingType.WELL -> {
            drawOval(StoneShadow, Offset(cx - hw * 0.34f, cy - hh * 0.26f), Size(hw * 0.68f, hh * 0.46f))
            drawOval(StoneLight, Offset(cx - hw * 0.34f, cy - hh * 0.42f), Size(hw * 0.68f, hh * 0.42f))
            drawOval(TurquoiseDark, Offset(cx - hw * 0.22f, cy - hh * 0.33f), Size(hw * 0.44f, hh * 0.26f))
            // Timber posts + pitched shade beam
            drawLine(TimberDark, Offset(cx - hw * 0.28f, cy - hh * 0.22f), Offset(cx - hw * 0.28f, cy - hh * 1.15f), strokeWidth = 4.5f)
            drawLine(TimberDark, Offset(cx + hw * 0.28f, cy - hh * 0.22f), Offset(cx + hw * 0.28f, cy - hh * 1.15f), strokeWidth = 4.5f)
            drawLine(TerracottaRoof, Offset(cx - hw * 0.4f, cy - hh * 1.12f), Offset(cx + hw * 0.4f, cy - hh * 1.12f), strokeWidth = 7f)
            // Hanging rope & copper bucket
            drawLine(Color(0xFFC2A374), Offset(cx, cy - hh * 1.08f), Offset(cx, cy - hh * 0.48f), strokeWidth = 2f)
            drawCircle(Color(0xFFB56E3D), radius = hw * 0.075f, center = Offset(cx, cy - hh * 0.46f))
        }
        BuildingType.GARDEN -> {
            // Low courtyard garden floor
            drawPath(diamondPath(cx, cy - hh * 0.02f, hw * 0.66f, hh * 0.64f), Color(0xFF5D8047))
            drawPath(diamondPath(cx, cy - hh * 0.02f, hw * 0.66f, hh * 0.64f), AdobeMid, style = Stroke(width = 3f))
            val sway = sin(animSec * 1.8f) * hw * 0.02f
            val trees = listOf(-0.26f to -0.1f, 0.24f to -0.08f, 0f to 0.14f)
            for ((tx, ty) in trees) {
                val px = cx + tx * hw
                val py = cy + ty * hh
                drawLine(TimberDark, Offset(px, py), Offset(px, py - hh * 0.48f), strokeWidth = 4.5f)
                drawCircle(Color(0xFF2D5532), radius = hw * 0.22f, center = Offset(px + sway, py - hh * 0.62f))
                drawCircle(Color(0xFF4F824B), radius = hw * 0.16f, center = Offset(px - hw * 0.06f + sway, py - hh * 0.72f))
                // Ruby pomegranates
                drawCircle(PomegranateAccent, radius = hw * 0.045f, center = Offset(px + hw * 0.07f + sway, py - hh * 0.58f))
                drawCircle(PomegranateAccent, radius = hw * 0.04f, center = Offset(px - hw * 0.08f + sway, py - hh * 0.66f))
            }
        }
        BuildingType.NONE -> Unit
    }

    // Compact level badge on upgraded buildings
    if (level >= 2L) {
        val bx = cx + hw * 0.42f
        val by = cy - hh * 0.18f
        drawCircle(TurquoiseDark, radius = hw * 0.12f, center = Offset(bx, by))
        drawCircle(SaffronAccent, radius = hw * 0.095f, center = Offset(bx, by))
    }
}

internal fun DrawScope.drawWeatherParticles(
    weather: VillageWeather,
    animSec: Float
) {
    val w = size.width
    val h = size.height
    when (weather) {
        VillageWeather.RAINY -> {
            for (i in 0 until 32) {
                val seed = i * 73.1f
                val px = ((seed * 19f) + animSec * 140f) % w
                val py = ((seed * 31f) + animSec * 620f) % h
                drawLine(Color(0x66B8E3EA), Offset(px, py), Offset(px - 8f, py + 24f), strokeWidth = 1.8f)
            }
        }
        VillageWeather.SNOWY -> {
            for (i in 0 until 28) {
                val seed = i * 51.7f
                val px = ((seed * 23f) + sin(animSec + i) * 35f + w) % w
                val py = ((seed * 29f) + animSec * 75f) % h
                drawCircle(Color(0xAAFFFFFF), radius = 2.5f + (i % 3), center = Offset(px, py))
            }
        }
        VillageWeather.DUSTY -> {
            for (i in 0 until 24) {
                val seed = i * 41.3f
                val px = ((seed * 37f) + animSec * 90f) % w
                val py = ((seed * 19f) + sin(animSec * 0.7f + i) * 20f + h) % h
                drawCircle(Color(0x44C99E67), radius = 3.5f + (i % 4), center = Offset(px, py))
            }
        }
        VillageWeather.SUNNY, VillageWeather.BREEZY -> {
            // Subtle warm golden pollen / sunlit dust motes
            for (i in 0 until 14) {
                val seed = i * 67.3f
                val px = ((seed * 29f) + animSec * 18f) % w
                val py = ((seed * 23f) + cos(animSec * 0.6f + i) * 24f + h) % h
                val alpha = 0.25f + 0.18f * sin(animSec * 2f + i)
                drawCircle(Color(0xFFFFEAB0).copy(alpha = alpha), radius = 2.6f, center = Offset(px, py))
            }
        }
    }
}

internal fun sortPlotsByDepth(plots: List<Plot>): List<Plot> =
    plots.sortedBy { IsometricMath.depthOrder(it.gridX.toInt(), it.gridY.toInt()) }
