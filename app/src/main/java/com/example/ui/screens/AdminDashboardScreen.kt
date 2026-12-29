package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun AdminDashboardScreen(
    users: List<UserAccount>,
    hosts: List<HostProfile>,
    calls: List<CallSession>,
    transactions: List<LedgerTransaction>,
    withdrawals: List<WithdrawalRequest>,
    reports: List<SafetyReport>,
    packages: List<CoinPackage>,
    config: PlatformConfig,
    onApproveHost: (String, Boolean) -> Unit,
    onBlockUser: (String, Boolean) -> Unit,
    onProcessWithdrawal: (WithdrawalRequest, WithdrawalStatus, String, String) -> Unit,
    onSavePackage: (CoinPackage) -> Unit,
    onTogglePackage: (String, Boolean) -> Unit,
    onResolveReport: (String, String) -> Unit,
    onSaveConfig: (PlatformConfig) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var tab by remember { mutableStateOf("Overview") }
    var editingPkg by remember { mutableStateOf<CoinPackage?>(null) }
    var showCreatePkg by remember { mutableStateOf(false) }
    val tabs = listOf("Overview", "Hosts", "Withdrawals", "Packages", "Reports", "Rates")

    val totalRechargeInr = transactions.filter { it.txType == TxType.RECHARGE.name && it.status == TxStatus.COMPLETED.name }.sumOf { it.amountInr }
    val totalSpentCoins = transactions.filter { it.txType != TxType.RECHARGE.name && it.txType != TxType.REFUND.name }.sumOf { it.grossCoins }
    val hostPayable = transactions.sumOf { it.hostShareCoins }
    val platformRevenue = transactions.sumOf { it.platformShareCoins }
    val pendingWd = withdrawals.count { it.status == WithdrawalStatus.PENDING.name }
    val userById = remember(users) { users.associateBy { it.userId } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PearlWhite)
            }
            Column {
                Text("Admin Console", style = MaterialTheme.typography.headlineMedium, color = PearlWhite)
                Text("Operations, KYC, Payouts & 50:50 Finance", style = MaterialTheme.typography.labelSmall, color = MistLavender)
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabs) { t ->
                FilterChip(
                    selected = tab == t,
                    onClick = { tab = t },
                    label = { Text(t) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (tab) {
                "Overview" -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AdminKpi("Users", "${users.size}", SkyInfo, Modifier.weight(1f))
                            AdminKpi("Hosts", "${hosts.count { it.verifiedHost }}", AuroraPink, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AdminKpi("Recharge ₹", "${totalRechargeInr.toInt()}", EmeraldLive, Modifier.weight(1f))
                            AdminKpi("Spent Coins", formatNumber(totalSpentCoins), ChampagneGold, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AdminKpi("Host Payable", formatNumber(hostPayable), ElectricViolet, Modifier.weight(1f))
                            AdminKpi("Platform Share", formatNumber(platformRevenue), AuroraPinkSoft, Modifier.weight(1f))
                        }
                    }
                    item {
                        GlassCard {
                            Text("Revenue Split & Activity Overview", style = MaterialTheme.typography.titleMedium, color = PearlWhite)
                            Spacer(Modifier.height(10.dp))
                            Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                                val bars = listOf(
                                    (users.size.toFloat() + 1f) to SkyInfo,
                                    (hosts.size.toFloat() + 1f) to AuroraPink,
                                    (calls.size.toFloat() + 1f) to ElectricViolet,
                                    (pendingWd.toFloat() + 1f) to AmberPending,
                                    (reports.size.toFloat() + 1f) to CrimsonAlert
                                )
                                val maxVal = bars.maxOf { it.first }.coerceAtLeast(1f)
                                val slot = size.width / bars.size
                                val barW = slot * 0.56f
                                bars.forEachIndexed { idx, (value, color) ->
                                    val h = (value / maxVal) * (size.height - 16f)
                                    drawRoundRect(
                                        color = color,
                                        topLeft = Offset(idx * slot + (slot - barW) / 2f, size.height - h),
                                        size = Size(barW, h),
                                        cornerRadius = CornerRadius(12f, 12f)
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Pending withdrawals: $pendingWd · Open reports: ${reports.count { it.status == "OPEN" }} · Calls metadata logged: ${calls.size}", style = MaterialTheme.typography.labelSmall, color = MistLavender)
                        }
                    }
                    item {
                        Text("Accounts Management", style = MaterialTheme.typography.titleMedium, color = PearlWhite)
                    }
                    items(users, key = { it.userId }) { u ->
                        GlassCard(contentPadding = PaddingValues(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.displayName, style = MaterialTheme.typography.titleSmall, color = PearlWhite)
                                    Text("${u.role} · KYC ${u.kycStatus} · Coins ${u.coinBalance}", style = MaterialTheme.typography.labelSmall, color = MistLavender)
                                }
                                TextButton(onClick = { onBlockUser(u.userId, !u.accountBlocked) }) {
                                    Text(if (u.accountBlocked) "Restore" else "Suspend", color = if (u.accountBlocked) EmeraldLive else CrimsonAlert)
                                }
                            }
                        }
                    }
                }

                "Hosts" -> {
                    if (hosts.isEmpty()) {
                        item { EmptyStatePanel(Icons.Filled.VerifiedUser, "No host applications", "Pending KYC host submissions appear here.") }
                    } else {
                        items(hosts, key = { it.userId }) { h ->
                            val docName = userById[h.userId]?.kycDocName.orEmpty()
                            GlassCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(h.displayName, style = MaterialTheme.typography.titleMedium, color = PearlWhite)
                                    StatusChip(
                                        label = h.kycStatus,
                                        color = when (h.kycStatus) {
                                            KycStatus.VERIFIED.name -> EmeraldLive
                                            KycStatus.REJECTED.name -> CrimsonAlert
                                            else -> AmberPending
                                        },
                                        background = when (h.kycStatus) {
                                            KycStatus.VERIFIED.name -> EmeraldLiveDark
                                            KycStatus.REJECTED.name -> CrimsonAlertDark
                                            else -> AmberPendingDark
                                        }
                                    )
                                }
                                Text("${h.city} · Audio ${h.audioRatePerMin}/m · Video ${h.videoRatePerMin}/m", style = MaterialTheme.typography.bodySmall, color = MistLavender)
                                if (docName.isNotBlank()) {
                                    Text("ID Doc: $docName", style = MaterialTheme.typography.labelSmall, color = SkyInfo)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onApproveHost(h.userId, true) },
                                        enabled = !h.verifiedHost,
                                        modifier = Modifier.weight(1f).testTag("admin_approve_host_${h.userId}")
                                    ) { Text(if (h.verifiedHost) "Approved" else "Approve") }
                                    OutlinedButton(
                                        onClick = { onApproveHost(h.userId, false) },
                                        enabled = h.kycStatus != KycStatus.REJECTED.name,
                                        modifier = Modifier.weight(1f).testTag("admin_reject_host_${h.userId}")
                                    ) { Text("Reject", color = if (h.kycStatus != KycStatus.REJECTED.name) CrimsonAlert else MutedPlum) }
                                }
                            }
                        }
                    }
                }

                "Withdrawals" -> {
                    if (withdrawals.isEmpty()) {
                        item { EmptyStatePanel(Icons.Filled.Payments, "No withdrawals queued", "Host payout requests appear here.") }
                    } else {
                        items(withdrawals, key = { it.id }) { wd ->
                            val isTerminal = wd.status == WithdrawalStatus.COMPLETED.name || wd.status == WithdrawalStatus.REJECTED.name
                            GlassCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${wd.hostName} · ${formatNumber(wd.amountCoins)} coins (₹${String.format("%.0f", wd.amountInr)})", style = MaterialTheme.typography.titleMedium, color = PearlWhite)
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
                                Text("${wd.payoutMethod} ${wd.upiId.ifBlank { wd.bankAccountMasked }}", style = MaterialTheme.typography.bodySmall, color = MistLavender)
                                if (wd.referenceNumber.isNotBlank()) {
                                    Text("Ref: ${wd.referenceNumber}", style = MaterialTheme.typography.labelSmall, color = SkyInfo)
                                }
                                if (!isTerminal) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onProcessWithdrawal(wd, WithdrawalStatus.COMPLETED, "UTR${System.currentTimeMillis() % 1000000}", "Approved via console") },
                                            modifier = Modifier.weight(1f).testTag("admin_pay_wd_${wd.id}")
                                        ) { Text("Mark Paid") }
                                        OutlinedButton(
                                            onClick = { onProcessWithdrawal(wd, WithdrawalStatus.REJECTED, "", "KYC/fraud review") },
                                            modifier = Modifier.weight(1f).testTag("admin_reject_wd_${wd.id}")
                                        ) { Text("Reject & Refund", color = CrimsonAlert) }
                                    }
                                }
                            }
                        }
                    }
                }

                "Packages" -> {
                    item {
                        VeloraGradientButton(
                            text = "Add Coin Package",
                            icon = Icons.Filled.Add,
                            testTag = "admin_add_package_btn",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { showCreatePkg = true }
                        )
                    }
                    items(packages, key = { it.id }) { pkg ->
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(pkg.name, style = MaterialTheme.typography.titleMedium, color = PearlWhite)
                                        if (pkg.popular) StatusChip("POPULAR", ObsidianNight, AuroraPink)
                                    }
                                    Text("${pkg.coins} + ${pkg.bonusCoins} bonus · ₹${pkg.priceInr.toInt()} · ${pkg.discountPct}% off", style = MaterialTheme.typography.bodySmall, color = ChampagneGold)
                                }
                                Switch(
                                    checked = pkg.active,
                                    onCheckedChange = { onTogglePackage(pkg.id, it) }
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            TextButton(onClick = { editingPkg = pkg }) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit Package", color = SkyInfo)
                            }
                        }
                    }
                }

                "Reports" -> {
                    if (reports.isEmpty()) {
                        item { EmptyStatePanel(Icons.Filled.Shield, "Inbox clear", "Safety reports and host ratings appear here.") }
                    } else {
                        items(reports, key = { it.id }) { rep ->
                            val isOpen = rep.status == "OPEN" || rep.status == "REVIEWED"
                            GlassCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${rep.category} · ${rep.targetName}", style = MaterialTheme.typography.titleMedium, color = PearlWhite)
                                    StatusChip(
                                        label = rep.status,
                                        color = if (isOpen) AmberPending else EmeraldLive,
                                        background = if (isOpen) AmberPendingDark else EmeraldLiveDark
                                    )
                                }
                                if (rep.rating > 0L) {
                                    Text("Rating: ${rep.rating} / 5 stars", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                                }
                                Text(rep.reason, style = MaterialTheme.typography.bodySmall, color = MistLavender)
                                if (isOpen) {
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { onResolveReport(rep.id, "RESOLVED") }, modifier = Modifier.weight(1f)) { Text("Resolve") }
                                        OutlinedButton(onClick = { onResolveReport(rep.id, "DISMISSED") }, modifier = Modifier.weight(1f)) { Text("Dismiss") }
                                    }
                                }
                            }
                        }
                    }
                }

                "Rates" -> {
                    item {
                        AdminConfigEditor(config = config, onSave = onSaveConfig)
                    }
                }
            }
        }
    }

    if (showCreatePkg || editingPkg != null) {
        AdminPackageDialog(
            initial = editingPkg ?: CoinPackage(
                id = "pack_${System.currentTimeMillis() % 100000}",
                name = "",
                coins = 500L,
                bonusCoins = 50L,
                priceInr = 399.0,
                discountPct = 0L,
                popular = false,
                sortOrder = (packages.size + 1).toLong(),
                active = true
            ),
            onDismiss = {
                showCreatePkg = false
                editingPkg = null
            },
            onSave = { pkg ->
                showCreatePkg = false
                editingPkg = null
                onSavePackage(pkg)
            }
        )
    }
}

