package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.flow.Flow

@Composable
fun MessagesInboxScreen(
    currentUserId: String,
    chats: List<ChatThread>,
    hosts: List<HostProfile>,
    activeChatId: String?,
    observeMessages: (String) -> Flow<List<ChatMessage>>,
    coinBalance: Long,
    onSelectChat: (String?) -> Unit,
    onStartChatWithHost: (HostProfile) -> Unit,
    onSendMessage: (ChatThread, String, MessageType, String?) -> Unit,
    onMarkMessagesRead: (String, List<ChatMessage>) -> Unit,
    onTypingChanged: (String, Boolean) -> Unit,
    onSendGift: (GiftItem, String, String, String) -> Unit,
    onStartCall: (HostProfile, CallType) -> Unit,
    onReportPeer: (String, String, ReportCategory, String) -> Unit,
    onBlockPeer: (String, String) -> Unit
) {
    val activeChat = chats.firstOrNull { it.id == activeChatId }

    if (activeChat != null) {
        BackHandler { onSelectChat(null) }
        val messages by remember(activeChat.id) { observeMessages(activeChat.id) }
            .collectAsStateWithLifecycle(initialValue = emptyList())
        val isPeerOne = activeChat.peerOneId == currentUserId
        val peerId = if (isPeerOne) activeChat.peerTwoId else activeChat.peerOneId
        val peerName = if (isPeerOne) activeChat.peerTwoName else activeChat.peerOneName
        val peerAvatarKey = if (isPeerOne) activeChat.peerTwoAvatarKey else "default"
        val matchingHost = hosts.firstOrNull { it.userId == peerId }
        val peerTyping = activeChat.typingUid.isNotBlank() && activeChat.typingUid == peerId

        LaunchedEffect(activeChat.id, messages.size) {
            if (messages.any { it.senderId != currentUserId && !it.readByPeer }) {
                onMarkMessagesRead(activeChat.id, messages)
            }
        }

        ChatConversationScreen(
            currentUserId = currentUserId,
            chatId = activeChat.id,
            peerName = peerName,
            peerAvatarKey = peerAvatarKey,
            peerOnline = matchingHost?.hostOnline ?: true,
            peerTyping = peerTyping,
            canCallPeer = matchingHost != null,
            messages = messages,
            coinBalance = coinBalance,
            onBack = { onSelectChat(null) },
            onTypingChanged = { typing -> onTypingChanged(activeChat.id, typing) },
            onSendText = { text -> onSendMessage(activeChat, text, MessageType.TEXT, null) },
            onSendSticker = { sticker -> onSendMessage(activeChat, sticker, MessageType.STICKER, null) },
            onAttachImage = { label -> onSendMessage(activeChat, "Shared photo · Moderation queued", MessageType.IMAGE, label) },
            onSendGift = { gift -> onSendGift(gift, peerId, peerName, activeChat.id) },
            onCall = { type ->
                if (matchingHost != null) onStartCall(matchingHost, type)
            },
            onReport = { cat, reason -> onReportPeer(peerId, peerName, cat, reason) },
            onBlock = {
                onBlockPeer(peerId, peerName)
                onSelectChat(null)
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text("Messages", style = MaterialTheme.typography.headlineLarge, color = PearlWhite)
        Text("Private real-time conversations", style = MaterialTheme.typography.bodyMedium, color = MistLavender)
        Spacer(Modifier.height(14.dp))

        if (hosts.isNotEmpty()) {
            Text("Quick Start", style = MaterialTheme.typography.labelMedium, color = MistLavender)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(hosts, key = { it.userId }) { host ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(68.dp)
                    ) {
                        Surface(
                            onClick = { onStartChatWithHost(host) },
                            shape = CircleShape,
                            color = VelvetSurface
                        ) {
                            VeloraAvatar(host.avatarKey, host.displayName, size = 58.dp, showLiveDot = true, isOnline = host.hostOnline)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(host.displayName.substringBefore(' '), style = MaterialTheme.typography.labelSmall, color = PearlWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (chats.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.ChatBubbleOutline,
                title = "No messages yet",
                subtitle = "Tap any verified host above to start a private conversation."
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(chats, key = { it.id }) { chat ->
                    val isPeerOne = chat.peerOneId == currentUserId
                    val peerName = if (isPeerOne) chat.peerTwoName else chat.peerOneName
                    val peerAvatar = if (isPeerOne) chat.peerTwoAvatarKey else "default"
                    Surface(
                        onClick = { onSelectChat(chat.id) },
                        shape = RoundedCornerShape(18.dp),
                        color = VelvetSurface,
                        border = BorderStroke(1.dp, VelvetBorder),
                        modifier = Modifier.fillMaxWidth().testTag("chat_row_${chat.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VeloraAvatar(peerAvatar, peerName, size = 52.dp, showLiveDot = true, isOnline = true)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(peerName, style = MaterialTheme.typography.titleMedium, color = PearlWhite)
                                    Text(formatTimestamp(chat.updatedAt).substringBefore(" ·"), style = MaterialTheme.typography.labelSmall, color = MutedPlum)
                                }
                                Text(
                                    text = chat.lastMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MistLavender,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatConversationScreen(
    currentUserId: String,
    chatId: String,
    peerName: String,
    peerAvatarKey: String,
    peerOnline: Boolean,
    peerTyping: Boolean,
    canCallPeer: Boolean,
    messages: List<ChatMessage>,
    coinBalance: Long,
    onBack: () -> Unit,
    onTypingChanged: (Boolean) -> Unit,
    onSendText: (String) -> Unit,
    onSendSticker: (String) -> Unit,
    onAttachImage: (String) -> Unit,
    onSendGift: (GiftItem) -> Unit,
    onCall: (CallType) -> Unit,
    onReport: (ReportCategory, String) -> Unit,
    onBlock: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    var showStickers by remember { mutableStateOf(false) }
    var showGifts by remember { mutableStateOf(false) }
    var showPeerMenu by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(chatId, draft.isNotBlank()) {
        onTypingChanged(draft.isNotBlank())
    }
    DisposableEffect(chatId) {
        onDispose { onTypingChanged(false) }
    }

    // Zero-permission Android Photo Picker (Google Play compliant!)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAttachImage("photo_${System.currentTimeMillis() % 10000}.jpg")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
    ) {
        // Header
        Surface(color = DeepVelvet, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PearlWhite)
                }
                VeloraAvatar(peerAvatarKey, peerName, size = 40.dp, showLiveDot = true, isOnline = peerOnline)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(peerName, style = MaterialTheme.typography.titleMedium, color = PearlWhite, maxLines = 1)
                    Text(
                        text = when {
                            peerTyping -> "Typing..."
                            peerOnline -> "Online now"
                            else -> "Replies quickly"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (peerTyping || peerOnline) EmeraldLive else MistLavender
                    )
                }
                if (canCallPeer) {
                    IconButton(onClick = { onCall(CallType.AUDIO) }, modifier = Modifier.testTag("chat_audio_call_btn")) {
                        Icon(Icons.Filled.Call, contentDescription = "Audio Call", tint = SkyInfo)
                    }
                    IconButton(onClick = { onCall(CallType.VIDEO) }, modifier = Modifier.testTag("chat_video_call_btn")) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Video Call", tint = AuroraPink)
                    }
                }
                Box {
                    IconButton(onClick = { showPeerMenu = true }, modifier = Modifier.testTag("chat_more_btn")) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = MistLavender)
                    }
                    DropdownMenu(expanded = showPeerMenu, onDismissRequest = { showPeerMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Report $peerName") },
                            onClick = {
                                showPeerMenu = false
                                showReportDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Block $peerName", color = CrimsonAlert) },
                            onClick = {
                                showPeerMenu = false
                                onBlock()
                            }
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val isMine = msg.senderId == currentUserId
                val isGift = msg.type == MessageType.GIFT.name
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isMine) 18.dp else 4.dp,
                            bottomEnd = if (isMine) 4.dp else 18.dp
                        ),
                        color = when {
                            isGift -> ChampagneGoldDark
                            isMine -> RoyalViolet
                            else -> VelvetSurface
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                isGift -> ChampagneGold
                                isMine -> ElectricViolet
                                else -> VelvetBorder
                            }
                        ),
                        modifier = Modifier.widthIn(max = 280.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (msg.type == MessageType.IMAGE.name) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.Image, contentDescription = null, tint = SkyInfo, modifier = Modifier.size(16.dp))
                                    Text(msg.mediaLabel.ifBlank { "Image attached" }, style = MaterialTheme.typography.labelSmall, color = SkyInfo)
                                }
                            }
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isGift) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isGift) ChampagneGold else PearlWhite
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(formatTimestamp(msg.createdAt).substringAfter(" · "), style = MaterialTheme.typography.labelSmall, color = MistLavender.copy(alpha = 0.75f))
                                if (isMine) {
                                    Icon(
                                        imageVector = Icons.Filled.DoneAll,
                                        contentDescription = "Read status",
                                        tint = if (msg.readByPeer) SkyInfo else MistLavender,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showStickers) {
            LazyRow(
                modifier = Modifier.fillMaxWidth().background(DeepVelvet).padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(VeloraCatalog.stickerPack) { sticker ->
                    AssistChip(
                        onClick = {
                            onSendSticker(sticker)
                            showStickers = false
                        },
                        label = { Text(sticker) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        // Composer Bar
        Surface(color = DeepVelvet, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showStickers = !showStickers }, modifier = Modifier.testTag("chat_sticker_btn")) {
                    Icon(Icons.Filled.EmojiEmotions, contentDescription = "Stickers", tint = MistLavender)
                }
                IconButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.testTag("chat_photo_btn")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = "Attach photo", tint = SkyInfo)
                }
                IconButton(onClick = { showGifts = true }, modifier = Modifier.testTag("chat_gift_btn")) {
                    Icon(Icons.Filled.CardGiftcard, contentDescription = "Send gift", tint = ChampagneGold)
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(1000) },
                    placeholder = { Text("Message...", maxLines = 1) },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = veloraTextFieldColors(),
                    modifier = Modifier.weight(1f).testTag("chat_message_input")
                )
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onSendText(draft)
                            draft = ""
                        }
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(AuroraPink)
                        .testTag("chat_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = ObsidianNight)
                }
            }
        }
    }

    if (showGifts) {
        GiftPickerDialog(
            hostName = peerName,
            coinBalance = coinBalance,
            onDismiss = { showGifts = false },
            onSelectGift = {
                showGifts = false
                onSendGift(it)
            }
        )
    }

    if (showReportDialog) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = DeepVelvet,
            title = { Text("Report $peerName", color = PearlWhite) },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(400) },
                    label = { Text("Describe the safety issue") },
                    minLines = 2,
                    colors = veloraTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    showReportDialog = false
                    onReport(ReportCategory.HARASSMENT, reason.ifBlank { "Reported from chat" })
                }) { Text("Submit") }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            }
        )
    }
}
