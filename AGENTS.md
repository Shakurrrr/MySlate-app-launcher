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
