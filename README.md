# Hypertranslator Android

Hypertranslator is a native Android translation app built with Kotlin and Jetpack Compose.

## Features
- Translate text between 20 languages
- Swap source and target languages
- Copy translated text
- Clear input
- Recent translation history (kept for the current app session)
- Light and dark themes
- Responsive native Android interface

## Build the APK

The GitHub Actions workflow builds a debug APK automatically on pushes to `main`.

1. Open the **Actions** tab in this repository.
2. Select **Build Hypertranslator APK**.
3. Open the completed workflow run.
4. Download the **Hypertranslator-debug** artifact.
5. Extract the ZIP and install `app-debug.apk` on your Android device.

You can also start a build manually with **Run workflow**.

## Translation service

Translations use the MyMemory API and require an internet connection. The free service has usage limits and availability may vary. This app currently provides 20 selectable languages.

## Project

- Language: Kotlin
- UI: Jetpack Compose + Material 3
- Minimum Android version: Android 6.0 (API 23)
- Application ID: `com.ilo966.hypertranslator`

Hypertranslator is an independent project and is not affiliated with Google Translate.
