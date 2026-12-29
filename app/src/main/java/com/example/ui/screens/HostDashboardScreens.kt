package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun HostHomeScreen(
    account: UserAccount,
    calls: List<CallSession>,
    config: PlatformConfig,
    onToggleOnline: (Boolean) -> Unit,
    onAcceptCall: (CallSession) -> Unit,
    onRejectCall: (CallSession) -> Unit,
    onOpenEarnings: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAiVerification: () -> Unit
) {
    val activeIncoming = calls.filter { it.statusEnum() == CallStatus.RINGING }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ObsidianNight),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Host Studio", style = MaterialTheme.typography.headlineLarge, color = PearlWhite)
                    Text(account.displayName, style = MaterialTheme.typography.bodyMedium, color = MistLavender)
                }
                LiveBadge(online = account.hostOnline)
            }
        }

        // Go Live Switch Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            if (account.hostOnline) listOf(Color(0xFF0E4427), Color(0xFF1F1236))
                            else listOf(VelvetSurfaceHigh, DeepVelvet)
                        )
                    )
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (account.hostOnline) "You are LIVE" else "Currently Offline",
                            style = MaterialTheme.typography.titleLarge,
                            color = PearlWhite
                        )
                        Text(
                            text = if (account.hostOnline) "Accepting 1-to-1 audio & video calls" else "Toggle on to appear in Discover",
                            style = MaterialTheme.typography.bodySmall,
                            color = MistLavender
                        )
                    }
                    Switch(
                        checked = account.hostOnline,
                        onCheckedChange = onToggleOnline,
                        modifier = Modifier.testTag("host_live_switch")
                    )
                }
            }
        }

        // KYC Status Banner
        if (account.kycEnum() != KycStatus.VERIFIED) {
            item {
                GlassCard(
                    containerColor = AmberPendingDark.copy(alpha = 0.72f),
                    borderColor = AmberPending.copy(alpha = 0.55f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = AmberPending)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Host Verification: ${account.kycStatus}", style = MaterialTheme.typography.titleSmall, color = PearlWhite)
                            Text("Run instant AI camera, mic & voice check to go live automatically.", style = MaterialTheme.typography.bodySmall, color = MistLavender)
                        }
                        TextButton(onClick = onOpenAiVerification, modifier = Modifier.heightIn(min = 48.dp).testTag("host_home_ai_verify_btn")) {
                            Text("AI Verify", color = ChampagneGold)
                        }
                    }
                }
            }
        }

        // Rate & Earnings Snapshot
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                HostMetricCard("Available", "${formatNumber(account.earningsBalance)} coins", ChampagneGold, Modifier.weight(1f), onOpenEarnings)
                HostMetricCard("Audio Rate", "${account.audioRatePerMin}/min", SkyInfo, Modifier.weight(1f), onOpenProfile)
                HostMetricCard("Video Rate", "${account.videoRatePerMin}/min", AuroraPink, Modifier.weight(1f), onOpenProfile)
            }
        }

        item {
            RevenueSplitMiniCard(
                grossCoins = 1000L,
                deductionPct = config.deductionPct,
                hostSharePct = config.hostSharePct
            )
        }

        item {
            Text("Incoming & Active Calls", style = MaterialTheme.typography.titleLarge, color = PearlWhite)
        }
        if (activeIncoming.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.PhoneCallback,
                    title = "No ringing calls right now",
                    subtitle = "Keep your status LIVE to receive incoming audio & video calls."
                )
            }
        } else {
            items(activeIncoming, key = { it.id }) { call ->
                IncomingCallCard(
                    call = call,
                    onAccept = { onAcceptCall(call) },
                    onReject = { onRejectCall(call) }
                )
            }
        }
    }
}

@Composable
private fun IncomingCallCard(
    call: CallSession,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    val isVideo = call.typeEnum() == CallType.VIDEO
    GlassCard(
        containerColor = DeepPlum.copy(alpha = 0.72f),
        borderColor = AuroraPink.copy(alpha = 0.65f),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                contentDescription = call.callType,
                tint = if (isVideo) AuroraPink else SkyInfo,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(call.callerName, style = MaterialTheme.typography.titleMedium, color = PearlWhite)
                Text(
                    text = "Incoming ${if (isVideo) "Video" else "Audio"} · ${call.ratePerMin} coins/min",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGold
                )
            }
            StatusChip("RINGING", EmeraldLive, EmeraldLiveDark)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = ObsidianNight),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("incoming_accept_${call.id}")
            ) {
                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Accept", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onReject,
                border = BorderStroke(1.dp, CrimsonAlert),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("incoming_reject_${call.id}")
            ) {
                Icon(Icons.Filled.CallEnd, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Decline", color = CrimsonAlert)
            }
        }
    }
}

