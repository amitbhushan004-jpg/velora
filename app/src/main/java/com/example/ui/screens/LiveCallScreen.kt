package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.CallSession
import com.example.data.CallStatus
import com.example.data.CallType
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun LiveCallScreen(
    call: CallSession,
    coinBalance: Long,
    isCaller: Boolean = true,
    onMarkActive: (String) -> Unit,
    onEndCall: (durationSeconds: Long, reason: String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isVideo = call.typeEnum() == CallType.VIDEO

    var micMuted by remember { mutableStateOf(false) }
    var cameraOn by remember { mutableStateOf(isVideo) }
    var speakerOn by remember { mutableStateOf(isVideo) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var ending by remember { mutableStateOf(false) }
    val finishCall: (String) -> Unit = { reason ->
        if (!ending) {
            ending = true
            onEndCall(elapsedSeconds, reason)
        }
    }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] ?: hasCameraPermission
        hasAudioPermission = grants[Manifest.permission.RECORD_AUDIO] ?: hasAudioPermission
    }

    LaunchedEffect(Unit) {
        val needed = mutableListOf<String>()
        if (!hasAudioPermission) needed.add(Manifest.permission.RECORD_AUDIO)
        if (isVideo && !hasCameraPermission) needed.add(Manifest.permission.CAMERA)
        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
    }

    // Apply real AudioManager speaker & mute states safely
    DisposableEffect(Unit) {
        val prevMode = audioManager?.mode ?: AudioManager.MODE_NORMAL
        onDispose {
            try {
                audioManager?.mode = prevMode
                audioManager?.isMicrophoneMute = false
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(micMuted, speakerOn) {
        try {
            audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager?.isMicrophoneMute = micMuted
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = speakerOn
        } catch (_: Exception) {}
    }

    // Auto-transition from RINGING -> ACTIVE and run real-time billing clock
    LaunchedEffect(call.id) {
        if (call.statusEnum() == CallStatus.RINGING) {
            delay(1200)
            onMarkActive(call.id)
        }
        while (!ending) {
            delay(1000)
            elapsedSeconds += 1L
            if (isCaller) {
                val estimatedCoins = ((elapsedSeconds + 59L) / 60L) * call.ratePerMin
                if (estimatedCoins > coinBalance && elapsedSeconds >= 5L) {
                    finishCall("Coin balance exhausted")
                    break
                }
            }
        }
    }

    val billedMinutes = ((elapsedSeconds + 59L) / 60L).coerceAtLeast(if (elapsedSeconds >= 5L) 1L else 0L)
    val usedCoins = billedMinutes * call.ratePerMin
    val remainingCoins = (coinBalance - usedCoins).coerceAtLeast(0L)
    val peerDisplayName = if (isCaller) call.hostName else call.callerName

    BackHandler {
        finishCall("User ended call")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
    ) {
        // Remote host visual stage
        VeloraHostPhoto(
            avatarKey = call.hostAvatarKey,
            contentDescription = call.hostName,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to ObsidianNight.copy(alpha = 0.72f),
                        0.5f to ObsidianNight.copy(alpha = 0.4f),
                        1f to ObsidianNight.copy(alpha = 0.94f)
                    )
                )
        )

        // Top Call Telemetry Bar
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ObsidianNight.copy(alpha = 0.75f),
                border = BorderStroke(1.dp, EmeraldLive.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.SignalCellularAlt, contentDescription = "Network quality", tint = EmeraldLive, modifier = Modifier.size(15.dp))
                    Text(
                        text = if (call.statusEnum() == CallStatus.ACTIVE) formatDuration(elapsedSeconds) else "Connecting...",
                        style = MaterialTheme.typography.labelMedium,
                        color = PearlWhite
                    )
                }
            }
            CoinPill(coins = if (isCaller) remainingCoins else usedCoins, onClick = {})
        }

        // Center Identity + Rate Transparency
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VeloraAvatar(
                avatarKey = if (isCaller) call.hostAvatarKey else "default",
                contentDescription = peerDisplayName,
                size = 110.dp,
                showLiveDot = true,
                isOnline = true
            )
            Text(peerDisplayName, style = MaterialTheme.typography.headlineLarge, color = PearlWhite)
            StatusChip(
                label = "${if (isVideo) "HD VIDEO" else "VOICE"} · ${call.ratePerMin} COINS/MIN",
                color = ChampagneGold,
                background = ObsidianNight.copy(alpha = 0.72f)
            )
            Text(
                text = if (isCaller) {
                    "Live RTC signaling active · Est. spend: $usedCoins coins"
                } else {
                    "Incoming call connected · Est. gross: $usedCoins coins (50% net)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MistLavender
            )
        }

        // Local CameraX Self-Preview PIP (stable binding — only rebinds on camera toggle/flip)
        if (isVideo && cameraOn && hasCameraPermission) {
            val previewView = remember {
                PreviewView(context).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            }
            LaunchedEffect(previewView, useFrontCamera, lifecycleOwner) {
                val providerFuture = ProcessCameraProvider.getInstance(context)
                providerFuture.addListener({
                    try {
                        val provider = providerFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val selector = if (useFrontCamera) {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        } else {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        }
                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, selector, preview)
                    } catch (_: Exception) {}
                }, ContextCompat.getMainExecutor(context))
            }
            DisposableEffect(Unit) {
                onDispose {
                    try {
                        ProcessCameraProvider.getInstance(context).get().unbindAll()
                    } catch (_: Exception) {}
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 104.dp, end = 16.dp)
                    .size(width = 112.dp, height = 156.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(DeepVelvet)
            ) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Bottom Call Controls
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = DeepVelvet.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, VelvetBorder),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CallControlBtn(
                    icon = if (micMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    label = if (micMuted) "Unmute" else "Mute",
                    active = micMuted,
                    onClick = { micMuted = !micMuted },
                    testTag = "call_mute_btn"
                )
                if (isVideo) {
                    CallControlBtn(
                        icon = if (cameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                        label = "Cam",
                        active = !cameraOn,
                        onClick = { cameraOn = !cameraOn },
                        testTag = "call_cam_btn"
                    )
                    CallControlBtn(
                        icon = Icons.Filled.Cameraswitch,
                        label = "Flip",
                        active = false,
                        onClick = { useFrontCamera = !useFrontCamera },
                        testTag = "call_flip_btn"
                    )
                }
                CallControlBtn(
                    icon = if (speakerOn) Icons.Filled.VolumeUp else Icons.Filled.VolumeDown,
                    label = "Speaker",
                    active = speakerOn,
                    onClick = { speakerOn = !speakerOn },
                    testTag = "call_speaker_btn"
                )
                IconButton(
                    onClick = { finishCall("Ended by user") },
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(CrimsonAlert)
                        .testTag("call_end_btn")
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = "End call", tint = PearlWhite, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}

@Composable
private fun CallControlBtn(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(if (active) AuroraPink else VelvetSurfaceHigh)
                .testTag(testTag)
        ) {
            Icon(icon, contentDescription = label, tint = if (active) ObsidianNight else PearlWhite)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MistLavender)
    }
}
