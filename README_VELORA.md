# Velora — 1-to-1 Live Calling & Social Chat Platform

**Velora** is an original dark-luxury Android social communication app built with **Kotlin, Jetpack Compose, Material 3, Firebase Auth (Google Sign-In via Credential Manager), Cloud Firestore, and CameraX**.

## Architecture Overview
- **Android App (`/app`)**: Dual-role UI (Member 5-tab nav & Host Creator 5-tab nav), adaptive `NavigationBar`/`NavigationRail`, mandatory 18+ age verification, real CameraX + `AudioManager` calling experience, real-time Firestore chat with zero-permission Photo Picker, coin wallet with sandbox Razorpay verification, host earnings & UPI/Bank withdrawal dashboard, in-app Admin Console, and Play Store legal/safety docs.
- **Database & Security (`/firestore.rules`, `/firebase-blueprint.json`)**: Named Firestore database `ai-studio-android-velora-bfdd0147-141a-4ccd-ad7c-3a80b9737ca0` with zero-trust rules, PII isolation (`/users` vs `/hosts`), denormalized `memberUids`, immutable financial ledger, and terminal call/withdrawal state locking.
- **Web Admin Dashboard (`/admin-dashboard/index.html`)**: Responsive standalone admin dashboard blueprint.
- **Backend Functions (`/backend/functions/index.js`)**: Production Razorpay HMAC-SHA256 webhook verification + atomic 50:50 revenue split settlement.

## 50:50 Revenue Sharing Formula
For every eligible paid interaction:
- `deductionCoins = floor(grossCoins * deductionPct / 100)`
- `eligibleNetCoins = grossCoins - deductionCoins`
- `hostShareCoins = floor(eligibleNetCoins * 50 / 100)`
- `platformShareCoins = eligibleNetCoins - hostShareCoins`

## Environment & Secrets Configuration
Configure these placeholders via the **Secrets panel in AI Studio** (see `.env.example`):
- `AGORA_APP_ID` — Agora RTC App ID (or `LIVEKIT_URL` for LiveKit Cloud)
- `RAZORPAY_KEY_ID` — Razorpay public key ID (`rzp_test_...` for sandbox)

Keep private secrets (`RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`, `AGORA_APP_CERTIFICATE`) strictly inside **Firebase Functions Secret Manager**.

## Build & Deployment Commands
1. Validate Firestore rules locally:
   ```bash
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```
2. Compile Android debug build:
   ```bash
   ./gradlew :app:compileDebugKotlin
   ```
3. Build signed release App Bundle (AAB) for Google Play:
   ```bash
   ./gradlew :app:bundleRelease
   ```
4. Deploy backend Cloud Functions:
   ```bash
   firebase deploy --only functions
   ```
