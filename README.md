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

### 2. StepStone (`stepstone/`)
Tactile 1v1 Grounding App — a visuo-acoustic co-presence and bedside line-of-sight triangulation game designed for **Xiaomi Redmi Pad 2 Pro** (12.1-inch 16:10, 120Hz / 360Hz touch sampling, quad stereo speakers, Android 15 / HyperOS 2.0) and optional **Redmi Smart Pen** sessions between bedbound patients and volunteers.

#### Key Clinical & Hardware Guardrails
- **True Tabletop Inversion & Zero-Text Play**: Radially/2-fold symmetric bedside landmark icons (`WINDOW`, `CEILING_LIGHT`, `CURTAIN`, `CLOCK`, `FOOTBOARD`, `DOOR`) with zero text strings during active play.
- **Bedside Line-of-Sight Triangulation (2.0s Hold)**: Claiming a landmark node requires spotting the physical landmark from the pillow and holding the ≥140dp (35mm) target for 2.0 seconds, with clockwise progress sweep, board depression, and rising harmonic sand-timer foley (`150ms` non-punitive decay on early release).
- **Kinesthetic Drag Resistance & Spatial Foley**: Heavy stone bars dragged from symmetrical player trays move through frame-rate-independent exponential damping (`alpha = 1f - exp(-7.0f * dtSeconds)`) inside `withFrameNanos` with velocity-modulated slate-on-wood friction audio and `normX` quad-speaker stereo panning (`SensoryFoleyEngine`), snapping onto eligible planar edges within `32dp`.
- **Planar Graph & 30s Volunteer Calibration**: Holding the central emblem for `3.0s` opens Calibration Mode (5–7 draggable landmarks, Bowyer-Watson Delaunay triangulation with `> 65%` perimeter pruning, DataStore persistence). Winning 3-node chains pulse calmly (`1.5s` cycle); stalemates offer a warm ambient reset emblem.
- **Redmi Smart Pen & HyperOS 2.0 Lockdown**: Accepts Touch and Stylus interchangeably (`48dp` tremor-forgiving stylus hold radius), suppresses all 4 `KEYCODE_STYLUS_BUTTON_*` barrel events and `BUTTON_STYLUS_*` masks, discards `size > 0.35` palm contacts, and activates `startLockTask()` + `systemGestureExclusionRects` + `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`.

---

## Building & Testing (`webuilt/` & `stepstone/`)

Requires **JDK 17** and **Android SDK 35** (`compileSdk = 35`, `minSdk = 29`, `targetSdk = 35`).

```powershell
# WeBuilt
cd webuilt
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug

# StepStone
cd ..\stepstone
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

Prebuilt APKs are placed in `webuilt/releases/WeBuilt-v1.0.0-mvp-debug.apk` and `stepstone/releases/StepStone-v1.0.0-mvp-debug.apk`.

---

## Pushing to GitHub (`Peter-James-Android-Apps`)

```powershell
git remote add origin https://github.com/<your-org-or-username>/Peter-James-Android-Apps.git
git push -u origin main
```
