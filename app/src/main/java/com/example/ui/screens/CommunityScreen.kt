package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.HowToVote
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessage
import com.example.data.model.CitizenRequest
import com.example.data.model.LedgerEntry
import com.example.data.model.Lottery
import com.example.data.model.Proposal
import com.example.data.model.Punishment
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.VillageEvent
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RoleBadge
import com.example.ui.theme.OliveContainer
import com.example.ui.theme.OliveGreen
import com.example.ui.theme.PomegranateContainer
import com.example.ui.theme.PomegranateRed
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.TerracottaSecondary
import com.example.ui.theme.TurquoiseContainer
import com.example.ui.theme.TurquoisePrimary

@Composable
fun CommunityScreen(
    user: UserProfile,
    chatMessages: List<ChatMessage>,
    events: List<VillageEvent>,
    lotteries: List<Lottery>,
    proposals: List<Proposal>,
    ledgerEntries: List<LedgerEntry>,
    punishments: List<Punishment>,
    requests: List<CitizenRequest>,
    onSendChat: (String) -> Unit,
    onJoinEvent: (VillageEvent) -> Unit,
    onBuyLotteryTicket: (Lottery) -> Unit,
    onVote: (Proposal, Boolean) -> Unit,
    onSubmitRequest: (String, String) -> Unit,
    onAppealPunishment: (Punishment, String) -> Unit,
    onDeletePii: () -> Unit,
    onSignOut: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("چت", "رویدادها", "رأی‌گیری", "تاریخچه")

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
            0 -> ChatTab(user, chatMessages, onSendChat)
            1 -> EventsAndLotteriesTab(user, events, lotteries, onJoinEvent, onBuyLotteryTicket)
            2 -> VotingTab(proposals, onVote)
            else -> HistoryAndAccountTab(
                user, ledgerEntries, punishments, requests,
                onSubmitRequest, onAppealPunishment, onDeletePii, onSignOut
            )
        }
    }
}

@Composable
private fun ChatTab(
    user: UserProfile,
    messages: List<ChatMessage>,
    onSendChat: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            reverseLayout = true,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    EmptyStateCard(
                        Icons.Rounded.Forum,
                        "گفت‌وگوی روستا آرام است",
                        "اولین پیام را برای همسایگان خود ارسال کنید!"
                    )
                }
            } else {
                items(messages, key = { it.id.ifBlank { it.senderId + it.text.hashCode() } }) { msg ->
                    val mine = msg.senderId == user.userId
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (mine) Arrangement.Start else Arrangement.End
                    ) {
                        Surface(
                            color = if (mine) TurquoiseContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(0.84f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        msg.senderName.ifBlank { "همسایه" },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TurquoisePrimary
                                    )
                                    RoleBadge(UserRole.fromKey(msg.senderRole))
                                }
                                Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 400) draft = it },
                    placeholder = {
                        Text(if (user.accountStatus == "muted") "شما در حالت سکوت موقت هستید" else "پیام به همسایگان...")
                    },
                    enabled = user.accountStatus != "muted",
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                IconButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onSendChat(draft)
                            draft = ""
                        }
                    },
                    enabled = user.accountStatus != "muted" && draft.isNotBlank(),
                    modifier = Modifier.testTag("chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "ارسال پیام", tint = TurquoisePrimary)
                }
            }
        }
    }
}