@Composable
private fun AdminKpi(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = VelvetSurface,
        border = BorderStroke(1.dp, VelvetBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MistLavender)
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = color)
        }
    }
}

@Composable
private fun AdminPackageDialog(
    initial: CoinPackage,
    onDismiss: () -> Unit,
    onSave: (CoinPackage) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var coins by remember { mutableStateOf(initial.coins.toString()) }
    var bonus by remember { mutableStateOf(initial.bonusCoins.toString()) }
    var price by remember { mutableStateOf(initial.priceInr.toInt().toString()) }
    var discount by remember { mutableStateOf(initial.discountPct.toString()) }
    var popular by remember { mutableStateOf(initial.popular) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepVelvet,
        title = { Text(if (initial.name.isBlank()) "Create Coin Package" else "Edit Package", color = PearlWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("Package Name") }, colors = veloraTextFieldColors(), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = coins, onValueChange = { coins = it.filter(Char::isDigit) }, label = { Text("Coins") }, colors = veloraTextFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = bonus, onValueChange = { bonus = it.filter(Char::isDigit) }, label = { Text("Bonus") }, colors = veloraTextFieldColors(), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = price, onValueChange = { price = it.filter(Char::isDigit) }, label = { Text("Price ₹") }, colors = veloraTextFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = discount, onValueChange = { discount = it.filter(Char::isDigit) }, label = { Text("Discount %") }, colors = veloraTextFieldColors(), modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Mark as Popular", color = MistLavender, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = popular, onCheckedChange = { popular = it })
                }
                if (err != null) Text(err.orEmpty(), color = CrimsonAlert, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                val c = coins.toLongOrNull() ?: 0L
                val p = price.toDoubleOrNull() ?: 0.0
                when {
                    name.trim().isEmpty() -> err = "Package name is required."
                    c < 10L -> err = "Coins must be at least 10."
                    p < 1.0 -> err = "Price must be at least ₹1."
                    else -> onSave(
                        initial.copy(
                            name = name.trim(),
                            coins = c,
                            bonusCoins = bonus.toLongOrNull() ?: 0L,
                            priceInr = p,
                            discountPct = (discount.toLongOrNull() ?: 0L).coerceIn(0L, 90L),
                            popular = popular
                        )
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AdminConfigEditor(config: PlatformConfig, onSave: (PlatformConfig) -> Unit) {
    var audio by remember(config) { mutableStateOf(config.audioRatePerMin.toString()) }
    var video by remember(config) { mutableStateOf(config.videoRatePerMin.toString()) }
    var hostPct by remember(config) { mutableStateOf(config.hostSharePct.toString()) }
    var deductionPct by remember(config) { mutableStateOf(config.deductionPct.toString()) }
    var minWd by remember(config) { mutableStateOf(config.minWithdrawalCoins.toString()) }
    var coinRate by remember(config) { mutableStateOf(config.coinToInrRate.toString()) }
    var msgCost by remember(config) { mutableStateOf(config.messageCoinCost.toString()) }
    var freeMsgs by remember(config) { mutableStateOf(config.freeMessagesAllowed.toString()) }
    var promo by remember(config) { mutableStateOf(config.promoBannerText) }

    GlassCard {
        Text("Call Rates & 50:50 Net Revenue Rules", style = MaterialTheme.typography.titleMedium, color = PearlWhite)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = audio, onValueChange = { audio = it.filter(Char::isDigit) }, label = { Text("Default Audio Rate (coins/min)") }, colors = veloraTextFieldColors(), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = video, onValueChange = { video = it.filter(Char::isDigit) }, label = { Text("Default Video Rate (coins/min)") }, colors = veloraTextFieldColors(), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = hostPct, onValueChange = { hostPct = it.filter(Char::isDigit) }, label = { Text("Host Share % (default 50)") }, colors = veloraTextFieldColors(), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = deductionPct, onValueChange = { deductionPct = it.filter(Char::isDigit) }, label = { Text("Tax/Gateway Deduction %") }, colors = veloraTextFieldColors(), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = msgCost, onValueChange = { msgCost = it.filter(Char::isDigit) }, label = { Text("Msg Coin Cost") }, colors = veloraTextFieldColors(), modifier = Modifier.weight(1f))
            OutlinedTextField(value = freeMsgs, onValueChange = { freeMsgs = it.filter(Char::isDigit) }, label = { Text("Free Messages") }, colors = veloraTextFieldColors(), modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = minWd, onValueChange = { minWd = it.filter(Char::isDigit) }, label = { Text("Min Withdrawal") }, colors = veloraTextFieldColors(), modifier = Modifier.weight(1f))
            OutlinedTextField(value = coinRate, onValueChange = { coinRate = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("₹ per Coin") }, colors = veloraTextFieldColors(), modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = promo, onValueChange = { promo = it.take(160) }, label = { Text("Promo Banner Copy") }, colors = veloraTextFieldColors(), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        VeloraGradientButton(
            text = "Save Platform Configuration",
            icon = Icons.Filled.Save,
            testTag = "admin_save_config_btn",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                onSave(
                    config.copy(
                        audioRatePerMin = (audio.toLongOrNull() ?: 20L).coerceIn(1L, 5000L),
                        videoRatePerMin = (video.toLongOrNull() ?: 50L).coerceIn(1L, 10000L),
                        hostSharePct = (hostPct.toLongOrNull() ?: 50L).coerceIn(10L, 90L),
                        deductionPct = (deductionPct.toLongOrNull() ?: 0L).coerceIn(0L, 40L),
                        messageCoinCost = (msgCost.toLongOrNull() ?: 0L).coerceAtLeast(0L),
                        freeMessagesAllowed = (freeMsgs.toLongOrNull() ?: 10L).coerceAtLeast(0L),
                        minWithdrawalCoins = (minWd.toLongOrNull() ?: 500L).coerceIn(100L, 100000L),
                        coinToInrRate = (coinRate.toDoubleOrNull() ?: 0.80).coerceAtLeast(0.01),
                        promoBannerText = promo
                    )
                )
            }
        )
    }
}
