# Progress Log (`cleanup-fixes`)

## 2026-12-24
- **Branch:** `cleanup-fixes` (**not merged, not pushed**).
- **Build:** Passing (`:app:assembleDebug`, 0 errors, 7 pre-existing deprecation warnings in `MainActivity.kt`). Android SDK Build-Tools `34.0.0` and Platform `35` installed after removing empty proxy lines from `gradle.properties`.
- **Commits on `cleanup-fixes`:**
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
  - `9af2494` Recorded progress in repo `AGENTS.md` (moved here so `AGENTS.md` stays rules-only).
- **Intentionally kept:** `security/PasswordStore.kt`, `HomeGridAdapter.kt`, `AppAdapter.kt`, `data/IconCache.kt`, `LauncherDeviceAdminReceiver.kt`, `res/xml/device_admin.xml`.
- **Untouched / next up:** Weather placeholder, calendar event sorting, `ExampleInstrumentedTest` old package name (`com.example.myslateapplauncher`), `libs.versions.toml` leftovers, `ShadeBlockerService`, kiosk/lock-task & remote lock implementation, and on-device testing of `cleanup-fixes` before merging.
