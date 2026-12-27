package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BuildingType
import com.example.data.model.CropType
import com.example.data.model.Plot
import com.example.data.model.UserProfile
import com.example.data.model.Village
import com.example.data.model.VillageNotification
import com.example.ui.components.BuildTraySheetContent
import com.example.ui.components.IsometricVillageCanvas
import com.example.ui.components.PlotInspectorSheetContent
import com.example.ui.components.QuickListSheetContent
import com.example.ui.components.VillageBottomDock
import com.example.ui.components.VillageCameraControls
import com.example.ui.components.VillageModeBanner
import com.example.ui.components.VillageNotificationsSheetContent
import com.example.ui.components.VillageTopHud
import com.example.ui.components.rememberIsometricCamera
import com.example.ui.theme.TurquoisePrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    onUpgradeHouse: (Plot) -> Unit,
    onPlaceBuilding: (Plot, BuildingType) -> Unit = { _, _ -> },
    onUpgradeBuilding: (Plot) -> Unit = {},
    onSwapPlots: (Plot, Plot) -> Unit = { _, _ -> }
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val camera = rememberIsometricCamera()

    var selectedPlotId by remember { mutableStateOf<String?>(null) }
    var placingBuilding by remember { mutableStateOf<BuildingType?>(null) }
    var moveModeActive by remember { mutableStateOf(false) }
    var moveSourcePlotId by remember { mutableStateOf<String?>(null) }
    var showBuildTray by remember { mutableStateOf(false) }
    var showQuickList by remember { mutableStateOf(false) }
    var showNotifSheet by remember { mutableStateOf(false) }
    var localHint by remember { mutableStateOf<String?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    LaunchedEffect(localHint) {
        if (localHint != null) {
            delay(2600L)
            localHint = null
        }
    }

    val isSpecialMode = placingBuilding != null || moveModeActive
    BackHandler(enabled = isSpecialMode) {
        placingBuilding = null
        moveModeActive = false
        moveSourcePlotId = null
    }

    val harvestReadyCount = remember(plots, user.userId, nowMs) {
        plots.count { it.ownerId == user.userId && it.readyForHarvest(nowMs) }
    }
    val hasEmptyOwnedPlot = remember(plots, user.userId) {
        plots.any { it.ownerId == user.userId && it.isEmptyBuildable }
    }

    val highlightPredicate: (Plot) -> Boolean = remember(placingBuilding, moveModeActive, moveSourcePlotId, user.userId) {
        { plot ->
            when {
                placingBuilding != null -> plot.ownerId == user.userId && plot.isEmptyBuildable
                moveModeActive && moveSourcePlotId != null -> plot.ownerId == user.userId && plot.plotDocId != moveSourcePlotId
                moveModeActive -> plot.ownerId == user.userId && (plot.hasBuilding || plot.hasCrop)
                else -> false
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed Clash-of-Clans–style 2.5D isometric village canvas
        IsometricVillageCanvas(
            village = village,
            plots = plots,
            currentUserId = user.userId,
            selectedPlotId = selectedPlotId,
            moveSourcePlotId = moveSourcePlotId,
            highlightPredicate = highlightPredicate,
            camera = camera,
            onPlotTap = { tapped ->
                val buildingToPlace = placingBuilding
                when {
                    buildingToPlace != null -> {
                        if (tapped.ownerId == user.userId && tapped.isEmptyBuildable) {
                            onPlaceBuilding(tapped, buildingToPlace)
                            placingBuilding = null
                        } else {
                            localHint = "لطفاً یک زمین خالی متعلق به خودتان انتخاب کنید."
                        }
                    }
                    moveModeActive -> {
                        val sourceId = moveSourcePlotId
                        if (sourceId == null) {
                            if (tapped.ownerId == user.userId) {
                                moveSourcePlotId = tapped.plotDocId
                            } else {
                                localHint = "فقط زمین‌های خودتان را می‌توانید جابه‌جا کنید."
                            }
                        } else if (tapped.plotDocId == sourceId) {
                            moveSourcePlotId = null
                        } else if (tapped.ownerId == user.userId) {
                            val sourcePlot = plots.firstOrNull { it.plotDocId == sourceId }
                            if (sourcePlot != null) {
                                onSwapPlots(sourcePlot, tapped)
                            }
                            moveSourcePlotId = null
                            moveModeActive = false
                        } else {
                            localHint = "مقصد جابه‌جایی باید متعلق به خودتان باشد."
                        }
                    }
                    else -> {
                        selectedPlotId = tapped.plotDocId
                    }
                }
            },
            onPlotLongPress = { pressed ->
                if (pressed.ownerId == user.userId) {
                    placingBuilding = null
                    selectedPlotId = null
                    moveModeActive = true
                    moveSourcePlotId = pressed.plotDocId
                    localHint = "حالا روی زمین مقصد خودتان بزنید تا جابه‌جا شود."
                } else {
                    localHint = "جابه‌جایی فقط روی زمین‌های خودتان ممکن است."
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Floating top HUD: village identity + resource pills + active mode banner
        Column(modifier = Modifier.align(Alignment.TopCenter)) {
            VillageTopHud(
                user = user,
                village = village,
                notificationCount = notifications.size,
                onCopyCode = {
                    clipboard.setText(AnnotatedString(village.code))
                    localHint = "کد دعوت «${village.code}» کپی شد."
                },
                onOpenNotifications = { showNotifSheet = true }
            )
            VillageModeBanner(
                placingBuilding = placingBuilding,
                moveModeActive = moveModeActive,
                moveSourceSelected = moveSourcePlotId != null,
                onCancel = {
                    placingBuilding = null
                    moveModeActive = false
                    moveSourcePlotId = null
                }
            )
            AnimatedVisibility(
                visible = localHint != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 6.dp, start = 20.dp, end = 20.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, TurquoisePrimary.copy(alpha = 0.5f)),
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = localHint.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Floating camera zoom / recenter controls
        VillageCameraControls(
            onZoomIn = { scope.launch { camera.zoomBy(1.22f) } },
            onZoomOut = { scope.launch { camera.zoomBy(0.82f) } },
            onRecenter = { scope.launch { camera.recenter() } },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp, top = 64.dp)
        )

        // Floating bottom action dock
        VillageBottomDock(
            moveModeActive = moveModeActive,
            harvestReadyCount = harvestReadyCount,
            onOpenBuildTray = {
                moveModeActive = false
                moveSourcePlotId = null
                placingBuilding = null
                showBuildTray = true
            },
            onToggleMoveMode = {
                placingBuilding = null
                if (moveModeActive) {
                    moveModeActive = false
                    moveSourcePlotId = null
                } else {
                    moveModeActive = true
                    moveSourcePlotId = null
                }
            },
            onOpenQuickList = { showQuickList = true },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    // Contextual Plot Inspector Bottom Sheet
    selectedPlotId?.let { plotId ->
        val freshPlot = plots.firstOrNull { it.plotDocId == plotId }
        if (freshPlot != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { selectedPlotId = null },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                PlotInspectorSheetContent(
                    plot = freshPlot,
                    user = user,
                    nowMs = nowMs,
                    onPlant = { crop ->
                        onPlant(freshPlot, crop)
                        selectedPlotId = null
                    },
                    onHarvest = {
                        onHarvest(freshPlot)
                        selectedPlotId = null
                    },
                    onHelpNeighbor = {
                        onHelpNeighbor(freshPlot)
                        selectedPlotId = null
                    },
                    onPurchase = {
                        onPurchasePlot(freshPlot)
                        selectedPlotId = null
                    },
                    onPlaceBuilding = { building ->
                        onPlaceBuilding(freshPlot, building)
                        selectedPlotId = null
                    },
                    onUpgradeBuilding = {
                        onUpgradeBuilding(freshPlot)
                        selectedPlotId = null
                    },
                    onUpgradeHouse = {
                        onUpgradeHouse(freshPlot)
                        selectedPlotId = null
                    },
                    onStartMove = {
                        selectedPlotId = null
                        placingBuilding = null
                        moveModeActive = true
                        moveSourcePlotId = freshPlot.plotDocId
                    }
                )
            }
        }
    }

    // Build Tray Bottom Sheet
    if (showBuildTray) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showBuildTray = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            BuildTraySheetContent(
                user = user,
                hasEmptyOwnedPlot = hasEmptyOwnedPlot,
                onSelectBuilding = { building ->
                    showBuildTray = false
                    moveModeActive = false
                    moveSourcePlotId = null
                    placingBuilding = building
                }
            )
        }
    }

    // Quick List Bottom Sheet
    if (showQuickList) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQuickList = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            QuickListSheetContent(
                plots = plots,
                currentUserId = user.userId,
                nowMs = nowMs,
                onSelectPlot = { plot ->
                    showQuickList = false
                    selectedPlotId = plot.plotDocId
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
            VillageNotificationsSheetContent(notifications = notifications)
        }
    }
}
