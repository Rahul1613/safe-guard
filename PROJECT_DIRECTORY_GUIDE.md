# SafeGuard Project Directory & Master Architecture Guide
**Application Name:** SafeGuard (Offline Personal, Road & Medical Safety System)  
**Package:** `com.safeguard.app`  
**Platform:** Android 8.0+ (Min SDK 26, Target SDK 34)  
**Tech Stack:** Kotlin, Jetpack Compose, Room SQLite, CameraX, Sensors, AES-256-GCM  

---

## 📁 Clean Project Directory Structure

```text
women safety device/
├── app/                                # Android Application Source Code
│   ├── keystore/                       # Production Release Keystores
│   │   └── safeguard-release-key.jks   # 25-Year Validity Official Release Key
│   └── src/
│       ├── main/                       # Production Code (Kotlin & Compose UI)
│       └── test/                       # 83 Automated Unit & Lifecycle Tests
│
├── release_deliverables/               # 🚀 EVERYTHING NEEDED FOR PLAY STORE & LAUNCH
│   ├── SafeGuard.apk                   # Direct-Installable Production Signed APK (~5.4 MB)
│   ├── SafeGuard.aab                   # Official Play Console Release Bundle (~8.4 MB)
│   ├── PlayStore_Submission_Dossier.md # Google Play Forms Answers & 60s Video Script
│   └── SafeGuard_PlayStore_Assets/     # Store Listing Visuals
│       ├── SafeGuard_App_Icon_512x512.png      # 512x512 HD Icon
│       ├── SafeGuard_Feature_Graphic_1024x500.png # 1024x500 Top Banner
│       ├── screenshots/                # 4 High-Converting Device Mockup Screenshots
│       ├── index.html                  # Free Hostable Product Landing Page
│       └── privacy_policy.html         # Hosted Legal Privacy Policy
│
├── marketing_material/                 # 📢 VIRAL MARKETING, PR & PITCH MATERIALS
│   ├── SafeGuard_Marketing_Playbook.md # Strategy, Pitches & WhatsApp/Telegram Broadcasts
│   ├── graphics/                       # Social Media & Print Graphics
│   │   ├── 01_Social_Media_Post_1080x1080.png    # Instagram/LinkedIn Square Post
│   │   ├── 02_Story_WhatsApp_Status_1080x1920.png # WhatsApp Status / Reel Banner
│   │   └── 03_Printable_A4_Safety_Poster.png      # Printable Campus & Hostel Flyer
│   ├── videos/                         # 10 High-Retention Video Scripts
│   │   ├── SafeGuard_10_Marketing_Video_Scripts.md # Complete Director's Cut Scripts
│   │   └── index.html                  # Interactive Visual Video Storyboard Viewer
│   └── presentation/                   # 4-Slide Executive Pitch Deck
│       ├── SafeGuard_Executive_Presentation.pptx  # 16:9 Widescreen PowerPoint Deck
│       └── SafeGuard_Presentation_Viewer.html     # Browser Instant Pitch Deck
│
├── docs/                               # 📚 ARCHITECTURE & LEGAL DOCUMENTATION
│   ├── SPEC.md                         # Technical Specification Document
│   ├── SafeGuard_Complete_App_Documentation.md # Exhaustive Feature & Logic Documentation
│   └── legal/
│       ├── PRIVACY.md                  # Markdown Privacy Policy
│       └── privacy_policy.html         # Web HTML Privacy Policy
│
├── tools/                              # 🛠️ AUTOMATION & GENERATOR SCRIPTS
│   ├── generate_designs.py             # Play Store Mockup & Banner Generator
│   ├── generate_marketing.py           # Marketing Graphics & Posters Generator
│   └── generate_ppt.py                 # Executive 4-Slide PPT Generator
│
├── scripts/                            # QA & Testing Scripts
│   └── emulator_qa_runner.sh           # Emulator Test Automation Harness
│
├── README.md                           # GitHub Project Readme
├── build.gradle.kts                    # Top-Level Gradle Configuration
└── settings.gradle.kts                 # Project Settings & Modules
```

---

## ⚡ Quick Access Guide: Where to Find What You Need

| What You Want to Do | Where to Look |
| :--- | :--- |
| **Install & Test App on Phone** | `release_deliverables/SafeGuard.apk` |
| **Upload to Google Play Console** | `release_deliverables/SafeGuard.aab` |
| **Fill Google Play Permissions Form** | `release_deliverables/PlayStore_Submission_Dossier.md` |
| **Present to Investors / Faculty / Friends** | `marketing_material/presentation/SafeGuard_Executive_Presentation.pptx` |
| **Post on Instagram / WhatsApp** | `marketing_material/graphics/` |
| **Shoot Viral Marketing Reels** | `marketing_material/videos/SafeGuard_10_Marketing_Video_Scripts.md` |
| **Read Complete System Logic** | `docs/SafeGuard_Complete_App_Documentation.md` |
| **Run Automated Tests** | `./gradlew testDebugUnitTest` |
