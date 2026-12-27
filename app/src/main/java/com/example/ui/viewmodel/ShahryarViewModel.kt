package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.friendlyPersianError
import com.example.data.model.AuditLog
import com.example.data.model.BuildingType
import com.example.data.model.ChatMessage
import com.example.data.model.CitizenRequest
import com.example.data.model.CropType
import com.example.data.model.EventLogRecord
import com.example.data.model.LedgerEntry
import com.example.data.model.Lottery
import com.example.data.model.MlDatasetExportRecord
import com.example.data.model.Plot
import com.example.data.model.Proposal
import com.example.data.model.Punishment
import com.example.data.model.ReplayReport
import com.example.data.model.StateSnapshotRecord
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.Village
import com.example.data.model.VillageBiome
import com.example.data.model.VillageEvent
import com.example.data.model.VillageNotification
import com.example.data.model.VillageSeason
import com.example.data.model.VillageWeather
import com.example.data.repository.CitizenActionsRepository
import com.example.data.repository.GovernanceRepository
import com.example.data.repository.ShahryarRepository
import com.example.domain.DatasetExportFilter
import com.example.domain.DatasetExporter
import com.example.domain.EventReplayEngine
import com.example.ui.state.FeedbackBanner
import com.example.ui.state.UiState
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ShahryarViewModel(
    private val currentUserId: String,
    private val db: FirebaseFirestore
) : ViewModel() {

    private val repo = ShahryarRepository(db)
    private val citizenActions = CitizenActionsRepository(db, repo.events)
    private val governance = GovernanceRepository(db, repo.events)

    private val _feedback = MutableStateFlow<FeedbackBanner?>(null)
    val feedback: StateFlow<FeedbackBanner?> = _feedback.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _replayReport = MutableStateFlow<ReplayReport?>(null)
    val replayReport: StateFlow<ReplayReport?> = _replayReport.asStateFlow()

    private val _exportPreview = MutableStateFlow<String>("")
    val exportPreview: StateFlow<String> = _exportPreview.asStateFlow()

    private fun <T> Flow<T>.toSafeUiState(defaultError: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error(friendlyPersianError(fsError ?: error).ifBlank { defaultError }))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private fun <T> Flow<List<T>>.toSafeList(): StateFlow<List<T>> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val currentUserState: StateFlow<UiState<UserProfile?>> =
        repo.observeCurrentUser(currentUserId)
            .toSafeUiState("خطا در دریافت پروفایل شهروند")

    private val activeProfileFlow: Flow<UserProfile?> =
        currentUserState.map { (it as? UiState.Success)?.data }.distinctUntilChanged()

    private val villageIdFlow: Flow<String> =
        activeProfileFlow.map { it?.villageId.orEmpty() }.distinctUntilChanged()

    val villageState: StateFlow<Village?> = villageIdFlow.flatMapLatest { vid ->
        if (vid.isBlank()) flowOf(null) else repo.observeVillage(currentUserId, vid)
    }.catch { error ->
        val fsError = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        emit(null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val plots: StateFlow<List<Plot>> = villageIdFlow.flatMapLatest { vid ->
        if (vid.isBlank()) flowOf(emptyList()) else repo.observePlots(currentUserId, vid)
    }.toSafeList()

    val citizens: StateFlow<List<UserProfile>> = villageIdFlow.flatMapLatest { vid ->
        if (vid.isBlank()) flowOf(emptyList()) else repo.observeCitizens(currentUserId, vid)
    }.toSafeList()

    val villageEvents: StateFlow<List<VillageEvent>> = villageIdFlow.flatMapLatest { vid ->
        if (vid.isBlank()) flowOf(emptyList()) else repo.observeEvents(currentUserId, vid)
    }.toSafeList()

    val lotteries: StateFlow<List<Lottery>> = villageIdFlow.flatMapLatest { vid ->
        if (vid.isBlank()) flowOf(emptyList()) else repo.observeLotteries(currentUserId, vid)
    }.toSafeList()

    val proposals: StateFlow<List<Proposal>> = villageIdFlow.flatMapLatest { vid ->
        if (vid.isBlank()) flowOf(emptyList()) else repo.observeProposals(currentUserId, vid)
    }.toSafeList()

    val chatMessages: StateFlow<List<ChatMessage>> = villageIdFlow.flatMapLatest { vid ->
        if (vid.isBlank()) flowOf(emptyList()) else repo.observeChat(currentUserId, vid)
    }.toSafeList()

    val notifications: StateFlow<List<VillageNotification>> = activeProfileFlow
        .map { (it?.villageId.orEmpty()) to (it?.parsedRole == UserRole.LEADER || it?.parsedRole == UserRole.MAYOR) }
        .distinctUntilChanged()
        .flatMapLatest { (vid, priv) ->
            if (vid.isBlank()) flowOf(emptyList()) else repo.observeNotifications(currentUserId, vid, priv)
        }.toSafeList()

    val ledgerEntries: StateFlow<List<LedgerEntry>> = activeProfileFlow
        .map { (it?.villageId.orEmpty()) to (it?.parsedRole == UserRole.LEADER || it?.parsedRole == UserRole.MAYOR) }
        .distinctUntilChanged()
        .flatMapLatest { (vid, priv) ->
            if (vid.isBlank()) flowOf(emptyList()) else repo.observeLedger(currentUserId, vid, priv)
        }.toSafeList()

    val punishments: StateFlow<List<Punishment>> = activeProfileFlow
        .map { (it?.villageId.orEmpty()) to (it?.parsedRole == UserRole.LEADER || it?.parsedRole == UserRole.MAYOR) }
        .distinctUntilChanged()
        .flatMapLatest { (vid, priv) ->
            if (vid.isBlank()) flowOf(emptyList()) else repo.observePunishments(currentUserId, vid, priv)
        }.toSafeList()

    val requests: StateFlow<List<CitizenRequest>> = activeProfileFlow
        .map { (it?.villageId.orEmpty()) to (it?.parsedRole == UserRole.LEADER || it?.parsedRole == UserRole.MAYOR) }
        .distinctUntilChanged()
        .flatMapLatest { (vid, priv) ->
            if (vid.isBlank()) flowOf(emptyList()) else repo.observeRequests(currentUserId, vid, priv)
        }.toSafeList()

    val auditLogs: StateFlow<List<AuditLog>> = activeProfileFlow
        .map { (it?.villageId.orEmpty()) to (it?.parsedRole == UserRole.LEADER || it?.parsedRole == UserRole.MAYOR) }
        .distinctUntilChanged()
        .flatMapLatest { (vid, priv) ->
            if (vid.isBlank() || !priv) flowOf(emptyList()) else repo.observeAuditLogs(currentUserId, vid)
        }.toSafeList()

    val eventLog: StateFlow<List<EventLogRecord>> = activeProfileFlow
        .map { (it?.villageId.orEmpty()) to (it?.parsedRole == UserRole.LEADER) }
        .distinctUntilChanged()
        .flatMapLatest { (vid, leader) ->
            if (vid.isBlank()) flowOf(emptyList()) else repo.observeEventLog(currentUserId, vid, leader)
        }.toSafeList()

    val snapshots: StateFlow<List<StateSnapshotRecord>> = activeProfileFlow
        .map { (it?.villageId.orEmpty()) to (it?.parsedRole == UserRole.LEADER) }
        .distinctUntilChanged()
        .flatMapLatest { (vid, leader) ->
            if (vid.isBlank() || !leader) flowOf(emptyList()) else repo.observeSnapshots(currentUserId, vid)
        }.toSafeList()

    val mlExports: StateFlow<List<MlDatasetExportRecord>> = activeProfileFlow
        .map { (it?.villageId.orEmpty()) to (it?.parsedRole == UserRole.LEADER) }
        .distinctUntilChanged()
        .flatMapLatest { (vid, leader) ->
            if (vid.isBlank() || !leader) flowOf(emptyList()) else repo.observeMlExports(currentUserId, vid)
        }.toSafeList()

    init {
        retryEnsureProfile()
    }

    fun retryEnsureProfile() {
        viewModelScope.launch {
            _busy.value = true
            try {
                repo.ensureUserProfile()
                    .onSuccess { clearFeedback() }
                    .onFailure { err -> postError(friendlyPersianError(err)) }
            } finally {
                _busy.value = false
            }
        }
    }

    fun clearFeedback() { _feedback.value = null }

    private fun postSuccess(msg: String) { _feedback.value = FeedbackBanner(msg, false) }
    private fun postError(msg: String) { _feedback.value = FeedbackBanner(msg, true) }

    private inline fun runAction(
        successMessage: String? = null,
        crossinline block: suspend () -> Result<Any?>
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                block()
                    .onSuccess { res ->
                        val msg = when {
                            res is String && successMessage == null -> res
                            successMessage != null -> successMessage
                            else -> "عملیات با موفقیت ثبت شد."
                        }
                        postSuccess(msg)
                    }
                    .onFailure { err -> postError(friendlyPersianError(err)) }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _busy.value = false
            }
        }
    }

    private fun userOrNull(): UserProfile? = (currentUserState.value as? UiState.Success)?.data

    // --- Onboarding ---
    fun foundVillage(name: String, biome: VillageBiome) = runAction(null) {
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("پروفایل آماده نیست."))
        repo.foundVillage(u, name, biome).map { code -> "روستا تأسیس شد! کد دعوت: $code" }
    }

    fun joinVillage(code: String) = runAction(null) {
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("پروفایل آماده نیست."))
        repo.joinVillageByCode(u, code).map { name -> "با موفقیت به روستای «$name» پیوستید." }
    }

    fun deletePrivatePii() = runAction("داده‌های شخصی حذف شد و تاریخچه رفتاری ناشناس باقی ماند.") {
        repo.deletePrivatePii()
    }

    // --- Citizen Gameplay ---
    fun plantCrop(plot: Plot, crop: CropType) = runAction("${crop.labelFa} با موفقیت کاشته شد.") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        citizenActions.plantCrop(v, u, plot, crop)
    }

    fun harvestCrop(plot: Plot) = runAction(null) {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        citizenActions.harvestCrop(v, u, plot)
    }

    fun helpNeighbor(plot: Plot) = runAction("مزرعه همسایه آبیاری شد! (+۱۲ سکه و +۶ امتیاز)") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        citizenActions.helpNeighborPlot(v, u, plot)
    }

    fun purchasePlot(plot: Plot) = runAction("قطعه زمین جدید به نام شما ثبت شد.") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        citizenActions.purchasePlot(v, u, plot, plots.value)
    }

    fun upgradeHouse(plot: Plot) = runAction("خانه با موفقیت ارتقا یافت!") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        citizenActions.upgradeHouse(v, u, plot)
    }

    fun placeBuilding(plot: Plot, building: BuildingType) = runAction("${building.labelFa} با موفقیت ساخته شد!") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        citizenActions.placeBuilding(v, u, plot, building)
    }

    fun upgradeBuilding(plot: Plot) = runAction("ساختمان با موفقیت ارتقا یافت!") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        citizenActions.upgradeBuilding(v, u, plot)
    }

    fun swapPlotContents(source: Plot, target: Plot) = runAction("مکان ساختمان و مزرعه با موفقیت جابه‌جا شد.") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        citizenActions.swapPlotContents(v, u, source, target)
    }

    fun joinEvent(event: VillageEvent) = runAction("ثبت‌نام در رویداد انجام شد.") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        citizenActions.joinEvent(v, u, event)
    }

    fun buyLotteryTicket(lottery: Lottery) = runAction("بلیت قرعه‌کشی خریداری شد.") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        citizenActions.buyLotteryTicket(v, u, lottery)
    }

    fun vote(proposal: Proposal, voteYes: Boolean) = runAction("رأی شما به‌صورت تغییرناپذیر ثبت شد.") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        citizenActions.voteOnProposal(v, u, proposal, voteYes)
    }

    fun sendChat(text: String) = runAction("پیام ارسال شد.") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        citizenActions.sendChatMessage(v, u, text)
    }

    fun submitRequest(type: String, desc: String) = runAction("درخواست شما برای بررسی شهردار ثبت شد.") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        citizenActions.submitCitizenRequest(v, u, type, desc)
    }

    fun appealPunishment(punishment: Punishment, appealText: String) = runAction("اعتراض شما ثبت شد.") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        citizenActions.appealPunishment(v, u, punishment, appealText)
    }

    // --- Mayor & Leader ---
    fun createEvent(title: String, desc: String, category: String, rewardCoins: Long, rewardScore: Long, entryFee: Long) =
        runAction("رویداد جدید ایجاد و به اهالی اعلام شد.") {
            val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
            val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
            governance.createEvent(v, u, title, desc, category, rewardCoins, rewardScore, entryFee)
        }

    fun createLottery(title: String, prizeCoins: Long, ticketPrice: Long) =
        runAction("قرعه‌کشی جدید ایجاد شد.") {
            val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
            val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
            governance.createLottery(v, u, title, prizeCoins, ticketPrice)
        }

    fun drawLottery(lottery: Lottery) = runAction(null) {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        governance.drawLotteryAuditable(v, u, lottery).map { "برنده قرعه‌کشی: $it" }
    }

    fun createProposal(title: String, desc: String, type: String) =
        runAction("همه‌پرسی جدید ایجاد شد.") {
            val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
            val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
            governance.createProposal(v, u, title, desc, type)
        }

    fun allocatePublicPlot(plot: Plot, target: UserProfile, reason: String) =
        runAction("زمین عمومی با موفقیت تخصیص یافت.") {
            val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
            val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
            governance.allocatePublicPlot(v, u, plot, target, reason)
        }

    fun issuePunishment(
        target: UserProfile,
        type: String,
        durationHours: Long,
        fineCoins: Long,
        reason: String,
        twoFactorConfirmed: Boolean
    ) = runAction("مجازات همراه با لاگ و امکان اعتراض ثبت شد.") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        governance.issuePunishment(v, u, target, type, durationHours, fineCoins, reason, twoFactorConfirmed)
    }

    fun reviewRequest(req: CitizenRequest, approve: Boolean, note: String) =
        runAction(if (approve) "درخواست تأیید شد." else "درخواست رد شد.") {
            val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
            val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
            governance.reviewCitizenRequest(v, u, req, approve, note)
        }

    // --- Leader Only ---
    fun updateEnvironment(
        biome: VillageBiome,
        season: VillageSeason,
        weather: VillageWeather,
        taxRate: Long,
        quota: Long,
        rulesNote: String,
        reason: String
    ) = runAction("محیط و قوانین روستا به‌روزرسانی شد.") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        governance.updateEnvironment(v, u, biome, season, weather, taxRate, quota, rulesNote, reason)
    }

    fun grantResources(target: UserProfile, coins: Long, score: Long, reason: String) =
        runAction("منابع با ثبت دفتر کل و لاگ به ${target.displayName} اعطا شد.") {
            val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
            val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
            governance.grantResources(v, u, target, coins, score, reason)
        }

    fun toggleMayor(target: UserProfile, appoint: Boolean, reason: String) =
        runAction(if (appoint) "${target.displayName} به عنوان شهردار منصوب شد." else "شهردار عزل شد.") {
            val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
            val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
            governance.appointOrDismissMayor(v, u, target, appoint, reason)
        }

    fun restoreAccount(target: UserProfile, reason: String) =
        runAction("حساب ${target.displayName} بازگردانی شد.") {
            val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
            val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
            governance.restoreAccount(v, u, target, reason)
        }

    fun createSnapshot() = runAction("اسنپ‌شات وضعیت روستا ثبت شد.") {
        val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
        val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
        governance.createStateSnapshot(v, u, citizens.value, plots.value)
    }

    fun compensateEvent(originalEventId: String, reason: String) =
        runAction("رویداد جبرانی بدون حذف تاریخچه ثبت شد.") {
            val v = villageState.value ?: return@runAction Result.failure(IllegalStateException("روستا یافت نشد."))
            val u = userOrNull() ?: return@runAction Result.failure(IllegalStateException("کاربر یافت نشد."))
            governance.recordCompensatingEvent(v, u, originalEventId, reason)
        }

    fun runEventReplay() {
        val report = EventReplayEngine.replay(eventLog.value, villageState.value)
        _replayReport.value = report
        if (report.parityVerified) {
            postSuccess("بازسازی ${report.eventsProcessed} رویداد با وضعیت فعلی کاملاً منطبق است.")
        } else {
            postError("بازسازی انجام شد اما ${report.mismatches.size} مغایرت شناسایی شد.")
        }
    }

    fun previewDatasetExport(roleFilter: String, eventTypePrefix: String) {
        val filter = DatasetExportFilter(roleFilter = roleFilter, eventTypePrefix = eventTypePrefix)
        val (jsonl, count) = DatasetExporter.exportJsonl(eventLog.value, filter)
        val sample = jsonl.lineSequence().firstOrNull().orEmpty()
        _exportPreview.value = if (count == 0) "ردیفی با این فیلتر پیدا نشد." else "تعداد ردیف: $count\n$sample"
    }

    fun exportAndShareDataset(
        context: Context,
        format: String,
        roleFilter: String,
        eventTypePrefix: String
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val filter = DatasetExportFilter(roleFilter = roleFilter, eventTypePrefix = eventTypePrefix)
                val (content, count) = if (format == "csv") {
                    DatasetExporter.exportCsv(eventLog.value, filter)
                } else {
                    DatasetExporter.exportJsonl(eventLog.value, filter)
                }
                if (count == 0) {
                    postError("هیچ رویدادی با فیلتر انتخاب‌شده یافت نشد.")
                    return@launch
                }
                val v = villageState.value
                val u = userOrNull()
                if (v != null && u != null) {
                    governance.recordMlExportAudit(v, u, format, count, roleFilter, eventTypePrefix)
                }
                val exportDir = File(context.cacheDir, "ml_exports").apply { mkdirs() }
                val ext = if (format == "csv") "csv" else "jsonl"
                val file = File(exportDir, "shahryar_dataset_${System.currentTimeMillis()}.$ext")
                file.writeText(content, Charsets.UTF_8)

                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = if (format == "csv") "text/csv" else "application/json"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "دیتاست ناشناس‌شده بازی شهریار ($count ردیف)")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "اشتراک‌گذاری دیتاست ML"))
                postSuccess("فایل $ext با $count ردیف ناشناس‌شده آماده اشتراک‌گذاری شد.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postError("خطا در تولید خروجی دیتاست: ${e.localizedMessage}")
            } finally {
                _busy.value = false
            }
        }
    }
}
