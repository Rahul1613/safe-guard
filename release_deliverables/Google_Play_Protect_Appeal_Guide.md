# Google Play Protect Official Appeal & Whitelisting Guide
**Package Name:** `com.safeguard.app`  
**App Name:** SafeGuard (Offline Personal, Road & Medical Safety System)  
**Goal:** Permanently eliminate the "Blocked by Play Protect" warning when sharing the APK directly with users.

---

## 1. Official Google Whitelisting Link
Google provides an official, free dispute form for developers whose safety/utility apps get falsely flagged by Play Protect's heuristic scanners:
👉 **[Google Play Protect Appeal Submission Form](https://support.google.com/googleplay/android-developer/contact/protectappeals)**

---

## 2. What to Fill in the Appeal Form

| Field | Exact Value to Enter |
| :--- | :--- |
| **Developer Name:** | Rahul / SafeGuard Safety Initiative |
| **Developer Email:** | Your primary Google / Gmail address |
| **Application Package Name:** | `com.safeguard.app` |
| **APK Download URL / File:** | Upload `/Users/rahul/Desktop/women safety device/release_deliverables/SafeGuard.apk` (or upload it to a Google Drive link and provide the public link) |

### Justification / Explanation (Copy & Paste this exact text):
```text
Dear Google Play Protect Security Team,

Our application, SafeGuard (package name: com.safeguard.app), is a dedicated personal physical safety, emergency SOS, and vehicle accident detection application built for women, elderly individuals, and commuters.

During direct APK testing with closed testers, Google Play Protect triggers a generic heuristic block due to the presence of:
1. AccessibilityService (Used EXCLUSIVELY for listening to physical hardware Volume Up + Volume Down hold events while the device screen is locked in a pocket/bag during an attack).
2. SEND_SMS & CALL_PHONE (Used EXCLUSIVELY to dispatch real-time GPS coordinates and place emergency calls to pre-configured trusted family contacts when the user is in severe peril or unconscious following a vehicle crash).

Privacy & Security Guarantees:
- SafeGuard does NOT read, capture, intercept, or log any on-screen text, typed passwords, or keystrokes (canRetrieveWindowContent is strictly set to false).
- The application contains ZERO third-party advertising SDKs, ZERO telemetry trackers, and operates 100% on-device with AES-256-GCM local encryption.
- SafeGuard does not engage in stalkerware, phishing, or background keystroke logging.

We respectfully request a manual security scan and whitelisting of our production-signed APK so that our emergency safety testers can install the application without false-positive blocking.

Thank you,
SafeGuard Security & Development Team
```

---

## 3. Timeline & What Happens Next
1. Google's Android Security Team manually scans the APK in their automated malware sandbox.
2. Within **24 to 48 hours**, they confirm whether the app contains malicious payload (which it does not).
3. Once approved, Play Protect updates its global definition hash.
4. **Result:** Anyone who receives `SafeGuard.apk` via WhatsApp can tap and install it normally—Play Protect will allow it without showing the red blocking screen.
