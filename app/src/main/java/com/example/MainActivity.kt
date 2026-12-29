package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.auth.performSignOut
import com.example.data.*
import com.example.payment.RazorpayPaymentManager
import com.example.ui.VeloraViewModel
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {

    private var paymentSuccessHandler: ((paymentId: String?, orderId: String?, signature: String?) -> Unit)? = null
    private var paymentErrorHandler: ((code: Int, response: String?) -> Unit)? = null

    fun setPaymentHandlers(
        onSuccess: (paymentId: String?, orderId: String?, signature: String?) -> Unit,
        onError: (code: Int, response: String?) -> Unit
    ) {
        paymentSuccessHandler = onSuccess
        paymentErrorHandler = onError
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Must run before setContent, ViewModels, or any Firebase AI Logic call.
        configureAppCheck(this, intent)
        setContent {
            VeloraTheme {
                VeloraAppRoot(hostActivity = this)
            }
        }
    }

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        paymentSuccessHandler?.invoke(
            razorpayPaymentId,
            paymentData?.orderId,
            paymentData?.signature
        )
    }

    override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
        paymentErrorHandler?.invoke(code, response)
    }
}

@Composable
private fun VeloraAppRoot(hostActivity: MainActivity) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val vm: VeloraViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        VeloraViewModel(
                            repository = VeloraRepository(db),
                            currentUserId = user.uid,
                            userEmail = user.email.orEmpty(),
                            isEmailVerified = user.isEmailVerified
                        )
                    }
                }
            )
            VeloraAuthenticatedShell(
                hostActivity = hostActivity,
                vm = vm,
                defaultDisplayName = user.displayName.orEmpty()
            )
        }
    }
}

