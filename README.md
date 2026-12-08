# SafeGuard — Production-Ready Personal Safety Platform

SafeGuard is an offline-first, production-ready personal safety Android application built in Kotlin and Jetpack Compose. Engineered for women, solo travelers, and vulnerable individuals, SafeGuard operates reliably even when the device is locked, the screen is turned off, or cellular internet is completely unavailable.

---

## 🛡️ Key Capabilities

| Feature | Description |
|---|---|
| **Discreet Level 1 Alert** | Rapid volume press (2–3 clicks) triggers an 8-second countdown before sending silent SMS with GPS coordinates and live tracking link. |
| **Emergency Level 2 Alert** | Rapid volume press (4+ clicks) forces 100% volume alarm siren, flashlight strobe, auto-call sequence across contacts, and continuous tracking. |
| **Duress PIN Protection** | Entering the duress code secretly fakes cancellation in the UI while continuing silent GPS tracking, evidence capture, and alerting contacts. |
| **Hardware Volume Engine** | Intercepts physical volume keys with zero screen lag via `AccessibilityService` even when screen is locked. |
| **Live Web Tracking** | Real-time Leaflet/OpenStreetMap web dashboard synchronized via Firebase Firestore with zero hosting costs. |
| **Fake Incoming Call** | Full-screen simulated incoming phone call with synthesized voice conversation to escape uncomfortable situations. |
| **Safe Walk Timer** | Countdown timer (5–120 min) with a 30-second challenge window; escalates automatically to Level 2 if PIN is not entered. |
| **Cab / Auto Safety OCR** | On-device ML Kit text recognition to snap and verify vehicle license plates, instantly notifying contacts. |
| **Nearby Emergency Services** | OpenStreetMap (`osmdroid`) + Overpass API map showing nearest police stations, hospitals, and pharmacies with offline caching. |
| **Evidence Recording** | MediaRecorder 30s AAC clips and CameraX alternating rear/front snapshots stored in AES-256-GCM encrypted internal storage. |
| **Multi-Language Support** | Full native localization in English, हिन्दी (Hindi), and मराठी (Marathi). |

---

## 🏛️ Architecture Overview

```mermaid
flowchart TD
    subgraph TriggerLayer["Trigger & Ingestion Layer"]
        A[Volume Button Presses] --> B[AccessibilityService Filter]
        C[In-App SOS Button] --> D[TriggerManager State Machine]
        E[Glance Widget / Tile] --> D
        B --> D
    end

    subgraph CoreEngine["Core Orchestration Engine"]
        D -->|2-3 Presses| F[Level 1 Alert Flow]
        D -->|4+ Presses| G[Level 2 Emergency Flow]
        F --> H[8s Countdown Screen]
        H -->|Not Cancelled| I[AlertOrchestrator]
        G -->|Instant Execution| I
    end

    subgraph DispatchLayer["Emergency Dispatch Channels"]
        I --> J[SmsManager Multipart SMS]
        I --> K[CallOrchestrator Auto-Dialer]
        I --> L[SirenPlayer & TorchStrobe]
        I --> M[Firestore Live Tracker]
        I --> N[WhatsApp Mode A/B Sender]
        I --> O[Telegram Bot API]
        I --> P[EvidenceCoordinator]
    end

    subgraph SecurityLayer["Data & Security Layer"]
        Q[Room SQLite Database]
        R[DataStore Preferences]
        S[Android Keystore AES-256-GCM]
        T[PBKDF2 Salted PIN Hasher]
        P --> S
        I --> Q
    end
```

---

## 📱 Hardware Triggers & Alert Levels

### Level 1: Discreet / Uncomfortable (2–3 Volume Presses)
- **Trigger**: Press either volume up or volume down 2–3 times within a 1.5-second rolling window.
- **Cancel Window**: Displays an 8-second visual countdown with haptic feedback.
- **Action**: Silently dispatches a multipart SMS to all emergency contacts containing your message, Google Maps pin, and a live web tracking link.
- **Tracking**: Updates GPS coordinates to Cloud Firestore every 15 seconds.

### Level 2: Danger / Emergency (4+ Volume Presses)
- **Trigger**: Press either volume button 4 or more times, or hold the in-app SOS button for 2 seconds.
- **Instant Execution**: No cancellation window.
- **Siren**: Synthesized alternating two-tone siren (800 Hz / 1200 Hz) routed through `STREAM_ALARM` at forced 100% volume.
- **Torch Strobe**: High-frequency strobe light via `CameraManager.setTorchMode`.
- **Auto-Call Sequence**: Dials Contact #1 via `Intent.ACTION_CALL`. If unanswered after 20 seconds, automatically rolls over to Contact #2, then #3, and repeats.
- **Evidence Capture**: Silently captures alternating front/rear photos every 20 seconds and records consecutive 30-second AAC audio clips in encrypted local storage.

### Duress PIN Protocol
- **Real PIN**: Stops siren, ends call sequence, cancels alerts, and notifies contacts that you are safe.
- **Duress PIN**: Feigns normal cancellation in the UI and silences the siren, but secretly maintains background GPS tracking, audio capture, and sends a covert alert to your contacts: *"Duress code used - she may be forced to cancel. Treat this as real danger."*

---

## 🔋 OEM Battery Reliability Guidelines

Aggressive background battery managers on Chinese OEM ROMs can terminate background services unless configured properly. SafeGuard includes interactive guides for:

### Xiaomi / Redmi / POCO (MIUI / HyperOS)
1. Open **Security** -> **Manage Apps** -> **SafeGuard**.
2. Turn **Autostart** ON.
3. Under **Battery Saver**, select **No Restrictions**.
4. In Recent Apps overview, long-press SafeGuard and tap the **Lock** icon.

### Samsung (One UI)
1. Open **Settings** -> **Battery and Device Care** -> **Battery**.
2. Tap **Background usage limits** -> **Never sleeping apps**.
3. Add **SafeGuard**.

### Oppo / Realme (ColorOS / Realme UI)
1. Open **Settings** -> **Apps** -> **SafeGuard**.
2. Enable **Auto-launch** and **Secondary launch**.
3. Under **Battery**, enable **Allow background activity**.

### Vivo / iQOO (Funtouch OS)
1. Open **iManager** -> **App Manager** -> **Autostart**.
2. Enable SafeGuard.
3. In **Settings** -> **Battery**, tap **High background power consumption** and allow SafeGuard.

---

## 🛠️ Building & Testing

### Prerequisites
- JDK 17 (`/opt/homebrew/opt/openjdk@17` or standard Java 17)
- Android SDK 35 (`minSdk 26`, `targetSdk 35`)

### Running Unit Tests & Lint
```bash
./gradlew testDebugUnitTest lintDebug
```

### Building Debug APK
```bash
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

### Building Minified Release APK & AAB
```bash
./gradlew assembleRelease bundleRelease
# Output: app/build/outputs/apk/release/app-release.apk
```

---

## License, Security & Privacy
- **License:** Distributed under the [MIT License](LICENSE).
- **Privacy Policy:** See [docs/legal/PRIVACY.md](docs/legal/PRIVACY.md) and [privacy_policy.html](privacy_policy.html).
- **Security:** See [SECURITY.md](SECURITY.md) for responsible disclosure guidelines.
- **Contributing:** See [CONTRIBUTING.md](CONTRIBUTING.md) before opening pull requests.
