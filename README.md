MySlates App Launcher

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


