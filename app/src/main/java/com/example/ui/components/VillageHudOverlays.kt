package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Upgrade
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.BuildingType
import com.example.data.model.CropType
import com.example.data.model.Plot
import com.example.data.model.UserProfile
import com.example.data.model.Village
import com.example.data.model.VillageNotification
import com.example.domain.EconomyValidator
import com.example.ui.theme.OliveContainer
import com.example.ui.theme.OliveGreen
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaSecondary
import com.example.ui.theme.TurquoiseContainer
import com.example.ui.theme.TurquoisePrimary

private val HudGlassBg = Color(0xECFAF2E4)
private val HudGlassBorder = Color(0xFFCCB693)

fun buildingIcon(type: BuildingType): ImageVector = when (type) {
    BuildingType.HOUSE -> Icons.Rounded.HomeWork
    BuildingType.WINDCATCHER -> Icons.Rounded.Air
    BuildingType.GRANARY -> Icons.Rounded.Warehouse
    BuildingType.BAZAAR -> Icons.Rounded.Storefront
    BuildingType.FOUNTAIN -> Icons.Rounded.Water
    BuildingType.WELL -> Icons.Rounded.WaterDrop
    BuildingType.GARDEN -> Icons.Rounded.Park
    BuildingType.NONE -> Icons.Rounded.AddCircleOutline
}

@Composable
fun VillageTopHud(
    user: UserProfile,
    village: Village,
    notificationCount: Int,
    onCopyCode: () -> Unit,
    onOpenNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Village header pill + environment + notifications
        Surface(
            color = HudGlassBg,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, HudGlassBorder),
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = village.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        RoleBadge(user.parsedRole)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (village.weather == "rainy" || village.weather == "snowy") {
                                Icons.Rounded.Cloud
                            } else {
                                Icons.Rounded.WbSunny
                            },
                            contentDescription = null,
                            tint = SaffronGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${village.parsedBiome.labelFa} • ${village.parsedSeason.labelFa} • ${village.parsedWeather.labelFa}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Copy village invite code button (48dp touch target)
                Surface(
                    color = TurquoiseContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onCopyCode)
                        .testTag("copy_village_code_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "کپی کد دعوت روستا",
                            tint = TurquoisePrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = village.code,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = TurquoisePrimary
                        )
                    }
                }

                // Notifications button with unread badge (48dp default IconButton target)
                Box(contentAlignment = Alignment.Center) {
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("notifications_button")
                    ) {
                        Icon(
                            Icons.Rounded.Notifications,
                            contentDescription = "اعلان‌های روستا",
                            tint = TerracottaSecondary
                        )
                    }
                    if (notificationCount > 0) {
                        Surface(
                            color = TerracottaSecondary,
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 8.dp, end = 8.dp)
                        ) {
                            Text(
                                text = if (notificationCount > 9) "9+" else "$notificationCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }

        // Compact floating resource pills row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HudResourcePill(
                icon = Icons.Rounded.MonetizationOn,
                value = "${user.coins}",
                label = "سکه",
                accent = SaffronGold,
                modifier = Modifier.weight(1f)
            )
            HudResourcePill(
                icon = Icons.Rounded.Star,
                value = "${user.score}",
                label = "امتیاز",
                accent = TurquoisePrimary,
                modifier = Modifier.weight(1f)
            )
            HudResourcePill(
                icon = Icons.Rounded.Bolt,
                value = "${user.energy}",
                label = "انرژی",
                accent = OliveGreen,
                modifier = Modifier.weight(1f)
            )
            HudResourcePill(
                icon = Icons.Rounded.Home,
                value = "س${user.houseLevel}",
                label = "خانه",
                accent = TerracottaSecondary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HudResourcePill(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = HudGlassBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(16.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun VillageModeBanner(
    placingBuilding: BuildingType?,
    moveModeActive: Boolean,
    moveSourceSelected: Boolean,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = placingBuilding != null || moveModeActive
    AnimatedVisibility(
        visible = active,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val text = when {
            placingBuilding != null ->
                "روی یکی از زمین‌های خالی خودتان بزنید تا «${placingBuilding.labelFa}» ساخته شود"
            moveModeActive && !moveSourceSelected ->
                "ابتدا ساختمان یا مزرعه خودتان را برای جابه‌جایی انتخاب کنید"
            else ->
                "حالا روی زمین مقصد خودتان بزنید تا جابه‌جایی انجام شود"
        }
        val bg = if (placingBuilding != null) TurquoiseContainer else SaffronContainer
        val accent = if (placingBuilding != null) TurquoisePrimary else SaffronGold

        Surface(
            color = bg.copy(alpha = 0.96f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, accent),
            shadowElevation = 5.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (placingBuilding != null) Icons.Rounded.Construction else Icons.Rounded.OpenWith,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("cancel_map_mode_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "لغو حالت", tint = accent)
                }
            }
        }
    }
}

@Composable
fun VillageCameraControls(
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onRecenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = HudGlassBg,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, HudGlassBorder),
        shadowElevation = 4.dp,
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(
                onClick = onZoomIn,
                modifier = Modifier.testTag("camera_zoom_in_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "بزرگ‌نمایی", tint = TurquoisePrimary)
            }
            HorizontalDivider(modifier = Modifier.width(28.dp), color = HudGlassBorder.copy(alpha = 0.6f))
            IconButton(
                onClick = onZoomOut,
                modifier = Modifier.testTag("camera_zoom_out_button")
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "کوچک‌نمایی", tint = TurquoisePrimary)
            }
            HorizontalDivider(modifier = Modifier.width(28.dp), color = HudGlassBorder.copy(alpha = 0.6f))
            IconButton(
                onClick = onRecenter,
                modifier = Modifier.testTag("camera_recenter_button")
            ) {
                Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "مرکز نقشه", tint = TerracottaSecondary)
            }
        }
    }
}

