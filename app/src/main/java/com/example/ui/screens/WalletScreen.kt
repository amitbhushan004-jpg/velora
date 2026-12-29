package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.payment.RazorpayPaymentManager
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun WalletScreen(
    account: UserAccount,
    packages: List<CoinPackage>,
    transactions: List<LedgerTransaction>,
    isBusy: Boolean,
    onPayWithRazorpay: (CoinPackage, String) -> Unit,
    onRechargeSandbox: (CoinPackage, String, Boolean) -> Unit
) {
    val activePackages = remember(packages) { packages.filter { it.active } }
    var selectedPackageId by remember { mutableStateOf<String?>(null) }
    val selectedPackage = activePackages.firstOrNull { it.id == selectedPackageId }
        ?: activePackages.firstOrNull { it.popular }
        ?: activePackages.firstOrNull()
    var selectedPaymentMethod by remember { mutableStateOf("UPI") }
    var selectedHistoryTab by remember { mutableStateOf("All") }
    var sandboxCredit by remember { mutableStateOf(true) }

    val razorpayKeyReady = remember { RazorpayPaymentManager.isKeyConfigured() }
    val razorpayBackendReady = remember { RazorpayPaymentManager.isBackendConfigured() }
    val razorpayLive = remember { RazorpayPaymentManager.isLiveMode() }
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(razorpayKeyReady) {
        if (razorpayKeyReady) {
            RazorpayPaymentManager.preloadIfConfigured(context)
        }
    }

    val paymentMethods = listOf("UPI", "Credit Card", "Debit Card", "Net Banking")
    val historyTabs = listOf("All", "Recharges", "Spending", "Gifts", "Refunds")

    val filteredTx = remember(transactions, selectedHistoryTab) {
        transactions.filter { tx ->
            when (selectedHistoryTab) {
                "Recharges" -> tx.txType == TxType.RECHARGE.name
                "Spending" -> tx.txType == TxType.AUDIO_CALL.name || tx.txType == TxType.VIDEO_CALL.name || tx.txType == TxType.MESSAGE.name
                "Gifts" -> tx.txType == TxType.GIFT.name
                "Refunds" -> tx.txType == TxType.REFUND.name
                else -> true
            }
        }
    }

    val pulseAlpha by animateFloatAsState(targetValue = if (isBusy) 0.6f else 1f, label = "walletPulse")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Coin Wallet", style = MaterialTheme.typography.headlineLarge, color = PearlWhite)
        }

        // Gold Vault Balance Hero
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF3D2A0B), Color(0xFF1F1236))
                        )
                    )
                    .padding(22.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AVAILABLE BALANCE", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            imageVector = Icons.Filled.MonetizationOn,
                            contentDescription = "Coins",
                            tint = ChampagneGold.copy(alpha = pulseAlpha),
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = formatNumber(account.coinBalance),
                            style = MaterialTheme.typography.displayLarge,
                            color = PearlWhite
                        )
                    }
                    Text(
                        text = "Used for audio/video calls, gifts & premium messaging",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistLavender
                    )
                }
            }
        }

        // Razorpay Gateway & Play Billing Compliance Banner
        item {
            val containerColor = if (razorpayKeyReady && razorpayBackendReady) {
                EmeraldLiveDark.copy(alpha = 0.72f)
            } else {
                AmberPendingDark.copy(alpha = 0.72f)
            }
            val borderColor = if (razorpayKeyReady && razorpayBackendReady) {
                EmeraldLive.copy(alpha = 0.55f)
            } else {
                AmberPending.copy(alpha = 0.55f)
            }
            val accentColor = if (razorpayKeyReady && razorpayBackendReady) EmeraldLive else AmberPending
            val bannerText = when {
                razorpayKeyReady && razorpayBackendReady && razorpayLive ->
                    "Razorpay Live Checkout active · Orders and HMAC-SHA256 signatures verified on backend before crediting coins."
                razorpayKeyReady && razorpayBackendReady ->
                    "Razorpay Test Checkout active · Server-side order creation and signature verification enabled."
                razorpayKeyReady ->
                    "Razorpay Checkout ready · Deploy Cloud Functions & set RAZORPAY_BACKEND_URL so captured payments credit automatically."
                else ->
                    "Razorpay setup pending: Add RAZORPAY_KEY_ID and RAZORPAY_BACKEND_URL in AI Studio Secrets to launch real in-app Razorpay Checkout."
            }

            GlassCard(
                containerColor = containerColor,
                borderColor = borderColor,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (razorpayKeyReady && razorpayBackendReady) Icons.Filled.VerifiedUser else Icons.Filled.Security,
                        contentDescription = null,
                        tint = accentColor
                    )
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.bodySmall,
                        color = PearlWhite,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!razorpayKeyReady) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Sandbox test credit (no real money charged)", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                        Switch(checked = sandboxCredit, onCheckedChange = { sandboxCredit = it }, modifier = Modifier.testTag("sandbox_credit_switch"))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Play Store Note: For digital coins in India, enroll in Google Play User Choice Billing and offer Google Play Billing alongside Razorpay.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MistLavender
                )
            }
        }

        // Coin Packages
        item {
            Text("Choose Recharge Pack", style = MaterialTheme.typography.titleLarge, color = PearlWhite)
        }
        items(activePackages, key = { it.id }) { pkg ->
            val isSelected = selectedPackage?.id == pkg.id
            Surface(
                onClick = { selectedPackageId = pkg.id },
                shape = RoundedCornerShape(20.dp),
                color = if (isSelected) DeepPlum.copy(alpha = 0.65f) else VelvetSurface,
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) ChampagneGold else VelvetBorder),
                modifier = Modifier.fillMaxWidth().testTag("coin_pkg_${pkg.id}")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(30.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(pkg.name, style = MaterialTheme.typography.titleMedium, color = PearlWhite)
                            if (pkg.popular) StatusChip("POPULAR", ObsidianNight, AuroraPink)
                            if (pkg.discountPct > 0) StatusChip("${pkg.discountPct}% OFF", EmeraldLive, EmeraldLiveDark)
                        }
                        Text(
                            text = "${formatNumber(pkg.coins)} + ${formatNumber(pkg.bonusCoins)} bonus coins",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChampagneGold
                        )
                    }
                    Text(
                        text = "₹${pkg.priceInr.toInt()}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = PearlWhite
                    )
                }
            }
        }

        // Payment Method Selector + Pay CTA
        item {
            Text("Payment Method", style = MaterialTheme.typography.titleMedium, color = PearlWhite)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(paymentMethods) { method ->
                    FilterChip(
                        selected = selectedPaymentMethod == method,
                        onClick = { selectedPaymentMethod = method },
                        label = { Text(method) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            selectedPackage?.let { pkg ->
                val ctaLabel = when {
                    isBusy -> "Processing Payment..."
                    razorpayKeyReady -> "Pay ₹${pkg.priceInr.toInt()} via Razorpay · ${formatNumber(pkg.coins + pkg.bonusCoins)} Coins"
                    else -> "Sandbox Recharge ${formatNumber(pkg.coins + pkg.bonusCoins)} Coins · ₹${pkg.priceInr.toInt()}"
                }
                VeloraGradientButton(
                    text = ctaLabel,
                    enabled = !isBusy,
                    icon = Icons.Filled.Lock,
                    brush = VeloraGoldGradient,
                    testTag = "recharge_submit_button",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (razorpayKeyReady) {
                            onPayWithRazorpay(pkg, selectedPaymentMethod)
                        } else {
                            onRechargeSandbox(pkg, selectedPaymentMethod, sandboxCredit)
                        }
                    }
                )
            }
        }

        // Ledger History
        item {
            Spacer(Modifier.height(4.dp))
            Text("Transaction Ledger", style = MaterialTheme.typography.titleLarge, color = PearlWhite)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(historyTabs) { tab ->
                    FilterChip(
                        selected = selectedHistoryTab == tab,
                        onClick = { selectedHistoryTab = tab },
                        label = { Text(tab) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        if (filteredTx.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.ReceiptLong,
                    title = "No transactions yet",
                    subtitle = "Recharges, calls, gifts, and refunds appear here in real time."
                )
            }
        } else {
            items(filteredTx, key = { it.id }) { tx ->
                TransactionLedgerCard(tx)
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
fun TransactionLedgerCard(tx: LedgerTransaction) {
    val isCredit = tx.txType == TxType.RECHARGE.name || tx.txType == TxType.REFUND.name
    GlassCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(tx.title, style = MaterialTheme.typography.titleSmall, color = PearlWhite)
                Text("${tx.txType.replace('_', ' ')} · ${formatTimestamp(tx.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MistLavender)
                if (tx.paymentRef.isNotBlank()) {
                    Text(
                        text = "Ref: ${tx.paymentRef}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedPlum
                    )
                }
                if (tx.hostShareCoins > 0L) {
                    Text(
                        text = "50:50 split → Host ${tx.hostShareCoins} · Platform ${tx.platformShareCoins}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricViolet
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${if (isCredit) "+" else "-"}${formatNumber(tx.grossCoins)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isCredit) EmeraldLive else ChampagneGold
                )
                StatusChip(
                    label = tx.status.replace('_', ' '),
                    color = if (tx.status == TxStatus.COMPLETED.name) EmeraldLive else AmberPending,
                    background = if (tx.status == TxStatus.COMPLETED.name) EmeraldLiveDark else AmberPendingDark
                )
            }
        }
    }
}
