# MonoGlass 0.1
Native Kotlin + Compose editor with RemoteViews home-screen widgets. Initial source prototype; not yet device-tested.

## Build
GitHub Actions builds a debug APK on pushes to main or master. Open Actions, select Build MonoGlass APK, and download the artifact from a successful run. Extract the ZIP before installing the APK.

For local builds use Android SDK 35, JDK 17, Gradle 8.11.1 and Android Studio.

## Features and limitations
Clock, photo, app list, music controls, text, battery and weather widgets; saved presets and JSON import/export. Music requires notification access and a compatible media session. Weather sends manually entered coordinates to Open-Meteo (default Chicago); review its terms before commercial use. Photos are stored locally. Glass uses transparency and gradients rather than live wallpaper blur. Fixed template layouts; no advanced layer editor or album artwork yet. Build and device testing are required. Debug APKs are for testing, not Play Store distribution.
