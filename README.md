# MonoGlass
Native Kotlin + Compose editor with RemoteViews home-screen widgets.

## Install
Download MonoGlass.apk from [Releases](https://github.com/larroldxii/MonoGlass/releases/latest). GitHub Actions builds and publishes the APK automatically on successful builds from main or master. Android 8.0+. Development builds are not intended for Play Store distribution. Persistent signing requires private repository secrets; without them, updates may require uninstalling the previous app (which removes local presets).

## Features
- Clock/date, text, photo, battery, weather, music, app list and app grid widgets.
- App grid: up to 12 apps, 2–4 columns, optional labels, monochrome or original icons, searchable picker and ordering.
- Music: album artwork and progress/duration if supplied by the active Android media session, play/pause, previous/next. Notification access required. Home screen progress is periodically refreshed while playing, subject to system/launcher limits.
- Glass, solid or transparent background; opacity, radius, border thickness/opacity, text scale, alignment and optional widget heading.
- Four preview size presets; preview approximates launcher layout.
- Save, rename, duplicate, import/export presets; manage individual installed widgets in the app.

## Limitations
No freeform layer editor, custom fonts/icon packs or true live wallpaper blur yet. Images are stored locally and excluded from preset exports. Weather sends manually entered coordinates to Open-Meteo; review its terms before commercial use. Actual device and launcher testing is still required.

For local builds use Android SDK 35, JDK 17 and Gradle 8.11.1.