@Composable
fun CallHistoryScreen(calls: List<CallSession>, isHostView: Boolean) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ObsidianNight),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Calls", style = MaterialTheme.typography.headlineLarge, color = PearlWhite)
            Text("Session history & transparent billing split", style = MaterialTheme.typography.bodyMedium, color = MistLavender)
        }
        if (calls.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Call,
                    title = "No call history yet",
                    subtitle = if (isHostView) "Your completed audio & video calls and earnings appear here." else "Start a voice or video call from Discover to see history."
                )
            }
        } else {
            items(calls, key = { it.id }) { call ->
                CallHistoryRow(call = call, isHostView = isHostView)
            }
        }
    }
}

@Composable
fun CallHistoryRow(call: CallSession, isHostView: Boolean) {
    val isVideo = call.typeEnum() == CallType.VIDEO
    GlassCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                contentDescription = call.callType,
                tint = if (isVideo) AuroraPink else SkyInfo,
                modifier = Modifier.size(26.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(if (isHostView) call.callerName else call.hostName, style = MaterialTheme.typography.titleMedium, color = PearlWhite)
                Text("${formatDuration(call.durationSeconds)} · ${formatTimestamp(call.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MistLavender)
                if (isHostView && call.grossCoins > 0) {
                    Text("Earned ${call.hostShareCoins} of ${call.grossCoins} coins (50% net)", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isHostView) "+${call.hostShareCoins}" else "-${call.grossCoins}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isHostView) EmeraldLive else ChampagneGold
                )
                StatusChip(
                    label = call.status,
                    color = if (call.statusEnum() == CallStatus.ENDED) EmeraldLive else AmberPending,
                    background = if (call.statusEnum() == CallStatus.ENDED) EmeraldLiveDark else AmberPendingDark
                )
            }
        }
    }
}

@Composable
fun HostEarningsScreen(
    account: UserAccount,
    transactions: List<LedgerTransaction>,
    withdrawals: List<WithdrawalRequest>,
    config: PlatformConfig,
    onRequestWithdrawal: (Long, PayoutMethod, String, String, String) -> Unit
) {
    var showWithdrawDialog by remember { mutableStateOf(false) }

    val earnedTx = transactions.filter { it.counterpartyId == account.userId && it.hostShareCoins > 0L }
    val totalHostEarned = maxOf(account.lifetimeEarnings, earnedTx.sumOf { it.hostShareCoins })
    val totalGiftEarned = earnedTx.filter { it.txType == TxType.GIFT.name }.sumOf { it.hostShareCoins }
    val grossSample = earnedTx.sumOf { it.grossCoins }.takeIf { it > 0L } ?: 1000L

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ObsidianNight),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Earnings Dashboard", style = MaterialTheme.typography.headlineLarge, color = PearlWhite)
            Text("50:50 eligible net revenue share · Transparent payout ledger", style = MaterialTheme.typography.bodySmall, color = MistLavender)
        }

        // Balance Hero
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF3E2B0A), Color(0xFF281242))))
                    .padding(22.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("AVAILABLE TO WITHDRAW", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(formatNumber(account.earningsBalance), style = MaterialTheme.typography.displayLarge, color = PearlWhite)
                        Text("coins", style = MaterialTheme.typography.titleMedium, color = ChampagneGold, modifier = Modifier.padding(bottom = 6.dp))
                    }
                    Text(
                        text = "≈ ₹${String.format("%.0f", account.earningsBalance * config.coinToInrRate)} · Pending: ${formatNumber(account.pendingEarnings)} coins",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistLavender
                    )
                    VeloraGradientButton(
                        text = "Request Withdrawal",
                        icon = Icons.Filled.AccountBalanceWallet,
                        brush = VeloraGoldGradient,
                        testTag = "request_withdrawal_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showWithdrawDialog = true }
                    )
                }
            }
        }

        // KPI Grid
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HostMetricCard("Lifetime", formatNumber(totalHostEarned), ChampagneGold, Modifier.weight(1f)) {}
                HostMetricCard("Gifts", formatNumber(totalGiftEarned), AuroraPink, Modifier.weight(1f)) {}
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HostMetricCard("Audio Min", "${account.audioMinutes}m", SkyInfo, Modifier.weight(1f)) {}
                HostMetricCard("Video Min", "${account.videoMinutes}m", ElectricViolet, Modifier.weight(1f)) {}
            }
        }

        // Transparent 50:50 Breakdown Statement
        item {
            RevenueSplitMiniCard(
                grossCoins = grossSample,
                deductionPct = config.deductionPct,
                hostSharePct = config.hostSharePct
            )
        }

        // Withdrawal History
        item {
            Text("Withdrawal History", style = MaterialTheme.typography.titleLarge, color = PearlWhite)
        }
        if (withdrawals.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Payments,
                    title = "No withdrawals yet",
                    subtitle = "Minimum withdrawal is ${config.minWithdrawalCoins} coins via UPI or bank transfer."
                )
            }
        } else {
            items(withdrawals, key = { it.id }) { wd ->
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${formatNumber(wd.amountCoins)} coins · ₹${String.format("%.0f", wd.amountInr)}", style = MaterialTheme.typography.titleMedium, color = PearlWhite)
                            Text(
                                text = if (wd.payoutMethod == PayoutMethod.UPI.name) "UPI: ${wd.upiId}" else "Bank: ${wd.bankAccountMasked} (${wd.ifscCode})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MistLavender
                            )
                            if (wd.referenceNumber.isNotBlank()) {
                                Text("Ref: ${wd.referenceNumber}", style = MaterialTheme.typography.labelSmall, color = SkyInfo)
                            }
                        }
                        StatusChip(
                            label = wd.status,
                            color = when (wd.status) {
                                WithdrawalStatus.COMPLETED.name -> EmeraldLive
                                WithdrawalStatus.REJECTED.name -> CrimsonAlert
                                else -> AmberPending
                            },
                            background = when (wd.status) {
                                WithdrawalStatus.COMPLETED.name -> EmeraldLiveDark
                                WithdrawalStatus.REJECTED.name -> CrimsonAlertDark
                                else -> AmberPendingDark
                            }
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showWithdrawDialog) {
        WithdrawalRequestDialog(
            availableCoins = account.earningsBalance,
            minCoins = config.minWithdrawalCoins,
            rate = config.coinToInrRate,
            initialUpi = account.upiId,
            onDismiss = { showWithdrawDialog = false },
            onSubmit = { amount, method, upi, last4, ifsc ->
                showWithdrawDialog = false
                onRequestWithdrawal(amount, method, upi, last4, ifsc)
            }
        )
    }
}

