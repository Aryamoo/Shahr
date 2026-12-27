package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.EventLogRecord
import com.example.data.model.MlDatasetExportRecord
import com.example.data.model.ReplayReport
import com.example.data.model.StateSnapshotRecord
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.Village
import com.example.data.model.VillageBiome
import com.example.data.model.VillageSeason
import com.example.data.model.VillageWeather
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatMetricCard
import com.example.ui.components.TwoFactorConfirmDialog
import com.example.ui.theme.OliveContainer
import com.example.ui.theme.OliveGreen
import com.example.ui.theme.PomegranateContainer
import com.example.ui.theme.PomegranateRed
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.TerracottaSecondary
import com.example.ui.theme.TurquoisePrimary

@Composable
fun LeaderPanelScreen(
    village: Village,
    citizens: List<UserProfile>,
    eventLog: List<EventLogRecord>,
    snapshots: List<StateSnapshotRecord>,
    mlExports: List<MlDatasetExportRecord>,
    replayReport: ReplayReport?,
    exportPreview: String,
    onUpdateEnvironment: (VillageBiome, VillageSeason, VillageWeather, Long, Long, String, String) -> Unit,
    onGrantResources: (UserProfile, Long, Long, String) -> Unit,
    onToggleMayor: (UserProfile, Boolean, String) -> Unit,
    onPermanentBan: (UserProfile, String) -> Unit,
    onRestoreAccount: (UserProfile, String) -> Unit,
    onCreateSnapshot: () -> Unit,
    onCompensateEvent: (String, String) -> Unit,
    onRunReplay: () -> Unit,
    onPreviewExport: (String, String) -> Unit,
    onExportAndShare: (android.content.Context, String, String, String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("محیط و اعضا", "رویدادها و Replay", "دیتاست ML")

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal) }
                )
            }
        }
        when (selectedTab) {
            0 -> EnvironmentAndUsersTab(
                village, citizens, onUpdateEnvironment, onGrantResources, onToggleMayor, onPermanentBan, onRestoreAccount
            )
            1 -> EventsAndReplayTab(
                eventLog, snapshots, replayReport, onCreateSnapshot, onCompensateEvent, onRunReplay
            )
            else -> MlExportTab(
                eventLog, mlExports, exportPreview, onPreviewExport, onExportAndShare
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EnvironmentAndUsersTab(
    village: Village,
    citizens: List<UserProfile>,
    onUpdateEnvironment: (VillageBiome, VillageSeason, VillageWeather, Long, Long, String, String) -> Unit,
    onGrantResources: (UserProfile, Long, Long, String) -> Unit,
    onToggleMayor: (UserProfile, Boolean, String) -> Unit,
    onPermanentBan: (UserProfile, String) -> Unit,
    onRestoreAccount: (UserProfile, String) -> Unit
) {
    var biome by remember(village.biome) { mutableStateOf(village.parsedBiome) }
    var season by remember(village.season) { mutableStateOf(village.parsedSeason) }
    var weather by remember(village.weather) { mutableStateOf(village.parsedWeather) }
    var taxRate by remember(village.taxRate) { mutableStateOf(village.taxRate.toString()) }
    var quota by remember(village.publicPlotQuota) { mutableStateOf(village.publicPlotQuota.toString()) }
    var rulesNote by remember(village.rulesNote) { mutableStateOf(village.rulesNote) }

    var pending2FaTitle by remember { mutableStateOf("") }
    var pending2FaDesc by remember { mutableStateOf("") }
    var pending2FaAction by remember { mutableStateOf<((String) -> Unit)?>(null) }

    var grantTarget by remember { mutableStateOf<UserProfile?>(null) }
    var grantCoins by remember { mutableStateOf("100") }
    var grantScore by remember { mutableStateOf("20") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = TurquoisePrimary)
                        Text("تنظیمات اقلیم، فصل و قوانین روستا", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text("اقلیم (Biome):", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VillageBiome.entries.forEach { b ->
                            FilterChip(selected = biome == b, onClick = { biome = b }, label = { Text(b.labelFa) })
                        }
                    }
                    Text("فصل:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VillageSeason.entries.forEach { s ->
                            FilterChip(selected = season == s, onClick = { season = s }, label = { Text(s.labelFa) })
                        }
                    }
                    Text("آب‌وهوا:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VillageWeather.entries.forEach { w ->
                            FilterChip(selected = weather == w, onClick = { weather = w }, label = { Text(w.labelFa) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = taxRate, onValueChange = { taxRate = it.filter(Char::isDigit) }, label = { Text("مالیات ٪") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = quota, onValueChange = { quota = it.filter(Char::isDigit) }, label = { Text("سهمیه زمین") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = rulesNote, onValueChange = { rulesNote = it }, label = { Text("آیین‌نامه روستا") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            pending2FaTitle = "تأیید تغییر محیط روستا"
                            pending2FaDesc = "فصل به ${season.labelFa}، هوا به ${weather.labelFa} و اقلیم به ${biome.labelFa} تغییر می‌کند و در AuditLog ثبت خواهد شد."
                            pending2FaAction = { reason ->
                                onUpdateEnvironment(biome, season, weather, taxRate.toLongOrNull() ?: 5L, quota.toLongOrNull() ?: 6L, rulesNote, reason)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TurquoisePrimary),
                        modifier = Modifier.fillMaxWidth().testTag("leader_save_env_button")
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("اعمال با تأیید دومرحله‌ای")
                    }
                }
            }
        }

        item {
            Text("شهروندان، اعطای منابع و نقش‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(citizens, key = { it.userId }) { c ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(c.displayName, fontWeight = FontWeight.Bold)
                            Text("سکه: ${c.coins} • امتیاز: ${c.score} • وضعیت: ${c.parsedStatus.labelFa}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RoleBadge(c.parsedRole)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { grantTarget = c }) {
                            Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("اعطای سکه/امتیاز")
                        }
                        if (c.parsedRole != UserRole.LEADER) {
                            val isMayor = c.parsedRole == UserRole.MAYOR
                            OutlinedButton(onClick = {
                                pending2FaTitle = if (isMayor) "عزل شهردار" else "انتصاب شهردار"
                                pending2FaDesc = "نقش ${c.displayName} در جدول تغییرناپذیر roleAssignments ثبت می‌شود."
                                pending2FaAction = { reason -> onToggleMayor(c, !isMayor, reason) }
                            }) {
                                Text(if (isMayor) "عزل شهردار" else "انتصاب شهردار")
                            }
                            if (c.parsedStatus == com.example.data.model.AccountStatus.ACTIVE) {
                                OutlinedButton(onClick = {
                                    pending2FaTitle = "مسدودسازی دائمی حساب"
                                    pending2FaDesc = "حساب ${c.displayName} مسدود و در AuditLog ثبت خواهد شد."
                                    pending2FaAction = { reason -> onPermanentBan(c, reason) }
                                }) {
                                    Text("بن دائمی", color = PomegranateRed)
                                }
                            } else {
                                OutlinedButton(onClick = {
                                    pending2FaTitle = "بازگردانی حساب"
                                    pending2FaDesc = "حساب ${c.displayName} به حالت فعال بازمی‌گردد."
                                    pending2FaAction = { reason -> onRestoreAccount(c, reason) }
                                }) {
                                    Text("بازگردانی", color = OliveGreen)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    grantTarget?.let { target ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { grantTarget = null },
            title = { Text("اعطای منابع به ${target.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = grantCoins, onValueChange = { grantCoins = it.filter(Char::isDigit) }, label = { Text("سکه") }, singleLine = true)
                    OutlinedTextField(value = grantScore, onValueChange = { grantScore = it.filter(Char::isDigit) }, label = { Text("امتیاز") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val coins = grantCoins.toLongOrNull() ?: 0L
                    val score = grantScore.toLongOrNull() ?: 0L
                    grantTarget = null
                    pending2FaTitle = "تأیید اعطای منابع"
                    pending2FaDesc = "+$coins سکه و +$score امتیاز به ${target.displayName} با ثبت LedgerEntry."
                    pending2FaAction = { reason -> onGrantResources(target, coins, score, reason) }
                }) { Text("ادامه به تأیید دومرحله‌ای") }
            },
            dismissButton = { OutlinedButton(onClick = { grantTarget = null }) { Text("انصراف") } }
        )
    }

    pending2FaAction?.let { action ->
        TwoFactorConfirmDialog(
            title = pending2FaTitle,
            description = pending2FaDesc,
            onDismiss = { pending2FaAction = null },
            onConfirm = { reason ->
                pending2FaAction = null
                action(reason)
            }
        )
    }
}

@Composable
private fun EventsAndReplayTab(
    eventLog: List<EventLogRecord>,
    snapshots: List<StateSnapshotRecord>,
    replayReport: ReplayReport?,
    onCreateSnapshot: () -> Unit,
    onCompensateEvent: (String, String) -> Unit,
    onRunReplay: () -> Unit
) {
    var roleFilter by remember { mutableStateOf("all") }
    var compTarget by remember { mutableStateOf<EventLogRecord?>(null) }

    val filtered = remember(eventLog, roleFilter) {
        if (roleFilter == "all") eventLog else eventLog.filter { it.actorRole == roleFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatMetricCard("کل رویدادها", "${eventLog.size}", Icons.Rounded.Analytics, TurquoisePrimary, Modifier.weight(1f))
                StatMetricCard("اسنپ‌شات‌ها", "${snapshots.size}", Icons.Rounded.CameraAlt, SaffronGold, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRunReplay,
                    colors = ButtonDefaults.buttonColors(containerColor = TurquoisePrimary),
                    modifier = Modifier.weight(1f).testTag("run_replay_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("بازسازی (Replay)")
                }
                OutlinedButton(
                    onClick = onCreateSnapshot,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ثبت اسنپ‌شات")
                }
            }
        }

        replayReport?.let { rep ->
            item {
                Surface(
                    color = if (rep.parityVerified) OliveContainer else PomegranateContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                if (rep.parityVerified) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (rep.parityVerified) OliveGreen else PomegranateRed
                            )
                            Text(
                                if (rep.parityVerified) "تطابق کامل بازسازی وضعیت تأیید شد" else "مغایرت شناسایی شد",
                                fontWeight = FontWeight.Bold,
                                color = if (rep.parityVerified) OliveGreen else PomegranateRed
                            )
                        }
                        Text("رویداد پردازش‌شده: ${rep.eventsProcessed} | جبرانی: ${rep.compensatingEventsCount}", style = MaterialTheme.typography.bodySmall)
                        Text("فصل: ${rep.reconstructedSeason} | هوا: ${rep.reconstructedWeather} | مجموع RewardSignal: ${"%.2f".format(rep.totalRewardSignal)}", style = MaterialTheme.typography.bodySmall)
                        rep.mismatches.forEach { m ->
                            Text("• $m", style = MaterialTheme.typography.labelSmall, color = PomegranateRed)
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("all" to "همه", "citizen" to "شهروند", "mayor" to "شهردار", "leader" to "رهبر").forEach { (k, label) ->
                    FilterChip(selected = roleFilter == k, onClick = { roleFilter = k }, label = { Text(label) })
                }
            }
        }

        items(filtered.take(40), key = { it.id.ifBlank { it.eventId } }) { ev ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(ev.eventType, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = TurquoisePrimary)
                        Text("R=${"%.1f".format(ev.rewardSignal)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = SaffronGold)
                    }
                    Text("نقش: ${ev.actorRole} • برچسب: ${ev.semanticLabel} • موجودیت: ${ev.entityType}/${ev.entityId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("نتیجه: ${ev.outcome} | corr: ${ev.correlationId.take(12)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(
                        onClick = { compTarget = ev },
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Icon(Icons.Rounded.SyncProblem, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ثبت رویداد جبرانی")
                    }
                }
            }
        }
    }

    compTarget?.let { target ->
        TwoFactorConfirmDialog(
            title = "رویداد جبرانی (بدون حذف تاریخچه)",
            description = "یک رویداد correction.compensated.v1 با ارجاع به ${target.eventId} ثبت می‌شود.",
            onDismiss = { compTarget = null },
            onConfirm = { reason ->
                compTarget = null
                onCompensateEvent(target.eventId, reason)
            }
        )
    }
}

@Composable
private fun MlExportTab(
    eventLog: List<EventLogRecord>,
    mlExports: List<MlDatasetExportRecord>,
    exportPreview: String,
    onPreviewExport: (String, String) -> Unit,
    onExportAndShare: (android.content.Context, String, String, String) -> Unit
) {
    val context = LocalContext.current
    var roleFilter by remember { mutableStateOf("all") }
    var prefixFilter by remember { mutableStateOf("") }
    var format by remember { mutableStateOf("jsonl") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = TurquoisePrimary)
                        Text("مرکز خروجی دیتاست یادگیری ماشین", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Surface(color = SaffronContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "تمام شناسه‌های کاربران، نشست‌ها و نام‌ها به‌صورت خودکار با هش نمک‌دار SHA-256 ناشناس‌سازی می‌شوند. برای تبدیل به Parquet از اسکریپت tools/export_to_parquet.py استفاده کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text("فرمت خروجی:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = format == "jsonl", onClick = { format = "jsonl" }, label = { Text("JSONL (توصیه‌شده)") })
                        FilterChip(selected = format == "csv", onClick = { format = "csv" }, label = { Text("CSV جدولی") })
                    }
                    Text("فیلتر نقش:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("all" to "همه", "citizen" to "شهروند", "mayor" to "شهردار", "leader" to "رهبر").forEach { (k, label) ->
                            FilterChip(selected = roleFilter == k, onClick = { roleFilter = k }, label = { Text(label) })
                        }
                    }
                    OutlinedTextField(
                        value = prefixFilter,
                        onValueChange = { prefixFilter = it },
                        label = { Text("پیشوند نوع رویداد (مثلاً plot. یا leader.)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onPreviewExport(roleFilter, prefixFilter) },
                            modifier = Modifier.weight(1f)
                        ) { Text("پیش‌نمایش ناشناس") }
                        Button(
                            onClick = { onExportAndShare(context, format, roleFilter, prefixFilter) },
                            enabled = eventLog.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = TerracottaSecondary),
                            modifier = Modifier.weight(1f).testTag("export_ml_dataset_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("خروجی و اشتراک")
                        }
                    }
                    if (exportPreview.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = exportPreview,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        item { Text("تاریخچه خروجی‌های ثبت‌شده (mlDatasetExports)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        if (mlExports.isEmpty()) {
            item { Text("هنوز خروجی دیتاستی گرفته نشده است.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(mlExports, key = { it.id.ifBlank { "${it.createdAt}_${it.rowCount}" } }) { ex ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "فرمت: ${ex.format.uppercase()} • ردیف: ${ex.rowCount} • فیلتر نقش: ${ex.roleFilter} • ناشناس: ${if (ex.anonymized) "بله" else "خیر"}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}
