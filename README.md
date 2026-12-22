## MySlates App Launcher

A custom Android launcher developed in Kotlin, purpose-built for corporate or educational tablets. MySlates Launcher offers a polished, One UI-inspired experience with curated access control, dynamic UI elements, and gesture-based navigationâ€”all while locking users into a controlled app environment.

ðŸš€ Features
Modern Dock Layout
A professionally styled bottom dock with custom-colored icons, tap animations, and visually consistent padding.

Minimalist Home Screen
Displays large-format digital clock, date, and optional weather icon with a gradient background for visual clarity.

Swipe-Based Panels

Swipe up to reveal whitelisted apps.

Swipe left for Recent Apps panel.

Swipe right for Quick Tools (Settings, Wi-Fi toggle, etc.).

Swipe down for Search.

App Whitelisting
Only approved apps are visible and accessible, suitable for enterprise or classroom lockdown environments.

Animated Tap Effects
All icons use selector-based scale animations for interactive feedback.

No Status Bar Clutter
Clean interface optimized for focus and task simplicity.

ðŸ§± Architecture
Layer	Implementation
Language	Kotlin
UI	ConstraintLayout, LinearLayout, FrameLayout
Gestures	GestureDetector.SimpleOnGestureListener
App Logic	PackageManager for app discovery
Animation	selector, scale, and layout transitions
UI Assets	Custom ImageView icons using .png and VectorDrawables

âš™ï¸ Configuration
âœ… Whitelisted Apps
You can modify this list in MainActivity.kt:

kotlin
Copy
Edit
private val allowedApps = listOf(
    "com.ATS.MySlates.Parent",
    "com.ATS.MySlates",
    "com.ATS.MySlates.Teacher",
    "com.adobe.reader",
    "com.android.settings",
    "com.android.dialer",
    "com.google.android.apps.messaging",
    "com.android.chrome",
    "org.chromium.chrome"
)
Only these apps appear in the swipe-up drawer and can be launched from dock icons.

ðŸ§­ UI Layout Overview
Section	Description
Top Panel	Time, Date, Weather
Center	Empty workspace (future widgets possible)
Bottom Dock	Fixed icons: Call, Message, Browser, Settings
Drawer Layer	Animated App Grid (Swipe Up)
Side Panels	Left: Recent Apps Â· Right: Quick Tools

ðŸ—‚ Project Structure
pgsql
Copy
Edit
MySlatesAppLauncher/
â”œâ”€â”€ app/
â”‚   â”œâ”€â”€ src/main/java/com/myslates/launcher/
â”‚   â”‚   â”œâ”€â”€ MainActivity.kt
â”‚   â”‚   â”œâ”€â”€ AppAdapter.kt
â”‚   â”‚   â”œâ”€â”€ AppObject.kt
â”‚   â”œâ”€â”€ res/
â”‚   â”‚   â”œâ”€â”€ layout/activity_main.xml
â”‚   â”‚   â”œâ”€â”€ drawable/
â”‚   â”‚   â”‚   â”œâ”€â”€ icon_call_bg.xml
â”‚   â”‚   â”‚   â”œâ”€â”€ icon_message_bg.xml
â”‚   â”‚   â”‚   â”œâ”€â”€ icon_browser_bg.xml
â”‚   â”‚   â”‚   â”œâ”€â”€ icon_settings_bg.xml
â”‚   â”‚   â”‚   â”œâ”€â”€ drag_handle.xml
â”‚   â”‚   â”‚   â””â”€â”€ gradient_background.xml
â”‚   â”‚   â””â”€â”€ mipmap/ or drawable-xxhdpi/ (custom icons)
â”œâ”€â”€ AndroidManifest.xml
â””â”€â”€ README.md
ðŸ“¦ Dependencies
âš ï¸ No third-party libraries used.
Built entirely using native Android SDK components to ensure maximum stability, offline compatibility, and full control over launcher behavior.

ðŸ§ª Tested On
Android 11 (API 30) â€“ Emulators & Samsung Tablets

Android 12/13 â€“ Real devices

Works well in kiosk/MDM-enforced environments

ðŸ›¡ï¸ License
This project is licensed under the MIT License.

ðŸ‘¨â€ðŸ’» Author
MySlates Engineering Team
For inquiries or enterprise integrations, contact: support@myslates.com

---



## ðŸ”„ Handover

### Current status
- Launcher is working: home screen with clock and date, app drawer (swipe up), calendar panel (swipe right), quick info panel (swipe left), dock, drag and drop, and an admin panel (long-press the clock).
- Registered as a HOME app. A device admin receiver, boot receiver and accessibility service (`ShadeBlockerService`) are declared in the manifest.
- **Remote device lock for financed tablets is NOT implemented yet.** See below.

### Remote lock (in progress)
Goal: lock a tablet remotely when an installment payment is missed, and unlock it once paid.

**Decided approach:** make the launcher the **device owner**, then use `DevicePolicyManager` for lock task (kiosk) mode and restrictions. The backend (Django) controls a `locked` flag per device.

**Still to build**
- `startLockTask()` is never called, and the saved `kioskEnabled` flag isn't used anywhere yet.
- Lock manager: `setLockTaskPackages`, and restrictions for safe boot, factory reset and adding users.
- Full-screen "payment overdue" screen.
- Networking: `INTERNET` permission, FCM push for instant lock/unlock, and a WorkManager check-in as fallback.
- Offline grace period, so a tablet locks itself if it hasn't checked in for X days.
- Backend `device_lock` model and endpoints, linked to the payment system.
- Block the admin panel and Accessibility settings while a device is locked.

**Limitation:** someone can wipe the tablet through recovery mode, which removes device owner and the lock. This can only be fixed at the manufacturing/supply side (pre-configured tablets, or zero-touch / Knox enrollment). Needs a decision from the business.

### Testing device owner on a tablet
1. Factory reset the tablet. Finish setup **without** adding a Google account.
2. Enable Developer options and USB debugging.
3. `adb install app-debug.apk`
4. `adb shell dpm set-device-owner com.myslates.launcher/.LauncherDeviceAdminReceiver`

Use a **debug build with `android:testOnly="true"`** while testing. A release build set as device owner can't be removed over ADB, and the tablet can get stuck. Don't enable `DISALLOW_DEBUGGING_FEATURES` until testing is done.

Test unit so far: S25 tablet, Android 10, locked bootloader (OEM unlocking disabled). The QR provisioning screen (6 taps) did not appear on it.

### Configuration
- App whitelist: `featuredApps` and `allowedApps` in `MainActivity.kt`.
- Dock apps: `loadBottomBarApps()` in `MainActivity.kt`.
- Admin panel: long-press the clock. A default PIN is hardcoded in `MainActivity.kt` until an admin password is set. **Change this before any production rollout.**

### Build and release
- `minSdk 26`, `targetSdk 35`, Kotlin, JDK 17.
- Release signing uses `myslates-release.jks`. **Keystore and passwords are shared outside this repo. Do not commit them.**

### Known issues and risks
- Signing passwords are no longer in source: they live in `keystore.properties` (not in git). Rotate them anyway, since the old one is in git history. `admin/serviceAccount.json` (Firebase admin key) is also handed over outside git.
- The default admin PIN is hardcoded.
- `loadApps()` runs on every `onResume()`, which is wasteful.
- The weather display shows random values, not real data.
- `wipe-data` is declared in `device_admin.xml` and isn't needed. Trim the policies to `force-lock`.



