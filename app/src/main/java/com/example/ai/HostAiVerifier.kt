package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

private const val TAG = "HostAiVerifier"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class MicDiagnostics(
    val sampleRateHz: Int,
    val durationMs: Long,
    val averageDb: Double,
    val peakDb: Double,
    val activeSpeechRatio: Double
) {
    val micPassed: Boolean
        get() = durationMs >= 2500L && peakDb > -38.0 && activeSpeechRatio >= 0.12
}

data class HostVerificationResult(
    val approved: Boolean,
    val cameraScore: Int,
    val voiceScore: Int,
    val micScore: Int,
    val adultAppearanceConfirmed: Boolean,
    val femaleHostConfirmed: Boolean,
    val voiceMatchesPrompt: Boolean,
    val summary: String,
    val tips: List<String>
) {
    fun toAuditDocLabel(): String {
        val stamp = System.currentTimeMillis()
        val tag = if (approved) "AI_VERIFIED" else "AI_REVIEW"
        return "${tag}_C${cameraScore}_V${voiceScore}_M${micScore}_$stamp".take(120)
    }
}

sealed interface HostVerificationUiState {
    data object Idle : HostVerificationUiState
    data object Analyzing : HostVerificationUiState
    data class Result(val verification: HostVerificationResult) : HostVerificationUiState
    data class Error(val message: String) : HostVerificationUiState
}

object HostAiVerifier {

    const val VERIFICATION_PHRASE = "Hello, I am ready to host live calls on Velora today."

    private val verificationSchema = Schema.obj(
        properties = mapOf(
            "approved" to Schema.boolean(description = "True only when all checks pass cleanly"),
            "cameraScore" to Schema.integer(description = "0 to 100 score for face/figure clarity and live framing"),
            "voiceScore" to Schema.integer(description = "0 to 100 score for clear natural female-presenting speech"),
            "micScore" to Schema.integer(description = "0 to 100 score for microphone sound clarity and signal strength"),
            "adultAppearanceConfirmed" to Schema.boolean(description = "True only if subject clearly appears 18+ adult"),
            "femaleHostConfirmed" to Schema.boolean(description = "True if visual presentation and voice match a female host"),
            "voiceMatchesPrompt" to Schema.boolean(description = "True if audible spoken words matching or resembling the prompt were captured"),
            "summary" to Schema.string(description = "Concise one-sentence explanation of the verification decision"),
            "tips" to Schema.array(
                items = Schema.string(),
                description = "Short actionable tips if retry is needed; empty list if approved"
            )
        )
    )

