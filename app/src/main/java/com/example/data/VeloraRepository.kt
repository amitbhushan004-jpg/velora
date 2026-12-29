package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class VeloraRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before continuing.")

    private fun sanitizeMap(raw: Map<String, Any?>): Map<String, Any> {
        val out = mutableMapOf<String, Any>()
        for ((k, v) in raw) {
            if (v != null) out[k] = v
        }
        return out
    }

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: (error as? Exception)
            if (root != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(root, op, path)
            }
            throw error
        }

    // --- USER ACCOUNT ---
    fun observeUserAccount(uid: String): Flow<UserAccount?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snap -> if (snap.exists()) snap.toObject(UserAccount::class.java, estimate) else null }
            .logFirestoreErrors(OperationType.GET, "users/$uid", uid)

    fun observeAllUsersAdmin(uid: String): Flow<List<UserAccount>> =
        db.collection("users")
            .snapshots()
            .map { snap -> snap.toObjects(UserAccount::class.java, estimate) }
            .logFirestoreErrors(OperationType.LIST, "users", uid)

    suspend fun completeOnboarding(
        displayName: String,
        email: String,
        phone: String,
        role: UserRole,
        gender: String,
        dobIso: String,
        bio: String,
        languages: List<String>,
        interests: List<String>,
        city: String
    ): Result<Unit> = runSafe(OperationType.CREATE, "users/${auth.currentUser?.uid ?: "anon"}") {
        val uid = requireUid()
        val cleanName = displayName.trim().take(60).ifBlank { "Velora Member" }
        val cleanBio = bio.trim().take(400)
        val initialCoins = if (role == UserRole.MEMBER) 200L else 0L // Welcome starter coins for sandbox trial
        val userPayload = sanitizeMap(
            mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "email" to email.trim().take(120),
                "phone" to phone.trim().take(20),
                "role" to role.name,
                "gender" to gender,
                "dobIso" to dobIso.trim().take(16),
                "ageVerified" to true,
                "bio" to cleanBio,
                "avatarKey" to if (role == UserRole.HOST) "ananya" else "default",
                "coinBalance" to initialCoins,
                "earningsBalance" to 0L,
                "pendingEarnings" to 0L,
                "lifetimeEarnings" to 0L,
                "audioMinutes" to 0L,
                "videoMinutes" to 0L,
                "giftsReceivedCount" to 0L,
                "hostOnline" to false,
                "kycStatus" to if (role == UserRole.HOST) KycStatus.PENDING.name else KycStatus.NONE.name,
                "accountBlocked" to false,
                "audioRatePerMin" to 20L,
                "videoRatePerMin" to 50L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        db.collection("users").document(uid).set(userPayload).await()

        if (role == UserRole.HOST) {
            val hostPayload = sanitizeMap(
                mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "tagline" to "New verified creator on Velora",
                    "bio" to cleanBio.ifBlank { "Warm conversations and live calls." },
                    "city" to city.trim().take(60).ifBlank { "India" },
                    "avatarKey" to "ananya",
                    "languages" to languages.take(10).ifEmpty { listOf("English", "Hindi") },
                    "interests" to interests.take(12).ifEmpty { listOf("Music", "Travel") },
                    "introVideoLabel" to "Intro clip pending",
                    "hostOnline" to false,
                    "verifiedHost" to false,
                    "kycStatus" to KycStatus.PENDING.name,
                    "rating" to 5.0,
                    "reviewCount" to 0L,
                    "audioRatePerMin" to 20L,
                    "videoRatePerMin" to 50L,
                    "responseMins" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("hosts").document(uid).set(hostPayload).await()
        }

        // Welcome notification
        createNotificationInternal(
            uid = uid,
            title = if (role == UserRole.HOST) "Host Application Received" else "Welcome to Velora",
            body = if (role == UserRole.HOST) {
                "Your 18+ age check passed. Submit your ID document in Profile for admin verification."
            } else {
                "Age verified! Enjoy 200 starter sandbox coins to explore chat, gifts & live calls."
            },
            category = if (role == UserRole.HOST) "SAFETY" else "WALLET"
        )
    }

    suspend fun updateProfile(
        displayName: String,
        bio: String,
        phone: String,
        upiId: String,
        audioRatePerMin: Long,
        videoRatePerMin: Long,
        isHost: Boolean
    ): Result<Unit> = runSafe(OperationType.UPDATE, "users/${auth.currentUser?.uid ?: "anon"}") {
        val uid = requireUid()
        val safeName = displayName.trim().take(60).ifBlank { error("Display name cannot be empty") }
        val safeAudio = audioRatePerMin.coerceIn(1L, 5000L)
        val safeVideo = videoRatePerMin.coerceIn(1L, 10000L)
        db.collection("users").document(uid).update(
            sanitizeMap(
                mapOf(
                    "displayName" to safeName,
                    "bio" to bio.trim().take(400),
                    "phone" to phone.trim().take(20),
                    "upiId" to upiId.trim().take(100),
                    "audioRatePerMin" to safeAudio,
                    "videoRatePerMin" to safeVideo,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        ).await()
        if (isHost) {
            val hostRef = db.collection("hosts").document(uid)
            val snap = hostRef.get().await()
            if (snap.exists()) {
                hostRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "bio" to bio.trim().take(400),
                        "audioRatePerMin" to safeAudio,
                        "videoRatePerMin" to safeVideo,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun toggleHostOnline(online: Boolean): Result<Unit> =
        runSafe(OperationType.UPDATE, "users/${auth.currentUser?.uid ?: "anon"}") {
            val uid = requireUid()
            db.collection("users").document(uid).update(
                mapOf("hostOnline" to online, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            val hostRef = db.collection("hosts").document(uid)
            if (hostRef.get().await().exists()) {
                hostRef.update(
                    mapOf("hostOnline" to online, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
        }

    suspend fun submitHostKyc(docLabel: String, introVideoLabel: String): Result<Unit> =
        runSafe(OperationType.UPDATE, "users/${auth.currentUser?.uid ?: "anon"}") {
            val uid = requireUid()
            val safeDoc = docLabel.trim().take(120).ifBlank { "govt_id_selected.jpg" }
            db.collection("users").document(uid).update(
                mapOf(
                    "kycStatus" to KycStatus.PENDING.name,
                    "kycDocName" to safeDoc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val hostRef = db.collection("hosts").document(uid)
            if (hostRef.get().await().exists()) {
                hostRef.update(
                    mapOf(
                        "introVideoLabel" to introVideoLabel.trim().take(120).ifBlank { "Intro Clip Ready" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

    suspend fun completeAiHostVerification(
        auditDocLabel: String,
        introSummary: String
    ): Result<Unit> = runSafe(OperationType.UPDATE, "users/${auth.currentUser?.uid ?: "anon"}") {
        val uid = requireUid()
        val safeAudit = auditDocLabel.trim().take(120)
        // Update users/{uid} first so subsequent hosts/{uid} rule sees kycStatus == 'VERIFIED'.
        db.collection("users").document(uid).update(
            mapOf(
                "kycStatus" to KycStatus.VERIFIED.name,
                "kycDocName" to safeAudit,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val hostRef = db.collection("hosts").document(uid)
        val hostSnap = hostRef.get().await()
        if (hostSnap.exists()) {
            hostRef.update(
                mapOf(
                    "verifiedHost" to true,
                    "kycStatus" to KycStatus.VERIFIED.name,
                    "introVideoLabel" to introSummary.trim().take(120).ifBlank { "AI Voice & Camera Verified" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        createNotificationInternal(
            uid = uid,
            title = "AI Host Verification Passed",
            body = "Your camera, microphone, and voice checks passed. You can now go LIVE to receive calls!",
            category = "SAFETY"
        )
    }

    suspend fun deleteAccountData(): Result<Unit> =
        runSafe(OperationType.DELETE, "users/${auth.currentUser?.uid ?: "anon"}") {
            val uid = requireUid()
            val hostRef = db.collection("hosts").document(uid)
            if (hostRef.get().await().exists()) {
                hostRef.delete().await()
            }
            db.collection("users").document(uid).delete().await()
        }

    // --- HOST DIRECTORY ---
    fun observeVerifiedHosts(uid: String): Flow<List<HostProfile>> =
        db.collection("hosts")
            .whereEqualTo("verifiedHost", true)
            .snapshots()
            .map { snap -> snap.toObjects(HostProfile::class.java, estimate) }
            .logFirestoreErrors(OperationType.LIST, "hosts", uid)

    fun observeAllHostsAdmin(uid: String): Flow<List<HostProfile>> =
        db.collection("hosts")
            .snapshots()
            .map { snap -> snap.toObjects(HostProfile::class.java, estimate) }
            .logFirestoreErrors(OperationType.LIST, "hosts", uid)

    // --- CHATS & MESSAGES ---
    fun observeChats(uid: String): Flow<List<ChatThread>> =
        db.collection("chats")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatThread::class.java, estimate)
                    .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "chats", uid)

    fun observeMessages(uid: String, chatId: String): Flow<List<ChatMessage>> =
        db.collection("chats").document(chatId).collection("messages")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, estimate)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "chats/$chatId/messages", uid)

    private fun deterministicChatId(uidA: String, uidB: String): String {
        val sorted = listOf(uidA, uidB).sorted()
        val clean = "${sorted[0]}_${sorted[1]}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return "chat_${clean.take(110)}"
    }

    suspend fun openOrCreateChat(
        currentName: String,
        host: HostProfile
    ): Result<String> = runSafe(OperationType.CREATE, "chats") {
        val uid = requireUid()
        require(host.userId != uid) { "You cannot start a chat with yourself." }
        val chatId = deterministicChatId(uid, host.userId)
        val ref = db.collection("chats").document(chatId)
        if (!ref.get().await().exists()) {
            ref.set(
                sanitizeMap(
                    mapOf(
                        "memberUids" to listOf(uid, host.userId),
                        "peerOneId" to uid,
                        "peerOneName" to currentName.trim().take(60).ifBlank { "Member" },
                        "peerTwoId" to host.userId,
                        "peerTwoName" to host.displayName.trim().take(60),
                        "peerTwoAvatarKey" to host.avatarKey,
                        "lastMessage" to "Say hello to ${host.displayName}!",
                        "lastSenderId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
        }
        chatId
    }

    suspend fun sendMessage(
        chatId: String,
        memberUids: List<String>,
        text: String,
        type: MessageType = MessageType.TEXT,
        gift: GiftItem? = null,
        mediaLabel: String? = null
    ): Result<Unit> = runSafe(OperationType.CREATE, "chats/$chatId/messages") {
        val uid = requireUid()
        val cleanText = text.trim().take(1000)
        require(cleanText.isNotEmpty()) { "Message cannot be empty" }
        require(memberUids.size == 2 && uid in memberUids && memberUids[0] != memberUids[1]) {
            "Invalid chat participants."
        }
        val msgRef = db.collection("chats").document(chatId).collection("messages").document()
        msgRef.set(
            sanitizeMap(
                mapOf(
                    "memberUids" to memberUids,
                    "senderId" to uid,
                    "type" to type.name,
                    "text" to cleanText,
                    "giftName" to gift?.name,
                    "giftCoins" to gift?.coins,
                    "mediaLabel" to mediaLabel?.take(120),
                    "readByPeer" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        ).await()
        db.collection("chats").document(chatId).update(
            mapOf(
                "lastMessage" to cleanText.take(300),
                "lastSenderId" to uid,
                "typingUid" to "",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun markMessagesRead(chatId: String, unreadMessages: List<ChatMessage>): Result<Unit> =
        runSafe(OperationType.UPDATE, "chats/$chatId/messages") {
            val uid = requireUid()
            val toMark = unreadMessages.filter { it.id.isNotBlank() && it.senderId != uid && !it.readByPeer }
            if (toMark.isEmpty()) return@runSafe
            val batch = db.batch()
            toMark.take(50).forEach { msg ->
                val ref = db.collection("chats").document(chatId).collection("messages").document(msg.id)
                batch.update(ref, mapOf("readByPeer" to true))
            }
            batch.commit().await()
        }

    suspend fun setTypingStatus(chatId: String, isTyping: Boolean): Result<Unit> =
        runSafe(OperationType.UPDATE, "chats/$chatId") {
            val uid = requireUid()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "typingUid" to if (isTyping) uid else "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    // --- CALLS ---
    fun observeCalls(uid: String): Flow<List<CallSession>> =
        db.collection("calls")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(CallSession::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "calls", uid)

    fun observeAllCallsAdmin(uid: String): Flow<List<CallSession>> =
        db.collection("calls")
            .snapshots()
            .map { snap ->
                snap.toObjects(CallSession::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "calls", uid)

    suspend fun startCall(
        callerName: String,
        host: HostProfile,
        callType: CallType,
        ratePerMin: Long
    ): Result<CallSession> = runSafe(OperationType.CREATE, "calls") {
        val uid = requireUid()
        require(host.userId != uid) { "You cannot call yourself." }
        val callRef = db.collection("calls").document()
        val payload = sanitizeMap(
            mapOf(
                "memberUids" to listOf(uid, host.userId),
                "callerId" to uid,
                "hostId" to host.userId,
                "callerName" to callerName.trim().take(60).ifBlank { "Member" },
                "hostName" to host.displayName.trim().take(60),
                "hostAvatarKey" to host.avatarKey,
                "callType" to callType.name,
                "status" to CallStatus.RINGING.name,
                "ratePerMin" to ratePerMin.coerceAtLeast(1L),
                "durationSeconds" to 0L,
                "grossCoins" to 0L,
                "deductionCoins" to 0L,
                "eligibleNetCoins" to 0L,
                "hostShareCoins" to 0L,
                "platformShareCoins" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        callRef.set(payload).await()
        CallSession(
            id = callRef.id,
            memberUids = listOf(uid, host.userId),
            callerId = uid,
            hostId = host.userId,
            callerName = callerName,
            hostName = host.displayName,
            hostAvatarKey = host.avatarKey,
            callType = callType.name,
            status = CallStatus.RINGING.name,
            ratePerMin = ratePerMin
        )
    }

    suspend fun updateCallStatus(callId: String, status: CallStatus, reason: String = ""): Result<Unit> =
        runSafe(OperationType.UPDATE, "calls/$callId") {
            requireUid()
            db.collection("calls").document(callId).update(
                sanitizeMap(
                    mapOf(
                        "status" to status.name,
                        "endedReason" to reason.take(120).ifBlank { null },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
        }

    suspend fun settleEndedCall(
        call: CallSession,
        durationSeconds: Long,
        currentBalance: Long,
        config: PlatformConfig,
        endedReason: String
    ): Result<RevenueSplit> = runSafe(OperationType.UPDATE, "calls/${call.id}") {
        val uid = requireUid()
        val billableMinutes = ((durationSeconds + 59L) / 60L).coerceAtLeast(if (durationSeconds >= 5L) 1L else 0L)
        val rawCharge = billableMinutes * call.ratePerMin
        val actualCharge = rawCharge.coerceAtMost(currentBalance.coerceAtLeast(0L))
        val split = calculateRevenueSplit(actualCharge, config.deductionPct, config.hostSharePct)

        val batch = db.batch()
        batch.update(
            db.collection("calls").document(call.id),
            mapOf(
                "status" to CallStatus.ENDED.name,
                "durationSeconds" to durationSeconds.coerceAtLeast(0L),
                "grossCoins" to split.grossCoins,
                "deductionCoins" to split.deductionCoins,
                "eligibleNetCoins" to split.eligibleNetCoins,
                "hostShareCoins" to split.hostShareCoins,
                "platformShareCoins" to split.platformShareCoins,
                "endedReason" to endedReason.take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        if (actualCharge > 0L) {
            val newBal = (currentBalance - actualCharge).coerceAtLeast(0L)
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coinBalance" to newBal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val txRef = db.collection("transactions").document()
            batch.set(
                txRef,
                sanitizeMap(
                    mapOf(
                        "memberUids" to listOf(uid, call.hostId),
                        "userId" to uid,
                        "counterpartyId" to call.hostId,
                        "counterpartyName" to call.hostName,
                        "txType" to if (call.typeEnum() == CallType.VIDEO) TxType.VIDEO_CALL.name else TxType.AUDIO_CALL.name,
                        "title" to "${if (call.typeEnum() == CallType.VIDEO) "Video" else "Audio"} Call · ${call.hostName}",
                        "grossCoins" to split.grossCoins,
                        "deductionCoins" to split.deductionCoins,
                        "eligibleNetCoins" to split.eligibleNetCoins,
                        "hostShareCoins" to split.hostShareCoins,
                        "platformShareCoins" to split.platformShareCoins,
                        "status" to TxStatus.COMPLETED.name,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
        }
        batch.commit().await()
        split
    }

    // --- WALLET, GIFTS & TRANSACTIONS ---
    fun observeTransactions(uid: String): Flow<List<LedgerTransaction>> =
        db.collection("transactions")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(LedgerTransaction::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "transactions", uid)

    fun observeAllTransactionsAdmin(uid: String): Flow<List<LedgerTransaction>> =
        db.collection("transactions")
            .snapshots()
            .map { snap ->
                snap.toObjects(LedgerTransaction::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "transactions", uid)

    suspend fun sendGift(
        gift: GiftItem,
        hostId: String,
        hostName: String,
        currentBalance: Long,
        config: PlatformConfig,
        chatId: String? = null
    ): Result<RevenueSplit> = runSafe(OperationType.CREATE, "transactions") {
        val uid = requireUid()
        require(currentBalance >= gift.coins) { "Insufficient coins. Recharge to send ${gift.name}." }
        require(hostId != uid) { "You cannot send a gift to yourself." }
        val split = calculateRevenueSplit(gift.coins, config.deductionPct, config.hostSharePct)
        val newBalance = (currentBalance - gift.coins).coerceAtLeast(0L)

        val batch = db.batch()
        batch.update(
            db.collection("users").document(uid),
            mapOf("coinBalance" to newBalance, "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.set(
            db.collection("transactions").document(),
            sanitizeMap(
                mapOf(
                    "memberUids" to listOf(uid, hostId),
                    "userId" to uid,
                    "counterpartyId" to hostId,
                    "counterpartyName" to hostName,
                    "txType" to TxType.GIFT.name,
                    "title" to "${gift.emoji} ${gift.name} to $hostName",
                    "grossCoins" to split.grossCoins,
                    "deductionCoins" to split.deductionCoins,
                    "eligibleNetCoins" to split.eligibleNetCoins,
                    "hostShareCoins" to split.hostShareCoins,
                    "platformShareCoins" to split.platformShareCoins,
                    "status" to TxStatus.COMPLETED.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        )
        batch.commit().await()

        if (!chatId.isNullOrBlank()) {
            sendMessage(
                chatId = chatId,
                memberUids = listOf(uid, hostId),
                text = "Sent ${gift.emoji} ${gift.name} (${gift.coins} coins)",
                type = MessageType.GIFT,
                gift = gift
            )
        }
        split
    }

    /** Creates a recharge order in Sandbox Verification Mode (production credits via server webhook). */
    suspend fun createRechargeOrder(
        pkg: CoinPackage,
        paymentMethod: String,
        currentBalance: Long,
        applySandboxCredit: Boolean
    ): Result<String> = runSafe(OperationType.CREATE, "transactions") {
        val uid = requireUid()
        val refId = "RZP_SBX_${UUID.randomUUID().toString().take(8).uppercase()}"
        val totalCoins = pkg.coins + pkg.bonusCoins
        val status = if (applySandboxCredit) TxStatus.COMPLETED else TxStatus.PENDING_VERIFICATION

        val batch = db.batch()
        batch.set(
            db.collection("transactions").document(),
            sanitizeMap(
                mapOf(
                    "memberUids" to listOf(uid),
                    "userId" to uid,
                    "txType" to TxType.RECHARGE.name,
                    "title" to "${pkg.name} (+$totalCoins coins)",
                    "grossCoins" to totalCoins,
                    "deductionCoins" to 0L,
                    "eligibleNetCoins" to totalCoins,
                    "hostShareCoins" to 0L,
                    "platformShareCoins" to 0L,
                    "amountInr" to pkg.priceInr,
                    "paymentMethod" to paymentMethod.take(40),
                    "paymentRef" to refId,
                    "status" to status.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        )

        if (applySandboxCredit) {
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coinBalance" to (currentBalance + totalCoins),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()

        if (applySandboxCredit) {
            createNotificationInternal(
                uid = uid,
                title = "Recharge Successful (Sandbox)",
                body = "+$totalCoins coins credited via $paymentMethod · Ref $refId",
                category = "WALLET"
            )
        }
        refId
    }

    /**
     * Records a real Razorpay payment reference as PENDING_VERIFICATION when
     * the verification backend URL is not yet deployed; server webhook credits coins.
     */
    suspend fun recordPendingRazorpayOrder(
        pkg: CoinPackage,
        paymentMethod: String,
        paymentId: String,
        orderId: String?
    ): Result<String> = runSafe(OperationType.CREATE, "transactions") {
        val uid = requireUid()
        val totalCoins = pkg.coins + pkg.bonusCoins
        val safeRef = paymentId.ifBlank { orderId.orEmpty() }
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .take(80)
            .ifBlank { "RZP_${UUID.randomUUID().toString().take(8).uppercase()}" }

        db.collection("transactions").document("rzp_pending_$safeRef").set(
            sanitizeMap(
                mapOf(
                    "memberUids" to listOf(uid),
                    "userId" to uid,
                    "txType" to TxType.RECHARGE.name,
                    "title" to "${pkg.name} (+$totalCoins coins)",
                    "grossCoins" to totalCoins,
                    "deductionCoins" to 0L,
                    "eligibleNetCoins" to totalCoins,
                    "hostShareCoins" to 0L,
                    "platformShareCoins" to 0L,
                    "amountInr" to pkg.priceInr,
                    "paymentMethod" to paymentMethod.take(40),
                    "paymentRef" to safeRef,
                    "status" to TxStatus.PENDING_VERIFICATION.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        ).await()

        createNotificationInternal(
            uid = uid,
            title = "Payment Awaiting Verification",
            body = "Ref $safeRef received. Coins credit once Razorpay webhook confirms capture.",
            category = "WALLET"
        )
        safeRef
    }

    // --- WITHDRAWALS ---
    fun observeWithdrawals(uid: String): Flow<List<WithdrawalRequest>> =
        db.collection("withdrawals")
            .whereEqualTo("hostId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(WithdrawalRequest::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "withdrawals", uid)

    fun observeAllWithdrawalsAdmin(uid: String): Flow<List<WithdrawalRequest>> =
        db.collection("withdrawals")
            .snapshots()
            .map { snap ->
                snap.toObjects(WithdrawalRequest::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "withdrawals", uid)

    suspend fun requestWithdrawal(
        hostName: String,
        amountCoins: Long,
        availableCoins: Long,
        coinToInrRate: Double,
        payoutMethod: PayoutMethod,
        upiId: String,
        bankAccountLast4: String,
        ifscCode: String,
        minWithdrawalCoins: Long
    ): Result<Unit> = runSafe(OperationType.CREATE, "withdrawals") {
        val uid = requireUid()
        require(amountCoins >= minWithdrawalCoins) { "Minimum withdrawal is $minWithdrawalCoins coins." }
        require(amountCoins <= availableCoins) { "Amount exceeds your available balance." }
        val amountInr = amountCoins * coinToInrRate
        val batch = db.batch()
        batch.set(
            db.collection("withdrawals").document(),
            sanitizeMap(
                mapOf(
                    "hostId" to uid,
                    "hostName" to hostName.trim().take(60),
                    "amountCoins" to amountCoins,
                    "amountInr" to amountInr,
                    "payoutMethod" to payoutMethod.name,
                    "upiId" to if (payoutMethod == PayoutMethod.UPI) upiId.trim().take(100) else null,
                    "bankAccountMasked" to if (payoutMethod == PayoutMethod.BANK) "••••${bankAccountLast4.takeLast(4)}" else null,
                    "ifscCode" to if (payoutMethod == PayoutMethod.BANK) ifscCode.trim().uppercase().take(20) else null,
                    "status" to WithdrawalStatus.PENDING.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )
        batch.update(
            db.collection("users").document(uid),
            mapOf(
                "earningsBalance" to (availableCoins - amountCoins).coerceAtLeast(0L),
                "pendingEarnings" to FieldValue.increment(amountCoins),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        createNotificationInternal(
            uid = uid,
            title = "Withdrawal Requested",
            body = "$amountCoins coins (₹${String.format("%.0f", amountInr)}) queued for admin approval.",
            category = "WITHDRAWAL"
        )
    }

    // --- REPORTS & RATINGS ---
    suspend fun submitReportOrRating(
        targetId: String,
        targetName: String,
        category: ReportCategory,
        reason: String,
        rating: Long = 0L
    ): Result<Unit> = runSafe(OperationType.CREATE, "reports") {
        val uid = requireUid()
        val cleanReason = reason.trim().take(500).ifBlank { "Submitted via Velora app" }
        db.collection("reports").document().set(
            sanitizeMap(
                mapOf(
                    "reporterId" to uid,
                    "targetId" to targetId.take(128),
                    "targetName" to targetName.trim().take(60),
                    "category" to category.name,
                    "reason" to cleanReason,
                    "rating" to rating.coerceIn(0L, 5L),
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        ).await()
    }

    fun observeAllReportsAdmin(uid: String): Flow<List<SafetyReport>> =
        db.collection("reports")
            .snapshots()
            .map { snap ->
                snap.toObjects(SafetyReport::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "reports", uid)

    // --- CONFIG, PACKAGES & NOTIFICATIONS ---
    fun observePlatformConfig(uid: String): Flow<PlatformConfig> =
        db.collection("platform_config").document("default")
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(PlatformConfig::class.java, estimate) ?: PlatformConfig()
                else PlatformConfig()
            }
            .logFirestoreErrors(OperationType.GET, "platform_config/default", uid)

    fun observeCoinPackages(uid: String): Flow<List<CoinPackage>> =
        db.collection("coin_packages")
            .snapshots()
            .map { snap ->
                val list = snap.toObjects(CoinPackage::class.java, estimate)
                if (list.isEmpty()) VeloraCatalog.defaultPackages else list.sortedBy { it.sortOrder }
            }
            .logFirestoreErrors(OperationType.LIST, "coin_packages", uid)

    fun observeNotifications(uid: String): Flow<List<AppNotification>> =
        db.collection("notifications")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "notifications", uid)

    suspend fun markNotificationRead(id: String): Result<Unit> =
        runSafe(OperationType.UPDATE, "notifications/$id") {
            requireUid()
            db.collection("notifications").document(id).update(mapOf("read" to true)).await()
        }

    // --- ADMIN ACTIONS ---
    suspend fun adminApproveHost(hostId: String, approve: Boolean): Result<Unit> =
        runSafe(OperationType.UPDATE, "hosts/$hostId") {
            requireUid()
            val status = if (approve) KycStatus.VERIFIED.name else KycStatus.REJECTED.name
            val userRef = db.collection("users").document(hostId)
            val userExists = userRef.get().await().exists()
            val batch = db.batch()
            batch.update(
                db.collection("hosts").document(hostId),
                mapOf(
                    "verifiedHost" to approve,
                    "kycStatus" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (userExists) {
                batch.update(
                    userRef,
                    mapOf("kycStatus" to status, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            if (userExists) {
                createNotificationInternal(
                    uid = hostId,
                    title = if (approve) "Host Verification Approved" else "Host Verification Rejected",
                    body = if (approve) {
                        "Your KYC is verified! Toggle Live in Host Studio to start receiving calls."
                    } else {
                        "Your verification submission needs attention. Please resubmit a clear ID document in Profile."
                    },
                    category = "SAFETY"
                )
            }
        }

    suspend fun adminBlockUser(targetUserId: String, blocked: Boolean): Result<Unit> =
        runSafe(OperationType.UPDATE, "users/$targetUserId") {
            requireUid()
            db.collection("users").document(targetUserId).update(
                mapOf("accountBlocked" to blocked, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    suspend fun adminProcessWithdrawal(
        withdrawal: WithdrawalRequest,
        newStatus: WithdrawalStatus,
        referenceNumber: String,
        note: String
    ): Result<Unit> = runSafe(OperationType.UPDATE, "withdrawals/${withdrawal.id}") {
        requireUid()
        val hostUserRef = db.collection("users").document(withdrawal.hostId)
        val hostUserSnap = hostUserRef.get().await()
        val batch = db.batch()
        batch.update(
            db.collection("withdrawals").document(withdrawal.id),
            sanitizeMap(
                mapOf(
                    "status" to newStatus.name,
                    "referenceNumber" to referenceNumber.trim().take(80).ifBlank { null },
                    "adminNote" to note.trim().take(240).ifBlank { null },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )
        // Reconcile pending escrow atomically on terminal outcomes
        val wasPending = withdrawal.status == WithdrawalStatus.PENDING.name ||
            withdrawal.status == WithdrawalStatus.APPROVED.name ||
            withdrawal.status == WithdrawalStatus.PROCESSING.name
        if (wasPending && hostUserSnap.exists()) {
            val currentPending = hostUserSnap.getLong("pendingEarnings") ?: 0L
            val currentEarnings = hostUserSnap.getLong("earningsBalance") ?: 0L
            when (newStatus) {
                WithdrawalStatus.COMPLETED -> {
                    batch.update(
                        hostUserRef,
                        mapOf(
                            "pendingEarnings" to (currentPending - withdrawal.amountCoins).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                WithdrawalStatus.REJECTED -> {
                    batch.update(
                        hostUserRef,
                        mapOf(
                            "pendingEarnings" to (currentPending - withdrawal.amountCoins).coerceAtLeast(0L),
                            "earningsBalance" to (currentEarnings + withdrawal.amountCoins),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                else -> {}
            }
        }
        batch.commit().await()
        if (hostUserSnap.exists()) {
            createNotificationInternal(
                uid = withdrawal.hostId,
                title = "Withdrawal ${newStatus.name.lowercase().replaceFirstChar { it.uppercase() }}",
                body = if (newStatus == WithdrawalStatus.COMPLETED) {
                    "${withdrawal.amountCoins} coins paid · Ref ${referenceNumber.ifBlank { "Processed" }}"
                } else {
                    "${withdrawal.amountCoins} coins refunded to your available earnings balance."
                },
                category = "WITHDRAWAL"
            )
        }
    }

    suspend fun adminSaveCoinPackage(pkg: CoinPackage): Result<Unit> =
        runSafe(OperationType.WRITE, "coin_packages/${pkg.id}") {
            requireUid()
            val safeId = pkg.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank {
                "pkg_${UUID.randomUUID().toString().take(8)}"
            }
            db.collection("coin_packages").document(safeId).set(
                mapOf(
                    "name" to pkg.name.trim().take(60).ifBlank { "Coin Pack" },
                    "coins" to pkg.coins.coerceIn(10L, 1_000_000L),
                    "bonusCoins" to pkg.bonusCoins.coerceIn(0L, 500_000L),
                    "priceInr" to pkg.priceInr.coerceAtLeast(1.0),
                    "discountPct" to pkg.discountPct.coerceIn(0L, 90L),
                    "popular" to pkg.popular,
                    "sortOrder" to pkg.sortOrder.coerceAtLeast(0L),
                    "active" to pkg.active
                )
            ).await()
        }

    suspend fun adminToggleCoinPackage(pkgId: String, active: Boolean): Result<Unit> =
        runSafe(OperationType.UPDATE, "coin_packages/$pkgId") {
            requireUid()
            db.collection("coin_packages").document(pkgId).update(mapOf("active" to active)).await()
        }

    suspend fun adminResolveReport(reportId: String, status: String): Result<Unit> =
        runSafe(OperationType.UPDATE, "reports/$reportId") {
            requireUid()
            db.collection("reports").document(reportId).update(
                mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    suspend fun adminSaveConfig(config: PlatformConfig): Result<Unit> =
        runSafe(OperationType.WRITE, "platform_config/default") {
            requireUid()
            db.collection("platform_config").document("default").set(
                sanitizeMap(
                    mapOf(
                        "audioRatePerMin" to config.audioRatePerMin.coerceIn(1L, 5000L),
                        "videoRatePerMin" to config.videoRatePerMin.coerceIn(1L, 10000L),
                        "hostSharePct" to config.hostSharePct.coerceIn(10L, 90L),
                        "deductionPct" to config.deductionPct.coerceIn(0L, 40L),
                        "messageCoinCost" to config.messageCoinCost.coerceAtLeast(0L),
                        "freeMessagesAllowed" to config.freeMessagesAllowed.coerceAtLeast(0L),
                        "minWithdrawalCoins" to config.minWithdrawalCoins.coerceIn(100L, 100000L),
                        "coinToInrRate" to config.coinToInrRate.coerceAtLeast(0.01),
                        "promoBannerText" to config.promoBannerText.trim().take(160),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
        }

    private suspend fun createNotificationInternal(
        uid: String,
        title: String,
        body: String,
        category: String
    ) {
        db.collection("notifications").document().set(
            mapOf(
                "userId" to uid,
                "title" to title.take(100),
                "body" to body.take(300),
                "category" to category,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private suspend fun <T> runSafe(
        op: OperationType,
        path: String,
        block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }
}
