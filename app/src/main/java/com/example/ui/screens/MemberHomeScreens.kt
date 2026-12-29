package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun MemberHomeScreen(
    account: UserAccount,
    hosts: List<HostProfile>,
    config: PlatformConfig,
    unreadNotifications: Int,
    onOpenWallet: () -> Unit,
    onOpenNotifications: () -> Unit,
    onHostClick: (HostProfile) -> Unit,
    onQuickCall: (HostProfile, CallType) -> Unit,
    onOpenDiscover: () -> Unit
) {
    val liveHosts = hosts.filter { it.hostOnline }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Velora",
                        style = MaterialTheme.typography.headlineLarge,
                        color = PearlWhite
                    )
                    Text(
                        text = "Hi, ${account.displayName.substringBefore(' ')}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistLavender
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CoinPill(coins = account.coinBalance, onClick = onOpenWallet)
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifications > 0) {
                                    Badge(containerColor = AuroraPink) {
                                        Text("$unreadNotifications", color = PearlWhite)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = "Notifications",
                                tint = PearlWhite
                            )
                        }
                    }
                }
            }
        }

        // Promo Gradient Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF4C1D95), Color(0xFF9D174D))
                        )
                    )
                    .clickable(onClick = onOpenWallet)
                    .testTag("home_promo_banner")
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(
                        label = "LIVE NOW · ${liveHosts.size} ONLINE",
                        color = ChampagneGold,
                        background = ObsidianNight.copy(alpha = 0.5f)
                    )
                    Text(
                        text = "Connect Face-to-Face in Seconds",
                        style = MaterialTheme.typography.titleLarge,
                        color = PearlWhite
                    )
                    Text(
                        text = config.promoBannerText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PearlWhite.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Live Now Horizontal Carousel
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Available Hosts", style = MaterialTheme.typography.titleLarge, color = PearlWhite)
                TextButton(onClick = onOpenDiscover, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("See all", color = AuroraPinkSoft)
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(hosts, key = { it.userId }) { host ->
                    FeaturedHostCard(
                        host = host,
                        onClick = { onHostClick(host) },
                        onAudioCall = { onQuickCall(host, CallType.AUDIO) },
                        onVideoCall = { onQuickCall(host, CallType.VIDEO) }
                    )
                }
            }
        }

        // Verified Hosts Spotlight List
        item {
            Text(
                text = "Verified Top Creators",
                style = MaterialTheme.typography.titleLarge,
                color = PearlWhite,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        items(hosts, key = { "row_${it.userId}" }) { host ->
            HostSpotlightRow(
                host = host,
                onClick = { onHostClick(host) },
                onVideoCall = { onQuickCall(host, CallType.VIDEO) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // Transparent 50:50 Model Card
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                RevenueSplitMiniCard(
                    grossCoins = 1000L,
                    deductionPct = config.deductionPct,
                    hostSharePct = config.hostSharePct
                )
            }
        }
    }
}

@Composable
private fun FeaturedHostCard(
    host: HostProfile,
    onClick: () -> Unit,
    onAudioCall: () -> Unit,
    onVideoCall: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = VelvetSurface,
        border = BorderStroke(1.dp, VelvetBorder),
        modifier = Modifier
            .width(220.dp)
            .height(290.dp)
            .testTag("featured_host_${host.userId}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            VeloraHostPhoto(
                avatarKey = host.avatarKey,
                contentDescription = host.displayName,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.45f to ObsidianNight.copy(alpha = 0.25f),
                            1f to ObsidianNight.copy(alpha = 0.94f)
                        )
                    )
            )
            LiveBadge(
                online = host.hostOnline,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ObsidianNight.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(12.dp))
                    Text(String.format("%.1f", host.rating), style = MaterialTheme.typography.labelSmall, color = PearlWhite)
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = host.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = PearlWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (host.verifiedHost) VerifiedBadge()
                }
                Text(
                    text = host.languages.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MistLavender,
                    maxLines = 1
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = onAudioCall,
                        shape = RoundedCornerShape(12.dp),
                        color = VelvetSurfaceHigh.copy(alpha = 0.95f),
                        border = BorderStroke(1.dp, VelvetBorder),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = "Audio Call", tint = SkyInfo, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${host.audioRatePerMin}", style = MaterialTheme.typography.labelSmall, color = PearlWhite)
                        }
                    }
                    Surface(
                        onClick = onVideoCall,
                        shape = RoundedCornerShape(12.dp),
                        color = AuroraPink,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = "Video Call", tint = ObsidianNight, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${host.videoRatePerMin}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = ObsidianNight)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HostSpotlightRow(
    host: HostProfile,
    onClick: () -> Unit,
    onVideoCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = VelvetSurface,
        border = BorderStroke(1.dp, VelvetBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VeloraAvatar(
                avatarKey = host.avatarKey,
                contentDescription = host.displayName,
                size = 62.dp,
                showLiveDot = true,
                isOnline = host.hostOnline
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(host.displayName, style = MaterialTheme.typography.titleMedium, color = PearlWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (host.verifiedHost) VerifiedBadge()
                }
                Text(host.tagline, style = MaterialTheme.typography.bodySmall, color = MistLavender, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Audio ${host.audioRatePerMin}/m", style = MaterialTheme.typography.labelSmall, color = SkyInfo)
                    Text("Video ${host.videoRatePerMin}/m", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                }
            }
            IconButton(
                onClick = onVideoCall,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AuroraPink.copy(alpha = 0.2f))
                    .testTag("spotlight_call_${host.userId}")
            ) {
                Icon(Icons.Filled.Videocam, contentDescription = "Start video call", tint = AuroraPink)
            }
        }
    }
}

