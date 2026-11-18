# SafeGuard — Women Safety App Specification

> **Source**: Antigravity Build Prompt & Product Specification  
> **Package**: `com.safeguard.app`  
> **Platform**: Native Android (Kotlin, Jetpack Compose, MinSdk 26, TargetSdk 34+)

---

## PART 1 - MASTER SPECIFICATION

### 1.1 Role and Goal
SafeGuard is a production-quality personal safety app built with Kotlin and Jetpack Compose.
- **Level 1 (Uncomfortable)**: User presses the phone's volume button 2–3 times. The app silently alerts her saved emergency contacts with a preset message and a live location link.
- **Level 2 (Danger / Emergency)**: If she presses 4 or more times, the app escalates immediately: sounds a loud siren at maximum volume, auto-calls emergency contacts in priority order, and continuously sends location updates and captures evidence.
- **Reliability Guarantee**: Must be reliable with the screen off, with the app closed / killed, and across aggressive OEM battery managers (Xiaomi/MIUI, Oppo/ColorOS, Vivo/Funtouch, Samsung/OneUI). Reliability beats features: never fail silently; always log failures and fall back to another channel.

---

### 1.2 Hard Constraints
1. **Zero Budget**: Free services only. No Twilio, MSG91, WhatsApp Business API, Google Maps billing, Firebase Cloud Functions, or Firebase Storage. No credit card required.
2. **Platform & Stack**: Native Android, Kotlin, minSdk 26 (Android 8.0 Oreo), targetSdk 34 (Android 14) or latest stable, Jetpack Compose, Material 3, Coroutines & Flow, Room, DataStore, WorkManager, Hilt.
3. **Power Button Limitation**: Android OS does not permit non-system apps to override or intercept the power button. Use **VOLUME UP** and **VOLUME DOWN** keys only.
4. **Privacy**: Contacts, PIN, and settings remain strictly on-device. The PIN is stored only as a salted cryptographic hash (PBKDF2 with HMAC-SHA256). Nothing is uploaded except alert telemetry during an active alert session.
5. **Honesty in UI**: Where an alert channel cannot be 100% guaranteed (e.g. WhatsApp auto-tap via Accessibility, Telegram bots), the app settings must transparently state this and treat SMS and phone calls as the primary guaranteed channels.
6. **Code Quality**: Strict MVVM + Clean Architecture, single responsibility per class, no hardcoded strings (`res/values/strings.xml` for all text), no secrets committed to git (`local.properties` and `BuildConfig`), KDoc on public classes, comprehensive unit tests for the trigger state machine and PIN logic.

---

### 1.3 Working Method
- Built in sequential phases (Phases 1 to 10). Finish and verify each phase before proceeding.
- Each phase delivers: files created, run instructions, manual test script, and known limitations.
- If an Android constraint prevents direct behavior, provide honest fallbacks.
- Never request unneeded permissions. Each dangerous permission requires an in-app rationale screen in plain language.

---

