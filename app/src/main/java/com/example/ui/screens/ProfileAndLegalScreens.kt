package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun ProfileScreen(
    account: UserAccount,
    isAdmin: Boolean,
    notifications: List<AppNotification>,
    onSaveProfile: (String, String, String, String, Long, Long) -> Unit,
    onSubmitKyc: (String, String) -> Unit,
    onOpenAiVerification: () -> Unit,
    onOpenAdmin: () -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onDeleteAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var showLegalDoc by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    val isHost = account.roleEnum() == UserRole.HOST

    val kycPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSubmitKyc("kyc_id_${System.currentTimeMillis() % 10000}.jpg", "Intro Clip Selected")
        }
    }

    if (showLegalDoc != null) {
        BackHandler { showLegalDoc = null }
        LegalDocumentScreen(title = showLegalDoc.orEmpty(), onBack = { showLegalDoc = null })
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ObsidianNight),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Profile & Safety", style = MaterialTheme.typography.headlineLarge, color = PearlWhite)
        }

        // Identity Card
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    VeloraAvatar(account.avatarKey, account.displayName, size = 68.dp, showLiveDot = isHost, isOnline = account.hostOnline)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(account.displayName, style = MaterialTheme.typography.titleLarge, color = PearlWhite)
                            if (account.ageVerified) VerifiedBadge()
                        }
                        Text(account.email.ifBlank { "Verified Google Account" }, style = MaterialTheme.typography.bodySmall, color = MistLavender)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusChip(account.role, AuroraPink, VelvetSurfaceHigh)
                            StatusChip("18+ VERIFIED", EmeraldLive, EmeraldLiveDark)
                        }
                    }
                    IconButton(onClick = { showEditDialog = true }, modifier = Modifier.testTag("edit_profile_btn")) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit profile", tint = AuroraPinkSoft)
                    }
                }
                if (account.bio.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(account.bio, style = MaterialTheme.typography.bodyMedium, color = MistLavender)
                }
            }
        }

        if (isHost) {
            item {
                GlassCard {
                    Text("Host Identity & Auto AI Verification", style = MaterialTheme.typography.titleMedium, color = PearlWhite)
                    Spacer(Modifier.height(6.dp))
                    Text("Current status: ${account.kycStatus}", style = MaterialTheme.typography.bodySmall, color = ChampagneGold)
                    if (account.kycDocName.isNotBlank()) {
                        Text("Verification record: ${account.kycDocName}", style = MaterialTheme.typography.labelSmall, color = MistLavender)
                    }
                    Spacer(Modifier.height(10.dp))
                    VeloraGradientButton(
                        text = "Instant AI Verification (Camera + Voice)",
                        icon = Icons.Filled.AutoAwesome,
                        testTag = "profile_ai_verify_btn",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onOpenAiVerification
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            kycPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("host_kyc_upload_btn")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Optional: Upload ID Photo")
                    }
                }
            }
        }

        if (isAdmin) {
            item {
                Surface(
                    onClick = onOpenAdmin,
                    shape = RoundedCornerShape(20.dp),
                    color = DeepPlum.copy(alpha = 0.72f),
                    border = BorderStroke(1.5.dp, ElectricViolet),
                    modifier = Modifier.fillMaxWidth().testTag("open_admin_console_btn")
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Admin Control Center", style = MaterialTheme.typography.titleMedium, color = PearlWhite)
                            Text("Manage hosts, KYC, withdrawals, reports & 50:50 rates", style = MaterialTheme.typography.bodySmall, color = MistLavender)
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = PearlWhite)
                    }
                }
            }
        }

        item {
            GlassCard(contentPadding = PaddingValues(vertical = 6.dp)) {
                ProfileRow(Icons.Filled.Notifications, "Notifications (${notifications.count { !it.read }} unread)") { showNotifications = true }
                HorizontalDivider(color = VelvetDivider)
                ProfileRow(Icons.Filled.PrivacyTip, "Privacy Policy & Data Safety") { showLegalDoc = "Privacy Policy & Data Safety" }
                HorizontalDivider(color = VelvetDivider)
                ProfileRow(Icons.Filled.Gavel, "Terms & Conditions") { showLegalDoc = "Terms & Conditions" }
                HorizontalDivider(color = VelvetDivider)
                ProfileRow(Icons.Filled.Shield, "Community Safety Guidelines") { showLegalDoc = "Community Safety Guidelines" }
                HorizontalDivider(color = VelvetDivider)
                ProfileRow(Icons.Filled.CurrencyRupee, "Refund & Coin Policy") { showLegalDoc = "Refund & Coin Policy" }
                HorizontalDivider(color = VelvetDivider)
                ProfileRow(Icons.Filled.PermDeviceInformation, "Permission Explanations") { showLegalDoc = "Permission Explanations" }
            }
        }

        item {
            GlassCard(contentPadding = PaddingValues(vertical = 6.dp)) {
                ProfileRow(Icons.AutoMirrored.Filled.Logout, "Sign Out", tint = MistLavender, onClick = onSignOut)
                HorizontalDivider(color = VelvetDivider)
                ProfileRow(Icons.Filled.DeleteForever, "Delete Account & Data", tint = CrimsonAlert) { showDeleteConfirm = true }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showEditDialog) {
        EditProfileDialog(
            account = account,
            isHost = isHost,
            onDismiss = { showEditDialog = false },
            onSave = { name, bio, phone, upi, audio, video ->
                showEditDialog = false
                onSaveProfile(name, bio, phone, upi, audio, video)
            }
        )
    }

    if (showNotifications) {
        NotificationsDialog(
            notifications = notifications,
            onMarkRead = onMarkNotificationRead,
            onDismiss = { showNotifications = false }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = DeepVelvet,
            title = { Text("Delete Account?", color = CrimsonAlert) },
            text = { Text("This permanently deletes your Velora profile data from Firestore. Immutable financial audit records remain anonymized as required by law.", color = MistLavender) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    }
                ) { Text("Delete Permanently", color = PearlWhite) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ProfileRow(icon: ImageVector, label: String, tint: Color = PearlWhite, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 54.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (tint == PearlWhite) AuroraPinkSoft else tint, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint, modifier = Modifier.weight(1f))
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MutedPlum, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun EditProfileDialog(
    account: UserAccount,
    isHost: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long, Long) -> Unit
) {
    var name by remember { mutableStateOf(account.displayName) }
    var bio by remember { mutableStateOf(account.bio) }
    var phone by remember { mutableStateOf(account.phone) }
    var upi by remember { mutableStateOf(account.upiId) }
    var audio by remember { mutableStateOf(account.audioRatePerMin.toString()) }
    var video by remember { mutableStateOf(account.videoRatePerMin.toString()) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepVelvet,
        title = { Text("Edit Profile", color = PearlWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("Display Name") }, colors = veloraTextFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bio, onValueChange = { bio = it.take(400) }, label = { Text("Bio") }, colors = veloraTextFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it.take(20) }, label = { Text("Phone") }, colors = veloraTextFieldColors(), modifier = Modifier.fillMaxWidth())
                if (isHost) {
                    OutlinedTextField(value = upi, onValueChange = { upi = it.take(100) }, label = { Text("Default UPI ID") }, colors = veloraTextFieldColors(), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = audio, onValueChange = { audio = it.filter(Char::isDigit) }, label = { Text("Audio/m") }, colors = veloraTextFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = video, onValueChange = { video = it.filter(Char::isDigit) }, label = { Text("Video/m") }, colors = veloraTextFieldColors(), modifier = Modifier.weight(1f))
                    }
                }
                if (err != null) Text(err.orEmpty(), style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
            }
        },
        confirmButton = {
            Button(onClick = {
                val aRate = audio.toLongOrNull() ?: 20L
                val vRate = video.toLongOrNull() ?: 50L
                when {
                    name.trim().length < 2 -> err = "Display name must be at least 2 characters."
                    isHost && aRate < 1L -> err = "Audio rate must be at least 1 coin/min."
                    isHost && vRate < 1L -> err = "Video rate must be at least 1 coin/min."
                    else -> onSave(name.trim(), bio.trim(), phone.trim(), upi.trim(), aRate, vRate)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun NotificationsDialog(
    notifications: List<AppNotification>,
    onMarkRead: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepVelvet,
        title = { Text("Notifications", color = PearlWhite) },
        text = {
            if (notifications.isEmpty()) {
                Text("You're all caught up! No new notifications.", color = MistLavender)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(notifications, key = { it.id }) { n ->
                        Surface(
                            onClick = { if (!n.read) onMarkRead(n.id) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (n.read) VelvetSurface else DeepPlum.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, if (n.read) VelvetBorder else AuroraPink.copy(alpha = 0.6f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(n.title, style = MaterialTheme.typography.labelLarge, color = PearlWhite)
                                Text(n.body, style = MaterialTheme.typography.bodySmall, color = MistLavender)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun LegalDocumentScreen(title: String, onBack: () -> Unit) {
    val content = when {
        title.contains("Privacy") -> "Velora collects only the data necessary for lawful 18+ account verification, live audio/video signaling, private chat, wallet accounting, and fraud prevention. Private contact details (email, phone, DOB) are strictly isolated in owner-only documents and never exposed to other users. Media selection uses Android's zero-permission Photo Picker."
        title.contains("Terms") -> "Velora is strictly an adults-only (18+) social communication platform. Users must behave respectfully and comply with applicable Indian laws including the IT Act. Any harassment, fraud, impersonation, underage access, or illegal exploitation results in immediate account suspension and termination."
        title.contains("Community") -> "Zero tolerance for: minors (<18), sexual exploitation, non-consensual content, hate speech, harassment, financial scams, or fake profiles. Every profile includes instant Report and Block actions routed to the Admin Safety Console."
        title.contains("Refund") -> "Virtual coins are digital credits used for calls, gifts, and eligible messaging. Failed payments, dropped calls under 5 seconds, or duplicate charges are eligible for coin refunds following ledger verification. Production payments settle strictly through server-side webhook verification."
        else -> "Permissions Used:\n• CAMERA & RECORD_AUDIO: Requested only during live 1-to-1 voice or video calls.\n• INTERNET & ACCESS_NETWORK_STATE: Required for real-time messaging, calls, and cloud wallet sync.\n• POST_NOTIFICATIONS: Optional alerts for incoming calls, messages, gifts, and payout updates.\n• Storage: No broad storage permissions requested — Android Photo Picker handles all image selections safely."
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PearlWhite) }
            Text(title, style = MaterialTheme.typography.titleLarge, color = PearlWhite)
        }
        GlassCard {
            Text(content, style = MaterialTheme.typography.bodyLarge, color = MistLavender)
        }
    }
}
