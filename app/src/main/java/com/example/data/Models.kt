package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val ADMIN_EMAIL = "amitbhushan004@gmail.com"

enum class UserRole { MEMBER, HOST }
enum class KycStatus { NONE, PENDING, VERIFIED, REJECTED }
enum class CallType { AUDIO, VIDEO }
enum class CallStatus { RINGING, ACCEPTED, ACTIVE, REJECTED, ENDED, MISSED }
enum class TxType { RECHARGE, AUDIO_CALL, VIDEO_CALL, GIFT, MESSAGE, REFUND, WITHDRAWAL }
enum class TxStatus { COMPLETED, PENDING, PENDING_VERIFICATION, FAILED, REFUNDED }
enum class PayoutMethod { UPI, BANK }
enum class WithdrawalStatus { PENDING, APPROVED, PROCESSING, COMPLETED, REJECTED }
enum class ReportCategory { HARASSMENT, SCAM, FAKE_PROFILE, UNDERAGE, SPAM, RATING }
enum class MessageType { TEXT, EMOJI, STICKER, GIFT, IMAGE, SYSTEM }

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = UserRole.MEMBER.name,
    val gender: String = "MALE",
    val dobIso: String = "",
    val ageVerified: Boolean = false,
    val bio: String = "",
    val avatarKey: String = "default",
    val coinBalance: Long = 0L,
    val earningsBalance: Long = 0L,
    val pendingEarnings: Long = 0L,
    val lifetimeEarnings: Long = 0L,
    val audioMinutes: Long = 0L,
    val videoMinutes: Long = 0L,
    val giftsReceivedCount: Long = 0L,
    val hostOnline: Boolean = false,
    val kycStatus: String = KycStatus.NONE.name,
    val kycDocName: String = "",
    val upiId: String = "",
    val accountBlocked: Boolean = false,
    val audioRatePerMin: Long = 20L,
    val videoRatePerMin: Long = 50L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = enumValues<UserRole>().firstOrNull { it.name == role } ?: UserRole.MEMBER
    fun kycEnum(): KycStatus = enumValues<KycStatus>().firstOrNull { it.name == kycStatus } ?: KycStatus.NONE
}

@Keep
@IgnoreExtraProperties
data class HostProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val tagline: String = "",
    val bio: String = "",
    val city: String = "",
    val avatarKey: String = "ananya",
    val languages: List<String> = emptyList(),
    val interests: List<String> = emptyList(),
    val introVideoLabel: String = "",
    val hostOnline: Boolean = false,
    val verifiedHost: Boolean = false,
    val kycStatus: String = KycStatus.PENDING.name,
    val rating: Double = 4.8,
    val reviewCount: Long = 0L,
    val audioRatePerMin: Long = 20L,
    val videoRatePerMin: Long = 50L,
    val responseMins: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val peerOneId: String = "",
    val peerOneName: String = "",
    val peerTwoId: String = "",
    val peerTwoName: String = "",
    val peerTwoAvatarKey: String = "ananya",
    val lastMessage: String = "",
    val lastSenderId: String = "",
    val typingUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val senderId: String = "",
    val type: String = MessageType.TEXT.name,
    val text: String = "",
    val giftName: String = "",
    val giftCoins: Long = 0L,
    val mediaLabel: String = "",
    val readByPeer: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val callerId: String = "",
    val hostId: String = "",
    val callerName: String = "",
    val hostName: String = "",
    val hostAvatarKey: String = "ananya",
    val callType: String = CallType.VIDEO.name,
    val status: String = CallStatus.RINGING.name,
    val ratePerMin: Long = 50L,
    val durationSeconds: Long = 0L,
    val grossCoins: Long = 0L,
    val deductionCoins: Long = 0L,
    val eligibleNetCoins: Long = 0L,
    val hostShareCoins: Long = 0L,
    val platformShareCoins: Long = 0L,
    val endedReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): CallType = enumValues<CallType>().firstOrNull { it.name == callType } ?: CallType.VIDEO
    fun statusEnum(): CallStatus = enumValues<CallStatus>().firstOrNull { it.name == status } ?: CallStatus.RINGING
}

@Keep
@IgnoreExtraProperties
data class LedgerTransaction(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val userId: String = "",
    val counterpartyId: String = "",
    val counterpartyName: String = "",
    val txType: String = TxType.AUDIO_CALL.name,
    val title: String = "",
    val grossCoins: Long = 0L,
    val deductionCoins: Long = 0L,
    val eligibleNetCoins: Long = 0L,
    val hostShareCoins: Long = 0L,
    val platformShareCoins: Long = 0L,
    val amountInr: Double = 0.0,
    val paymentMethod: String = "",
    val paymentRef: String = "",
    val status: String = TxStatus.COMPLETED.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WithdrawalRequest(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val amountCoins: Long = 0L,
    val amountInr: Double = 0.0,
    val payoutMethod: String = PayoutMethod.UPI.name,
    val upiId: String = "",
    val bankAccountMasked: String = "",
    val ifscCode: String = "",
    val status: String = WithdrawalStatus.PENDING.name,
    val referenceNumber: String = "",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetId: String = "",
    val targetName: String = "",
    val category: String = ReportCategory.HARASSMENT.name,
    val reason: String = "",
    val rating: Long = 0L,
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformConfig(
    @DocumentId val id: String = "default",
    val audioRatePerMin: Long = 20L,
    val videoRatePerMin: Long = 50L,
    val hostSharePct: Long = 50L,
    val deductionPct: Long = 0L,
    val messageCoinCost: Long = 0L,
    val freeMessagesAllowed: Long = 10L,
    val minWithdrawalCoins: Long = 500L,
    val coinToInrRate: Double = 0.80,
    val promoBannerText: String = "Welcome bonus: 20% extra coins on Gold & Platinum packs",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CoinPackage(
    @DocumentId val id: String = "",
    val name: String = "",
    val coins: Long = 0L,
    val bonusCoins: Long = 0L,
    val priceInr: Double = 0.0,
    val discountPct: Long = 0L,
    val popular: Boolean = false,
    val sortOrder: Long = 0L,
    val active: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "PROMO",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class GiftItem(
    val id: String,
    val name: String,
    val emoji: String,
    val coins: Long
)

data class RevenueSplit(
    val grossCoins: Long,
    val deductionCoins: Long,
    val eligibleNetCoins: Long,
    val hostShareCoins: Long,
    val platformShareCoins: Long,
    val deductionPct: Long,
    val hostSharePct: Long
)

/** Transparent 50:50 net revenue sharing calculator. */
fun calculateRevenueSplit(
    grossCoins: Long,
    deductionPct: Long = 0L,
    hostSharePct: Long = 50L
): RevenueSplit {
    val safeGross = grossCoins.coerceAtLeast(0L)
    val safeDeductionPct = deductionPct.coerceIn(0L, 40L)
    val safeHostPct = hostSharePct.coerceIn(10L, 90L)
    val deductionCoins = (safeGross * safeDeductionPct) / 100L
    val eligibleNetCoins = (safeGross - deductionCoins).coerceAtLeast(0L)
    val hostShare = (eligibleNetCoins * safeHostPct) / 100L
    val platformShare = (eligibleNetCoins - hostShare).coerceAtLeast(0L)
    return RevenueSplit(
        grossCoins = safeGross,
        deductionCoins = deductionCoins,
        eligibleNetCoins = eligibleNetCoins,
        hostShareCoins = hostShare,
        platformShareCoins = platformShare,
        deductionPct = safeDeductionPct,
        hostSharePct = safeHostPct
    )
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