@Composable
fun DiscoverScreen(
    hosts: List<HostProfile>,
    onHostClick: (HostProfile) -> Unit,
    onQuickCall: (HostProfile, CallType) -> Unit
) {
    var selectedFilter by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    val filters = listOf("All", "Live Now", "English", "Hindi", "Marathi", "Malayalam", "Punjabi")

    val filtered = remember(hosts, selectedFilter, searchQuery) {
        hosts.filter { h ->
            val matchesQuery = searchQuery.isBlank() ||
                h.displayName.contains(searchQuery, ignoreCase = true) ||
                h.city.contains(searchQuery, ignoreCase = true) ||
                h.interests.any { it.contains(searchQuery, ignoreCase = true) }
            val matchesFilter = when (selectedFilter) {
                "All" -> true
                "Live Now" -> h.hostOnline
                else -> h.languages.any { it.equals(selectedFilter, ignoreCase = true) }
            }
            matchesQuery && matchesFilter
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text("Discover Hosts", style = MaterialTheme.typography.headlineLarge, color = PearlWhite)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search name, city or interest...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MistLavender) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = MistLavender)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = veloraTextFieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("discover_search_input")
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filters) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.PersonSearch,
                title = "No matching hosts",
                subtitle = "Try clearing your search or choosing another language filter."
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filtered, key = { it.userId }) { host ->
                    Surface(
                        onClick = { onHostClick(host) },
                        shape = RoundedCornerShape(22.dp),
                        color = VelvetSurface,
                        border = BorderStroke(1.dp, VelvetBorder),
                        modifier = Modifier.fillMaxWidth().height(250.dp)
                    ) {
                        Box {
                            VeloraHostPhoto(
                                avatarKey = host.avatarKey,
                                contentDescription = host.displayName,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0f to Color.Transparent,
                                            0.5f to ObsidianNight.copy(alpha = 0.25f),
                                            1f to ObsidianNight.copy(alpha = 0.94f)
                                        )
                                    )
                            )
                            LiveBadge(host.hostOnline, Modifier.align(Alignment.TopStart).padding(10.dp))
                            Column(
                                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(host.displayName, style = MaterialTheme.typography.titleSmall, color = PearlWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (host.verifiedHost) VerifiedBadge()
                                }
                                Text("${host.city} · ★ ${String.format("%.1f", host.rating)}", style = MaterialTheme.typography.labelSmall, color = MistLavender)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${host.videoRatePerMin} coins/min", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                                    Spacer(Modifier.weight(1f))
                                    IconButton(onClick = { onQuickCall(host, CallType.VIDEO) }) {
                                        Icon(Icons.Filled.Videocam, contentDescription = "Video Call", tint = AuroraPink)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HostDetailSheet(
    host: HostProfile,
    coinBalance: Long,
    onDismiss: () -> Unit,
    onStartAudioCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onOpenChat: () -> Unit,
    onSendGift: (GiftItem) -> Unit,
    onReport: (ReportCategory, String, Long) -> Unit,
    onBlock: () -> Unit
) {
    var showGiftSheet by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showRateDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DeepVelvet,
        contentColor = PearlWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                VeloraAvatar(host.avatarKey, host.displayName, size = 76.dp, showLiveDot = true, isOnline = host.hostOnline)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(host.displayName, style = MaterialTheme.typography.headlineMedium, color = PearlWhite)
                        if (host.verifiedHost) VerifiedBadge()
                    }
                    Text("${host.city} · ${host.introVideoLabel.ifBlank { "Verified Creator" }}", style = MaterialTheme.typography.bodySmall, color = MistLavender)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("★ ${String.format("%.1f", host.rating)} (${host.reviewCount})", style = MaterialTheme.typography.labelMedium, color = ChampagneGold)
                        Text("~${host.responseMins} min reply", style = MaterialTheme.typography.labelMedium, color = EmeraldLive)
                    }
                }
            }

            Text(host.bio, style = MaterialTheme.typography.bodyMedium, color = MistLavender)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (host.languages + host.interests).forEach { tag ->
                    StatusChip(tag, PearlWhite, VelvetSurfaceHigh)
                }
            }

            // Transparent Per-Minute Rate Box
            GlassCard(containerColor = VelvetSurface, contentPadding = PaddingValues(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Call, contentDescription = null, tint = SkyInfo)
                        Text("${host.audioRatePerMin} coins/min", style = MaterialTheme.typography.titleSmall, color = PearlWhite)
                        Text("Audio Call Rate", style = MaterialTheme.typography.labelSmall, color = MistLavender)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Videocam, contentDescription = null, tint = AuroraPink)
                        Text("${host.videoRatePerMin} coins/min", style = MaterialTheme.typography.titleSmall, color = PearlWhite)
                        Text("Video Call Rate", style = MaterialTheme.typography.labelSmall, color = MistLavender)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = ChampagneGold)
                        Text(formatNumber(coinBalance), style = MaterialTheme.typography.titleSmall, color = ChampagneGold)
                        Text("Your Balance", style = MaterialTheme.typography.labelSmall, color = MistLavender)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                VeloraGradientButton(
                    text = "Video Call",
                    icon = Icons.Filled.Videocam,
                    onClick = onStartVideoCall,
                    testTag = "sheet_video_call_btn",
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onStartAudioCall,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SkyInfo),
                    modifier = Modifier.weight(1f).height(52.dp).testTag("sheet_audio_call_btn")
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, tint = SkyInfo, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Audio", color = PearlWhite)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(
                    onClick = onOpenChat,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("sheet_chat_btn")
                ) {
                    Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Chat")
                }
                FilledTonalButton(
                    onClick = { showGiftSheet = true },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("sheet_gift_btn")
                ) {
                    Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Gift")
                }
                IconButton(onClick = { showRateDialog = true }, modifier = Modifier.testTag("sheet_rate_btn")) {
                    Icon(Icons.Filled.Star, contentDescription = "Rate host", tint = ChampagneGold)
                }
                IconButton(onClick = { showReportDialog = true }, modifier = Modifier.testTag("sheet_report_btn")) {
                    Icon(Icons.Filled.Flag, contentDescription = "Report host", tint = CrimsonAlert)
                }
            }
        }
    }

    if (showGiftSheet) {
        GiftPickerDialog(
            hostName = host.displayName,
            coinBalance = coinBalance,
            onDismiss = { showGiftSheet = false },
            onSelectGift = { gift ->
                showGiftSheet = false
                onSendGift(gift)
            }
        )
    }

    if (showReportDialog) {
        ReportHostDialog(
            hostName = host.displayName,
            onDismiss = { showReportDialog = false },
            onSubmit = { cat, reason ->
                showReportDialog = false
                onReport(cat, reason, 0L)
            },
            onBlock = {
                showReportDialog = false
                onBlock()
                onDismiss()
            }
        )
    }

    if (showRateDialog) {
        RateHostDialog(
            hostName = host.displayName,
            onDismiss = { showRateDialog = false },
            onSubmit = { stars, note ->
                showRateDialog = false
                onReport(ReportCategory.RATING, note, stars.toLong())
            }
        )
    }
}

