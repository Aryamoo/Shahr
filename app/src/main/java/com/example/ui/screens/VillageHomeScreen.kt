package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Upgrade
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CropType
import com.example.data.model.Plot
import com.example.data.model.UserProfile
import com.example.data.model.Village
import com.example.data.model.VillageNotification
import com.example.domain.EconomyValidator
import com.example.ui.components.ResourceChip
import com.example.ui.components.RoleBadge
import com.example.ui.theme.OliveContainer
import com.example.ui.theme.OliveGreen
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SoftClay
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaSecondary
import com.example.ui.theme.TurquoiseContainer
import com.example.ui.theme.TurquoisePrimary
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VillageHomeScreen(
    user: UserProfile,
    village: Village,
    plots: List<Plot>,
    notifications: List<VillageNotification>,
    onPlant: (Plot, CropType) -> Unit,
    onHarvest: (Plot) -> Unit,
    onHelpNeighbor: (Plot) -> Unit,
    onPurchasePlot: (Plot) -> Unit,
    onUpgradeHouse: (Plot) -> Unit
) {
    var selectedPlot by remember { mutableStateOf<Plot?>(null) }
    var showNotifSheet by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val heroPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_village_hero) else null
    val farmPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_farm_harvest) else null
    val sortedPlots = remember(plots) { plots.sortedWith(compareBy({ it.gridY }, { it.gridX })) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Banner with Village Info & Environment
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                AsyncImage(
                    model = R.drawable.img_village_hero,
                    contentDescription = "منظره روستای ${village.name}",
                    placeholder = heroPreview,
                    error = heroPreview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x331E160F), Color(0xCC1E160F))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoleBadge(user.parsedRole)
                    Surface(
                        color = Color(0xB3FAF4EA),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp)
                        ) {
                            Icon(
                                if (village.weather == "rainy" || village.weather == "snowy") Icons.Rounded.Cloud else Icons.Rounded.WbSunny,
                                contentDescription = null,
                                tint = SaffronGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "${village.parsedSeason.labelFa} • ${village.parsedWeather.labelFa}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            IconButton(onClick = { showNotifSheet = true }) {
                                Icon(
                                    Icons.Rounded.Notifications,
                                    contentDescription = "اعلان‌های روستا",
                                    tint = TurquoisePrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = village.name,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFAF4EA)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${village.parsedBiome.labelFa} • بودجه: ${village.budget} • اعضا: ${village.memberCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFF3E4CE),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = Color(0x40FAF4EA),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable {
                                clipboard.setText(AnnotatedString(village.code))
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "کپی کد روستا", tint = Color.White, modifier = Modifier.size(12.dp))
                                Text(village.code, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Player Resources Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ResourceChip(Icons.Rounded.MonetizationOn, "سکه", "${user.coins}", SaffronGold, SaffronContainer, Modifier.weight(1f))
                ResourceChip(Icons.Rounded.Star, "امتیاز", "${user.score}", TurquoisePrimary, TurquoiseContainer, Modifier.weight(1f))
                ResourceChip(Icons.Rounded.Bolt, "انرژی", "${user.energy}", OliveGreen, OliveContainer, Modifier.weight(1f))
                ResourceChip(Icons.Rounded.Home, "خانه", "سطح ${user.houseLevel}", TerracottaSecondary, TerracottaContainer, Modifier.weight(1f))
            }
        }

        // Village Rules Strip
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AsyncImage(
                        model = R.drawable.img_farm_harvest,
                        contentDescription = "مزرعه",
                        placeholder = farmPreview,
                        error = farmPreview,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "آیین‌نامه روستا (مالیات ${village.taxRate}٪ • نسخه وضعیت ${village.stateVersion})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TurquoisePrimary
                        )
                        Text(
                            text = village.rulesNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "نقشه زمین‌ها و مزارع (۴×۴)",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "روی هر قطعه بزنید تا بکارید، برداشت کنید، ارتقا دهید یا زمین بخرید",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 4x4 Interactive Village Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in 0 until EconomyValidator.PLOT_GRID_SIZE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (col in 0 until EconomyValidator.PLOT_GRID_SIZE) {
                            val plot = sortedPlots.firstOrNull { it.gridX == col.toLong() && it.gridY == row.toLong() }
                            if (plot != null) {
                                PlotGridTile(
                                    plot = plot,
                                    isMine = plot.ownerId == user.userId,
                                    nowMs = nowMs,
                                    onClick = { selectedPlot = plot },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.95f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(SoftClay.copy(alpha = 0.5f))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Inventory Summary
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("انبار محصولات من", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InventoryBadge("گندم", user.wheat, SaffronGold, Modifier.weight(1f))
                        InventoryBadge("زعفران", user.saffron, TerracottaSecondary, Modifier.weight(1f))
                        InventoryBadge("زیتون", user.olive, OliveGreen, Modifier.weight(1f))
                        InventoryBadge("انار", user.pomegranate, Color(0xFFA33232), Modifier.weight(1f))
                    }
                }
            }
        }
    }

    // Plot Detail Modal Bottom Sheet
    selectedPlot?.let { livePlot ->
        val freshPlot = plots.firstOrNull { it.plotDocId == livePlot.plotDocId } ?: livePlot
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedPlot = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            PlotActionSheetContent(
                plot = freshPlot,
                user = user,
                nowMs = nowMs,
                onPlant = { crop ->
                    onPlant(freshPlot, crop)
                    selectedPlot = null
                },
                onHarvest = {
                    onHarvest(freshPlot)
                    selectedPlot = null
                },
                onHelpNeighbor = {
                    onHelpNeighbor(freshPlot)
                    selectedPlot = null
                },
                onPurchase = {
                    onPurchasePlot(freshPlot)
                    selectedPlot = null
                },
                onUpgradeHouse = {
                    onUpgradeHouse(freshPlot)
                    selectedPlot = null
                }
            )
        }
    }

    // Notifications Modal Sheet
    if (showNotifSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotifSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("اعلان‌های روستا", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (notifications.isEmpty()) {
                    Text(
                        "هنوز اعلانی ثبت نشده است.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    notifications.take(12).forEach { notif ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(notif.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PlotGridTile(
    plot: Plot,
    isMine: Boolean,
    nowMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val crop = plot.parsedCrop
    val ready = plot.readyForHarvest(nowMs)
    val bgColor by animateColorAsState(
        when {
            plot.publicEmpty -> MaterialTheme.colorScheme.surface
            isMine && ready -> SaffronContainer
            isMine -> OliveContainer
            else -> TerracottaContainer
        },
        label = "plotBg"
    )
    val borderColor = when {
        plot.publicEmpty -> MaterialTheme.colorScheme.outline
        isMine && ready -> SaffronGold
        isMine -> OliveGreen
        else -> TerracottaSecondary
    }
    val progress = if (crop != CropType.NONE && plot.readyAtMs > plot.plantedAtMs) {
        ((nowMs - plot.plantedAtMs).toFloat() / (plot.readyAtMs - plot.plantedAtMs).toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = modifier
            .aspectRatio(0.92f)
            .clickable(onClick = onClick)
            .testTag("plot_tile_${plot.gridX}_${plot.gridY}"),
        color = bgColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (isMine) 1.8.dp else 1.dp, borderColor.copy(alpha = if (plot.publicEmpty) 0.6f else 0.9f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${plot.gridX},${plot.gridY}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (plot.houseLevel > 0) {
                    Surface(
                        color = borderColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            "ح${plot.houseLevel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = borderColor,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(borderColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        plot.publicEmpty -> Icons.Rounded.AddCircleOutline
                        ready -> Icons.Rounded.CheckCircle
                        crop != CropType.NONE -> Icons.Rounded.Eco
                        else -> Icons.Rounded.HomeWork
                    },
                    contentDescription = null,
                    tint = borderColor,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = when {
                        plot.publicEmpty -> "${plot.priceCoins} سکه"
                        crop != CropType.NONE && ready -> "آماده!"
                        crop != CropType.NONE -> crop.labelFa
                        isMine -> "زمین من"
                        else -> plot.ownerName.ifBlank { "همسایه" }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (crop != CropType.NONE && !ready) {
                    Spacer(Modifier.height(2.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        color = borderColor,
                        trackColor = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun InventoryBadge(
    label: String,
    count: Long,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = accent.copy(alpha = 0.1f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun PlotActionSheetContent(
    plot: Plot,
    user: UserProfile,
    nowMs: Long,
    onPlant: (CropType) -> Unit,
    onHarvest: () -> Unit,
    onHelpNeighbor: () -> Unit,
    onPurchase: () -> Unit,
    onUpgradeHouse: () -> Unit
) {
    val isMine = plot.ownerId == user.userId
    val crop = plot.parsedCrop
    val ready = plot.readyForHarvest(nowMs)
    val remainingSec = ((plot.readyAtMs - nowMs) / 1000L).coerceAtLeast(0L)
    val upgradeCost = EconomyValidator.houseUpgradeCost(plot.houseLevel)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "قطعه زمین (${plot.gridX}, ${plot.gridY})",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = when {
                plot.publicEmpty -> "زمین عمومی خالی — آماده خرید یا تخصیص با سهمیه"
                isMine -> "مالک: شما | سطح خانه: ${plot.houseLevel} | سطح زمین: ${plot.landLevel}"
                else -> "مالک: ${plot.ownerName.ifBlank { "همسایه" }} | سطح خانه: ${plot.houseLevel}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (plot.publicEmpty) {
            Button(
                onClick = onPurchase,
                enabled = user.coins >= plot.priceCoins,
                colors = ButtonDefaults.buttonColors(containerColor = TurquoisePrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("purchase_plot_button")
            ) {
                Icon(Icons.Rounded.MonetizationOn, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("خرید زمین (${plot.priceCoins} سکه)")
            }
        } else if (isMine) {
            if (crop == CropType.NONE) {
                Text("انتخاب محصول برای کاشت:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                CropType.plantable.forEach { plantCrop ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(plantCrop.labelFa, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "هزینه: ${plantCrop.seedCost} سکه • رشد: ${plantCrop.growDurationMs / 1000} ثانیه • سود: ${plantCrop.harvestCoins} سکه",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { onPlant(plantCrop) },
                                enabled = user.coins >= plantCrop.seedCost && user.energy >= plantCrop.energyCost,
                                colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                                modifier = Modifier.testTag("plant_${plantCrop.key}_button")
                            ) {
                                Icon(Icons.Rounded.Agriculture, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("کاشت")
                            }
                        }
                    }
                }
            } else if (ready) {
                Button(
                    onClick = onHarvest,
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronGold),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("harvest_crop_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("برداشت محصول ${crop.labelFa} (${if (plot.watered) "+۲۵٪ پاداش آبیاری" else "عادی"})")
                }
            } else {
                Surface(
                    color = OliveContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "${crop.labelFa} در حال رشد است • $remainingSec ثانیه باقی‌مانده" + if (plot.watered) " (آبیاری‌شده)" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OliveGreen,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            OutlinedButton(
                onClick = onUpgradeHouse,
                enabled = user.coins >= upgradeCost,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("upgrade_house_button")
            ) {
                Icon(Icons.Rounded.Upgrade, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("ارتقای خانه به سطح ${plot.houseLevel + 1} ($upgradeCost سکه)")
            }
        } else {
            if (crop != CropType.NONE && !plot.watered) {
                Button(
                    onClick = onHelpNeighbor,
                    colors = ButtonDefaults.buttonColors(containerColor = TurquoisePrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("water_neighbor_button")
                ) {
                    Icon(Icons.Rounded.WaterDrop, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("آبیاری و کمک به همسایه (+۱۲ سکه و +۶ امتیاز)")
                }
            } else {
                Text(
                    "این قطعه متعلق به همسایه شماست.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}
