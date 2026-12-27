package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AnimalPen
import com.example.data.model.FarmItem
import com.example.data.model.FarmState
import com.example.data.model.MachineKind
import com.example.data.model.ProductionRecipe
import com.example.data.model.RoadsideListing
import com.example.data.model.TruckOrder
import com.example.data.model.UserProfile
import com.example.data.model.VillageNotification
import com.example.ui.components.FarmInteractiveKind
import com.example.ui.components.FeedbackToastCard
import com.example.ui.components.HayDayBottomHud
import com.example.ui.components.HayDayTopHud
import com.example.ui.components.HayDayWorldCanvas
import com.example.ui.components.InventoryDialog
import com.example.ui.components.MachineQueueDialog
import com.example.ui.components.RoadsideShopDialog
import com.example.ui.components.TruckOrdersDialog
import com.example.ui.state.FeedbackBanner
import com.example.ui.theme.TurquoisePrimary
import com.example.ui.theme.WarmCharcoal
import com.example.ui.theme.WarmParchment
import kotlinx.coroutines.delay

@Composable
fun HayDayFarmScreen(
    user: UserProfile,
    myFarm: FarmState,
    allFarms: List<FarmState>,
    visitingFarmerId: String?,
    roadsideListings: List<RoadsideListing>,
    notifications: List<VillageNotification>,
    feedback: FeedbackBanner?,
    truckDispatchSeq: Int,
    isGuest: Boolean,
    onDismissFeedback: () -> Unit,
    onPlantBatch: (List<String>, FarmItem) -> Unit,
    onHarvestBatch: (List<String>) -> Unit,
    onPenClick: (AnimalPen) -> Unit,
    onQueueRecipe: (ProductionRecipe) -> Unit,
    onCollectMachineReady: (MachineKind) -> Unit,
    onDeliverOrder: (TruckOrder) -> Unit,
    onWaterNeighborField: (String) -> Unit,
    onLikeNeighbor: () -> Unit,
    onCreateListing: (FarmItem, Long, Long) -> Unit,
    onBuyListing: (RoadsideListing) -> Unit,
    onVisitNeighbor: (String) -> Unit,
    onReturnHome: () -> Unit,
    onOpenCommunity: (() -> Unit)? = null,
    onOpenMayor: (() -> Unit)? = null,
    onOpenLeader: (() -> Unit)? = null,
    onExitGuest: (() -> Unit)? = null
) {
    val activeFarm = remember(visitingFarmerId, allFarms, myFarm) {
        if (visitingFarmerId != null && visitingFarmerId != myFarm.ownerId) {
            allFarms.firstOrNull { it.ownerId == visitingFarmerId } ?: myFarm
        } else {
            myFarm
        }
    }
    val isVisiting = activeFarm.ownerId != myFarm.ownerId

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    var showInventory by remember { mutableStateOf(false) }
    var showOrders by remember { mutableStateOf(false) }
    var showShop by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var activeMachine by remember { mutableStateOf<MachineKind?>(null) }

    val openListingsCount = remember(roadsideListings) { roadsideListings.count { it.status == "open" } }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Full-screen 60fps Hay Day meadow & sprite world
        HayDayWorldCanvas(
            farm = activeFarm,
            isVisiting = isVisiting,
            openListingsCount = openListingsCount,
            truckDispatchSeq = truckDispatchSeq,
            onPlantBatch = onPlantBatch,
            onHarvestBatch = onHarvestBatch,
            onWaterField = onWaterNeighborField,
            onPenClick = onPenClick,
            onBuildingClick = { kind ->
                when (kind) {
                    FarmInteractiveKind.FARMHOUSE, FarmInteractiveKind.BARN, FarmInteractiveKind.SILO -> showInventory = true
                    FarmInteractiveKind.MILL -> activeMachine = MachineKind.MILL
                    FarmInteractiveKind.BAKERY -> activeMachine = MachineKind.BAKERY
                    FarmInteractiveKind.DAIRY -> activeMachine = MachineKind.DAIRY
                    FarmInteractiveKind.ORDER_BOARD, FarmInteractiveKind.TRUCK -> showOrders = true
                    FarmInteractiveKind.SHOP -> showShop = true
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Floating safe-drawing HUD chrome (leaves >80% meadow clear)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Column(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                HayDayTopHud(
                    activeFarm = activeFarm,
                    coins = user.coins,
                    score = user.score,
                    isVisiting = isVisiting,
                    isGuest = isGuest,
                    unreadCount = notifications.count { !it.readFlag },
                    onReturnHome = onReturnHome,
                    onLikeNeighbor = onLikeNeighbor,
                    onOpenNotifications = { showNotifications = true },
                    onExitGuest = onExitGuest
                )
                AnimatedVisibility(visible = feedback != null) {
                    feedback?.let { banner ->
                        FeedbackToastCard(
                            banner = banner,
                            onDismiss = onDismissFeedback,
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 2.dp)
                                .widthIn(max = 480.dp)
                                .align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }

            HayDayBottomHud(
                userRole = user.parsedRole,
                farms = allFarms,
                currentUid = myFarm.ownerId,
                visitingUid = if (isVisiting) activeFarm.ownerId else null,
                onOpenInventory = { showInventory = true },
                onOpenShop = { showShop = true },
                onOpenOrders = { showOrders = true },
                onOpenCommunity = onOpenCommunity,
                onOpenMayor = onOpenMayor,
                onOpenLeader = onOpenLeader,
                onVisitNeighbor = onVisitNeighbor,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    // Modal Overlays
    if (showInventory) {
        InventoryDialog(farm = myFarm, onDismiss = { showInventory = false })
    }
    if (showOrders && !isVisiting) {
        TruckOrdersDialog(
            farm = myFarm,
            onDeliver = { order ->
                onDeliverOrder(order)
                showOrders = false
            },
            onDismiss = { showOrders = false }
        )
    }
    activeMachine?.let { kind ->
        if (!isVisiting) {
            MachineQueueDialog(
                kind = kind,
                farm = myFarm,
                nowMs = nowMs,
                onQueueRecipe = onQueueRecipe,
                onCollectReady = { onCollectMachineReady(kind) },
                onDismiss = { activeMachine = null }
            )
        }
    }
    if (showShop) {
        RoadsideShopDialog(
            myFarm = myFarm,
            currentUid = myFarm.ownerId,
            coins = user.coins,
            listings = roadsideListings,
            onBuy = onBuyListing,
            onCreateListing = onCreateListing,
            onDismiss = { showShop = false }
        )
    }
    if (showNotifications) {
        Dialog(onDismissRequest = { showNotifications = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = WarmParchment,
                modifier = Modifier.widthIn(min = 320.dp, max = 520.dp).padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Notifications, contentDescription = null, tint = TurquoisePrimary)
                            Text("اعلان‌های روستا", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = WarmCharcoal)
                        }
                        IconButton(onClick = { showNotifications = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "بستن")
                        }
                    }
                    if (notifications.isEmpty()) {
                        Text("اعلان جدیدی وجود ندارد.", modifier = Modifier.padding(vertical = 16.dp))
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(notifications.take(15), key = { it.id }) { n ->
                                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                        Text(n.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                        Text(n.body, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
