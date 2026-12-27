package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HowToVote
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLog
import com.example.data.model.CitizenRequest
import com.example.data.model.Lottery
import com.example.data.model.Plot
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.Village
import com.example.ui.components.StatMetricCard
import com.example.ui.theme.OliveGreen
import com.example.ui.theme.PomegranateRed
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.TerracottaSecondary
import com.example.ui.theme.TurquoisePrimary

@Composable
fun MayorPanelScreen(
    actor: UserProfile,
    village: Village,
    citizens: List<UserProfile>,
    plots: List<Plot>,
    lotteries: List<Lottery>,
    requests: List<CitizenRequest>,
    auditLogs: List<AuditLog>,
    onCreateEvent: (title: String, desc: String, category: String, rewardCoins: Long, rewardScore: Long, entryFee: Long) -> Unit,
    onCreateLottery: (title: String, prizeCoins: Long, ticketPrice: Long) -> Unit,
    onDrawLottery: (Lottery) -> Unit,
    onCreateProposal: (title: String, desc: String, type: String) -> Unit,
    onAllocatePublicPlot: (Plot, UserProfile, String) -> Unit,
    onIssuePunishment: (target: UserProfile, type: String, durationHours: Long, fineCoins: Long, reason: String) -> Unit,
    onReviewRequest: (CitizenRequest, Boolean, String) -> Unit
) {
    var evTitle by remember { mutableStateOf("") }
    var evScore by remember { mutableStateOf("25") }
    var evFee by remember { mutableStateOf("10") }

    var lotTitle by remember { mutableStateOf("") }
    var lotPrize by remember { mutableStateOf("200") }
    var lotTicket by remember { mutableStateOf("20") }

    var propTitle by remember { mutableStateOf("") }
    var propDesc by remember { mutableStateOf("") }

    val nonSelfCitizens = citizens.filter { it.userId != actor.userId && it.parsedRole == UserRole.CITIZEN }
    val emptyPublicPlots = plots.filter { it.publicEmpty }

    var selectedTarget by remember { mutableStateOf<UserProfile?>(null) }
    var selectedPlot by remember { mutableStateOf<Plot?>(null) }
    var allocReason by remember { mutableStateOf("") }

    var punType by remember { mutableStateOf("fine") }
    var punFine by remember { mutableStateOf("20") }
    var punHours by remember { mutableStateOf("12") }
    var punReason by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("پنل مدیریت شهردار", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "شهردار مجاز به خلق امتیاز دلخواه، بن دائمی یا واگذاری بدون سهمیه نیست.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Village KPIs
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatMetricCard("بودجه روستا", "${village.budget}", Icons.Rounded.AccountBalance, SaffronGold, Modifier.weight(1f))
                StatMetricCard("سهمیه زمین", "${village.publicPlotsAllocated}/${village.publicPlotQuota}", Icons.Rounded.Landscape, TurquoisePrimary, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatMetricCard("جمعیت", "${village.memberCount}", Icons.Rounded.Groups, OliveGreen, Modifier.weight(1f))
                StatMetricCard("درخواست باز", "${requests.count { it.status == "pending" }}", Icons.Rounded.History, TerracottaSecondary, Modifier.weight(1f))
            }
        }

        // Create Event / Festival
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Celebration, contentDescription = null, tint = OliveGreen)
                        Text("برگزاری مسابقه یا جشنواره", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(value = evTitle, onValueChange = { evTitle = it }, label = { Text("عنوان رویداد") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("mayor_event_title_input"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = evScore, onValueChange = { evScore = it.filter(Char::isDigit) }, label = { Text("امتیاز") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = evFee, onValueChange = { evFee = it.filter(Char::isDigit) }, label = { Text("ورودی (سکه)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Button(
                        onClick = {
                            onCreateEvent(evTitle, "رویداد اجتماعی و رقابتی روستای ${village.name}", "festival", 0L, evScore.toLongOrNull() ?: 25L, evFee.toLongOrNull() ?: 10L)
                            evTitle = ""
                        },
                        enabled = evTitle.trim().length >= 2,
                        colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                        modifier = Modifier.fillMaxWidth().testTag("mayor_create_event_button")
                    ) { Text("ایجاد و اعلام رویداد") }
                }
            }
        }

        // Create & Draw Auditable Lottery
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.ConfirmationNumber, contentDescription = null, tint = SaffronGold)
                        Text("قرعه‌کشی شفاف (SHA-256 Seed)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(value = lotTitle, onValueChange = { lotTitle = it }, label = { Text("عنوان قرعه‌کشی") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = lotPrize, onValueChange = { lotPrize = it.filter(Char::isDigit) }, label = { Text("جایزه") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = lotTicket, onValueChange = { lotTicket = it.filter(Char::isDigit) }, label = { Text("قیمت بلیت") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Button(
                        onClick = {
                            onCreateLottery(lotTitle, lotPrize.toLongOrNull() ?: 200L, lotTicket.toLongOrNull() ?: 20L)
                            lotTitle = ""
                        },
                        enabled = lotTitle.trim().length >= 2,
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronGold),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("ساخت قرعه‌کشی") }

                    lotteries.filter { it.status == "open" }.forEach { lot ->
                        OutlinedButton(
                            onClick = { onDrawLottery(lot) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("اجرای قرعه‌کشی «${lot.title}» (${lot.ticketCount} بلیت)")
                        }
                    }
                }
            }
        }

        // Create Voting Proposal
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.HowToVote, contentDescription = null, tint = TurquoisePrimary)
                        Text("ایجاد رأی‌گیری / پروژه عمرانی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(value = propTitle, onValueChange = { propTitle = it }, label = { Text("عنوان پیشنهاد") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = propDesc, onValueChange = { propDesc = it }, label = { Text("توضیح کوتاه") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            onCreateProposal(propTitle, propDesc, "project")
                            propTitle = ""; propDesc = ""
                        },
                        enabled = propTitle.trim().length >= 2,
                        colors = ButtonDefaults.buttonColors(containerColor = TurquoisePrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("انتشار همه‌پرسی") }
                }
            }
        }

        // Public Plot Allocation & Punishment (if citizens exist)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Gavel, contentDescription = null, tint = PomegranateRed)
                        Text("تخصیص زمین سهمیه‌ای و مجازات موقت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    if (nonSelfCitizens.isEmpty()) {
                        Text(
                            "هنوز شهروند دیگری به روستا نپیوسته است. کد دعوت روستا (${village.code}) را برای پیوستن شهروندان به اشتراک بگذارید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text("انتخاب شهروند:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            nonSelfCitizens.take(4).forEach { c ->
                                FilterChip(
                                    selected = selectedTarget?.userId == c.userId,
                                    onClick = { selectedTarget = c },
                                    label = { Text(c.displayName) }
                                )
                            }
                        }

                        if (emptyPublicPlots.isNotEmpty()) {
                            Text("تخصیص زمین عمومی (${village.publicPlotsAllocated}/${village.publicPlotQuota}):", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                emptyPublicPlots.take(3).forEach { p ->
                                    FilterChip(
                                        selected = selectedPlot?.plotDocId == p.plotDocId,
                                        onClick = { selectedPlot = p },
                                        label = { Text("(${p.gridX},${p.gridY})") }
                                    )
                                }
                            }
                            OutlinedTextField(value = allocReason, onValueChange = { allocReason = it }, label = { Text("دلیل تخصیص زمین") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Button(
                                onClick = {
                                    val t = selectedTarget; val p = selectedPlot
                                    if (t != null && p != null) {
                                        onAllocatePublicPlot(p, t, allocReason)
                                        allocReason = ""
                                    }
                                },
                                enabled = selectedTarget != null && selectedPlot != null && allocReason.trim().length >= 2,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("تخصیص زمین عمومی با لاگ") }
                        }

                        Text("اعمال مجازات موقت (همراه با حق اعتراض):", style = MaterialTheme.typography.labelMedium, color = PomegranateRed)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = punType == "fine", onClick = { punType = "fine" }, label = { Text("جریمه") })
                            FilterChip(selected = punType == "temp_mute", onClick = { punType = "temp_mute" }, label = { Text("سکوت موقت") })
                            FilterChip(selected = punType == "temp_restriction", onClick = { punType = "temp_restriction" }, label = { Text("محدودیت") })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = punFine, onValueChange = { punFine = it.filter(Char::isDigit) }, label = { Text("سکه جریمه") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = punHours, onValueChange = { punHours = it.filter(Char::isDigit) }, label = { Text("ساعت") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = punReason, onValueChange = { punReason = it }, label = { Text("دلیل مجازات (اجباری)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                selectedTarget?.let { t ->
                                    onIssuePunishment(t, punType, punHours.toLongOrNull() ?: 12L, punFine.toLongOrNull() ?: 20L, punReason)
                                    punReason = ""
                                }
                            },
                            enabled = selectedTarget != null && punReason.trim().length >= 2,
                            colors = ButtonDefaults.buttonColors(containerColor = PomegranateRed),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("ثبت مجازات با لاگ") }
                    }
                }
            }
        }

        // Pending Requests Review
        val pending = requests.filter { it.status == "pending" }
        if (pending.isNotEmpty()) {
            item { Text("بررسی درخواست‌های شهروندان", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(pending, key = { it.id }) { req ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${req.requesterName} • ${req.requestType}", fontWeight = FontWeight.Bold)
                        Text(req.description, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onReviewRequest(req, true, "تأیید شد") }, colors = ButtonDefaults.buttonColors(containerColor = OliveGreen), modifier = Modifier.weight(1f)) { Text("تأیید") }
                            OutlinedButton(onClick = { onReviewRequest(req, false, "رد شد") }, modifier = Modifier.weight(1f)) { Text("رد") }
                        }
                    }
                }
            }
        }

        // Recent Audit Logs
        item { Text("آخرین گزارش‌های AuditLog", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(auditLogs.take(10), key = { it.id.ifBlank { it.action + it.targetId } }) { log ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("${log.action} (${log.actorRole})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = TurquoisePrimary)
                    Text("دلیل: ${log.reason}", style = MaterialTheme.typography.bodySmall)
                    Text(log.details, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