@Composable
fun VillageBottomDock(
    moveModeActive: Boolean,
    harvestReadyCount: Int,
    onOpenBuildTray: () -> Unit,
    onToggleMoveMode: () -> Unit,
    onOpenQuickList: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = HudGlassBg,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.2.dp, HudGlassBorder),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockActionButton(
                icon = Icons.Rounded.Construction,
                label = "ساخت‌وساز",
                accent = TurquoisePrimary,
                active = false,
                badgeCount = 0,
                onClick = onOpenBuildTray,
                modifier = Modifier
                    .weight(1f)
                    .testTag("dock_build_button")
            )
            DockActionButton(
                icon = Icons.Rounded.OpenWith,
                label = if (moveModeActive) "پایان جابه‌جایی" else "جابه‌جایی",
                accent = SaffronGold,
                active = moveModeActive,
                badgeCount = 0,
                onClick = onToggleMoveMode,
                modifier = Modifier
                    .weight(1f)
                    .testTag("dock_move_button")
            )
            DockActionButton(
                icon = Icons.Rounded.Layers,
                label = "لیست سریع",
                accent = OliveGreen,
                active = false,
                badgeCount = harvestReadyCount,
                onClick = onOpenQuickList,
                modifier = Modifier
                    .weight(1f)
                    .testTag("dock_quick_list_button")
            )
        }
    }
}

