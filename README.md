# MySlates App Launcher

A custom Android launcher written in Kotlin for MySlates tablets. It keeps users inside a curated set of apps, with an admin-protected exit, and is being extended with remote lock support for financed tablets.

## Features

- **Home screen:** large clock and date, plus a weather line (placeholder data for now).
- **Dock:** up to 3 apps at the bottom. Apps can be dragged in and out.
- **App drawer:** swipe up for a 2-column grid with search. Drag apps from the drawer to the dock.
- **Side panels:** swipe right for the calendar (events stored on the device), swipe left for quick info (battery, storage, memory).
- **App whitelist:** only approved apps are shown. Approved apps that are not installed open their Play Store page.
- **Admin panel:** long-press the clock. Protected by a PIN or admin password (EncryptedSharedPreferences, PBKDF2) with a lockout after repeated wrong attempts.
- **Kiosk behaviour:** immersive mode, registered as the HOME app, relaunches after boot, accessibility service (`ShadeBlockerService`).

## Tech

| Item | Detail |
|---|---|
| Language | Kotlin, JDK 17 |
| SDK | minSdk 26, targetSdk 35 |
| UI | XML views (FrameLayout, LinearLayout), RecyclerView, GridView |
| Storage | SharedPreferences, EncryptedSharedPreferences (androidx.security-crypto) |
| Libraries | AppCompat, Material, RecyclerView, core-ktx, Compose BOM (declared), coroutines-play-services |

## Configuration

- **Whitelist:** `featuredApps` and `allowedApps` in `MainActivity.kt`. The Play Store is always allowed.
- **Dock apps:** `loadBottomBarApps()` in `MainActivity.kt`.
- **Admin access:** long-press the clock. Until an admin password is set, a default PIN is hardcoded in `MainActivity.kt`. Set a password before any rollout.

## Project structure

```
MySlateapplauncher/
  app/src/main/
    AndroidManifest.xml
    java/com/myslates/launcher/
      MainActivity.kt                 launcher UI, drawer, dock, panels, admin panel
      App.kt
      LauncherDeviceAdminReceiver.kt  device admin receiver (used by the manifest)
      MyDeviceAdminReceiver.kt        second receiver, check if still needed
      ShadeBlockerService.kt          accessibility service
      boot/BootReceiver.kt            starts the launcher after boot
      security/PasswordStore.kt
      ui/theme/                       admin login and change password screens, app preview adapter
      data/                           icon cache and repository
    res/xml/                          device_admin, device_admin_policies, acc_service_config
  admin/                              Node scripts (set-pin.js), need serviceAccount.json (not in git)
  keystore.properties                 signing passwords (not in git)
```

## Build

```
./gradlew assembleDebug
./gradlew assembleRelease
```

Release signing reads `keystore.properties` in the project root (not in git):

```
storePassword=...
keyPassword=...
```

The keystore file `myslates-release.jks` is also kept out of git.

## Tested on

- S25 tablet, Android 10 (device owner testing in progress).

## Handover

### Current status
- Launcher works: home screen, app drawer, dock, drag and drop, calendar and quick info panels, admin panel.
- Registered as a HOME app. A device admin receiver, boot receiver and accessibility service are declared in the manifest.
- **Remote device lock for financed tablets is NOT implemented yet.**

### Remote lock (in progress)
Goal: lock a tablet remotely when an installment payment is missed, and unlock it once paid.

**Decided approach:** make the launcher the device owner, then use `DevicePolicyManager` for lock task (kiosk) mode and restrictions. The backend (Django) controls a `locked` flag per device.

**Still to build**
- `startLockTask()` is never called, and the saved `kioskEnabled` flag is not used yet.
- Lock manager: `setLockTaskPackages`, and restrictions for safe boot, factory reset and adding users.
- Full-screen "payment overdue" screen.
- Networking: `INTERNET` permission, FCM push for instant lock/unlock, WorkManager check-in as fallback.
- Offline grace period, so a tablet locks itself if it has not checked in for X days.
- Backend `device_lock` model and endpoints, linked to the payment system.
- Block the admin panel and Accessibility settings while a device is locked.

**Limitation:** a tablet can be wiped through recovery mode, which removes device owner and the lock. This can only be fixed on the manufacturing/supply side (pre-configured tablets, or zero-touch / Knox enrollment). Needs a decision from the business.

### Testing device owner on a tablet
1. Factory reset the tablet. Finish setup **without** adding a Google account.
2. Enable Developer options and USB debugging.
3. `adb install app-debug.apk`
4. `adb shell dpm set-device-owner com.myslates.launcher/.LauncherDeviceAdminReceiver`

Use a **debug build with `android:testOnly="true"`** while testing. A release build set as device owner cannot be removed over ADB, and the tablet can get stuck. Do not enable `DISALLOW_DEBUGGING_FEATURES` until testing is done.

Test unit so far: S25 tablet, Android 10, locked bootloader (OEM unlocking disabled). The QR provisioning screen (6 taps) did not appear on it.

### Handed over outside git
- `myslates-release.jks` and the passwords in `keystore.properties`.
- `admin/serviceAccount.json` (Firebase admin key).

### Known issues and risks
- Signing passwords are no longer in source, but the old one is in git history. Rotate it.
- The default admin PIN is hardcoded.
- `loadApps()` runs on every `onResume()`, which is wasteful.
- The weather display shows random values, not real data.
- `wipe-data` is declared in the device admin policies and is not needed. Trim to `force-lock`.
- Two device admin receivers exist (`LauncherDeviceAdminReceiver`, `MyDeviceAdminReceiver`). Keep the one the manifest uses and delete the other.

### Contacts
- Product owner: [name]
- Backend: [name]
- Questions about the launcher: [name / email]

## License

MIT License.

## Contact

support@myslates.com