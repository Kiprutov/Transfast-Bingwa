# Bingwa Sokoni

**100% Open-Source Android Automation for Safaricom Bingwa Sokoni (`*180*5#`) & M-Pesa Agents**

[![License: MIT](https://img.shields.io/badge/License-MIT-008749.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024%2B)-0F766E.svg)]()
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF.svg)]()

> **Open Source & Free for Everyone:** Bingwa Sokoni is released under the [MIT License](LICENSE). Anyone is free to use, inspect, fork, modify, self-host, and distribute this software for personal or commercial Bingwa Sokoni operations—with zero telemetry, zero hidden servers, and zero subscription lock-in.

---

## Why Bingwa Sokoni?

Bingwa Sokoni agents often lose sales or risk double-charging customers when manually reading M-Pesa SMS confirmations and dialing `*180*5#` under busy network conditions. **Bingwa Sokoni** replaces manual dialing with a permission-based, resilient on-device background service built for **maximum uptime** and **graceful error recovery**.

### Core Features

- **Dual-Channel M-Pesa Detection:** Listens for incoming M-Pesa confirmations via both `SMS_RECEIVED` broadcast and a redundant `NotificationListenerService`, ensuring messages are captured even on aggressive OEM battery savers.
- **Zero Double-Fulfillment (Idempotency):** Every order is indexed in a local **Room** SQLite database by its unique 10-character M-Pesa transaction code (`mpesaCode`), guaranteeing duplicate alerts never trigger a second bundle purchase.
- **Serialized `*180*5#` USSD Queue:** Carrier SIM cards cannot run parallel USSD sessions. Orders are queued in Room and executed strictly one at a time with configurable inter-USSD cooldowns (`2s–15s`).
- **Two USSD Execution Modes:**
  - **Interactive Menu (`AccessibilityService`):** Automatically dials `*180*5#`, navigates multi-step carrier dialogs, enters the customer's normalized Safaricom number (`07...` / `01...`), confirms, and dismisses the popup cleanly.
  - **Direct Shortcode (`TelephonyManager.sendUssdRequest`):** Runs silent single-hop USSD requests on Android 8.0+ with Dual-SIM slot selection (`Auto`, `SIM 1`, `SIM 2`).
- **Smart Error Classification & Auto-Retry:**
  - **Transient Carrier Errors** (*Connection problem, Invalid MMI, Network busy, Timeout*) automatically schedule exponential backoff retries.
  - **Fatal / Account Errors** (*Insufficient balance, Invalid number*) stop retrying immediately and trigger a high-priority operator alert.
  - **Masked Phone Numbers:** Detects masked M-Pesa Till numbers (e.g., `254712***678`), flags the order as `NEEDS_PHONE`, and lets the agent enter the number in one tap.
- **24/7 Uptime Architecture:** Uses a `specialUse` Foreground Service (`START_STICKY`), `BOOT_COMPLETED` auto-resume, SIM/Airplane-mode pre-flight checks, and a guided **Setup & Health** checklist.
- **SMS Inbox Recovery Sync:** Automatically recovers missed M-Pesa confirmations from `Telephony.Sms.Inbox` on startup or with one-tap **Sync SMS** so no customer payment is ever skipped.

---

## Privacy & Zero-Secrets Architecture

- **100% On-Device Processing:** All M-Pesa SMS messages, customer phone numbers, bundle rules, and execution logs stay exclusively on your Android device in local Room & DataStore storage.
- **No External Backend / No Analytics:** The app makes zero network calls to third-party servers.
- **Secret Hygiene:** `.env`, signing keystores (`*.jks`, `*.keystore`), and `local.properties` are strictly excluded via [`.gitignore`](.gitignore). See [SECURITY.md](SECURITY.md) for details.

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material Design 3
- **Persistence:** Room Database (KSP) + Jetpack DataStore Preferences
- **Background & System Integration:** Foreground Service (`specialUse`), `BroadcastReceiver` (`SMS_RECEIVED`, `BOOT_COMPLETED`), `NotificationListenerService`, `AccessibilityService`, `TelephonyManager` / `SubscriptionManager`

---

## Getting Started (Build from Source)

### Prerequisites
- Android Studio (Ladybug or newer) / JDK 17+
- Android SDK 36 (minSdk 24 / Android 7.0+)

### 1. Clone & Configure Local Environment
```bash
git clone https://github.com/<your-username>/bingwa-sokoni.git
cd bingwa-sokoni
```
*(Optional)* If you customize secrets locally via the Secrets Gradle Plugin, copy `.env.example` to `.env`—never commit `.env`:
```bash
cp .env.example .env
```

### 2. Run Unit Tests
```bash
./gradlew :app:testDebugUnitTest --tests com.example.MpesaParserAndUssdTest
```

### 3. Build Debug APK
```bash
./gradlew :app:assembleDebug
```
The output APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.

---

## First-Time Phone Setup (Android 13+)

1. Install the APK on your Android phone with your Safaricom Bingwa Sokoni SIM inserted.
2. If sideloaded outside Google Play, Android 13+ restricts Accessibility and Notification Listener toggles by default:
   - Open **Settings → Apps → Bingwa Sokoni → ⋮ (top-right) → Allow restricted settings**.
3. Open **Bingwa Sokoni → Setup** and enable all **6 Uptime Guards**:
   - SMS Access (`RECEIVE_SMS`, `READ_SMS`)
   - Phone & Dual-SIM (`CALL_PHONE`, `READ_PHONE_STATE`)
   - USSD Menu Auto-Responder (Accessibility)
   - Backup Notification Reader
   - Unrestricted Battery Optimization
   - Service & Alert Notifications
4. Review your `*180*5#` steps in the **Bundles** tab and tap **Start** on the **Control** tab to begin live fulfillment.

---

## Contributing

Contributions from the Kenyan developer & Bingwa agent community are warmly welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening an issue or pull request.

## Disclaimer

Bingwa Sokoni is an independent open-source utility and is **not affiliated with, endorsed by, or sponsored by Safaricom PLC or M-Pesa**. Users are responsible for complying with carrier terms of service and verifying their `*180*5#` USSD menu steps inside the app's **Bundles** tab whenever Safaricom updates menu structures.

## License

Licensed under the [MIT License](LICENSE).