### 1.4 Tech Stack Matrix
| Layer | Technology Choice |
|---|---|
| **Language / UI** | Kotlin 1.9+, Jetpack Compose, Material 3, Navigation Compose |
| **Architecture** | MVVM + Repository Pattern, Hilt Dependency Injection, Coroutines + StateFlow |
| **Local Data** | Room Database (contacts, alert logs, sessions), DataStore Preferences (settings), EncryptedSharedPreferences / Android Keystore (PIN hash) |
| **Trigger Engine** | `AccessibilityService` key-event filter (primary), `ForegroundService` with Shake Detection & `MediaSession` (secondary), Glance Panic Widget, Quick Settings Tile, In-app SOS button |
| **SMS** | `SmsManager` (user's own SIM card via subscription ID, zero backend, works offline) |
| **Phone Calls** | `Intent.ACTION_CALL` with `CALL_PHONE` permission |
| **WhatsApp** | Mode A: Pre-filled `whatsapp://` intent. Mode B (opt-in): AccessibilityService auto-clicks Send |
| **Telegram** | Telegram Bot API over HTTPS (free): `sendMessage`, `sendLocation`, `sendDocument`, `sendVoice` |
| **Location** | Google Fused Location Provider (high accuracy, foreground service with `FOREGROUND_SERVICE_LOCATION`) |
| **Live Tracking** | Firebase Spark Plan: Anonymous Auth + Firestore document + Firebase Hosting static Leaflet/OSM tracking page |
| **Maps / Nearby** | `osmdroid` (OpenStreetMap) + Overpass API (police, hospitals, pharmacies) with offline caching |
| **Evidence** | CameraX silent still capture + MediaRecorder AAC audio clips saved in encrypted app storage, optional Telegram backup |
| **OCR** | ML Kit on-device Text Recognition (cab/auto license plate capture) |
| **Testing** | JUnit 5 / JUnit 4, Turbine, MockK, AndroidX Test, Device Test Matrix |

---

### 1.5 Target Project Structure
```text
app/src/main/java/com/safeguard/app/
├── di/                                # Hilt dependency injection modules
│   ├── DatabaseModule.kt
│   ├── RepositoryModule.kt
│   └── NetworkModule.kt
├── data/
│   ├── local/
│   │   ├── db/                        # Room Database, DAOs, Entities
│   │   │   ├── SafeGuardDatabase.kt
│   │   │   ├── ContactDao.kt
│   │   │   ├── AlertSessionDao.kt
│   │   │   └── ChannelResultDao.kt
│   │   ├── preferences/               # DataStore Settings
│   │   │   └── AppPreferences.kt
│   │   └── security/                  # Encrypted storage & PBKDF2 PIN hashing
│   │       └── SecurePinStorage.kt
│   ├── remote/
│   │   ├── TelegramApi.kt
│   │   ├── OverpassApi.kt
│   │   └── FirestoreTracker.kt
│   └── repository/
│       ├── ContactRepositoryImpl.kt
│       ├── SettingsRepositoryImpl.kt
│       ├── AlertRepositoryImpl.kt
│       └── PlacesRepositoryImpl.kt
├── domain/
│   ├── model/
│   │   ├── Contact.kt
│   │   ├── AlertLevel.kt
│   │   ├── AlertSession.kt
│   │   ├── Settings.kt
│   │   └── ChannelResult.kt
│   ├── trigger/
│   │   ├── PressCounter.kt            # Pure Kotlin state machine for button presses
│   │   └── TriggerSource.kt           # VOLUME_KEY, SHAKE, WIDGET, TILE, IN_APP
│   ├── alert/
│   │   ├── AlertOrchestrator.kt
│   │   └── sender/                    # ChannelSenders (SMS, WhatsApp, Telegram, Call)
│   │       ├── SmsSender.kt
│   │       ├── WhatsAppSender.kt
│   │       ├── TelegramSender.kt
│   │       └── CallSender.kt
│   └── pin/
│       └── PinManager.kt              # Real PIN, Duress PIN, PBKDF2 hashing, Rate Limiting
├── service/
│   ├── SafeGuardAccessibilityService.kt # Volume key filter & WhatsApp auto-send
│   ├── AlertForegroundService.kt        # Active alert lifecycle, location updates, retries
│   ├── GuardForegroundService.kt        # Keep-alive, shake sensor listener, MediaSession
│   ├── SirenController.kt               # STREAM_ALARM max volume looping siren & wakelock
│   └── FakeCallService.kt               # Realistic incoming call overlay & audio playback
├── receiver/
│   ├── BootReceiver.kt                  # Autostart guard service on device boot
│   ├── BatteryReceiver.kt               # 5% low battery emergency SMS alert
│   └── SmsSentReceiver.kt               # SMS Sent & Delivered PendingIntent tracking
├── widget/
│   └── SafeGuardPanicWidget.kt          # Glance AppWidget for instant 1-tap / hold panic
├── tile/
│   └── SafeGuardTileService.kt          # Quick Settings pull-down tile
└── ui/
    ├── onboarding/                      # 7-step wizard (welcome, contacts, msgs, PINs, perms, brand, test)
    ├── contacts/                        # Emergency contacts management screen
    ├── home/                            # Protection status card, SOS button, Quick tiles
    ├── alert/                           # Countdown screen, active siren & PIN cancel screen
    ├── settings/                        # All app settings, triggers, SIM, privacy
    ├── safewalk/                        # Walk timer with automatic timeout escalation
    ├── fakecall/                        # Fake incoming call trigger & customizer
    ├── nearby/                          # OSM Map with police, hospitals & emergency call buttons
    └── theme/                           # Material 3 colors, typography, shapes

web/tracking/                            # Static Firebase Hosting Leaflet tracking web client
├── index.html
├── app.js
└── styles.css
```

---

## PART 2 - FEATURE SPECIFICATION

### 2.1 Onboarding Flow (First Run)
1. **Screen 1: Welcome**: Overview of Level 1 (discreet/silent 2–3 presses) and Level 2 (danger/siren/calls 4+ presses).
2. **Screen 2: Emergency Contacts**: Add 1 to 5 contacts (name, phone number, priority order 1–5, optional Telegram chat ID). Pick via contact picker or enter manually.
3. **Screen 3: Preset Messages**:
   - Level 1 template: `"I am travelling and feel unsafe. Please track me."`
   - Level 2 template: `"EMERGENCY! I need help right now."`
   - Both customizable by user.
4. **Screen 4: PIN & Duress PIN**:
   - Set 4–6 digit Real PIN.
   - Set different 4–6 digit Duress PIN.
   - Plain explanation: Duress PIN looks identical to a cancel on screen, but secretly keeps tracking, audio recording, and alerts contacts that the user was forced to cancel.
5. **Screen 5: Permission Wizard**: Single permission per screen with friendly plain-language rationale:
   - SMS (`SEND_SMS`)
   - Phone Calls (`CALL_PHONE`, `READ_PHONE_STATE`)
   - Location (Precise foreground, then Background location)
   - Notifications (`POST_NOTIFICATIONS`)
   - Microphone (`RECORD_AUDIO` for evidence)
   - Camera (`CAMERA` for evidence)
   - Contacts (`READ_CONTACTS`)
   - Display Over Other Apps (`SYSTEM_ALERT_WINDOW` for fake call)
   - Accessibility Service (detect volume button presses while screen is off/locked)
   - Ignore Battery Optimizations (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`)
6. **Screen 6: Brand-Specific Guide**:
   - Targeted guidelines based on `Build.MANUFACTURER`:
     - Xiaomi / POCO: Autostart, Battery Saver "No restrictions"
     - Oppo / Realme: Allow background running, Auto-launch
     - Vivo / iQOO: High background power consumption allowed
     - Samsung: "Never sleeping apps", Auto-restart
   - Direct intent deep links to vendor settings pages where possible.
7. **Screen 7: Trigger Self-Test**:
   - User presses Volume button 3 times. Screen displays `"Trigger detected! (Test Mode - no messages sent)"`.

---

### 2.2 Trigger Engine (Core Reliability Component)
- Implemented as `PressCounter`, a pure Kotlin class testable with a mock/fake clock.
- **Press Sequence Window**: 1.5 seconds (configurable 1.0 – 3.0 s) after the last press.
- **Level 1 Trigger**: 2 or 3 presses followed by window expiry.
- **Level 2 Trigger**: 4 or more presses fires **immediately** (no waiting for window timeout).
- **Escalation**: If Level 1 is already active and any new trigger occurs within 10 minutes, escalate to Level 2 immediately.
- **Single Press**: Ignored for alerts (volume adjustment proceeds normally). Key events are not swallowed unless a 2+ press sequence is underway.
- **Debouncing**: Ignore repeat events (`event.repeatCount > 0`) and long presses.
- **Haptic Confirmation**: Single haptic pulse for each accepted press; distinct double pulse when an alert level triggers.
- **In-App SOS / Widget / Tile**: Single tap starts Level 1; long-press (2s) starts Level 2.
- **Shake Detection**: Optional sensor listener; 3 strong shakes within 2 seconds registers as 3 presses.
- **Volume Key Capture**:
  - Primary: `AccessibilityService` (`flagRequestFilterKeyEvents`, `canRequestFilterKeyEvents="true"`). Intercepts `KEYCODE_VOLUME_UP` and `KEYCODE_VOLUME_DOWN`.
  - Secondary fallback: `GuardForegroundService` with `MediaSession` and silent looping audio track.
- **Home Status Card**:
  - Green: "Protection active" (both Accessibility & Guard Service running).
  - Red: "Protection not working: tap to fix" (service disabled or permission revoked).
- **Boot Recovery**: `BootReceiver` restarts `GuardForegroundService` upon system reboot (`RECEIVE_BOOT_COMPLETED`).

---

### 2.3 Level 1 Alert — Uncomfortable (2–3 Presses)
1. Immediately launches `AlertForegroundService` (type `location`).
2. Shows a persistent, discreet ongoing notification.
3. Vibrates and displays a full-screen **8-second cancel countdown**: `"Sending alert... Cancel with PIN"`.
   - Real PIN cancels alert and sends nothing.
   - Duress PIN triggers silent alert mode.
4. If countdown expires:
   - High-accuracy GPS location obtained (falls back to last known location if no fix within 8s).
   - Generates unique tracking session token.
   - Sends multipart SMS via `SmsManager` to all emergency contacts: preset text + Google Maps link (`https://maps.google.com/?q=LAT,LNG`) + live tracking link (`https://YOUR-PROJECT.web.app/t/{token}`).
   - Sends Telegram alert and location (if enabled).
   - Pre-fills WhatsApp intent (or auto-sends if Mode B enabled).
5. Updates location to live tracking page every 15 seconds.
6. Sends fresh SMS with updated location every 2 minutes (configurable).
7. Tracks SMS delivery with `PendingIntent` for Sent and Delivered callbacks. Retries failed SMS up to 3 times with 5-second backoff. Logs all channel results in Room.

---

### 2.4 Level 2 Alert — Danger / Emergency (4+ Presses)
1. **Instant Execution**: No cancel countdown for siren and phone calls.
2. **Loud Siren**:
   - `STREAM_ALARM` audio stream, volume forced to 100%.
   - Loops audio continuously holding partial `WAKE_LOCK`.
   - Listens to volume key changes; re-forces to max if attacker attempts to lower volume.
   - Siren silences **only** with Real PIN or Duress PIN.
3. **Auto-Call Sequence**:
   - Dials Contact #1 via `Intent.ACTION_CALL`.
   - Uses `TelephonyCallback` / `PhoneStateListener` to monitor call duration.
   - If call ends in under 20 seconds (unanswered or rejected), auto-dials Contact #2, then #3, then loops once.
   - Call sequence terminates once a call lasts 20 seconds or longer.
   - Enables device speakerphone (`AudioManager.setSpeakerphoneOn(true)`).
4. **Emergency SMS & Telegram**:
   - Sends high-priority message: `"EMERGENCY! I need help right now. Live location: <link>"`.
5. **Flashlight Strobe**: Toggles camera flash via `CameraManager.setTorchMode` in strobe frequency.
6. **Automatic Evidence Recording**: Starts background audio capture and periodic photos.
7. **Quick Helpline Dials**: Direct buttons for 112, 1091 (Women Helpline), 100.

---

### 2.5 Messaging Channels Details
- **SMS (Primary, Offline, Guaranteed)**:
  - Uses `SmsManager.getSmsManagerForSubscriptionId(simSubId)` to respect dual-SIM selection.
  - Multi-part message segmentation via `divideMessage()`.
  - Includes user name, timestamp, preset text, maps link, tracking link.
- **WhatsApp (Best Effort)**:
  - Mode A (Default): Opens `whatsapp://send?phone=NUMBER&text=ENCODED`. User taps send once.
  - Mode B (Opt-in Accessibility): Detects WhatsApp chat screen and automatically clicks Send button (id/content description). 6-second timeout; fails gracefully without blocking other channels.
- **Telegram (Free, Automated)**:
  - HTTPS requests to `https://api.telegram.org/bot<TOKEN>/...`.
  - Methods: `sendMessage`, `sendLocation`, `sendDocument`, `sendVoice`.
  - Dynamic pairing via bot deep link `t.me/Bot?start=TOKEN` and QR code.

---

### 2.6 Phone Calls
- Uses `Intent.ACTION_CALL` with `CALL_PHONE` permission.
- Starts from foreground service or active Alert Activity with `FLAG_ACTIVITY_NEW_TASK`.
- Full-screen notification intent ensures reliable launch over lock screen.
- Speakerphone enabled on connect.

---

### 2.7 Live Tracking System (Firebase Spark)
- Random 128-bit base64url token per session.
- Document: `sessions/{token}`
  - Fields: `lat`, `lng`, `accuracy`, `speed`, `battery`, `level` (1 or 2), `status` ('active' | 'ended'), `updatedAt` (server timestamp), `userName`.
- Static web page (`web/tracking/`) hosted on Firebase Hosting:
  - Leaflet + OpenStreetMap renderer.
  - Real-time updates via Firestore JS SDK `onSnapshot`.
  - Status display: battery %, speed, last updated time.
  - Auto-stale indicator after 30 minutes without updates.
- Firestore Security Rules:
  - `allow get: if true;` (anyone with token can view)
  - `allow list, query: if false;` (cannot enumerate sessions)
  - `allow create, update: if request.auth.uid == request.resource.data.ownerUid;`
  - `allow delete: if false;`

---

### 2.8 PIN and Duress PIN Security
- **Salted PBKDF2 with HMAC-SHA256**: 100,000 iterations, 32-byte salt, stored securely.
- **Real PIN**: Stops siren, stops tracking, ends session, sends `"I am safe now"` notification to contacts.
- **Duress PIN**:
  - UI mimics a successful cancellation exactly (siren stops, UI shows "Alert Cancelled", notification dismisses).
  - Secretly enters `ACTIVE_SILENT` state:
    - Continues background GPS tracking and Firestore sync every 60s.
    - Continues silent audio/photo evidence capture.
    - Sends covert SMS to contacts: `"Duress code used - she may be forced to cancel. Treat this as real danger."`
- **Rate Limiting**: 5 consecutive incorrect attempts triggers a 30-second lockout. Wrong PIN entries during an active siren do not stop or quiet the siren.

---

### 2.9 Extra Safety Features
- **Fake Incoming Call**: Full-screen simulated incoming call UI with caller name/photo (e.g. "Dad" or "Office"). Plays recorded voice clip when answered.
- **Safe Walk Timer**: Countdown timer (5–120 min). If user does not enter PIN before time expires, a 30s challenge is presented. Failure to enter PIN escalates immediately to Level 2.
- **Low Battery Alert**: At 5% battery, sends single SMS with last known coordinates and battery status.
- **Check-in Reminder**: Scheduled check-in notification; failure to acknowledge within 10 minutes triggers Level 1 alert.
- **Cab/Auto License Plate OCR**: On-device camera capture with ML Kit text recognition; instantly extracts plate number and shares via SMS/Telegram.
- **Nearby Emergency Services**: `osmdroid` map displaying nearest police stations, hospitals, and pharmacies queried via Overpass API with local SQLite/Room caching.
- **Multi-Language**: Full English, Hindi, and Marathi localization via `res/values/strings.xml`, `res/values-hi/`, `res/values-mr/`.
- **Silent Mode**: Stealth configuration suppressing vibrations and displaying innocuous notification ("System sync in progress").

---

### 2.10 Evidence Recording
- Foreground service with `camera|microphone` types.
- Audio: 30-second AAC clips recorded consecutively up to configured limit.
- Photos: Silent still captures alternating rear/front cameras every 20 seconds.
- Storage: AES-256 encrypted internal storage; queued for upload to user's private Telegram chat.

---

## PART 3 - IMPLEMENTATION PHASES

- **Phase 1**: Project setup and data layer (Hilt, Room, DataStore, Entities, Repositories, PinManager PBKDF2 + tests, Onboarding screens 1–4).
- **Phase 2**: Permission wizard & home screen (Screens 5–7, brand battery guide, self-test, home status card, SOS button, settings screen, self-check).
- **Phase 3**: Trigger engine (`PressCounter` state machine + tests, `SafeGuardAccessibilityService`, `GuardForegroundService`, `Glance` widget, Quick Settings tile).
- **Phase 4**: Level 1 alert (`AlertOrchestrator`, `AlertForegroundService`, 8s countdown, SMS + Tracking link, WhatsApp, Telegram, Alert Log).
- **Phase 5**: Level 2 alert (Instant escalation, `STREAM_ALARM` siren, auto-call sequence, torch strobe, duress PIN handling).
- **Phase 6**: Live tracking (Firebase Spark, FirestoreTracker, Leaflet web client, security rules).
- **Phase 7**: Fake call, Safe Walk timer, low battery alert, check-in reminder.
- **Phase 8**: Evidence capture (CameraX, audio recording, encrypted storage) & WhatsApp auto-send.
- **Phase 9**: Nearby help (`osmdroid` + Overpass), cab plate OCR (ML Kit), Hindi/Marathi localization.
- **Phase 10**: Hardening, unit/instrumented tests, `PRIVACY.md`, `README.md`, R8 signed release APK.

---

## PART 4 - VERIFICATION & DEMO READINESS
- Volume key trigger operates with screen off and locked.
- 5 presses triggers max siren + auto-call sequence.
- Duress PIN secretly continues tracking and alerts contacts of duress.
- Works across Xiaomi, Samsung, Oppo, Vivo.
