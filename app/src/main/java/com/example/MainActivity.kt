package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.signOutFromGoogle
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeedbackToastCard
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.GuestVillageScreen
import com.example.ui.screens.LeaderPanelScreen
import com.example.ui.screens.MayorPanelScreen
import com.example.ui.screens.VillageHomeScreen
import com.example.ui.screens.VillageOnboardingScreen
import com.example.ui.state.UiState
import com.example.ui.theme.ShahryarTheme
import com.example.ui.viewmodel.ShahryarViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val isFirebaseReady = configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            ShahryarTheme {
                ShahryarAppRoot(isFirebaseReady = isFirebaseReady)
            }
        }
    }
}

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("روستا", Icons.Rounded.Home, Icons.Outlined.Home),
    COMMUNITY("جامعه", Icons.Rounded.Forum, Icons.Outlined.Forum),
    MAYOR("شهردار", Icons.Rounded.Gavel, Icons.Outlined.Gavel),
    LEADER("رهبر", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
}

@Composable
private fun ShahryarAppRoot(isFirebaseReady: Boolean) {
    if (!isFirebaseReady) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateCard(
                icon = Icons.Rounded.AdminPanelSettings,
                title = "پیکربندی آنلاین Firebase موجود نیست",
                subtitle = "این نسخه APK بدون فایل app/google-services.json ساخته شده است. فایل را در GitHub Secrets با نام GOOGLE_SERVICES_JSON اضافه کنید و دوباره بیلد بگیرید."
            )
        }
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestMode by remember { mutableStateOf(false) }
    var checkingAutoSignIn by remember { mutableStateOf(Firebase.auth.currentUser == null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) checkingAutoSignIn = false
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    checkingAutoSignIn = false
                },
                onUnauthenticated = {
                    checkingAutoSignIn = false
                }
            )
        }
    }

    val user = currentUser
    when {
        checkingAutoSignIn -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        user == null && isGuestMode -> {
            GuestVillageScreen(
                onExitToAuth = { isGuestMode = false }
            )
        }
        user == null -> {
            AuthScreen(
                onAuthSuccess = {
                    isGuestMode = false
                    currentUser = Firebase.auth.currentUser
                },
                onGuestModeClick = { isGuestMode = true }
            )
        }
        else -> {
            val uid = user.uid
            key(uid) {
                val appContext = context.applicationContext
                val vm: ShahryarViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val db = FirebaseFirestore.getInstance(
                                appContext.getString(R.string.firestore_database_id)
                            )
                            ShahryarViewModel(currentUserId = uid, db = db)
                        }
                    }
                )
                AuthenticatedVillageShell(
                    viewModel = vm,
                    onSignOut = {
                        signOutFromGoogle(credentialManager, scope) {
                            currentUser = null
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedVillageShell(
    viewModel: ShahryarViewModel,
    onSignOut: () -> Unit
) {
    val userState by viewModel.currentUserState.collectAsStateWithLifecycle()
    val village by viewModel.villageState.collectAsStateWithLifecycle()
    val plots by viewModel.plots.collectAsStateWithLifecycle()
    val citizens by viewModel.citizens.collectAsStateWithLifecycle()
    val events by viewModel.villageEvents.collectAsStateWithLifecycle()
    val lotteries by viewModel.lotteries.collectAsStateWithLifecycle()
    val proposals by viewModel.proposals.collectAsStateWithLifecycle()
    val chat by viewModel.chatMessages.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val ledger by viewModel.ledgerEntries.collectAsStateWithLifecycle()
    val punishments by viewModel.punishments.collectAsStateWithLifecycle()
    val requests by viewModel.requests.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val eventLog by viewModel.eventLog.collectAsStateWithLifecycle()
    val snapshots by viewModel.snapshots.collectAsStateWithLifecycle()
    val mlExports by viewModel.mlExports.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val replayReport by viewModel.replayReport.collectAsStateWithLifecycle()
    val exportPreview by viewModel.exportPreview.collectAsStateWithLifecycle()

    when (val state = userState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text("در حال بارگذاری روستای شهریار...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EmptyStateCard(
                        icon = Icons.Rounded.AdminPanelSettings,
                        title = "خطا در اتصال به سرور",
                        subtitle = state.message
                    )
                    androidx.compose.material3.OutlinedButton(onClick = onSignOut) {
                        Text("خروج و ورود دوباره")
                    }
                }
            }
        }
        is UiState.Success -> {
            val profile = state.data
            if (profile == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val banner = feedback
                        if (banner != null && banner.isError) {
                            EmptyStateCard(
                                icon = Icons.Rounded.AdminPanelSettings,
                                title = "خطا در ساخت یا دریافت پروفایل",
                                subtitle = banner.message
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                androidx.compose.material3.Button(
                                    onClick = viewModel::retryEnsureProfile,
                                    enabled = !busy
                                ) {
                                    Text(if (busy) "در حال تلاش..." else "تلاش مجدد")
                                }
                                androidx.compose.material3.OutlinedButton(onClick = onSignOut) {
                                    Text("خروج")
                                }
                            }
                        } else {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text("در حال آماده‌سازی پروفایل شهروند...", style = MaterialTheme.typography.bodyMedium)
                            androidx.compose.material3.TextButton(onClick = onSignOut) {
                                Text("بازگشت به صفحه ورود")
                            }
                        }
                    }
                }
            } else if (profile.villageId.isBlank() || village == null) {
                VillageOnboardingScreen(
                    user = profile,
                    busy = busy,
                    feedback = feedback,
                    onDismissFeedback = viewModel::clearFeedback,
                    onFoundVillage = viewModel::foundVillage,
                    onJoinVillage = viewModel::joinVillage,
                    onSignOut = onSignOut
                )
            } else {
                val activeVillage = village!!
                val availableTabs = remember(profile.parsedRole) {
                    buildList {
                        add(AppTab.HOME)
                        add(AppTab.COMMUNITY)
                        if (profile.parsedRole == UserRole.MAYOR || profile.parsedRole == UserRole.LEADER) {
                            add(AppTab.MAYOR)
                        }
                        if (profile.parsedRole == UserRole.LEADER) {
                            add(AppTab.LEADER)
                        }
                    }
                }
                var currentTab by remember { mutableStateOf(AppTab.HOME) }
                if (currentTab !in availableTabs) currentTab = AppTab.HOME

                if (currentTab != AppTab.HOME) {
                    BackHandler { currentTab = AppTab.HOME }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isExpanded = maxWidth >= 700.dp

                    val contentBody: @Composable (Modifier) -> Unit = { mod ->
                        Column(modifier = mod.fillMaxSize()) {
                            AnimatedVisibility(visible = feedback != null) {
                                feedback?.let { banner ->
                                    FeedbackToastCard(
                                        banner = banner,
                                        onDismiss = viewModel::clearFeedback,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                when (currentTab) {
                                    AppTab.HOME -> VillageHomeScreen(
                                        user = profile,
                                        village = activeVillage,
                                        plots = plots,
                                        notifications = notifications,
                                        onPlant = viewModel::plantCrop,
                                        onHarvest = viewModel::harvestCrop,
                                        onHelpNeighbor = viewModel::helpNeighbor,
                                        onPurchasePlot = viewModel::purchasePlot,
                                        onUpgradeHouse = viewModel::upgradeHouse,
                                        onPlaceBuilding = viewModel::placeBuilding,
                                        onUpgradeBuilding = viewModel::upgradeBuilding,
                                        onSwapPlots = viewModel::swapPlotContents
                                    )
                                    AppTab.COMMUNITY -> CommunityScreen(
                                        user = profile,
                                        chatMessages = chat,
                                        events = events,
                                        lotteries = lotteries,
                                        proposals = proposals,
                                        ledgerEntries = ledger,
                                        punishments = punishments,
                                        requests = requests,
                                        onSendChat = viewModel::sendChat,
                                        onJoinEvent = viewModel::joinEvent,
                                        onBuyLotteryTicket = viewModel::buyLotteryTicket,
                                        onVote = viewModel::vote,
                                        onSubmitRequest = viewModel::submitRequest,
                                        onAppealPunishment = viewModel::appealPunishment,
                                        onDeletePii = viewModel::deletePrivatePii,
                                        onSignOut = onSignOut
                                    )
                                    AppTab.MAYOR -> MayorPanelScreen(
                                        actor = profile,
                                        village = activeVillage,
                                        citizens = citizens,
                                        plots = plots,
                                        lotteries = lotteries,
                                        requests = requests,
                                        auditLogs = auditLogs,
                                        onCreateEvent = viewModel::createEvent,
                                        onCreateLottery = viewModel::createLottery,
                                        onDrawLottery = viewModel::drawLottery,
                                        onCreateProposal = viewModel::createProposal,
                                        onAllocatePublicPlot = viewModel::allocatePublicPlot,
                                        onIssuePunishment = { target, type, hours, fine, reason ->
                                            viewModel.issuePunishment(target, type, hours, fine, reason, profile.parsedRole == UserRole.LEADER)
                                        },
                                        onReviewRequest = viewModel::reviewRequest
                                    )
                                    AppTab.LEADER -> LeaderPanelScreen(
                                        village = activeVillage,
                                        citizens = citizens,
                                        eventLog = eventLog,
                                        snapshots = snapshots,
                                        mlExports = mlExports,
                                        replayReport = replayReport,
                                        exportPreview = exportPreview,
                                        onUpdateEnvironment = viewModel::updateEnvironment,
                                        onGrantResources = viewModel::grantResources,
                                        onToggleMayor = viewModel::toggleMayor,
                                        onPermanentBan = { target, reason ->
                                            viewModel.issuePunishment(target, "permanent_ban", 0L, 0L, reason, true)
                                        },
                                        onRestoreAccount = viewModel::restoreAccount,
                                        onCreateSnapshot = viewModel::createSnapshot,
                                        onCompensateEvent = viewModel::compensateEvent,
                                        onRunReplay = viewModel::runEventReplay,
                                        onPreviewExport = viewModel::previewDatasetExport,
                                        onExportAndShare = viewModel::exportAndShareDataset
                                    )
                                }
                            }
                        }
                    }

                    if (isExpanded) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                        ) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                availableTabs.forEach { tab ->
                                    NavigationRailItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                if (currentTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) }
                                    )
                                }
                            }
                            contentBody(Modifier.weight(1f))
                        }
                    } else {
                        Scaffold(
                            containerColor = MaterialTheme.colorScheme.background,
                            contentWindowInsets = WindowInsets.safeDrawing,
                            bottomBar = {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    availableTabs.forEach { tab ->
                                        NavigationBarItem(
                                            selected = currentTab == tab,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    if (currentTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) }
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            contentBody(Modifier.padding(innerPadding))
                        }
                    }
                }
            }
        }
    }
}