    private val sharedSystemInstruction = content {
        text(
            "You are Velora's automated on-platform host safety and quality verifier. " +
                "You analyze a live front-camera portrait photo, a short live voice audio clip, and microphone signal diagnostics. " +
                "Strictly protect minors: set adultAppearanceConfirmed=false if the person looks under 18 or age is unclear. " +
                "Approve (approved=true) ONLY if: (1) a single clear adult woman is visible in good framing/lighting (no blank screen, ceiling, or photo-of-a-screen if obvious), " +
                "(2) the microphone audio clearly contains live audible human speech (not silence, static, or TV music only), " +
                "(3) the voice presentation matches a female host, and (4) cameraScore >= 60, voiceScore >= 60, and micScore >= 55. " +
                "Be polite, fair, and practical for real mobile phone cameras and microphones in normal room lighting."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = verificationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sharedSystemInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun runWithFallback(block: suspend (GenerativeModel) -> String): String {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun verifyHost(
        selfieBitmap: Bitmap,
        voiceWavBytes: ByteArray,
        mic: MicDiagnostics
    ): HostVerificationResult {
        val scaledBitmap = scaleBitmapForAi(selfieBitmap, maxDimension = 720)
        val promptContent = content {
            image(scaledBitmap)
            inlineData(voiceWavBytes, "audio/wav")
            text(
                """
                Verify this applicant for a Female Host Creator account on Velora (18+ adults-only live calling app).
                Expected spoken phrase: "$VERIFICATION_PHRASE"
                Measured microphone diagnostics:
                - Sample rate: ${mic.sampleRateHz} Hz
                - Duration: ${mic.durationMs} ms
                - Average level: ${"%.1f".format(mic.averageDb)} dBFS
                - Peak level: ${"%.1f".format(mic.peakDb)} dBFS
                - Active speech ratio: ${(mic.activeSpeechRatio * 100).toInt()}%
                Evaluate camera face/figure clarity, apparent 18+ adult status, female host presentation (visual + voice), and live microphone sound quality.
                Return strictly the requested JSON object.
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI verifier returned an empty response. Please try again.")
        }

        val json = JSONObject(jsonText)
        val camScore = json.optInt("cameraScore", 0).coerceIn(0, 100)
        val voiceScore = json.optInt("voiceScore", 0).coerceIn(0, 100)
        val micScore = json.optInt("micScore", 0).coerceIn(0, 100)
        val adultOk = json.optBoolean("adultAppearanceConfirmed", false)
        val femaleOk = json.optBoolean("femaleHostConfirmed", false)
        val matchesPrompt = json.optBoolean("voiceMatchesPrompt", false)
        val modelApproved = json.optBoolean("approved", false)
        val tipsArr = json.optJSONArray("tips")
        val tips = buildList {
            if (tipsArr != null) {
                for (i in 0 until tipsArr.length()) {
                    val tip = tipsArr.optString(i).trim()
                    if (tip.isNotEmpty()) add(tip)
                }
            }
        }
        val finalApproved = modelApproved &&
            adultOk &&
            femaleOk &&
            mic.micPassed &&
            camScore >= 60 &&
            voiceScore >= 60 &&
            micScore >= 55

        val summary = json.optString("summary", "").trim().ifBlank {
            if (finalApproved) {
                "Camera, voice, and microphone checks passed."
            } else {
                "Please retake the camera and voice check in brighter lighting with clearer audio."
            }
        }

        return HostVerificationResult(
            approved = finalApproved,
            cameraScore = camScore,
            voiceScore = voiceScore,
            micScore = micScore,
            adultAppearanceConfirmed = adultOk,
            femaleHostConfirmed = femaleOk,
            voiceMatchesPrompt = matchesPrompt,
            summary = summary,
            tips = tips
        )
    }

    fun scaleBitmapForAi(source: Bitmap, maxDimension: Int = 720): Bitmap {
        val width = source.width
        val height = source.height
        val longest = max(width, height)
        if (longest <= maxDimension || width <= 0 || height <= 0) return source
        val scale = maxDimension.toFloat() / longest.toFloat()
        val targetW = max(1, (width * scale).toInt())
        val targetH = max(1, (height * scale).toInt())
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    /** Encodes 16-bit mono PCM samples into a compact RIFF/WAVE ByteArray for Gemini inlineData. */
    fun buildWavBytes(pcmSamples: ShortArray, sampleRateHz: Int = 16_000): ByteArray {
        val byteDataSize = pcmSamples.size * 2
        val totalSize = 36 + byteDataSize
        val out = ByteArrayOutputStream(44 + byteDataSize)

        fun writeAscii(s: String) = s.forEach { out.write(it.code) }
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }

        writeAscii("RIFF")
        writeIntLE(totalSize)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeIntLE(16) // PCM chunk size
        writeShortLE(1)  // AudioFormat PCM
        writeShortLE(1)  // Mono
        writeIntLE(sampleRateHz)
        writeIntLE(sampleRateHz * 2) // ByteRate
        writeShortLE(2)  // BlockAlign
        writeShortLE(16) // BitsPerSample
        writeAscii("data")
        writeIntLE(byteDataSize)

        for (sample in pcmSamples) {
            val s = sample.toInt()
            out.write(s and 0xFF)
            out.write((s shr 8) and 0xFF)
        }
        return out.toByteArray()
    }
}
