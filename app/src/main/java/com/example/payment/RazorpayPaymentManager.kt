package com.example.payment

import android.app.Activity
import com.example.BuildConfig
import com.example.data.CoinPackage
import com.razorpay.Checkout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.roundToLong

data class RazorpayServerOrder(
    val orderId: String,
    val amountPaise: Long,
    val currency: String,
    val keyId: String,
    val packageName: String,
    val totalCoins: Long
)

data class RazorpayVerificationResult(
    val status: String,
    val totalCoins: Long
)

data class PendingRazorpayContext(
    val pkg: CoinPackage,
    val paymentMethod: String,
    val serverOrderId: String? = null
)

object RazorpayPaymentManager {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    fun configuredKeyId(): String = BuildConfig.RAZORPAY_KEY_ID.trim()

    fun configuredBackendUrl(): String = BuildConfig.RAZORPAY_BACKEND_URL.trim().trimEnd('/')

    fun isKeyConfigured(): Boolean {
        val key = configuredKeyId()
        return (key.startsWith("rzp_test_") || key.startsWith("rzp_live_")) &&
            !key.contains("PLACEHOLDER", ignoreCase = true)
    }

    fun isBackendConfigured(): Boolean {
        val url = configuredBackendUrl()
        return url.startsWith("https://") &&
            !url.contains("YOUR_REGION", ignoreCase = true) &&
            !url.contains("PLACEHOLDER", ignoreCase = true)
    }

    fun isLiveMode(): Boolean = isKeyConfigured() && configuredKeyId().startsWith("rzp_live_")

    @Volatile
    private var isPreloaded: Boolean = false

    /**
     * Lazily preloads Razorpay Checkout only when a valid Key ID is configured
     * so app startup does not eagerly spin up a WebView renderer process.
     */
    fun preloadIfConfigured(context: android.content.Context) {
        if (isPreloaded || !isKeyConfigured()) return
        synchronized(this) {
            if (isPreloaded) return
            runCatching {
                Checkout.preload(context.applicationContext)
                isPreloaded = true
            }
        }
    }

    /**
     * Calls the deployed Cloud Function `createRazorpayOrder` so order totals
     * and Razorpay Key Secret remain strictly on the backend.
     */
    suspend fun createServerOrder(
        idToken: String,
        packageId: String
    ): Result<RazorpayServerOrder> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = configuredBackendUrl()
            require(isBackendConfigured()) { "Payment backend URL is not configured." }
            val payload = JSONObject().put("packageId", packageId).toString()
            val request = Request.Builder()
                .url("$baseUrl/createRazorpayOrder")
                .addHeader("Authorization", "Bearer $idToken")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val msg = runCatching { JSONObject(body).optString("error") }
                        .getOrDefault("")
                        .ifBlank { "Unable to start payment order (HTTP ${response.code})." }
                    throw IllegalStateException(msg)
                }
                val json = JSONObject(body)
                val orderId = json.getString("orderId")
                require(orderId.isNotBlank()) { "Server returned an empty Razorpay order ID." }
                RazorpayServerOrder(
                    orderId = orderId,
                    amountPaise = json.getLong("amountPaise"),
                    currency = json.optString("currency", "INR"),
                    keyId = json.optString("keyId", configuredKeyId()),
                    packageName = json.optString("packageName", "Coin Pack"),
                    totalCoins = json.getLong("totalCoins")
                )
            }
        }
    }

    /**
     * Sends Razorpay Checkout signature payload to `verifyRazorpayPayment`
     * for HMAC-SHA256 verification and atomic Firestore coin credit.
     */
    suspend fun verifyServerPayment(
        idToken: String,
        orderId: String,
        paymentId: String,
        signature: String,
        paymentMethod: String
    ): Result<RazorpayVerificationResult> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = configuredBackendUrl()
            require(isBackendConfigured()) { "Payment backend URL is not configured." }
            val payload = JSONObject().apply {
                put("orderId", orderId)
                put("paymentId", paymentId)
                put("signature", signature)
                put("paymentMethod", paymentMethod)
            }.toString()

            val request = Request.Builder()
                .url("$baseUrl/verifyRazorpayPayment")
                .addHeader("Authorization", "Bearer $idToken")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val msg = runCatching { JSONObject(body).optString("error") }
                        .getOrDefault("")
                        .ifBlank { "Payment verification failed (HTTP ${response.code})." }
                    throw IllegalStateException(msg)
                }
                val json = JSONObject(body)
                RazorpayVerificationResult(
                    status = json.optString("status", "CREDITED"),
                    totalCoins = json.optLong("totalCoins", 0L)
                )
            }
        }
    }

    /**
     * Launches the native Razorpay Checkout UI sheet (UPI, Cards, Net Banking, Wallets).
     */
    fun launchCheckout(
        activity: Activity,
        keyId: String,
        serverOrderId: String?,
        pkg: CoinPackage,
        amountPaiseOverride: Long?,
        userId: String,
        userEmail: String,
        userPhone: String,
        preferredMethod: String
    ): Result<Unit> = runCatching {
        require(keyId.startsWith("rzp_test_") || keyId.startsWith("rzp_live_")) {
            "Valid Razorpay Key ID is required."
        }
        val checkout = Checkout()
        checkout.setKeyID(keyId)

        val totalCoins = pkg.coins + pkg.bonusCoins
        val amountPaise = amountPaiseOverride ?: (pkg.priceInr * 100.0).roundToLong()
        require(amountPaise >= 100L) { "Minimum Razorpay transaction amount is ₹1." }

        val options = JSONObject().apply {
            put("name", "Velora")
            put("description", "${pkg.name} · $totalCoins coins")
            put("theme.color", "#FF4D8D")
            put("currency", "INR")
            put("amount", amountPaise)
            if (!serverOrderId.isNullOrBlank()) {
                put("order_id", serverOrderId)
            }
            put("retry", JSONObject().put("enabled", true).put("max_count", 2))
            put("notes", JSONObject().apply {
                put("userId", userId)
                put("packageId", pkg.id)
                put("preferredMethod", preferredMethod)
            })
            val prefill = JSONObject()
            if (userEmail.isNotBlank()) prefill.put("email", userEmail)
            val digits = userPhone.filter { it.isDigit() }
            if (digits.length >= 10) prefill.put("contact", digits.takeLast(10))
            if (prefill.length() > 0) put("prefill", prefill)
        }

        checkout.open(activity, options)
    }
}
