package com.example.data

import com.example.R

object VeloraCatalog {
    val defaultGifts = listOf(
        GiftItem("rose", "Velvet Rose", "🌹", 25L),
        GiftItem("spark", "Aurora Heart", "💜", 50L),
        GiftItem("coffee", "Café Date", "☕", 100L),
        GiftItem("crown", "Royal Crown", "👑", 250L),
        GiftItem("diamond", "Star Diamond", "💎", 500L),
        GiftItem("bouquet", "Grand Bouquet", "💐", 1000L)
    )

    val defaultPackages = listOf(
        CoinPackage(id = "starter", name = "Starter Package", coins = 100L, bonusCoins = 10L, priceInr = 99.0, discountPct = 0L, popular = false, sortOrder = 1L, active = true),
        CoinPackage(id = "silver", name = "Silver Package", coins = 300L, bonusCoins = 45L, priceInr = 249.0, discountPct = 10L, popular = false, sortOrder = 2L, active = true),
        CoinPackage(id = "gold", name = "Gold Package", coins = 750L, bonusCoins = 150L, priceInr = 599.0, discountPct = 18L, popular = true, sortOrder = 3L, active = true),
        CoinPackage(id = "platinum", name = "Platinum Package", coins = 1800L, bonusCoins = 420L, priceInr = 1299.0, discountPct = 22L, popular = false, sortOrder = 4L, active = true),
        CoinPackage(id = "premium", name = "Premium Package", coins = 4500L, bonusCoins = 1200L, priceInr = 2999.0, discountPct = 28L, popular = false, sortOrder = 5L, active = true)
    )

    /** Curated showcase host previews used while the Firestore directory is empty or loading. */
    val showcaseHosts = listOf(
        HostProfile(
            id = "host_ananya",
            userId = "host_ananya",
            displayName = "Ananya Verma",
            tagline = "Late-night melodies, travel stories & warm chats",
            bio = "Lifestyle creator & classical vocalist from Mumbai. Love talking about cinema, coffee spots, and travel adventures.",
            city = "Mumbai",
            avatarKey = "ananya",
            languages = listOf("English", "Hindi", "Marathi"),
            interests = listOf("Music", "Travel", "Movies"),
            introVideoLabel = "0:28 Intro Clip",
            hostOnline = true,
            verifiedHost = true,
            kycStatus = KycStatus.VERIFIED.name,
            rating = 4.9,
            reviewCount = 318L,
            audioRatePerMin = 20L,
            videoRatePerMin = 50L,
            responseMins = 1L
        ),
        HostProfile(
            id = "host_meera",
            userId = "host_meera",
            displayName = "Meera Nair",
            tagline = "Podcast host, tech banter & deep conversations",
            bio = "Audio storyteller & wellness enthusiast from Bengaluru. Always up for thoughtful 1-to-1 conversations and career chats.",
            city = "Bengaluru",
            avatarKey = "meera",
            languages = listOf("English", "Malayalam", "Hindi"),
            interests = listOf("Podcasts", "Books", "Fitness"),
            introVideoLabel = "0:34 Intro Clip",
            hostOnline = true,
            verifiedHost = true,
            kycStatus = KycStatus.VERIFIED.name,
            rating = 4.8,
            reviewCount = 246L,
            audioRatePerMin = 25L,
            videoRatePerMin = 60L,
            responseMins = 1L
        ),
        HostProfile(
            id = "host_kavya",
            userId = "host_kavya",
            displayName = "Kavya Kapoor",
            tagline = "Art, design, café hopping & cheerful energy",
            bio = "Interior designer & weekend baker from Delhi. Join me for relaxing voice notes or live video catch-ups.",
            city = "New Delhi",
            avatarKey = "kavya",
            languages = listOf("English", "Hindi", "Punjabi"),
            interests = listOf("Art", "Baking", "Fashion"),
            introVideoLabel = "0:22 Intro Clip",
            hostOnline = false,
            verifiedHost = true,
            kycStatus = KycStatus.VERIFIED.name,
            rating = 4.9,
            reviewCount = 194L,
            audioRatePerMin = 18L,
            videoRatePerMin = 45L,
            responseMins = 2L
        )
    )

    fun avatarDrawable(key: String): Int = when (key.lowercase()) {
        "meera" -> R.drawable.img_host_meera
        "kavya" -> R.drawable.img_host_kavya
        else -> R.drawable.img_host_ananya
    }

    val stickerPack = listOf(
        "✨ Shining Bright",
        "🎉 Great Vibe!",
        "💜 Thinking of you",
        "☕ Coffee soon?",
        "🌟 Amazing talk!",
        "🎵 Music mood"
    )
}