@Composable
private fun DockActionButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    active: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clickable(onClick = onClick),
        color = if (active) accent.copy(alpha = 0.22f) else accent.copy(alpha = 0.10f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (active) 1.5.dp else 1.dp, accent.copy(alpha = if (active) 0.9f else 0.35f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(19.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (badgeCount > 0) {
                Surface(
                    color = SaffronGold,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    Text(
                        text = "$badgeCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BuildTraySheetContent(
    user: UserProfile,
    hasEmptyOwnedPlot: Boolean,
    onSelectBuilding: (BuildingType) -> Unit
) {
    val headerPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_build_header) else null
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(18.dp))
        ) {
            AsyncImage(
                model = R.drawable.img_build_header,
                contentDescription = "کارگاه ساخت‌وساز سنتی شهریار",
                placeholder = headerPreview,
                error = headerPreview,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x201E160F), Color(0xCC1E160F))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp)
            ) {
                Text(
                    text = "ساخت‌وساز معماری سنتی",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFAF4EA)
                )
                Text(
                    text = if (hasEmptyOwnedPlot) {
                        "یک سازه انتخاب کنید و روی زمین خالی خودتان روی نقشه بگذارید"
                    } else {
                        "برای ساخت، ابتدا یک زمین عمومی بخرید یا زمین خالی داشته باشید"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFF3E4CE)
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(BuildingType.buildable, key = { it.key }) { building ->
                val canAfford = user.coins >= building.buildCost
                val enabled = canAfford && hasEmptyOwnedPlot
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.2.dp,
                        if (enabled) TurquoisePrimary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.width(156.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(TurquoiseContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = buildingIcon(building),
                                    contentDescription = building.labelFa,
                                    tint = TurquoisePrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = building.labelFa,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "+${building.buildScore} امتیاز",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OliveGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Text(
                            text = building.shortDescFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.heightIn(min = 34.dp)
                        )

                        Button(
                            onClick = { onSelectBuilding(building) },
                            enabled = enabled,
                            colors = ButtonDefaults.buttonColors(containerColor = TurquoisePrimary),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("build_select_${building.key}_button")
                        ) {
                            Icon(Icons.Rounded.MonetizationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${building.buildCost} سکه", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickListSheetContent(
    plots: List<Plot>,
    currentUserId: String,
    nowMs: Long,
    onSelectPlot: (Plot) -> Unit
) {
    val harvestReady = plots.filter { it.ownerId == currentUserId && it.readyForHarvest(nowMs) }
    val neighborThirsty = plots.filter { it.ownerId != currentUserId && !it.publicEmpty && it.hasCrop && !it.watered }
    val emptyOwned = plots.filter { it.ownerId == currentUserId && it.isEmptyBuildable }
    val emptyPublic = plots.filter { it.publicEmpty }.sortedBy { it.priceCoins }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "دسترسی سریع به زمین‌ها",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        if (harvestReady.isNotEmpty()) {
            item { QuickSectionHeader("آماده برداشت (${harvestReady.size})", SaffronGold) }
            items(harvestReady, key = { "hr_${it.plotDocId}" }) { plot ->
                QuickPlotRow(
                    plot = plot,
                    subtitle = "${plot.parsedCrop.labelFa} آماده برداشت است",
                    accent = SaffronGold,
                    icon = Icons.Rounded.CheckCircle,
                    onClick = { onSelectPlot(plot) }
                )
            }
        }
        if (neighborThirsty.isNotEmpty()) {
            item { QuickSectionHeader("کمک به همسایه (${neighborThirsty.size})", TurquoisePrimary) }
            items(neighborThirsty, key = { "nb_${it.plotDocId}" }) { plot ->
                QuickPlotRow(
                    plot = plot,
                    subtitle = "${plot.ownerName.ifBlank { "همسایه" }} • ${plot.parsedCrop.labelFa} تشنه است",
                    accent = TurquoisePrimary,
                    icon = Icons.Rounded.WaterDrop,
                    onClick = { onSelectPlot(plot) }
                )
            }
        }
        if (emptyOwned.isNotEmpty()) {
            item { QuickSectionHeader("زمین‌های خالی من (${emptyOwned.size})", OliveGreen) }
            items(emptyOwned, key = { "eo_${it.plotDocId}" }) { plot ->
                QuickPlotRow(
                    plot = plot,
                    subtitle = "آماده ساخت‌وساز یا کاشت محصول",
                    accent = OliveGreen,
                    icon = Icons.Rounded.Eco,
                    onClick = { onSelectPlot(plot) }
                )
            }
        }
        if (emptyPublic.isNotEmpty()) {
            item { QuickSectionHeader("زمین‌های عمومی قابل خرید (${emptyPublic.size})", TerracottaSecondary) }
            items(emptyPublic.take(6), key = { "ep_${it.plotDocId}" }) { plot ->
                QuickPlotRow(
                    plot = plot,
                    subtitle = "قیمت خرید: ${plot.priceCoins} سکه",
                    accent = TerracottaSecondary,
                    icon = Icons.Rounded.AddCircleOutline,
                    onClick = { onSelectPlot(plot) }
                )
            }
        }
        if (harvestReady.isEmpty() && neighborThirsty.isEmpty() && emptyOwned.isEmpty() && emptyPublic.isEmpty()) {
            item {
                Text(
                    "مورد خاصی برای نمایش سریع وجود ندارد.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun QuickSectionHeader(title: String, color: Color) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = color,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun QuickPlotRow(
    plot: Plot,
    subtitle: String,
    accent: Color,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        color = accent.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "قطعه (${plot.gridX + 1}، ${plot.gridY + 1})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "مشاهده",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
fun PlotInspectorSheetContent(
    plot: Plot,
    user: UserProfile,
    nowMs: Long,
    onPlant: (CropType) -> Unit,
    onHarvest: () -> Unit,
    onHelpNeighbor: () -> Unit,
    onPurchase: () -> Unit,
    onPlaceBuilding: (BuildingType) -> Unit,
    onUpgradeBuilding: () -> Unit,
    onUpgradeHouse: () -> Unit,
    onStartMove: () -> Unit
) {
    val isMine = plot.ownerId == user.userId
    val crop = plot.parsedCrop
    val building = plot.effectiveBuilding
    val buildingLevel = plot.effectiveBuildingLevel
    val ready = plot.readyForHarvest(nowMs)
    val remainingSec = ((plot.readyAtMs - nowMs) / 1000L).coerceAtLeast(0L)
    val progress = if (crop != CropType.NONE && plot.readyAtMs > plot.plantedAtMs) {
        ((nowMs - plot.plantedAtMs).toFloat() / (plot.readyAtMs - plot.plantedAtMs).toFloat()).coerceIn(0f, 1f)
    } else 0f

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            building != BuildingType.NONE -> "${building.labelFa} (سطح $buildingLevel)"
                            crop != CropType.NONE -> "مزرعه ${crop.labelFa}"
                            plot.publicEmpty -> "زمین عمومی (${plot.gridX + 1}، ${plot.gridY + 1})"
                            else -> "قطعه زمین (${plot.gridX + 1}، ${plot.gridY + 1})"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            plot.publicEmpty -> "آزاد برای خرید یا تخصیص شهرداری • موقعیت (${plot.gridX + 1}، ${plot.gridY + 1})"
                            isMine -> "مالک: شما • موقعیت (${plot.gridX + 1}، ${plot.gridY + 1}) • سطح زمین: ${plot.landLevel}"
                            else -> "مالک: ${plot.ownerName.ifBlank { "همسایه" }} • موقعیت (${plot.gridX + 1}، ${plot.gridY + 1})"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (building != BuildingType.NONE) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(TurquoiseContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            buildingIcon(building),
                            contentDescription = building.labelFa,
                            tint = TurquoisePrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }

        if (plot.publicEmpty) {
            item {
                Button(
                    onClick = onPurchase,
                    enabled = user.coins >= plot.priceCoins,
                    colors = ButtonDefaults.buttonColors(containerColor = TurquoisePrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("purchase_plot_button")
                ) {
                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("خرید زمین (${plot.priceCoins} سکه)")
                }
            }
        } else if (isMine) {
            // Move/Swap action for any owned plot
            item {
                OutlinedButton(
                    onClick = onStartMove,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, SaffronGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("start_move_plot_button")
                ) {
                    Icon(Icons.Rounded.OpenWith, contentDescription = null, tint = SaffronGold)
                    Spacer(Modifier.width(6.dp))
                    Text("جابه‌جایی مکان این قطعه روی نقشه", color = MaterialTheme.colorScheme.onBackground)
                }
            }

            if (building != BuildingType.NONE) {
                val isHouse = building == BuildingType.HOUSE
                val upgradeCost = if (isHouse) {
                    EconomyValidator.houseUpgradeCost(plot.houseLevel.coerceAtLeast(1L))
                } else {
                    building.upgradeCost(buildingLevel.coerceAtLeast(1L))
                }
                val canUpgrade = buildingLevel < building.maxLevel && user.coins >= upgradeCost
                item {
                    Button(
                        onClick = { if (isHouse) onUpgradeHouse() else onUpgradeBuilding() },
                        enabled = canUpgrade,
                        colors = ButtonDefaults.buttonColors(containerColor = TurquoisePrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("upgrade_building_button")
                    ) {
                        Icon(Icons.Rounded.Upgrade, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (buildingLevel >= building.maxLevel) {
                                "حداکثر سطح ممکن"
                            } else {
                                "ارتقا به سطح ${buildingLevel + 1} ($upgradeCost سکه)"
                            }
                        )
                    }
                }
            }

            if (crop != CropType.NONE) {
                if (ready) {
                    item {
                        Button(
                            onClick = onHarvest,
                            colors = ButtonDefaults.buttonColors(containerColor = SaffronGold),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("harvest_crop_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("برداشت ${crop.labelFa} (${if (plot.watered) "+۲۵٪ پاداش آبیاری" else "عادی"})")
                        }
                    }
                } else {
                    item {
                        Surface(
                            color = OliveContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "${crop.labelFa} در حال رشد • $remainingSec ثانیه باقی‌مانده" +
                                        if (plot.watered) " (آبیاری‌شده)" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OliveGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = OliveGreen,
                                    trackColor = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                )
                            }
                        }
                    }
                }
            }

            // Empty owned plot: offer quick Build + Plant
            if (plot.isEmptyBuildable) {
                item {
                    Text(
                        "ساخت ساختمان در این زمین:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BuildingType.buildable, key = { "insp_${it.key}" }) { b ->
                            Surface(
                                color = TurquoiseContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, TurquoisePrimary.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(enabled = user.coins >= b.buildCost) { onPlaceBuilding(b) }
                                    .testTag("inspector_build_${b.key}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        buildingIcon(b),
                                        contentDescription = b.labelFa,
                                        tint = if (user.coins >= b.buildCost) TurquoisePrimary else Color.Gray,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(b.labelFa, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text("${b.buildCost} سکه", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        "یا کاشت محصول کشاورزی:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(CropType.plantable, key = { "crop_${it.key}" }) { plantCrop ->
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
                                    "هزینه: ${plantCrop.seedCost} • رشد: ${plantCrop.growDurationMs / 1000} ثانیه • سود: ${plantCrop.harvestCoins} سکه",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { onPlant(plantCrop) },
                                enabled = user.coins >= plantCrop.seedCost && user.energy >= plantCrop.energyCost,
                                colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("plant_${plantCrop.key}_button")
                            ) {
                                Icon(Icons.Rounded.Agriculture, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("کاشت")
                            }
                        }
                    }
                }
            }
        } else {
            item {
                if (crop != CropType.NONE && !plot.watered) {
                    Button(
                        onClick = onHelpNeighbor,
                        colors = ButtonDefaults.buttonColors(containerColor = TurquoisePrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("water_neighbor_button")
                    ) {
                        Icon(Icons.Rounded.WaterDrop, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("آبیاری و کمک به همسایه (+۱۲ سکه و +۶ امتیاز)")
                    }
                } else {
                    Surface(
                        color = TerracottaContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (plot.watered) {
                                "این مزرعه همسایه قبلاً آبیاری شده است."
                            } else {
                                "این قطعه متعلق به همسایه شماست."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }
}

@Composable
fun VillageNotificationsSheetContent(
    notifications: List<VillageNotification>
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