@Composable
private fun HostMetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = VelvetSurface,
        border = BorderStroke(1.dp, VelvetBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MistLavender)
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = accent)
        }
    }
}

@Composable
private fun WithdrawalRequestDialog(
    availableCoins: Long,
    minCoins: Long,
    rate: Double,
    initialUpi: String,
    onDismiss: () -> Unit,
    onSubmit: (Long, PayoutMethod, String, String, String) -> Unit
) {
    var method by remember { mutableStateOf(PayoutMethod.UPI) }
    var amountText by remember { mutableStateOf(minCoins.toString()) }
    var upiId by remember { mutableStateOf(initialUpi) }
    var bankLast4 by remember { mutableStateOf("") }
    var ifsc by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepVelvet,
        title = { Text("Request Host Payout", color = PearlWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Available: ${formatNumber(availableCoins)} coins · Min: $minCoins", style = MaterialTheme.typography.bodySmall, color = ChampagneGold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = method == PayoutMethod.UPI, onClick = { method = PayoutMethod.UPI }, label = { Text("UPI ID") }, modifier = Modifier.heightIn(min = 48.dp))
                    FilterChip(selected = method == PayoutMethod.BANK, onClick = { method = PayoutMethod.BANK }, label = { Text("Bank") }, modifier = Modifier.heightIn(min = 48.dp))
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Coins to withdraw") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = veloraTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (method == PayoutMethod.UPI) {
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it },
                        label = { Text("UPI ID (e.g. name@upi)") },
                        colors = veloraTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = bankLast4,
                        onValueChange = { bankLast4 = it.filter(Char::isDigit).take(16) },
                        label = { Text("Account Number (stored masked)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = veloraTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ifsc,
                        onValueChange = { ifsc = it.uppercase().take(11) },
                        label = { Text("IFSC Code") },
                        colors = veloraTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                val coins = amountText.toLongOrNull() ?: 0L
                Text("Est. Payout: ₹${String.format("%.0f", coins * rate)}", style = MaterialTheme.typography.labelMedium, color = EmeraldLive)
                if (error != null) Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
            }
        },
        confirmButton = {
            Button(onClick = {
                val coins = amountText.toLongOrNull() ?: 0L
                when {
                    coins < minCoins -> error = "Minimum withdrawal is $minCoins coins."
                    coins > availableCoins -> error = "Insufficient available earnings."
                    method == PayoutMethod.UPI && !upiId.contains('@') -> error = "Enter a valid UPI ID."
                    method == PayoutMethod.BANK && (bankLast4.length < 4 || ifsc.length < 6) -> error = "Enter valid bank details & IFSC."
                    else -> onSubmit(coins, method, upiId, bankLast4.takeLast(4), ifsc)
                }
            }) { Text("Submit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
