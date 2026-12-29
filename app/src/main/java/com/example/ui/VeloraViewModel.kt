package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.HostAiVerifier
import com.example.ai.HostVerificationUiState
import com.example.ai.MicDiagnostics
import com.example.data.*
import com.example.payment.PendingRazorpayContext
import com.example.payment.RazorpayPaymentManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class VeloraViewModel(
    private val repository: VeloraRepository,
    val currentUserId: String,
    val userEmail: String,
    isEmailVerified: Boolean = false
) : ViewModel() {

    val isAdmin: Boolean = isEmailVerified && userEmail.equals(ADMIN_EMAIL, ignoreCase = true)

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _activeCall = MutableStateFlow<CallSession?>(null)
    val activeCall: StateFlow<CallSession?> = _activeCall.asStateFlow()

    private val _selectedHost = MutableStateFlow<HostProfile?>(null)
    val selectedHost: StateFlow<HostProfile?> = _selectedHost.asStateFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    private val _blockedHostIds = MutableStateFlow<Set<String>>(emptySet())
    val blockedHostIds: StateFlow<Set<String>> = _blockedHostIds.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _aiVerificationState = MutableStateFlow<HostVerificationUiState>(HostVerificationUiState.Idle)
    val aiVerificationState: StateFlow<HostVerificationUiState> = _aiVerificationState.asStateFlow()

    private var pendingRazorpay: PendingRazorpayContext? = null

    private fun <T> Flow<T>.toUiState(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                emit(UiState.Error(friendlyErrorMessage(root).ifBlank { fallbackError }))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val userState: StateFlow<UiState<UserAccount?>> =
        repository.observeUserAccount(currentUserId).toUiState("Unable to load account")

    val hostsState: StateFlow<UiState<List<HostProfile>>> =
        combine(
            repository.observeVerifiedHosts(currentUserId),
            _blockedHostIds
        ) { live, blocked ->
            val liveIds = live.map { it.userId }.toSet()
            val showcase = VeloraCatalog.showcaseHosts.filterNot { it.userId in liveIds }
            (live + showcase).filterNot { it.userId in blocked }
        }.toUiState("Unable to load hosts")

    val chatsState: StateFlow<UiState<List<ChatThread>>> =
        repository.observeChats(currentUserId).toUiState("Unable to load messages")

    val callsState: StateFlow<UiState<List<CallSession>>> =
        repository.observeCalls(currentUserId).toUiState("Unable to load calls")

    val transactionsState: StateFlow<UiState<List<LedgerTransaction>>> =
        repository.observeTransactions(currentUserId).toUiState("Unable to load ledger")

    val withdrawalsState: StateFlow<UiState<List<WithdrawalRequest>>> =
        repository.observeWithdrawals(currentUserId).toUiState("Unable to load withdrawals")

    val configState: StateFlow<PlatformConfig> =
        repository.observePlatformConfig(currentUserId)
            .catch { emit(PlatformConfig()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PlatformConfig())

    val packagesState: StateFlow<List<CoinPackage>> =
        repository.observeCoinPackages(currentUserId)
            .catch { emit(VeloraCatalog.defaultPackages) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), VeloraCatalog.defaultPackages)

    val notificationsState: StateFlow<List<AppNotification>> =
        repository.observeNotifications(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Admin streams (only active when verified admin)
    val adminUsersState: StateFlow<List<UserAccount>> =
        if (isAdmin) repository.observeAllUsersAdmin(currentUserId).catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
        else MutableStateFlow(emptyList())

    val adminHostsState: StateFlow<List<HostProfile>> =
        if (isAdmin) repository.observeAllHostsAdmin(currentUserId).catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
        else MutableStateFlow(emptyList())

    val adminWithdrawalsState: StateFlow<List<WithdrawalRequest>> =
        if (isAdmin) repository.observeAllWithdrawalsAdmin(currentUserId).catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
        else MutableStateFlow(emptyList())

    val adminTransactionsState: StateFlow<List<LedgerTransaction>> =
        if (isAdmin) repository.observeAllTransactionsAdmin(currentUserId).catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
        else MutableStateFlow(emptyList())

    val adminReportsState: StateFlow<List<SafetyReport>> =
        if (isAdmin) repository.observeAllReportsAdmin(currentUserId).catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
        else MutableStateFlow(emptyList())

    val adminCallsState: StateFlow<List<CallSession>> =
        if (isAdmin) repository.observeAllCallsAdmin(currentUserId).catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
        else MutableStateFlow(emptyList())

    fun clearToast() { _toastMessage.value = null }
    fun showToast(message: String) { _toastMessage.value = message }
    fun selectHost(host: HostProfile?) { _selectedHost.value = host }
    fun selectChat(chatId: String?) { _activeChatId.value = chatId }
    fun clearActiveCall() { _activeCall.value = null }

    fun observeMessages(chatId: String): Flow<List<ChatMessage>> =
        repository.observeMessages(currentUserId, chatId).catch { emit(emptyList()) }

    fun completeOnboarding(
        displayName: String,
        phone: String,
        role: UserRole,
        gender: String,
        dobIso: String,
        bio: String,
        languages: List<String>,
        interests: List<String>,
        city: String
    ) = viewModelScope.launch {
        _isBusy.value = true
        val res = repository.completeOnboarding(
            displayName = displayName,
            email = userEmail,
            phone = phone,
            role = role,
            gender = gender,
            dobIso = dobIso,
            bio = bio,
            languages = languages,
            interests = interests,
            city = city
        )
        _isBusy.value = false
        res.onSuccess {
            _toastMessage.value = if (role == UserRole.HOST) "Host profile created! Pending verification." else "Welcome to Velora! 200 starter coins added."
        }.onFailure {
            _toastMessage.value = friendlyErrorMessage(it)
        }
    }

    fun openChatWithHost(host: HostProfile, onOpened: (String) -> Unit) = viewModelScope.launch {
        val currentName = (userState.value as? UiState.Success)?.data?.displayName ?: "Member"
        repository.openOrCreateChat(currentName, host)
            .onSuccess { chatId ->
                _activeChatId.value = chatId
                onOpened(chatId)
            }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    fun sendMessage(chat: ChatThread, text: String, type: MessageType = MessageType.TEXT, mediaLabel: String? = null) =
        viewModelScope.launch {
            repository.sendMessage(chat.id, chat.memberUids, text, type, mediaLabel = mediaLabel)
                .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
        }

    fun markMessagesRead(chatId: String, messages: List<ChatMessage>) = viewModelScope.launch {
        repository.markMessagesRead(chatId, messages)
    }

    fun setTypingStatus(chatId: String, isTyping: Boolean) = viewModelScope.launch {
        repository.setTypingStatus(chatId, isTyping)
    }

    fun startCall(host: HostProfile, callType: CallType) = viewModelScope.launch {
        val account = (userState.value as? UiState.Success)?.data ?: return@launch
        val rate = if (callType == CallType.VIDEO) host.videoRatePerMin else host.audioRatePerMin
        if (account.coinBalance < rate) {
            _toastMessage.value = "Need at least $rate coins/min to start this call. Please recharge."
            return@launch
        }
        repository.startCall(account.displayName, host, callType, rate)
            .onSuccess { session -> _activeCall.value = session }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    fun acceptIncomingCall(call: CallSession) = viewModelScope.launch {
        repository.updateCallStatus(call.id, CallStatus.ACTIVE)
            .onSuccess { _activeCall.value = call.copy(status = CallStatus.ACTIVE.name) }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    fun rejectIncomingCall(call: CallSession) = viewModelScope.launch {
        repository.updateCallStatus(call.id, CallStatus.REJECTED, "Declined by host")
            .onSuccess { _toastMessage.value = "Call declined" }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    fun markCallActive(callId: String) = viewModelScope.launch {
        repository.updateCallStatus(callId, CallStatus.ACTIVE)
        _activeCall.update { it?.copy(status = CallStatus.ACTIVE.name) }
    }

    fun endActiveCall(durationSeconds: Long, reason: String) = viewModelScope.launch {
        val call = _activeCall.value ?: return@launch
        val isCaller = call.callerId == currentUserId
        if (!isCaller) {
            repository.updateCallStatus(call.id, CallStatus.ENDED, reason)
            _activeCall.value = null
            _toastMessage.value = "Call ended"
            return@launch
        }
        val balance = (userState.value as? UiState.Success)?.data?.coinBalance ?: 0L
        val config = configState.value
        repository.settleEndedCall(call, durationSeconds, balance, config, reason)
            .onSuccess { split ->
                _activeCall.value = null
                _toastMessage.value = if (split.grossCoins > 0L) {
                    "Call ended · ${split.grossCoins} coins billed (50:50 split: ${split.hostShareCoins} host / ${split.platformShareCoins} platform)"
                } else {
                    "Call ended · No charge applied"
                }
            }
            .onFailure {
                _activeCall.value = null
                _toastMessage.value = friendlyErrorMessage(it)
            }
    }

    fun sendGift(gift: GiftItem, hostId: String, hostName: String, chatId: String? = null) = viewModelScope.launch {
        val balance = (userState.value as? UiState.Success)?.data?.coinBalance ?: 0L
        repository.sendGift(gift, hostId, hostName, balance, configState.value, chatId)
            .onSuccess { split ->
                _toastMessage.value = "${gift.emoji} Sent ${gift.name}! Host earns ${split.hostShareCoins} coins (50% net)."
            }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    fun prepareRazorpayOrder(
        pkg: CoinPackage,
        paymentMethod: String,
        onReady: (keyId: String, serverOrderId: String?, amountPaise: Long?) -> Unit
    ) = viewModelScope.launch {
        if (!RazorpayPaymentManager.isKeyConfigured()) {
            _toastMessage.value = "Add RAZORPAY_KEY_ID in AI Studio Secrets to launch live/test Razorpay Checkout."
            return@launch
        }
        _isBusy.value = true
        if (RazorpayPaymentManager.isBackendConfigured()) {
            val idToken = runCatching {
                Firebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
            }.getOrDefault("")
            if (idToken.isBlank()) {
                _isBusy.value = false
                _toastMessage.value = "Please sign in again before making a payment."
                return@launch
            }
            RazorpayPaymentManager.createServerOrder(idToken, pkg.id)
                .onSuccess { order ->
                    pendingRazorpay = PendingRazorpayContext(pkg, paymentMethod, order.orderId)
                    onReady(order.keyId, order.orderId, order.amountPaise)
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _toastMessage.value = err.message ?: "Unable to initialize Razorpay order."
                }
        } else {
            pendingRazorpay = PendingRazorpayContext(pkg, paymentMethod, null)
            onReady(RazorpayPaymentManager.configuredKeyId(), null, null)
        }
    }

    fun onRazorpaySuccess(
        paymentId: String?,
        orderId: String?,
        signature: String?
    ) = viewModelScope.launch {
        val pending = pendingRazorpay
        pendingRazorpay = null
        if (pending == null) {
            _isBusy.value = false
            _toastMessage.value = "Payment received${if (!paymentId.isNullOrBlank()) " ($paymentId)" else ""}. Check wallet history shortly."
            return@launch
        }

        val resolvedOrderId = orderId?.takeIf { it.isNotBlank() } ?: pending.serverOrderId
        if (!resolvedOrderId.isNullOrBlank() && !paymentId.isNullOrBlank() && !signature.isNullOrBlank() && RazorpayPaymentManager.isBackendConfigured()) {
            val idToken = runCatching {
                Firebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
            }.getOrDefault("")
            if (idToken.isBlank()) {
                _isBusy.value = false
                _toastMessage.value = "Payment captured ($paymentId). Sign in to refresh your verified balance."
                return@launch
            }
            RazorpayPaymentManager.verifyServerPayment(
                idToken = idToken,
                orderId = resolvedOrderId,
                paymentId = paymentId,
                signature = signature,
                paymentMethod = pending.paymentMethod
            ).onSuccess { result ->
                _toastMessage.value = if (result.status == "ALREADY_CREDITED") {
                    "Payment already verified · ${result.totalCoins} coins in wallet."
                } else {
                    "Payment verified! +${result.totalCoins} coins added to your wallet."
                }
            }.onFailure { err ->
                // Never credit client-side if server verification fails; record reference for support/webhook.
                repository.recordPendingRazorpayOrder(pending.pkg, pending.paymentMethod, paymentId, resolvedOrderId)
                _toastMessage.value = "Verification delayed for $paymentId. Coins will credit once confirmed. (${err.message ?: "Retry pending"})"
            }
        } else {
            repository.recordPendingRazorpayOrder(
                pkg = pending.pkg,
                paymentMethod = pending.paymentMethod,
                paymentId = paymentId.orEmpty(),
                orderId = resolvedOrderId
            ).onSuccess { ref ->
                _toastMessage.value = "Payment received ($ref). Awaiting Razorpay webhook verification to credit coins."
            }.onFailure {
                _toastMessage.value = "Payment received (${paymentId.orEmpty()}). Webhook verification pending."
            }
        }
        _isBusy.value = false
    }

    fun onRazorpayError(code: Int, response: String?) {
        pendingRazorpay = null
        _isBusy.value = false
        val clean = response.orEmpty().trim()
        _toastMessage.value = when {
            code == 2 || clean.contains("cancel", ignoreCase = true) -> "Payment cancelled."
            clean.isNotBlank() && clean.length < 140 -> "Payment failed: $clean"
            else -> "Payment could not be completed (code $code). No coins were charged."
        }
    }

    fun rechargeCoins(pkg: CoinPackage, paymentMethod: String, sandboxInstantCredit: Boolean) = viewModelScope.launch {
        val balance = (userState.value as? UiState.Success)?.data?.coinBalance ?: 0L
        _isBusy.value = true
        repository.createRechargeOrder(pkg, paymentMethod, balance, sandboxInstantCredit)
            .onSuccess { ref ->
                _toastMessage.value = if (sandboxInstantCredit) {
                    "Sandbox recharge credited: +${pkg.coins + pkg.bonusCoins} coins · $ref"
                } else {
                    "Order created ($ref). Awaiting server webhook verification."
                }
            }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
        _isBusy.value = false
    }

    fun toggleHostOnline(online: Boolean) = viewModelScope.launch {
        repository.toggleHostOnline(online)
            .onSuccess { _toastMessage.value = if (online) "You are now LIVE for calls" else "You are now Offline" }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    fun updateProfile(
        displayName: String,
        bio: String,
        phone: String,
        upiId: String,
        audioRate: Long,
        videoRate: Long
    ) = viewModelScope.launch {
        val isHost = (userState.value as? UiState.Success)?.data?.roleEnum() == UserRole.HOST
        repository.updateProfile(displayName, bio, phone, upiId, audioRate, videoRate, isHost)
            .onSuccess { _toastMessage.value = "Profile saved" }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    fun submitKyc(docLabel: String, introLabel: String) = viewModelScope.launch {
        repository.submitHostKyc(docLabel, introLabel)
            .onSuccess { _toastMessage.value = "Verification documents submitted for admin review." }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    fun resetAiVerification() {
        _aiVerificationState.value = HostVerificationUiState.Idle
    }

    fun runAiHostVerification(
        selfieBitmap: Bitmap,
        voiceWavBytes: ByteArray,
        mic: MicDiagnostics
    ) = viewModelScope.launch {
        _aiVerificationState.value = HostVerificationUiState.Analyzing
        try {
            val result = HostAiVerifier.verifyHost(selfieBitmap, voiceWavBytes, mic)
            _aiVerificationState.value = HostVerificationUiState.Result(result)
            if (result.approved) {
                repository.completeAiHostVerification(
                    auditDocLabel = result.toAuditDocLabel(),
                    introSummary = "AI Verified · Cam ${result.cameraScore}% · Voice ${result.voiceScore}% · Mic ${result.micScore}%"
                ).onSuccess {
                    _toastMessage.value = "Host verified automatically! You can now go LIVE."
                }.onFailure { err ->
                    _toastMessage.value = friendlyErrorMessage(err)
                }
            }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            Log.e("VeloraViewModel", "AI host verification timed out", e)
            _aiVerificationState.value = HostVerificationUiState.Error(
                "AI verification timed out. Please check your internet connection and try again."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("VeloraViewModel", "AI host verification failed", e)
            _aiVerificationState.value = HostVerificationUiState.Error(
                e.localizedMessage ?: "AI verification failed. Please retry."
            )
        }
    }

    fun requestWithdrawal(
        amountCoins: Long,
        method: PayoutMethod,
        upiId: String,
        bankLast4: String,
        ifsc: String
    ) = viewModelScope.launch {
        val account = (userState.value as? UiState.Success)?.data ?: return@launch
        val config = configState.value
        repository.requestWithdrawal(
            hostName = account.displayName,
            amountCoins = amountCoins,
            availableCoins = account.earningsBalance,
            coinToInrRate = config.coinToInrRate,
            payoutMethod = method,
            upiId = upiId,
            bankAccountLast4 = bankLast4,
            ifscCode = ifsc,
            minWithdrawalCoins = config.minWithdrawalCoins
        ).onSuccess {
            _toastMessage.value = "Withdrawal request submitted for admin approval."
        }.onFailure {
            _toastMessage.value = friendlyErrorMessage(it)
        }
    }

    fun reportOrRate(targetId: String, targetName: String, category: ReportCategory, reason: String, rating: Long = 0L) =
        viewModelScope.launch {
            repository.submitReportOrRating(targetId, targetName, category, reason, rating)
                .onSuccess {
                    _toastMessage.value = if (category == ReportCategory.RATING) "Thanks for rating $targetName!" else "Report submitted to safety team."
                }
                .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
        }

    fun blockHostLocally(hostId: String, hostName: String) {
        _blockedHostIds.update { it + hostId }
        _toastMessage.value = "$hostName blocked from your discovery feed."
    }

    fun markNotificationRead(id: String) = viewModelScope.launch {
        repository.markNotificationRead(id)
    }

    fun deleteAccountData(onDone: () -> Unit) = viewModelScope.launch {
        repository.deleteAccountData()
            .onSuccess {
                _toastMessage.value = "Account data deleted."
                onDone()
            }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    // Admin actions
    fun adminApproveHost(hostId: String, approve: Boolean) = viewModelScope.launch {
        repository.adminApproveHost(hostId, approve)
            .onSuccess { _toastMessage.value = if (approve) "Host approved & verified" else "Host rejected" }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    fun adminBlockUser(targetUid: String, blocked: Boolean) = viewModelScope.launch {
        repository.adminBlockUser(targetUid, blocked)
            .onSuccess { _toastMessage.value = if (blocked) "Account suspended" else "Account restored" }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    fun adminProcessWithdrawal(withdrawal: WithdrawalRequest, status: WithdrawalStatus, ref: String, note: String) = viewModelScope.launch {
        repository.adminProcessWithdrawal(withdrawal, status, ref, note)
            .onSuccess { _toastMessage.value = "Withdrawal updated to ${status.name}" }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    fun adminSaveCoinPackage(pkg: CoinPackage) = viewModelScope.launch {
        repository.adminSaveCoinPackage(pkg)
            .onSuccess { _toastMessage.value = "Package '${pkg.name}' saved" }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    fun adminToggleCoinPackage(pkgId: String, active: Boolean) = viewModelScope.launch {
        repository.adminToggleCoinPackage(pkgId, active)
            .onSuccess { _toastMessage.value = if (active) "Package enabled" else "Package hidden" }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    fun adminResolveReport(id: String, status: String) = viewModelScope.launch {
        repository.adminResolveReport(id, status)
            .onSuccess { _toastMessage.value = "Report marked $status" }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    fun adminSaveConfig(config: PlatformConfig) = viewModelScope.launch {
        repository.adminSaveConfig(config)
            .onSuccess { _toastMessage.value = "Platform rates & 50:50 split updated" }
            .onFailure { _toastMessage.value = friendlyErrorMessage(it) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5000L
    }
}
