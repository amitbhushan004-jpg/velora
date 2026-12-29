package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ai.HostAiVerifier
import com.example.ai.HostVerificationResult
import com.example.ai.HostVerificationUiState
import com.example.ai.MicDiagnostics
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

private const val SAMPLE_RATE_HZ = 16_000
private const val RECORD_DURATION_MS = 5_000L

@Composable
fun HostAiVerificationScreen(
    uiState: HostVerificationUiState,
    onRunVerification: (Bitmap, ByteArray, MicDiagnostics) -> Unit,
    onResetState: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasMicPermission = granted }

    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var isCapturingPhoto by remember { mutableStateOf(false) }

    var isRecording by remember { mutableStateOf(false) }
    var recordProgress by remember { mutableFloatStateOf(0f) }
    var liveLevel by remember { mutableFloatStateOf(0f) }
    var waveLevels by remember { mutableStateOf(List(20) { 0.08f }) }
    var recordedWav by remember { mutableStateOf<ByteArray?>(null) }
    var micDiagnostics by remember { mutableStateOf<MicDiagnostics?>(null) }
    var micError by remember { mutableStateOf<String?>(null) }

    val animatedLevel by animateFloatAsState(targetValue = liveLevel, label = "micLevel")

    fun startVoiceRecording() {
        if (!hasMicPermission) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        micError = null
        recordedWav = null
        micDiagnostics = null
        isRecording = true
        recordProgress = 0f
        onResetState()

        scope.launch {
            val result = withContext(Dispatchers.IO) {
                recordVoiceSample(
                    onProgress = { progress, amp ->
                        recordProgress = progress
                        liveLevel = amp
                        waveLevels = (waveLevels.drop(1) + amp.coerceIn(0.06f, 1f))
                    }
                )
            }
            isRecording = false
            liveLevel = 0f
            result.onSuccess { (wav, diag) ->
                recordedWav = wav
                micDiagnostics = diag
                if (!diag.micPassed) {
                    micError = "Sound level was too quiet or short. Speak clearly closer to the mic and try again."
                }
            }.onFailure { err ->
                micError = err.message ?: "Unable to access microphone. Please retry."
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("ai_verify_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = PearlWhite
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Automatic AI Host Verification",
                        style = MaterialTheme.typography.titleLarge,
                        color = PearlWhite
                    )
                    Text(
                        "Live camera, microphone sound & voice check · No third party",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistLavender
                    )
                }
            }
        }

        // Privacy note
        item {
            GlassCard(
                containerColor = DeepPlum.copy(alpha = 0.55f),
                borderColor = ElectricViolet.copy(alpha = 0.55f),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ElectricViolet)
                    Text(
                        "Your live selfie and 5-second voice sample are analyzed in memory by Velora's built-in AI only — never stored publicly or shared with third-party KYC vendors.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PearlWhite
                    )
                }
            }
        }

        // STEP 1: Live Camera & Figure Check
        item {
            GlassCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("1. Live Camera & Figure Check", style = MaterialTheme.typography.titleMedium, color = PearlWhite)
                    if (capturedBitmap != null) {
                        StatusChip("CAPTURED", EmeraldLive, EmeraldLiveDark)
                    } else {
                        StatusChip("REQUIRED", AmberPending, AmberPendingDark)
                    }
                }
                Spacer(Modifier.height(10.dp))

                val previewBmp = capturedBitmap
                if (previewBmp != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.5.dp, EmeraldLive, RoundedCornerShape(18.dp))
                    ) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = "Captured verification selfie",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            capturedBitmap = null
                            cameraError = null
                            onResetState()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("retake_selfie_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Retake Live Photo")
                    }
                } else if (!hasCameraPermission) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
                    ) {
                        Icon(Icons.Filled.CameraFront, contentDescription = null, tint = AuroraPinkSoft, modifier = Modifier.size(44.dp))
                        Text(
                            "Allow camera access to check live framing & lighting.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MistLavender
                        )
                        VeloraGradientButton(
                            text = "Enable Front Camera",
                            icon = Icons.Filled.CameraAlt,
                            testTag = "grant_camera_verify_btn",
                            onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(VelvetSurfaceHigh)
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val providerFuture = ProcessCameraProvider.getInstance(ctx)
                                providerFuture.addListener({
                                    runCatching {
                                        val provider = providerFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        val capture = ImageCapture.Builder()
                                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                            .build()
                                        imageCaptureRef = capture
                                        provider.unbindAll()
                                        provider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_FRONT_CAMERA,
                                            preview,
                                            capture
                                        )
                                    }.onFailure { err ->
                                        cameraError = err.localizedMessage ?: "Camera unavailable on this device."
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        // Subtle oval face & shoulder framing guide
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(width = 165.dp, height = 215.dp)
                                .border(2.dp, AuroraPink.copy(alpha = 0.78f), CircleShape)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (cameraError != null) {
                        Text(cameraError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
                        Spacer(Modifier.height(6.dp))
                    }
                    VeloraGradientButton(
                        text = if (isCapturingPhoto) "Capturing..." else "Capture Live Selfie",
                        enabled = !isCapturingPhoto && imageCaptureRef != null,
                        icon = Icons.Filled.PhotoCamera,
                        testTag = "capture_selfie_btn",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val capture = imageCaptureRef ?: return@VeloraGradientButton
                            isCapturingPhoto = true
                            cameraError = null
                            capture.takePicture(
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        val bmp = runCatching { imageProxyToBitmap(image) }.getOrNull()
                                        image.close()
                                        isCapturingPhoto = false
                                        if (bmp != null) {
                                            capturedBitmap = bmp
                                            onResetState()
                                        } else {
                                            cameraError = "Could not process photo. Please try again."
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        isCapturingPhoto = false
                                        cameraError = exception.message ?: "Photo capture failed."
                                    }
                                }
                            )
                        }
                    )
                }
            }
        }

        // STEP 2: Microphone Sound & Voice Check
        item {
            GlassCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("2. Mic Sound & Voice Check", style = MaterialTheme.typography.titleMedium, color = PearlWhite)
                    when {
                        micDiagnostics?.micPassed == true -> StatusChip("AUDIO READY", EmeraldLive, EmeraldLiveDark)
                        isRecording -> StatusChip("RECORDING", AuroraPink, VelvetSurfaceHigh)
                        else -> StatusChip("REQUIRED", AmberPending, AmberPendingDark)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Read aloud clearly for 5 seconds:",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGold
                )
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VelvetSurfaceHigh,
                    border = BorderStroke(1.dp, VelvetBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "\"${HostAiVerifier.VERIFICATION_PHRASE}\"",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = PearlWhite,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))
                // Live Microphone Waveform Bars
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianNight.copy(alpha = 0.7f))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    waveLevels.forEach { bar ->
                        val heightFraction = if (isRecording) max(0.14f, bar) else 0.14f
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .fillMaxHeight(heightFraction)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    when {
                                        isRecording -> AuroraPink
                                        micDiagnostics?.micPassed == true -> EmeraldLive
                                        else -> MutedPlum
                                    }
                                )
                        )
                    }
                }

                if (isRecording) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { recordProgress.coerceIn(0f, 1f) },
                        color = AuroraPink,
                        trackColor = VelvetSurfaceHigh,
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Listening... level ${(animatedLevel * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = AuroraPinkSoft
                    )
                }

                micDiagnostics?.let { diag ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Peak ${"%.1f".format(diag.peakDb)} dB · Avg ${"%.1f".format(diag.averageDb)} dB · Active speech ${(diag.activeSpeechRatio * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (diag.micPassed) EmeraldLive else AmberPending
                    )
                }
                if (micError != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(micError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
                }

                Spacer(Modifier.height(12.dp))
                VeloraGradientButton(
                    text = when {
                        isRecording -> "Recording Voice (5s)..."
                        !hasMicPermission -> "Enable Microphone"
                        recordedWav != null -> "Re-record 5s Voice Test"
                        else -> "Start 5s Voice & Mic Test"
                    },
                    enabled = !isRecording,
                    icon = Icons.Filled.Mic,
                    brush = VeloraGoldGradient,
                    testTag = "record_voice_verify_btn",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { startVoiceRecording() }
                )
            }
        }

        // STEP 3: Run Automatic AI Verification
        item {
            val readyToVerify = capturedBitmap != null &&
                recordedWav != null &&
                micDiagnostics?.micPassed == true &&
                uiState !is HostVerificationUiState.Analyzing

            VeloraGradientButton(
                text = if (uiState is HostVerificationUiState.Analyzing) {
                    "Analyzing Camera, Voice & Mic..."
                } else {
                    "Run Automatic AI Verification"
                },
                enabled = readyToVerify,
                icon = Icons.Filled.VerifiedUser,
                testTag = "run_ai_verify_btn",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val bmp = capturedBitmap ?: return@VeloraGradientButton
                    val wav = recordedWav ?: return@VeloraGradientButton
                    val diag = micDiagnostics ?: return@VeloraGradientButton
                    onRunVerification(bmp, wav, diag)
                }
            )
        }

        // AI Analysis State Panel
        when (uiState) {
            is HostVerificationUiState.Analyzing -> {
                item {
                    GlassCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = AuroraPink, modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                            Text(
                                "Checking camera framing, 18+ appearance, female voice clarity & mic quality...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PearlWhite
                            )
                        }
                    }
                }
            }
            is HostVerificationUiState.Error -> {
                item {
                    GlassCard(
                        containerColor = CrimsonAlert.copy(alpha = 0.14f),
                        borderColor = CrimsonAlert.copy(alpha = 0.55f)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = CrimsonAlert)
                            Text(uiState.message, style = MaterialTheme.typography.bodyMedium, color = PearlWhite)
                        }
                    }
                }
            }
            is HostVerificationUiState.Result -> {
                item {
                    VerificationResultCard(uiState.verification, onBack)
                }
            }
            HostVerificationUiState.Idle -> Unit
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun VerificationResultCard(result: HostVerificationResult, onDone: () -> Unit) {
    val accent = if (result.approved) EmeraldLive else AmberPending
    val bg = if (result.approved) EmeraldLiveDark.copy(alpha = 0.72f) else AmberPendingDark.copy(alpha = 0.72f)
    GlassCard(containerColor = bg, borderColor = accent.copy(alpha = 0.65f)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (result.approved) Icons.Filled.CheckCircle else Icons.Filled.Info,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (result.approved) "Verified Automatically!" else "Retry Needed",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = PearlWhite
                )
                Text(result.summary, style = MaterialTheme.typography.bodySmall, color = MistLavender)
            }
        }
        Spacer(Modifier.height(12.dp))
        ScoreBarRow("Camera & Figure", result.cameraScore, accent)
        Spacer(Modifier.height(6.dp))
        ScoreBarRow("Voice Check", result.voiceScore, accent)
        Spacer(Modifier.height(6.dp))
        ScoreBarRow("Mic Sound Quality", result.micScore, accent)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusChip(
                label = if (result.adultAppearanceConfirmed) "18+ OK" else "AGE UNCLEAR",
                color = if (result.adultAppearanceConfirmed) EmeraldLive else CrimsonAlert,
                background = ObsidianNight
            )
            StatusChip(
                label = if (result.femaleHostConfirmed) "FEMALE OK" else "RETRY VOICE/CAM",
                color = if (result.femaleHostConfirmed) EmeraldLive else AmberPending,
                background = ObsidianNight
            )
        }
        if (result.tips.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            result.tips.forEach { tip ->
                Text("• $tip", style = MaterialTheme.typography.bodySmall, color = PearlWhite)
            }
        }
        if (result.approved) {
            Spacer(Modifier.height(12.dp))
            VeloraGradientButton(
                text = "Go Live in Host Studio",
                icon = Icons.Filled.Sensors,
                testTag = "ai_verify_done_btn",
                modifier = Modifier.fillMaxWidth(),
                onClick = onDone
            )
        }
    }
}