@Composable
fun GiftPickerDialog(
    hostName: String,
    coinBalance: Long,
    onDismiss: () -> Unit,
    onSelectGift: (GiftItem) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepVelvet,
        title = { Text("Send Gift to $hostName", color = PearlWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Available Balance: ${formatNumber(coinBalance)} coins · Host earns 50% net", style = MaterialTheme.typography.bodySmall, color = ChampagneGold)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(250.dp)
                ) {
                    items(VeloraCatalog.defaultGifts, key = { it.id }) { gift ->
                        Surface(
                            onClick = { onSelectGift(gift) },
                            shape = RoundedCornerShape(16.dp),
                            color = VelvetSurface,
                            border = BorderStroke(1.dp, VelvetBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(gift.emoji, style = MaterialTheme.typography.headlineMedium)
                                Text(gift.name, style = MaterialTheme.typography.labelMedium, color = PearlWhite)
                                Text("${gift.coins} coins", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = MistLavender) }
        }
    )
}

@Composable
private fun ReportHostDialog(
    hostName: String,
    onDismiss: () -> Unit,
    onSubmit: (ReportCategory, String) -> Unit,
    onBlock: () -> Unit
) {
    var category by remember { mutableStateOf(ReportCategory.HARASSMENT) }
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepVelvet,
        title = { Text("Report or Block $hostName", color = PearlWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(ReportCategory.HARASSMENT, ReportCategory.SCAM, ReportCategory.FAKE_PROFILE, ReportCategory.UNDERAGE)) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.name.replace('_', ' '), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(400) },
                    label = { Text("Describe the issue") },
                    minLines = 2,
                    colors = veloraTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = onBlock) {
                    Icon(Icons.Filled.Block, contentDescription = null, tint = CrimsonAlert)
                    Spacer(Modifier.width(6.dp))
                    Text("Block $hostName immediately", color = CrimsonAlert)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(category, reason.ifBlank { "Safety report submitted" }) }) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RateHostDialog(
    hostName: String,
    onDismiss: () -> Unit,
    onSubmit: (Int, String) -> Unit
) {
    var stars by remember { mutableIntStateOf(5) }
    var feedback by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepVelvet,
        title = { Text("Rate $hostName", color = PearlWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    (1..5).forEach { idx ->
                        IconButton(onClick = { stars = idx }) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "$idx stars",
                                tint = if (idx <= stars) ChampagneGold else MutedPlum,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = feedback,
                    onValueChange = { feedback = it.take(300) },
                    label = { Text("Optional review") },
                    colors = veloraTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(stars, feedback.ifBlank { "Rated $stars stars" }) }) {
                Text("Submit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
