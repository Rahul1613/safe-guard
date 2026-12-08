# Google Play Console Submission & Reviewer Dossier
**Application Name:** SafeGuard (Women & Personal Emergency Safety System)  
**Package Name:** `com.safeguard.app`  
**Target SDK:** 34 (Android 14) / Min SDK: 26 (Android 8.0)  
**Date of Preparation:** November 29, 2026  

---

## 1. Executive Summary for Google Play Reviewers

SafeGuard is an offline-first, mission-critical personal safety emergency application designed primarily for women and vulnerable individuals facing physical peril, stalkers, medical emergencies, or dangerous situations.

Because emergencies frequently occur when:
1. The victim cannot look at or tap the phone screen,
2. The phone screen is locked or in a pocket/bag,
3. Mobile data or Wi-Fi is unavailable or degraded,

SafeGuard relies on physical hardware triggers (AccessibilityService API for Volume button chord/hold) and carrier SMS dispatch (`SEND_SMS`) to ensure immediate emergency alert delivery.

---

## 2. SMS and Call Log Permission Declaration

### Question: Core Functional Use Case
**Selected Category:**  
`Physical Safety / Emergency Alert` (Direct SMS dispatch during emergency activation)

### Justification Statement (Exact Form Text):
> "SafeGuard is a dedicated personal safety emergency alert app. In critical emergency situations (such as assault, kidnapping, or acute medical distress), cellular mobile data networks are frequently disabled, unavailable, or too slow. The SEND_SMS permission is strictly necessary as the core fallback mechanism to transmit life-saving distress SMS messages containing the user's real-time GPS coordinates directly to their pre-configured emergency contacts without requiring user interaction with the screen once triggered. The app does not read the user's personal inbox or historical SMS messages, and SMS dispatch occurs exclusively upon physical or in-app emergency trigger activation."

### Video Demonstration Link:
- **Hosting URL:** Provide the unlisted YouTube or Google Drive link showcasing physical volume activation and SMS dispatch.
- **Video Script Summary:** (See Section 4 below).

---

## 3. Accessibility Service API Declaration (AccessibilityService)

### Policy Confirmation:
SafeGuard adheres strictly to the Google Play Accessibility Policy by providing a **Prominent In-App Disclosure** prior to guiding the user to Android Settings.

### Prominent In-App Disclosure Text (Displayed in `PermissionWizardScreen`):
> **Title:** Physical Trigger via Accessibility Service  
> **Body:** SafeGuard uses the Android AccessibilityService API exclusively to detect when you press and hold both Volume buttons together for 3 seconds or rapidly press them while the screen is locked, in order to trigger emergency SOS alerts. SafeGuard does NOT monitor, collect, read, or store any on-screen text, typed passwords, keystrokes, personal communications, or user interactions.  
> **Privacy Guarantee:** No keystroke or screen data is ever logged, stored, or transmitted.

### Reviewer Explanation (Exact Form Text):
> "SafeGuard uses an AccessibilityService exclusively for physical key event listening (`KeyEvent.KEYCODE_VOLUME_UP` and `KeyEvent.KEYCODE_VOLUME_DOWN`). This enables victims of violence, harassment, or medical emergencies to trigger an SOS alert discreetly by holding both volume buttons for 3 seconds without having to unlock their device or look at the screen. SafeGuard does not request or use any window content inspection capabilities (`canRetrieveWindowContent` is false), does not capture typed keystrokes, and does not record screen content."

---

## 4. Video Demonstration Script for Play Store Submission

When recording the mandatory demonstration video for Google Play Reviewers, execute the following 60-second sequence:

1. **Step 1: In-App Prominent Disclosure (0:00 - 0:15)**
   - Open SafeGuard on a physical device.
   - Navigate to the Setup Wizard / Permissions screen.
   - Tap "Grant Permission" on the Accessibility Service card.
   - Show the prominent disclosure dialog explaining the 3-second volume button hold trigger and privacy guarantee.
   - Tap "Agree and Open Settings", toggle SafeGuard on in Android Accessibility Settings, and return to the app.

2. **Step 2: SMS Permission Disclosure (0:15 - 0:25)**
   - Tap "Grant Permission" on the SMS card.
   - Show the prominent disclosure explaining emergency coordinate dispatch over carrier SIM.
   - Tap "Agree and Grant" and accept the runtime dialog.

3. **Step 3: Physical Lock Screen Trigger (0:25 - 0:45)**
   - Lock the phone screen.
   - Press and hold both Volume buttons together for 3 seconds.
   - The phone vibrates, screen illuminates with Level 1 / Level 2 emergency countdown.

4. **Step 4: Emergency Dispatch & SMS Delivery (0:45 - 1:00)**
   - Let the countdown expire (or tap Trigger Now).
   - Display the recipient phone (or default messaging app) receiving the SMS:
     *"EMERGENCY SOS! I need help immediately. My live location: https://maps.google.com/?q=..."*
   - End video.

---

## 5. Google Play Data Safety Form Responses

### Data Collection & Sharing Overview:
| Data Type | Collected? | Shared? | Purpose | Ephemeral? |
| :--- | :--- | :--- | :--- | :--- |
| **Approximate & Precise Location** | Yes | Yes (with user's trusted contacts only) | App functionality (Emergency dispatch & SafeWalk tracking) | No (Stored locally on-device for 7 days, then purged) |
| **Name & Phone Number** | Yes | No | App functionality (Contact prioritization) | Stored locally encrypted |
| **Photos / Videos / Audio** | Yes | No | Emergency evidence gathering | Encrypted with AES-256-GCM locally; deleted after 7 days |
| **Contacts** | Yes | No | App functionality (Selecting emergency contacts) | Stored locally only |
| **Device or other IDs** | No | No | N/A | N/A |

### Security Practices:
- **Data Encrypted in Transit:** Yes (All network calls use TLS 1.3 / HTTPS).
- **Data Encrypted at Rest:** Yes (Room Database encrypted / EncryptedSharedPreferences / Jetpack Security MasterKey).
- **Data Deletion Mechanism:** Yes (Users can delete all emergency data, contacts, and evidence directly in-app under Settings -> Clear Safety Data, or by uninstalling).

---

## 6. Release Verification & Keystore Details

- **Keystore Location:** `app/keystore/safeguard-release-key.jks`
- **Key Alias:** `safeguard_key`
- **Validity:** 10,000 days (Through April 2054)
- **Signature Schemes:** APK Signature Scheme v2 & v3 enabled
- **Target SDK:** 34
- **Release AAB Path:** `/Users/rahul/Desktop/SafeGuard.aab`
- **Release APK Path:** `/Users/rahul/Desktop/SafeGuard.apk`
- **Privacy Policy URL:** Host `/Users/rahul/Desktop/privacy_policy.html` on GitHub Pages, Firebase Hosting, or your personal domain and paste into Play Console Store Listing.