@Composable
private fun ScoreBarRow(label: String, score: Int, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = PearlWhite)
            Text("$score%", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = color)
        }
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            color = color,
            trackColor = ObsidianNight.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
        )
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap {
    val raw = image.toBitmap()
    val rotation = image.imageInfo.rotationDegrees
    val matrix = Matrix().apply {
        if (rotation != 0) postRotate(rotation.toFloat())
        // Mirror front camera photo naturally
        postScale(-1f, 1f)
    }
    return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
}

@SuppressLint("MissingPermission")
private fun recordVoiceSample(
    onProgress: (progress: Float, normalizedAmp: Float) -> Unit
): Result<Pair<ByteArray, MicDiagnostics>> = runCatching {
    val channel = AudioFormat.CHANNEL_IN_MONO
    val encoding = AudioFormat.ENCODING_PCM_16BIT
    val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE_HZ, channel, encoding)
    require(minBuf > 0) { "Microphone is unavailable on this device." }
    val bufferSize = max(minBuf * 2, SAMPLE_RATE_HZ / 2)
    val recorder = AudioRecord(
        MediaRecorder.AudioSource.MIC,
        SAMPLE_RATE_HZ,
        channel,
        encoding,
        bufferSize
    )
    require(recorder.state == AudioRecord.STATE_INITIALIZED) {
        "Unable to initialize microphone recorder."
    }

    val targetSamples = (SAMPLE_RATE_HZ * (RECORD_DURATION_MS / 1000.0)).toInt()
    val captured = ShortArray(targetSamples)
    val chunk = ShortArray(1024)
    var totalRead = 0
    var activeChunks = 0
    var totalChunks = 0
    var rmsSum = 0.0
    var peakRms = 0.0

    try {
        recorder.startRecording()
        val startMs = System.currentTimeMillis()
        while (totalRead < targetSamples && System.currentTimeMillis() - startMs < RECORD_DURATION_MS + 1500L) {
            val read = recorder.read(chunk, 0, minOf(chunk.size, targetSamples - totalRead))
            if (read <= 0) continue
            System.arraycopy(chunk, 0, captured, totalRead, read)
            totalRead += read

            var sumSq = 0.0
            for (i in 0 until read) {
                val norm = chunk[i].toDouble() / 32768.0
                sumSq += norm * norm
            }
            val rms = sqrt(sumSq / read.toDouble())
            rmsSum += rms
            if (rms > peakRms) peakRms = rms
            totalChunks++
            if (rms > 0.015) activeChunks++

            val amp = (rms * 5.5).toFloat().coerceIn(0f, 1f)
            onProgress(totalRead.toFloat() / targetSamples.toFloat(), amp)
        }
    } finally {
        runCatching { recorder.stop() }
        runCatching { recorder.release() }
    }

    require(totalRead > SAMPLE_RATE_HZ) { "Audio capture was too short. Please try again." }
    val trimmed = captured.copyOf(totalRead)
    val avgRms = if (totalChunks > 0) rmsSum / totalChunks else 0.0
    val avgDb = if (avgRms > 1e-6) 20.0 * log10(avgRms) else -90.0
    val peakDb = if (peakRms > 1e-6) 20.0 * log10(peakRms) else -90.0
    val activeRatio = if (totalChunks > 0) activeChunks.toDouble() / totalChunks.toDouble() else 0.0
    val durationMs = (totalRead * 1000L) / SAMPLE_RATE_HZ

    val diag = MicDiagnostics(
        sampleRateHz = SAMPLE_RATE_HZ,
        durationMs = durationMs,
        averageDb = avgDb,
        peakDb = peakDb,
        activeSpeechRatio = activeRatio
    )
    HostAiVerifier.buildWavBytes(trimmed, SAMPLE_RATE_HZ) to diag
}
