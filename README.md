# Peter James Android Apps

Native Android applications built for clinical and community care at the Peter James Centre.

## Apps in This Repository

### 1. WeBuilt (`webuilt/`)
Visual Co-Op Delirium Support App — a zero-fail, offline-first Jetpack Compose tablet application designed for **Xiaomi Redmi Pad 2 Pro** (12.1-inch 16:10, 2560×1600, Android 15 / HyperOS 2.0) and **Redmi Smart Pen** co-op sessions between bedbound patients and volunteers/care companions.

#### Key Clinical & Hardware Guardrails
- **Bottom-75% Ergonomic 4×3 Canvas**: Keeps all 12 anchor tiles comfortably within ~122mm vertical reach for bedbound patients, with ≥34mm × 44mm touch targets and 8dp grid spacing.
- **Zero-Fail Sandbox**: Additive-only canvas during patient sessions with no destructive delete icons or error dialogs.
- **WCAG AAA High-Contrast Themes**: *Warm Parchment* (`#FAF8F5` / `#1A1A1A`) for daytime and *Slate Calming* (`#0F172A` / `#F8FAFC`) for nighttime sundowning.
- **Hybrid Touch + Redmi Smart Pen Co-Op Drawing**: Low-level `awaitPointerEventScope` dual-pointer tracking (250ms hold disambiguation, palm rejection during stylus activity, Centripetal Catmull-Rom tremor smoothing, pressure-modulated 8dp–18dp stroke width, and proactive auto-latching).
- **Spatial SoundPool Foley (No Vibration Motors)**: Low-latency stereo-panned acoustic feedback across the Redmi Pad 2 Pro's quad speakers (`SensoryFoleyEngine`).
- **Complete Offline Guarantee**: No `INTERNET` permission; all photos (`.jpg`), voice memos (`.m4a`), and Room SQLite state stay in local `context.filesDir`.
- **Discharge Sanitization**: Hidden 3000ms top-left Caregiver Drawer includes an atomic "Clear Patient Data" purge that wipes all Room rows and local media files.

#### Xiaomi HyperOS 2.0 & Redmi Smart Pen Setup (Clinical Deployment)
1. **App Pinning & Ward Kiosk Lockdown**:
   - On the tablet, enable **Settings > More security settings > App pinning** (or **Additional settings > App pinning**).
   - Launch WeBuilt, open the hidden Caregiver Drawer (hold the top-left corner continuously for 3 seconds), and tap **Activate Ward Lock**.
   - Confirm the system "Pin this app?" prompt before handing the tablet to the patient.
2. **Redmi Smart Pen Side-Button Physical Guardrail**:
   - WeBuilt swallows all stylus barrel key events (`KEYCODE_STYLUS_BUTTON_*`) and ignores `BUTTON_STYLUS_*` bitmasks in-app.
   - Because HyperOS 2.0 lacks a global toggle to disable OS-level pen barrel shortcuts, slide a **soft cushioned foam pencil grip** over the Redmi Smart Pen barrel covering both physical side buttons during bedside sessions.

---

## Building & Testing (`webuilt/`)

Requires **JDK 17** and **Android SDK 35** (`compileSdk = 35`, `minSdk = 29`, `targetSdk = 35`).

```powershell
cd webuilt
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
.\gradlew.bat assembleRelease
```

Prebuilt APK output is placed in `webuilt/releases/WeBuilt-v1.0.0-mvp-debug.apk`.

---

## Pushing to GitHub (`Peter-James-Android-Apps`)

```powershell
git remote add origin https://github.com/<your-org-or-username>/Peter-James-Android-Apps.git
git push -u origin main
```
