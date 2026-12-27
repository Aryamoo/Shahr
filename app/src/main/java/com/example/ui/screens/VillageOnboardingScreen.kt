package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.UserProfile
import com.example.data.model.VillageBiome
import com.example.ui.components.FeedbackToastCard
import com.example.ui.state.FeedbackBanner
import com.example.ui.theme.TerracottaSecondary
import com.example.ui.theme.TurquoisePrimary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VillageOnboardingScreen(
    user: UserProfile,
    busy: Boolean,
    feedback: FeedbackBanner?,
    onDismissFeedback: () -> Unit,
    onFoundVillage: (name: String, biome: VillageBiome) -> Unit,
    onJoinVillage: (code: String) -> Unit,
    onSignOut: () -> Unit
) {
    var villageName by remember { mutableStateOf("باغ‌شهر مهر") }
    var selectedBiome by remember { mutableStateOf(VillageBiome.ZAGROS) }
    var joinCode by remember { mutableStateOf("") }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_village_hero)
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "سلام ${user.displayName}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "یک روستا بنیان‌گذاری کنید یا با کد دعوت بپیوندید",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onSignOut) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "خروج از حساب",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            feedback?.let {
                FeedbackToastCard(banner = it, onDismiss = onDismissFeedback)
            }

            AsyncImage(
                model = R.drawable.img_village_hero,
                contentDescription = "نمای روستای شهریار",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(22.dp))
            )

            // Option 1: Found a new village (becomes Leader)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AddBusiness, contentDescription = null, tint = TurquoisePrimary)
                        Text("بنیان‌گذاری روستای جدید (نقش رهبر)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "با تأسیس روستا، نقش «رهبر» به صورت رسمی به شما تعلق می‌گیرد و یک شبکه زمین ۴×۴ همراه با EventLog و دفتر کل فعال می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = villageName,
                        onValueChange = { villageName = it },
                        label = { Text("نام روستا") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("village_name_input")
                    )
                    Text(
                        "اقلیم روستا (Biome):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VillageBiome.entries.forEach { biome ->
                            FilterChip(
                                selected = selectedBiome == biome,
                                onClick = { selectedBiome = biome },
                                label = { Text(biome.labelFa) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Landscape, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                    Text(
                        selectedBiome.descFa,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Button(
                        onClick = { onFoundVillage(villageName, selectedBiome) },
                        enabled = !busy && villageName.trim().length >= 2,
                        colors = ButtonDefaults.buttonColors(containerColor = TurquoisePrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("found_village_button")
                    ) {
                        if (busy) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                        } else {
                            Text("تأسیس روستا و شروع")
                        }
                    }
                }
            }

            // Option 2: Join existing village by code (as Citizen)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = null, tint = TerracottaSecondary)
                        Text("پیوستن با کد دعوت (نقش شهروند)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = { joinCode = it.uppercase().take(8) },
                        label = { Text("کد ۶ کاراکتری روستا") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_code_input")
                    )
                    Button(
                        onClick = { onJoinVillage(joinCode) },
                        enabled = !busy && joinCode.trim().length >= 4,
                        colors = ButtonDefaults.buttonColors(containerColor = TerracottaSecondary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("join_village_button")
                    ) {
                        Text("پیوستن به روستا")
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