private data class NavTab(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val memberTabs = listOf(
    NavTab("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavTab("discover", "Discover", Icons.Filled.Explore, Icons.Outlined.Explore),
    NavTab("messages", "Messages", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    NavTab("wallet", "Wallet", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    NavTab("profile", "Profile", Icons.Filled.Person, Icons.Outlined.PersonOutline)
)

private val hostTabs = listOf(
    NavTab("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavTab("calls", "Calls", Icons.Filled.Call, Icons.Outlined.Call),
    NavTab("earnings", "Earnings", Icons.Filled.TrendingUp, Icons.Outlined.TrendingUp),
    NavTab("messages", "Messages", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    NavTab("profile", "Profile", Icons.Filled.Person, Icons.Outlined.PersonOutline)
)

@Composable
private fun VeloraAuthenticatedShell(
    hostActivity: MainActivity,
    vm: VeloraViewModel,
    defaultDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    DisposableEffect(hostActivity, vm) {
        hostActivity.setPaymentHandlers(
            onSuccess = { paymentId, orderId, signature ->
                vm.onRazorpaySuccess(paymentId, orderId, signature)
            },
            onError = { code, response ->
                vm.onRazorpayError(code, response)
            }
        )
        onDispose {
            hostActivity.setPaymentHandlers(
                onSuccess = { _, _, _ -> },
                onError = { _, _ -> }
            )
        }
    }

    val userState by vm.userState.collectAsStateWithLifecycle()
    val hostsState by vm.hostsState.collectAsStateWithLifecycle()
    val chatsState by vm.chatsState.collectAsStateWithLifecycle()
    val callsState by vm.callsState.collectAsStateWithLifecycle()
    val txState by vm.transactionsState.collectAsStateWithLifecycle()
    val wdState by vm.withdrawalsState.collectAsStateWithLifecycle()
    val config by vm.configState.collectAsStateWithLifecycle()
    val packages by vm.packagesState.collectAsStateWithLifecycle()
    val notifications by vm.notificationsState.collectAsStateWithLifecycle()
    val activeCall by vm.activeCall.collectAsStateWithLifecycle()
    val selectedHost by vm.selectedHost.collectAsStateWithLifecycle()
    val activeChatId by vm.activeChatId.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()

    val adminUsers by vm.adminUsersState.collectAsStateWithLifecycle()
    val adminHosts by vm.adminHostsState.collectAsStateWithLifecycle()
    val adminCalls by vm.adminCallsState.collectAsStateWithLifecycle()
    val adminTx by vm.adminTransactionsState.collectAsStateWithLifecycle()
    val adminWd by vm.adminWithdrawalsState.collectAsStateWithLifecycle()
    val adminReports by vm.adminReportsState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf("home") }
    var showAdminConsole by remember { mutableStateOf(false) }
    var showAiVerification by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    val aiVerificationState by vm.aiVerificationState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearToast()
        }
    }

    // Automatic AI Host Verification Full-Screen Flow
    if (showAiVerification) {
        HostAiVerificationScreen(
            uiState = aiVerificationState,
            onRunVerification = vm::runAiHostVerification,
            onResetState = vm::resetAiVerification,
            onBack = {
                vm.resetAiVerification()
                showAiVerification = false
            }
        )
        return
    }

    // Active Live Call Full-Screen Overlay
    val callSession = activeCall
    if (callSession != null) {
        val currentBal = (userState as? UiState.Success)?.data?.coinBalance ?: 0L
        LiveCallScreen(
            call = callSession,
            coinBalance = currentBal,
            isCaller = callSession.callerId == vm.currentUserId,
            onMarkActive = vm::markCallActive,
            onEndCall = vm::endActiveCall
        )
        return
    }

    // Admin Console Full-Screen View
    if (showAdminConsole && vm.isAdmin) {
        AdminDashboardScreen(
            users = adminUsers,
            hosts = adminHosts,
            calls = adminCalls,
            transactions = adminTx,
            withdrawals = adminWd,
            reports = adminReports,
            packages = packages,
            config = config,
            onApproveHost = vm::adminApproveHost,
            onBlockUser = vm::adminBlockUser,
            onProcessWithdrawal = vm::adminProcessWithdrawal,
            onSavePackage = vm::adminSaveCoinPackage,
            onTogglePackage = vm::adminToggleCoinPackage,
            onResolveReport = vm::adminResolveReport,
            onSaveConfig = vm::adminSaveConfig,
            onBack = { showAdminConsole = false }
        )
        return
    }

    when (val state = userState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize().background(ObsidianNight),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = AuroraPink)
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier.fillMaxSize().background(ObsidianNight).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Unable to load account", style = MaterialTheme.typography.titleLarge, color = PearlWhite)
                    Text(state.message, style = MaterialTheme.typography.bodyMedium, color = MistLavender)
                    Button(onClick = { performSignOut(credentialManager, scope) }) { Text("Sign Out") }
                }
            }
        }
        is UiState.Success -> {
            val account = state.data
            if (account == null || !account.ageVerified) {
                OnboardingScreen(
                    initialName = defaultDisplayName,
                    isBusy = isBusy,
                    onComplete = { name, phone, role, gender, dob, bio, langs, ints, city ->
                        vm.completeOnboarding(name, phone, role, gender, dob, bio, langs, ints, city)
                    },
                    onSignOut = { performSignOut(credentialManager, scope) }
                )
            } else if (account.accountBlocked) {
                Box(
                    modifier = Modifier.fillMaxSize().background(ObsidianNight).padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.Block, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(52.dp))
                        Text("Account Suspended", style = MaterialTheme.typography.headlineMedium, color = PearlWhite)
                        Text("Your account has been temporarily restricted by moderation.", style = MaterialTheme.typography.bodyMedium, color = MistLavender)
                        Button(onClick = { performSignOut(credentialManager, scope) }) { Text("Sign Out") }
                    }
                }
            } else {
                val isHost = account.roleEnum() == UserRole.HOST
                val tabs = if (isHost) hostTabs else memberTabs
                val hosts = (hostsState as? UiState.Success)?.data ?: VeloraCatalog.showcaseHosts
                val chats = (chatsState as? UiState.Success)?.data.orEmpty()
                val calls = (callsState as? UiState.Success)?.data.orEmpty()
                val txList = (txState as? UiState.Success)?.data.orEmpty()
                val wdList = (wdState as? UiState.Success)?.data.orEmpty()

                BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianNight)) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        containerColor = ObsidianNight,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            if (!useRail && !(currentTab == "messages" && activeChatId != null)) {
                                NavigationBar(
                                    containerColor = DeepVelvet,
                                    tonalElevation = 0.dp
                                ) {
                                    tabs.forEach { tab ->
                                        val selected = currentTab == tab.id
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                currentTab = tab.id
                                                if (tab.id != "messages") vm.selectChat(null)
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label, maxLines = 1) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = AuroraPink,
                                                selectedTextColor = PearlWhite,
                                                indicatorColor = DeepPlum,
                                                unselectedIconColor = MutedPlum,
                                                unselectedTextColor = MutedPlum
                                            ),
                                            modifier = Modifier.testTag("nav_${tab.id}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            if (useRail) {
                                NavigationRail(containerColor = DeepVelvet) {
                                    tabs.forEach { tab ->
                                        val selected = currentTab == tab.id
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = {
                                                currentTab = tab.id
                                                if (tab.id != "messages") vm.selectChat(null)
                                            },
                                            icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, tab.label) },
                                            label = { Text(tab.label) },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = AuroraPink,
                                                indicatorColor = DeepPlum,
                                                unselectedIconColor = MutedPlum
                                            )
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                when (currentTab) {
                                    "home" -> if (isHost) {
                                        HostHomeScreen(
                                            account = account,
                                            calls = calls,
                                            config = config,
                                            onToggleOnline = vm::toggleHostOnline,
                                            onAcceptCall = vm::acceptIncomingCall,
                                            onRejectCall = vm::rejectIncomingCall,
                                            onOpenEarnings = { currentTab = "earnings" },
                                            onOpenProfile = { currentTab = "profile" },
                                            onOpenAiVerification = {
                                                vm.resetAiVerification()
                                                showAiVerification = true
                                            }
                                        )
                                    } else {
                                        MemberHomeScreen(
                                            account = account,
                                            hosts = hosts,
                                            config = config,
                                            unreadNotifications = notifications.count { !it.read },
                                            onOpenWallet = { currentTab = "wallet" },
                                            onOpenNotifications = { showNotificationsDialog = true },
                                            onHostClick = { vm.selectHost(it) },
                                            onQuickCall = { host, type -> vm.startCall(host, type) },
                                            onOpenDiscover = { currentTab = "discover" }
                                        )
                                    }

                                    "discover" -> DiscoverScreen(
                                        hosts = hosts,
                                        onHostClick = { vm.selectHost(it) },
                                        onQuickCall = { host, type -> vm.startCall(host, type) }
                                    )

                                    "calls" -> CallHistoryScreen(calls = calls, isHostView = isHost)

                                    "earnings" -> HostEarningsScreen(
                                        account = account,
                                        transactions = txList,
                                        withdrawals = wdList,
                                        config = config,
                                        onRequestWithdrawal = vm::requestWithdrawal
                                    )

                                    "messages" -> MessagesInboxScreen(
                                        currentUserId = vm.currentUserId,
                                        chats = chats,
                                        hosts = hosts,
                                        activeChatId = activeChatId,
                                        observeMessages = vm::observeMessages,
                                        coinBalance = account.coinBalance,
                                        onSelectChat = vm::selectChat,
                                        onStartChatWithHost = { host ->
                                            vm.openChatWithHost(host) {}
                                        },
                                        onSendMessage = { chat, text, type, mediaLabel ->
                                            vm.sendMessage(chat, text, type, mediaLabel)
                                        },
                                        onMarkMessagesRead = vm::markMessagesRead,
                                        onTypingChanged = vm::setTypingStatus,
                                        onSendGift = { gift, hostId, hostName, chatId ->
                                            vm.sendGift(gift, hostId, hostName, chatId)
                                        },
                                        onStartCall = { host, type -> vm.startCall(host, type) },
                                        onReportPeer = { id, name, cat, reason ->
                                            vm.reportOrRate(id, name, cat, reason)
                                        },
                                        onBlockPeer = vm::blockHostLocally
                                    )

                                    "wallet" -> WalletScreen(
                                        account = account,
                                        packages = packages,
                                        transactions = txList,
                                        isBusy = isBusy,
                                        onPayWithRazorpay = { pkg, method ->
                                            vm.prepareRazorpayOrder(pkg, method) { keyId, orderId, amountPaise ->
                                                RazorpayPaymentManager.launchCheckout(
                                                    activity = hostActivity,
                                                    keyId = keyId,
                                                    serverOrderId = orderId,
                                                    pkg = pkg,
                                                    amountPaiseOverride = amountPaise,
                                                    userId = vm.currentUserId,
                                                    userEmail = vm.userEmail,
                                                    userPhone = account.phone,
                                                    preferredMethod = method
                                                ).onFailure { err ->
                                                    vm.onRazorpayError(
                                                        code = -1,
                                                        response = err.message ?: "Unable to open Razorpay Checkout"
                                                    )
                                                }
                                            }
                                        },
                                        onRechargeSandbox = vm::rechargeCoins
                                    )

                                    "profile" -> ProfileScreen(
                                        account = account,
                                        isAdmin = vm.isAdmin,
                                        notifications = notifications,
                                        onSaveProfile = vm::updateProfile,
                                        onSubmitKyc = vm::submitKyc,
                                        onOpenAiVerification = {
                                            vm.resetAiVerification()
                                            showAiVerification = true
                                        },
                                        onOpenAdmin = { showAdminConsole = true },
                                        onMarkNotificationRead = vm::markNotificationRead,
                                        onDeleteAccount = {
                                            vm.deleteAccountData { performSignOut(credentialManager, scope) }
                                        },
                                        onSignOut = { performSignOut(credentialManager, scope) }
                                    )
                                }
                            }
                        }
                    }

                    // Host Profile Detail Modal Sheet
                    val hostSheet = selectedHost
                    if (hostSheet != null) {
                        HostDetailSheet(
                            host = hostSheet,
                            coinBalance = account.coinBalance,
                            onDismiss = { vm.selectHost(null) },
                            onStartAudioCall = {
                                vm.selectHost(null)
                                vm.startCall(hostSheet, CallType.AUDIO)
                            },
                            onStartVideoCall = {
                                vm.selectHost(null)
                                vm.startCall(hostSheet, CallType.VIDEO)
                            },
                            onOpenChat = {
                                vm.selectHost(null)
                                vm.openChatWithHost(hostSheet) { currentTab = "messages" }
                            },
                            onSendGift = { gift ->
                                vm.sendGift(gift, hostSheet.userId, hostSheet.displayName)
                            },
                            onReport = { cat, reason, rating ->
                                vm.reportOrRate(hostSheet.userId, hostSheet.displayName, cat, reason, rating)
                            },
                            onBlock = { vm.blockHostLocally(hostSheet.userId, hostSheet.displayName) }
                        )
                    }

                    if (showNotificationsDialog) {
                        NotificationsDialog(
                            notifications = notifications,
                            onMarkRead = vm::markNotificationRead,
                            onDismiss = { showNotificationsDialog = false }
                        )
                    }
                }
            }
        }
    }
}
