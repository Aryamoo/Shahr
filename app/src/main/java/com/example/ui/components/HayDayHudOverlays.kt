package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.FarmCatalog
import com.example.data.model.FarmItem
import com.example.data.model.FarmState
import com.example.data.model.MachineKind
import com.example.data.model.ProductionMachine
import com.example.data.model.ProductionRecipe
import com.example.data.model.RoadsideListing
import com.example.data.model.TruckOrder
import com.example.data.model.UserRole
import com.example.ui.theme.OliveGreen
import com.example.ui.theme.PomegranateRed
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.TerracottaSecondary
import com.example.ui.theme.TurquoiseContainer
import com.example.ui.theme.TurquoisePrimary
import com.example.ui.theme.WarmCharcoal
import com.example.ui.theme.WarmParchment

@Composable
fun HayDayTopHud(
    activeFarm: FarmState,
    coins: Long,
    score: Long,
    isVisiting: Boolean,
    isGuest: Boolean,
    unreadCount: Int,
    onReturnHome: () -> Unit,
    onLikeNeighbor: () -> Unit,
    onOpenNotifications: () -> Unit,
    onExitGuest: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        // Right side in RTL = Level star + XP + Silo/Barn caps
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = WarmParchment.copy(alpha = 0.94f),
                shadowElevation = 6.dp,
                border = BorderStroke(1.5.dp, SaffronGold)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(SaffronGold),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${activeFarm.farmLevel}",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp
                        )
                    }
                    Column(modifier = Modifier.width(86.dp)) {
                        Text(
                            text = if (isVisiting) activeFarm.ownerName else "مزرعه شما",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = WarmCharcoal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        LinearProgressIndicator(
                            progress = { (activeFarm.xp.toFloat() / activeFarm.xpForNextLevel.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = TurquoisePrimary,
                            trackColor = TurquoiseContainer
                        )
                    }
                }
            }

            if (isVisiting) {
                Surface(
                    onClick = onReturnHome,
                    shape = RoundedCornerShape(24.dp),
                    color = TurquoisePrimary,
                    shadowElevation = 6.dp,
                    modifier = Modifier.testTag("return_home_farm_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("مزرعه من", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(
                    onClick = onLikeNeighbor,
                    shape = CircleShape,
                    color = WarmParchment.copy(alpha = 0.94f),
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.5.dp, PomegranateRed.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("like_neighbor_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Favorite, contentDescription = "لایک مزرعه", tint = PomegranateRed, modifier = Modifier.size(18.dp))
                        Text("${activeFarm.likes}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = WarmCharcoal)
                    }
                }
            } else {
                SmallMetricPill(Icons.Rounded.Warehouse, "${activeFarm.siloUsed}/${activeFarm.siloCapacity}", OliveGreen)
                SmallMetricPill(Icons.Rounded.Inventory2, "${activeFarm.barnUsed}/${activeFarm.barnCapacity}", TerracottaSecondary)
            }
        }

        // Left side in RTL = Coins, Score, Guest/Bell
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmallMetricPill(Icons.Rounded.MonetizationOn, "$coins", SaffronGold)
            SmallMetricPill(Icons.Rounded.Star, "$score", TurquoisePrimary)

            if (isGuest && onExitGuest != null) {
                Surface(
                    onClick = onExitGuest,
                    shape = RoundedCornerShape(20.dp),
                    color = SaffronContainer,
                    border = BorderStroke(1.dp, SaffronGold),
                    shadowElevation = 4.dp,
                    modifier = Modifier.testTag("guest_exit_to_login_button")
                ) {
                    Text(
                        "ورود آنلاین",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = WarmCharcoal
                    )
                }
            } else {
                Surface(
                    onClick = onOpenNotifications,
                    shape = CircleShape,
                    color = WarmParchment.copy(alpha = 0.94f),
                    shadowElevation = 5.dp,
                    modifier = Modifier.minimumInteractiveComponentSize().size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Notifications, contentDescription = "اعلان‌ها", tint = WarmCharcoal, modifier = Modifier.size(20.dp))
                        if (unreadCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(PomegranateRed)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallMetricPill(icon: ImageVector, value: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = WarmParchment.copy(alpha = 0.94f),
        shadowElevation = 5.dp,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = WarmCharcoal)
        }
    }
}

@Composable
fun HayDayBottomHud(
    userRole: UserRole,
    farms: List<FarmState>,
    currentUid: String,
    visitingUid: String?,
    onOpenInventory: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenCommunity: (() -> Unit)?,
    onOpenMayor: (() -> Unit)?,
    onOpenLeader: (() -> Unit)?,
    onVisitNeighbor: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        // Quick action icon buttons
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FloatingActionCircle(Icons.Rounded.Inventory2, "انبار", TerracottaSecondary, "hud_inventory_btn", onOpenInventory)
            FloatingActionCircle(Icons.Rounded.Storefront, "غرفه", OliveGreen, "hud_shop_btn", onOpenShop)
            FloatingActionCircle(Icons.Rounded.LocalShipping, "سفارش", SaffronGold, "hud_orders_btn", onOpenOrders)
            if (onOpenCommunity != null) {
                FloatingActionCircle(Icons.Rounded.Forum, "جامعه", TurquoisePrimary, "hud_community_btn", onOpenCommunity)
            }
            if ((userRole == UserRole.MAYOR || userRole == UserRole.LEADER) && onOpenMayor != null) {
                FloatingActionCircle(Icons.Rounded.Gavel, "شهردار", TerracottaSecondary, "hud_mayor_btn", onOpenMayor)
            }
            if (userRole == UserRole.LEADER && onOpenLeader != null) {
                FloatingActionCircle(Icons.Rounded.AdminPanelSettings, "رهبر", PomegranateRed, "hud_leader_btn", onOpenLeader)
            }
        }

        // Live Online Neighbors Strip
        val neighbors = remember(farms, currentUid) { farms.filter { it.ownerId != currentUid } }
        if (neighbors.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = WarmParchment.copy(alpha = 0.9f),
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.4f)),
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(neighbors, key = { it.ownerId }) { nf ->
                        val selected = nf.ownerId == visitingUid
                        val helpCount = nf.needsHelpCount
                        Surface(
                            onClick = { onVisitNeighbor(nf.ownerId) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) TurquoiseContainer else Color.White,
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) TurquoisePrimary else Color(0xFFE0D4C0)),
                            modifier = Modifier.testTag("neighbor_chip_${nf.ownerId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(modifier = Modifier.size(28.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(if (nf.isOnline) OliveGreen else TerracottaSecondary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = nf.ownerName.take(1).ifBlank { "؟" },
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                    if (nf.isOnline) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF4CAF50))
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = nf.ownerName.take(10),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = WarmCharcoal,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "سطح ${nf.farmLevel}",
                                        fontSize = 9.sp,
                                        color = Color(0xFF6D5D4E)
                                    )
                                }
                                if (helpCount > 0) {
                                    Icon(
                                        Icons.Rounded.WaterDrop,
                                        contentDescription = "نیاز به آبیاری",
                                        tint = Color(0xFF0288D1),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingActionCircle(
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = WarmParchment.copy(alpha = 0.94f),
        shadowElevation = 6.dp,
        border = BorderStroke(1.2.dp, tint.copy(alpha = 0.5f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = WarmCharcoal)
        }
    }
}

@Composable
fun TruckOrdersDialog(
    farm: FarmState,
    onDeliver: (TruckOrder) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = WarmParchment,
            shadowElevation = 12.dp,
            modifier = Modifier.widthIn(min = 340.dp, max = 560.dp).fillMaxHeight(0.84f).padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                DialogHeader("تخته سفارش‌های کامیون", Icons.Rounded.LocalShipping, SaffronGold, onDismiss)
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(farm.orders, key = { it.id }) { order ->
                        val item = order.item
                        val owned = if (item != null) farm.countOf(item) else 0L
                        val canSend = owned >= order.quantity
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (canSend) Color(0xFFF0F8EE) else Color.White,
                            border = BorderStroke(1.dp, if (canSend) OliveGreen else Color(0xFFE0D4C0))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(order.customerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = WarmCharcoal)
                                    Text(
                                        "${order.quantity}× ${item?.labelFa ?: order.itemKey} (موجودی: $owned)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (canSend) OliveGreen else PomegranateRed
                                    )
                                    Text("پاداش: ${order.coinReward} سکه • ${order.xpReward} XP", style = MaterialTheme.typography.labelSmall, color = SaffronGold)
                                }
                                Button(
                                    onClick = { onDeliver(order) },
                                    enabled = canSend,
                                    colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                                    modifier = Modifier.testTag("deliver_order_${order.id}")
                                ) {
                                    Text("ارسال")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MachineQueueDialog(
    kind: MachineKind,
    farm: FarmState,
    nowMs: Long,
    onQueueRecipe: (ProductionRecipe) -> Unit,
    onCollectReady: () -> Unit,
    onDismiss: () -> Unit
) {
    val machine: ProductionMachine = farm.machines.firstOrNull { it.kind == kind } ?: ProductionMachine("m_${kind.key}", kind)
    val recipes = remember(kind) { FarmCatalog.recipesFor(kind) }
    val readyCount = machine.readyCount(nowMs)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = WarmParchment,
            shadowElevation = 12.dp,
            modifier = Modifier.widthIn(min = 340.dp, max = 560.dp).fillMaxHeight(0.86f).padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                DialogHeader(kind.labelFa, Icons.Rounded.Warehouse, TurquoisePrimary, onDismiss)
                Spacer(Modifier.height(8.dp))

                if (readyCount > 0) {
                    Button(
                        onClick = onCollectReady,
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronGold),
                        modifier = Modifier.fillMaxWidth().testTag("collect_machine_ready_btn")
                    ) {
                        Text("برداشت $readyCount محصول آماده!", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (machine.queue.isNotEmpty()) {
                    Text("در صف تولید (${machine.queue.size}):", style = MaterialTheme.typography.labelMedium, color = WarmCharcoal)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        items(machine.queue) { qi ->
                            val r = FarmCatalog.recipeById(qi.recipeId)
                            Surface(shape = RoundedCornerShape(12.dp), color = TurquoiseContainer) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    Text(r?.labelFa ?: "محصول", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        if (qi.isReady(nowMs)) "آماده!" else "${((qi.readyAtMs - nowMs).coerceAtLeast(0L) / 1000L)}ث",
                                        fontSize = 10.sp,
                                        color = if (qi.isReady(nowMs)) OliveGreen else TurquoisePrimary
                                    )
                                }
                            }
                        }
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(recipes, key = { it.id }) { rec ->
                        val hasAll = rec.inputs.all { (item, qty) -> farm.countOf(item) >= qty }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, if (hasAll) TurquoisePrimary else Color(0xFFE0D4C0))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${rec.labelFa} (${rec.outputQty}×)", fontWeight = FontWeight.Bold, color = WarmCharcoal)
                                    Text(
                                        rec.inputs.entries.joinToString(" + ") { (i, q) -> "${q} ${i.labelFa} (${farm.countOf(i)})" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (hasAll) OliveGreen else PomegranateRed
                                    )
                                    Text("زمان: ${rec.durationMs / 1000L}ث • +${rec.xp} XP", fontSize = 10.sp, color = Color(0xFF6D5D4E))
                                }
                                Button(
                                    onClick = { onQueueRecipe(rec) },
                                    enabled = hasAll && machine.queue.size < 6,
                                    colors = ButtonDefaults.buttonColors(containerColor = TurquoisePrimary)
                                ) {
                                    Text("تولید")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoadsideShopDialog(
    myFarm: FarmState,
    currentUid: String,
    coins: Long,
    listings: List<RoadsideListing>,
    onBuy: (RoadsideListing) -> Unit,
    onCreateListing: (FarmItem, Long, Long) -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = buy, 1 = sell
    var sellItem by remember { mutableStateOf(FarmItem.WHEAT) }
    var sellQty by remember { mutableLongStateOf(2L) }
    var sellPrice by remember { mutableLongStateOf(30L) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = WarmParchment,
            shadowElevation = 12.dp,
            modifier = Modifier.widthIn(min = 360.dp, max = 600.dp).fillMaxHeight(0.88f).padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                DialogHeader("غرفه فروش کنار جاده", Icons.Rounded.Storefront, OliveGreen, onDismiss)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("خرید از همسایه‌ها") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("فروش کالای من") })
                }

                if (tab == 0) {
                    val open = listings.filter { it.status == "open" }
                    if (open.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                            Text("فعلاً کالایی در غرفه‌های روستا گذاشته نشده است.", color = Color(0xFF6D5D4E))
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(open, key = { it.id }) { ls ->
                                val isMine = ls.sellerId == currentUid
                                val canBuy = !isMine && coins >= ls.priceCoins
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFE0D4C0))
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${ls.quantity}× ${ls.item?.labelFa ?: ls.itemKey}", fontWeight = FontWeight.Bold, color = WarmCharcoal)
                                            Text("فروشنده: ${ls.sellerName}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6D5D4E))
                                        }
                                        if (isMine) {
                                            Text("${ls.priceCoins} سکه (مال شما)", style = MaterialTheme.typography.labelMedium, color = TurquoisePrimary)
                                        } else {
                                            Button(
                                                onClick = { onBuy(ls) },
                                                enabled = canBuy,
                                                colors = ButtonDefaults.buttonColors(containerColor = OliveGreen)
                                            ) {
                                                Text("خرید ${ls.priceCoins}")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val available = remember(myFarm.inventory) { FarmItem.sellable.filter { myFarm.countOf(it) > 0L } }
                    if (available.isEmpty()) {
                        Text("موجودی برای فروش ندارید.", color = PomegranateRed, modifier = Modifier.padding(16.dp))
                    } else {
                        if (sellItem !in available) sellItem = available.first()
                        val maxQty = myFarm.countOf(sellItem).coerceAtMost(20L)
                        if (sellQty > maxQty) sellQty = maxQty.coerceAtLeast(1L)

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                            items(available) { item ->
                                FilterChip(
                                    selected = sellItem == item,
                                    onClick = {
                                        sellItem = item
                                        sellQty = 1L
                                        sellPrice = item.basePrice
                                    },
                                    label = { Text("${item.labelFa} (${myFarm.countOf(item)})") }
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("تعداد:", fontWeight = FontWeight.Bold)
                            IconButton(onClick = { if (sellQty > 1L) sellQty-- }) { Icon(Icons.Rounded.Remove, contentDescription = "کم کردن") }
                            Text("$sellQty", fontWeight = FontWeight.Black)
                            IconButton(onClick = { if (sellQty < maxQty) sellQty++ }) { Icon(Icons.Rounded.Add, contentDescription = "زیاد کردن") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("قیمت:", fontWeight = FontWeight.Bold)
                            IconButton(onClick = { if (sellPrice > 5L) sellPrice -= 5L }) { Icon(Icons.Rounded.Remove, contentDescription = "کاهش قیمت") }
                            Text("$sellPrice سکه", fontWeight = FontWeight.Black, color = SaffronGold)
                            IconButton(onClick = { if (sellPrice < 5000L) sellPrice += 5L }) { Icon(Icons.Rounded.Add, contentDescription = "افزایش قیمت") }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                onCreateListing(sellItem, sellQty, sellPrice)
                                tab = 0
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                            modifier = Modifier.fillMaxWidth().testTag("create_listing_submit_btn")
                        ) {
                            Text("ثبت در غرفه فروش", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InventoryDialog(
    farm: FarmState,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = WarmParchment,
            shadowElevation = 12.dp,
            modifier = Modifier.widthIn(min = 340.dp, max = 560.dp).fillMaxHeight(0.84f).padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                DialogHeader("سیلو و انبار مزرعه", Icons.Rounded.Inventory2, TerracottaSecondary, onDismiss)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("سیلو (${farm.siloUsed}/${farm.siloCapacity})", fontWeight = FontWeight.Bold, color = OliveGreen)
                        Spacer(Modifier.height(6.dp))
                        FarmItem.entries.filter { it.isSilo }.forEach { item ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(item.labelFa, style = MaterialTheme.typography.bodySmall)
                                Text("${farm.countOf(item)}", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("انبار (${farm.barnUsed}/${farm.barnCapacity})", fontWeight = FontWeight.Bold, color = TerracottaSecondary)
                        Spacer(Modifier.height(6.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            items(FarmItem.entries.filter { !it.isSilo }) { item ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.labelFa, style = MaterialTheme.typography.bodySmall)
                                    Text("${farm.countOf(item)}", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogHeader(title: String, icon: ImageVector, accent: Color, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = accent)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = WarmCharcoal)
        }
        IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = "بستن", tint = WarmCharcoal)
        }
    }
}
