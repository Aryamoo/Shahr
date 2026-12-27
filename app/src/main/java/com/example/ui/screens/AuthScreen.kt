package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.firebase.onGoogleWebSignInClicked
import com.example.ui.theme.OliveGreen
import com.example.ui.theme.PomegranateContainer
import com.example.ui.theme.PomegranateRed
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.TurquoiseContainer
import com.example.ui.theme.TurquoisePrimary

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onGuestModeClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val credentialManager = remember { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var sha1Diagnostic by remember { mutableStateOf<String?>(null) }
    var sha1Copied by remember { mutableStateOf(false) }

    val meadowPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_hayday_meadow) else null
    val farmhousePreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_sprite_farmhouse) else null

    Box(modifier = Modifier.fillMaxSize()) {
        // Sunny lush Hay Day meadow full-bleed backdrop
        AsyncImage(
            model = R.drawable.img_hayday_meadow,
            contentDescription = "چمن‌زار و باغ آفتابی شهریار",
            placeholder = meadowPreview,
            error = meadowPreview,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0x441B3510), Color(0x661B3510))
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            val isLandscape = maxWidth >= 600.dp

            val heroContent: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    modifier = mod,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                ) {
                    AsyncImage(
                        model = R.drawable.img_sprite_farmhouse,
                        contentDescription = "خانه روستایی شهریار",
                        placeholder = farmhousePreview,
                        error = farmhousePreview,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(if (isLandscape) 170.dp else 150.dp)
                    )
                    Text(
                        text = "شهریار",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFF8E8)
                    )
                    Text(
                        text = "مزرعه آنلاین، زنده و پرجنب‌وجوش شما و دوستانتان",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFFF6E7C6),
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AuthChip(Icons.Rounded.Agriculture, "کاشت کشیدنی", OliveGreen)
                        AuthChip(Icons.Rounded.Groups, "بازدید دوستان", TurquoisePrimary)
                        AuthChip(Icons.Rounded.Storefront, "غرفه فروش", SaffronGold)
                    }
                }
            }

            val loginCard: @Composable (Modifier) -> Unit = { mod ->
                Card(
                    modifier = mod.widthIn(max = 420.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xF5FFF8EC)),
                    border = BorderStroke(2.dp, Color(0xFFD6B47B)),
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "ورود به روستای آنلاین شهریار",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        errorMessage?.let { msg ->
                            Surface(
                                color = PomegranateContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = msg,
                                    color = PomegranateRed,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        sha1Diagnostic?.let { sha1 ->
                            Surface(
                                color = SaffronContainer,
                                border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        clipboard.setText(AnnotatedString(sha1))
                                        sha1Copied = true
                                    }
                                    .testTag("copy_sha1_diagnostic_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "کپی SHA-1", tint = SaffronGold, modifier = Modifier.size(16.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (sha1Copied) "SHA-1 کپی شد — در Firebase ثبت کنید" else "SHA-1 واقعی این APK (برای کپی بزنید):",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = sha1,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                errorMessage = null
                                sha1Copied = false
                                isLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onAuthSuccess = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { err ->
                                        isLoading = false
                                        errorMessage = err
                                    },
                                    onAuthCancelled = {
                                        isLoading = false
                                    },
                                    onSha1Diagnostic = { sha ->
                                        sha1Diagnostic = sha
                                    }
                                )
                            },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TurquoisePrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("در حال اتصال به گوگل...")
                            } else {
                                Icon(Icons.Rounded.AccountCircle, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("ورود با حساب گوگل", fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                errorMessage = null
                                isLoading = true
                                onGoogleWebSignInClicked(
                                    context = context,
                                    onAuthSuccess = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { err ->
                                        isLoading = false
                                        errorMessage = err
                                    }
                                )
                            },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, TurquoisePrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("google_browser_sign_in_button")
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("ورود گوگل از طریق مرورگر (بدون خطای 28444)", style = MaterialTheme.typography.labelLarge)
                        }

                        TextButton(
                            onClick = onGuestModeClick,
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("guest_sign_in_button")
                        ) {
                            Icon(Icons.Rounded.PersonOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ورود به عنوان مهمان (آفلاین / آزمایشی)", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally)
                ) {
                    heroContent(Modifier.weight(1f).fillMaxHeight())
                    loginCard(Modifier.weight(1f))
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
                ) {
                    heroContent(Modifier.fillMaxWidth())
                    loginCard(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun AuthChip(icon: ImageVector, label: String, color: Color) {
    Surface(
        color = Color(0xEBFFF8EC),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF3E2D1A))
        }
    }
}
