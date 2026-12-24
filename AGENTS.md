# MySlates App Launcher: agent rules

## Never
- Read, print or edit: keystore.properties, *.jks, admin/serviceAccount.json, local.properties.
- Commit to master, push, or change signing config in app/build.gradle.kts, unless asked.
- Implement the remote lock, FCM or kiosk mode unless the task says so.

## Always
- Work on a feature branch, one commit per fix.
- Make the smallest change that fixes the issue. Don't refactor unrelated code.
- Run the debug build after each fix.

## Build
- JDK 17: C:\Users\XPS\.jdks\temurin-17.0.21.1 (Android Studio's bundled JDK 25 is too new for Gradle 8.13).
- Command: $env:JAVA_HOME="C:\Users\XPS\.jdks\temurin-17.0.21.1"; .\gradlew.bat :app:assembleDebug

## Project facts
- Package com.myslates.launcher, minSdk 26, targetSdk 35.
- Device admin receiver in use: LauncherDeviceAdminReceiver.
- Remote lock plan: device owner + DevicePolicyManager lock task mode, backend flag in Django. Not built yet.

## Current progress (2026-12-24)
- **Branch:** `cleanup-fixes` (10 commits ahead of `master`; **not merged, not pushed**).
- **Build:** Passing (`:app:assembleDebug`, 0 errors, 7 pre-existing deprecation warnings in `MainActivity.kt`). Android SDK Build-Tools `34.0.0` and Platform `35` installed after removing empty proxy lines from `gradle.properties`.
- **Completed on `cleanup-fixes`:**
  - `a6b9ecc` Fixed `Properties` import in `app/build.gradle.kts` (`signingConfigs` untouched).
  - `11a89b1` Removed hardcoded `PARENTAL_PIN` and private `PasswordStore` from `MainActivity.kt`; now uses `com.myslates.launcher.security.PasswordStore` and prompts "Set admin password" when unset.
  - `3c31f69` Split `loadApps()` so setup/TextWatcher/dock load run once in `onCreate()`, persisted dock packages in `SharedPreferences` (`dock_packages`), moved WebP icon caching off the main thread (`iconCacheExecutor`), added `packageChangeReceiver` in `onStart`/`onStop`, and only refreshes in `onResume()` if installed allowed packages changed.
  - `8dc1702` Added the 12 missing `com.sencatech.*` `<queries>` entries in `AndroidManifest.xml`.
  - `e16ec7b` Replaced hardcoded dock drop limit `3` with `DOCK_MAX`.
  - `0d16399` Trimmed `res/xml/device_admin.xml` policies to `<force-lock />` only.
  - `df74aa0` Added `AGENTS.md`.
  - `b41f453` Removed empty proxy system properties from `gradle.properties`.
  - `a267041` Deleted 12 unused Kotlin files (`MyDeviceAdminReceiver.kt`, `BundledIcon.kt`, `DraggedAppView.kt`, `DroppedApp.kt`, `HomeAdapter.kt`, `data/PreviewApp.kt`, `ui/theme/AppPreviewAdapter.kt`, `ui/theme/AdminLoginDialog.kt`, `ui/theme/ChangePasswordScreen.kt`, `ui/theme/Color.kt`, `ui/theme/Theme.kt`, `ui/theme/Type.kt`) and removed unused `AppPreviewAdapter`/`PreviewApp` references from `MainActivity.kt`.
  - `f5ff9ea` Deleted 4 unused XML files (`res/xml/device_admin_policies.xml`, `res/layout/dragged_app_view.xml`, `res/layout/home_app_item.xml`, `res/layout/item_app_preview.xml`).
- **Intentionally kept:** `security/PasswordStore.kt`, `HomeGridAdapter.kt`, `AppAdapter.kt`, `data/IconCache.kt`, `LauncherDeviceAdminReceiver.kt`, `res/xml/device_admin.xml`.
- **Untouched / next up:** Weather placeholder, calendar event sorting, `ExampleInstrumentedTest` old package name (`com.example.myslateapplauncher`), `libs.versions.toml` leftovers, `ShadeBlockerService`, kiosk/lock-task & remote lock implementation, and on-device testing of `cleanup-fixes` before merging.
