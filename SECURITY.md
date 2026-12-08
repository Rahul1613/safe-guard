# Security Policy

## Supported Versions

| Version | Supported |
| --- | --- |
| 1.0.x | Yes |

## Security Architecture Highlights

- **Encrypted PIN & Local Vault:** Real and Duress PINs are stored via `EncryptedSharedPreferences` and Android Keystore (`AES-256-GCM`). Captured photo and audio evidence is encrypted locally on-device.
- **Emergency-Only Network Transmission:** Live GPS coordinates, battery level, and display name are transmitted to Firebase Firestore only when Live Tracking is enabled during an active SOS or Safe Walk session, protected by Firebase Anonymous Auth and Firestore security rules.
- **No Ad Trackers or Background Harvesting:** SafeGuard contains zero advertising SDKs and does not sell or share user data.

## Reporting a Vulnerability

If you discover a security vulnerability, please **do not** open a public GitHub issue. Instead:

1. Open a private security advisory on GitHub (`Security -> Advisories -> Report a vulnerability`), or
2. Contact the repository maintainer directly via GitHub (`@Rahul1613`) with:
   - Steps to reproduce the issue
   - Affected Android version / device model
   - Potential impact assessment

We aim to acknowledge reports within 48 hours and release fixes promptly.
