# Slope Archive

[日本語](README.md) | **English**

**Slope Archive** is a privacy-first, offline-only **Android (Jetpack Compose) archive viewer** for browsing local folders of dated text messages, photos, videos, and voice memos in a clean chat timeline, unified media gallery, call-style voice player, and time-accurate **Playback** mode.

> **Privacy-First & 100% Offline**  
> The `public` release APK contains **no `INTERNET` permission** and never transmits any data to external servers. All indexing, caching, favorites, and playback scheduling happen strictly on your device.

---

## Features

- **Chat-Style Archive Timeline**
  - Automatically organizes subfolders into rooms with group-tag filtering, in-room search, year/month jump, right-edge fast scrubber, and message favorites.
  - Dynamically replaces name placeholders (`%%%` / `％％％`) in messages with your configured display name (defaults to `あなた` when unset).
- **Unified Fullscreen Photo & Video Viewer**
  - Supports pinch-to-zoom, double-tap zoom, horizontal swipe navigation, video scrubbing, playback speed (`1.0x`–`2.0x`), loop, mute, and saving to `Downloads/SlopeArchive`.
- **Call-Style Voice Message Player**
  - One-tap inline playback from voice cards with a floating active-call mini bar that expands into a call-style fullscreen player (or centered 2-column card on tablets/foldables).
- **Archive Playback (Re-live Messages at Their Original Time)**
  - **Time Machine Mode**: Maps a chosen archive start date to today and replays each day's messages at their exact original timestamps.
  - **On This Day Mode**: Replays messages from the current calendar month/day in a selected past year.
  - **Time Capsule View**: Hides future messages beyond the current playback timestamp and reveals them as they arrive (with a one-tap banner toggle to peek at the full archive anytime).
  - **Incoming Voice Call Overlay**: Shows a call-style incoming screen while the app is open, or delivers a gentle notification in the background.
- **Themes, Accent Colors & Dynamic App Icons**
  - Light / Dark / System themes with 6 accent colors (Sky, Purple, Sakura, Mint, Amber, Monochrome).
  - Choose from **13 launcher app icons** (Default + 6 Pastel + 6 White) directly in Settings, including Android 13+ monochrome themed icon support.
- **Phone, Tablet & Foldable (2-Pane) Adaptive Layout**

---

## Installation (GitHub Releases)

1. Download the latest `SlopeArchive-vX.X.X.apk` from the **Releases** page.
2. Open the APK on your Android device (Android 7.0+ / API 24+) and allow installing from unknown sources if prompted.
3. Follow the 3-step onboarding wizard to set your **display name**, **theme & color**, and **archive folder / ZIP**.

### Importing Archives
1. **Local Device Folder (Recommended)**: Select a folder on internal storage or SD card via Android's Storage Access Framework (SAF).
   - Each subfolder becomes a room, and its parent folder name is assigned as a group tag.
   - Supports both timestamped archive filenames (including 14-digit UTC `YYYYMMDDHHMMSS` converted to your local timezone) and standard text/image/video/audio files.
2. **Import ZIP Archive (Local & Google Drive — No OAuth Required)**:
   - Opens Android's standard document picker (`ACTION_OPEN_DOCUMENT`), allowing you to pick `.zip` files stored locally or directly from **Google Drive** in the picker sidebar without any API keys or sign-in.
   - Enforces Zip Slip path-traversal protection and extraction size/entry limits, and automatically cleans up extracted files when all rooms from that ZIP are removed.
3. **Syncing Uncompressed Google Drive Folders**:
   - For large uncompressed folders on Google Drive, syncing them to local storage with tools like `Autosync for Google Drive`, `FolderSync`, or `Syncthing` and importing via **Local Device Folder** provides the fastest offline experience.

### If Playback Notifications Are Delayed
On some OEM devices (Galaxy, Xiaomi, OPPO, etc.), aggressive battery optimization can delay background alarms. Set **App Info → Battery → Unrestricted** for Slope Archive if you want precise playback delivery.

---

## Building from Source

### Requirements
- JDK 17
- Android SDK (`compileSdk 36`, `minSdk 24`)

### Distribution Flavors
- **`public` (GitHub Releases)**: Supports Local Device Folders (SAF) + ZIP Archive Import (Local & Google Drive via Android document picker). Omits direct Google Drive API code and `INTERNET` / `ACCESS_NETWORK_STATE` / `GET_ACCOUNTS` permissions.
- **`developer` (Self-Hosted / Personal)**: Enables direct Google Drive API folder browsing (`AccountManager` / OAuth 2.0 token) and playback test controls.

### Unit Tests & Debug Builds
```bash
# Public flavor
./gradlew testPublicDebugUnitTest assemblePublicDebug

# Developer flavor (with direct Google Drive API)
./gradlew testDeveloperDebugUnitTest assembleDeveloperDebug
```

### Signed Release APK Build
1. Copy `keystore.properties.example` to `keystore.properties` and fill in your Keystore path and credentials (both `keystore.properties` and `*.jks` are `.gitignore`d).
2. Run:
```bash
./gradlew assemblePublicRelease
```
The R8-minified, resource-shrunk APK is written to `app/build/outputs/apk/public/release/`.

---

## Disclaimer
Slope Archive is an independent, read-only viewer for organizing and browsing local files that users already store on their own device or personal cloud storage. It is not affiliated with any specific service or organization and does not scrape or download external content.

## License
MIT License — see [LICENSE](LICENSE) for details.