@Composable
private fun EventsAndLotteriesTab(
    user: UserProfile,
    events: List<VillageEvent>,
    lotteries: List<Lottery>,
    onJoinEvent: (VillageEvent) -> Unit,
    onBuyLotteryTicket: (Lottery) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("مسابقات و جشنواره‌ها", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        if (events.isEmpty()) {
            item {
                EmptyStateCard(
                    Icons.Rounded.Celebration,
                    "رویداد فعالی وجود ندارد",
                    "شهردار یا رهبر می‌توانند مسابقه یا جشنواره جدید برگزار کنند."
                )
            }
        } else {
            items(events, key = { it.id }) { ev ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(ev.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(ev.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "ورودی: ${ev.entryFee} سکه • پاداش امتیاز: ${ev.rewardScore} • شرکت‌کنندگان: ${ev.participantCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TurquoisePrimary
                        )
                        Button(
                            onClick = { onJoinEvent(ev) },
                            enabled = ev.status == "active" && user.coins >= ev.entryFee,
                            colors = ButtonDefaults.buttonColors(containerColor = OliveGreen)
                        ) {
                            Text(if (ev.status == "active") "شرکت در رویداد" else "پایان یافته")
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text("قرعه‌کشی‌های قابل ممیزی", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        if (lotteries.isEmpty()) {
            item {
                EmptyStateCard(
                    Icons.Rounded.ConfirmationNumber,
                    "قرعه‌کشی فعالی نیست",
                    "تمام قرعه‌کشی‌ها با بذر SHA-256 ثبت و قابل بررسی هستند."
                )
            }
        } else {
            items(lotteries, key = { it.id }) { lot ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = if (lot.status == "drawn") SaffronContainer else MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(lot.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("جایزه: ${lot.prizeCoins} سکه • بلیت: ${lot.ticketPrice} سکه • فروخته‌شده: ${lot.ticketCount}", style = MaterialTheme.typography.bodySmall)
                        if (lot.status == "drawn") {
                            Text("برنده: ${lot.winnerName}", fontWeight = FontWeight.Bold, color = OliveGreen)
                            Text("کد راستی‌آزمایی (SHA-256 Seed): ${lot.drawSeed}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Button(
                                onClick = { onBuyLotteryTicket(lot) },
                                enabled = user.coins >= lot.ticketPrice,
                                colors = ButtonDefaults.buttonColors(containerColor = SaffronGold)
                            ) {
                                Text("خرید بلیت (${lot.ticketPrice} سکه)")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VotingTab(
    proposals: List<Proposal>,
    onVote: (Proposal, Boolean) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("همه‌پرسی و انتخاب شهردار", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        if (proposals.isEmpty()) {
            item {
                EmptyStateCard(
                    Icons.Rounded.HowToVote,
                    "پیشنهاد فعالی برای رأی‌گیری نیست",
                    "پروژه‌های عمرانی و انتخابات شهردار اینجا نمایش داده می‌شوند."
                )
            }
        } else {
            items(proposals, key = { it.id }) { prop ->
                val total = (prop.votesYes + prop.votesNo).coerceAtLeast(1L)
                val yesRatio = prop.votesYes.toFloat() / total.toFloat()
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(prop.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(prop.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LinearProgressIndicator(
                            progress = { yesRatio },
                            color = OliveGreen,
                            trackColor = PomegranateContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("موافق: ${prop.votesYes}", style = MaterialTheme.typography.labelSmall, color = OliveGreen)
                            Text("مخالف: ${prop.votesNo}", style = MaterialTheme.typography.labelSmall, color = PomegranateRed)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onVote(prop, true) },
                                enabled = prop.status == "open",
                                colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.ThumbUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("موافقم")
                            }
                            OutlinedButton(
                                onClick = { onVote(prop, false) },
                                enabled = prop.status == "open",
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.ThumbDown, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("مخالفم")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryAndAccountTab(
    user: UserProfile,
    ledgerEntries: List<LedgerEntry>,
    punishments: List<Punishment>,
    requests: List<CitizenRequest>,
    onSubmitRequest: (String, String) -> Unit,
    onAppealPunishment: (Punishment, String) -> Unit,
    onDeletePii: () -> Unit,
    onSignOut: () -> Unit
) {
    var reqType by remember { mutableStateOf("public_plot") }
    var reqDesc by remember { mutableStateOf("") }
    var appealTarget by remember { mutableStateOf<Punishment?>(null) }
    var appealText by remember { mutableStateOf("") }
    var confirmDeletePii by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Citizen Profile Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(user.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("تجربه (XP): ${user.xp} • وضعیت: ${user.parsedStatus.labelFa}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RoleBadge(user.parsedRole)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { confirmDeletePii = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp), tint = PomegranateRed)
                            Spacer(Modifier.width(4.dp))
                            Text("حذف داده شخصی", color = PomegranateRed)
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("خروج")
                        }
                    }
                }
            }
        }

        // Submit Citizen Request
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ثبت درخواست برای شهردار", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = reqType == "public_plot", onClick = { reqType = "public_plot" }, label = { Text("زمین عمومی") })
                        FilterChip(selected = reqType == "aid", onClick = { reqType = "aid" }, label = { Text("کمک") })
                        FilterChip(selected = reqType == "festival_idea", onClick = { reqType = "festival_idea" }, label = { Text("جشنواره") })
                    }
                    OutlinedTextField(
                        value = reqDesc,
                        onValueChange = { reqDesc = it },
                        label = { Text("توضیح درخواست") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSubmitRequest(reqType, reqDesc)
                            reqDesc = ""
                        },
                        enabled = reqDesc.trim().length >= 4,
                        colors = ButtonDefaults.buttonColors(containerColor = TurquoisePrimary)
                    ) {
                        Text("ارسال درخواست")
                    }
                }
            }
        }

        // Punishments & Appeals
        if (punishments.isNotEmpty()) {
            item { Text("سوابق انضباطی و اعتراض", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(punishments, key = { it.id }) { pun ->
                Surface(
                    color = PomegranateContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Gavel, contentDescription = null, tint = PomegranateRed, modifier = Modifier.size(16.dp))
                            Text("${pun.punishmentType} (${pun.status})", fontWeight = FontWeight.Bold, color = PomegranateRed)
                        }
                        Text("دلیل: ${pun.reason}", style = MaterialTheme.typography.bodySmall)
                        if (pun.appealText.isNotBlank()) {
                            Text("اعتراض شما: ${pun.appealText}", style = MaterialTheme.typography.labelSmall, color = TerracottaSecondary)
                        } else if (pun.status == "active" && pun.targetUserId == user.userId) {
                            OutlinedButton(onClick = { appealTarget = pun; appealText = "" }) {
                                Text("ثبت اعتراض")
                            }
                        }
                    }
                }
            }
        }

        // Requests Status
        if (requests.isNotEmpty()) {
            item { Text("درخواست‌های ثبت‌شده", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(requests.take(8), key = { it.id }) { r ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${r.requestType} • ${r.status}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = TurquoisePrimary)
                        Text(r.description, style = MaterialTheme.typography.bodySmall)
                        if (r.reviewNote.isNotBlank()) {
                            Text("پاسخ: ${r.reviewNote}", style = MaterialTheme.typography.labelSmall, color = OliveGreen)
                        }
                    }
                }
            }
        }

        // Ledger Transactions
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = SaffronGold)
                Text("دفتر کل اقتصادی (Ledger)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
        if (ledgerEntries.isEmpty()) {
            item { Text("هنوز تراکنشی ثبت نشده است.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(ledgerEntries.take(25), key = { it.id.ifBlank { it.idempotencyKey } }) { le ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(le.reason, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("کلید: ${le.idempotencyKey}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            val sign = if (le.coinsDelta >= 0) "+" else ""
                            Text(
                                "$sign${le.coinsDelta} سکه",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (le.coinsDelta >= 0) OliveGreen else PomegranateRed
                            )
                            if (le.scoreDelta != 0L) {
                                Text("+${le.scoreDelta} امتیاز", style = MaterialTheme.typography.labelSmall, color = TurquoisePrimary)
                            }
                        }
                    }
                }
            }
        }
    }

    appealTarget?.let { pun ->
        AlertDialog(
            onDismissRequest = { appealTarget = null },
            title = { Text("ثبت اعتراض به مجازات") },
            text = {
                OutlinedTextField(
                    value = appealText,
                    onValueChange = { appealText = it },
                    label = { Text("دلیل اعتراض خود را بنویسید") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAppealPunishment(pun, appealText)
                        appealTarget = null
                    },
                    enabled = appealText.trim().length >= 3
                ) { Text("ارسال اعتراض") }
            },
            dismissButton = { OutlinedButton(onClick = { appealTarget = null }) { Text("انصراف") } }
        )
    }

    if (confirmDeletePii) {
        AlertDialog(
            onDismissRequest = { confirmDeletePii = false },
            title = { Text("حق فراموش شدن (حذف PII)") },
            text = { Text("اطلاعات هویتی خصوصی شما (ایمیل و نام کامل) حذف و نام نمایشی ناشناس می‌شود، اما رویدادهای رفتاری ناشناس‌شده در EventLog برای آموزش مدل ML حفظ خواهند شد.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeletePii = false
                        onDeletePii()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PomegranateRed)
                ) { Text("حذف اطلاعات شخصی") }
            },
            dismissButton = { OutlinedButton(onClick = { confirmDeletePii = false }) { Text("انصراف") } }
        )
    }
}
