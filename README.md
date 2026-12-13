<div align="center">

<img src="docs/banner.png" alt="Lumi" width="100%">

# 🌸 Lumi 🌸

<p><i>your music · your videos · your style</i></p>

<p>Music and video player for Android: plays and browses your local library
(MP3/MP4), with a live visualizer, synchronized lyrics, listening stats, an
equalizer, and YouTube search & downloads right inside the app — no account,
no browser, no hassle. 🎧</p>

<p>
  <a href="https://github.com/Irregulaar/lumi-player/releases/latest"><img alt="Latest version" src="https://img.shields.io/github/v/release/Irregulaar/lumi-player?label=version&color=E77EA8&style=for-the-badge"></a>
  <a href="https://github.com/Irregulaar/lumi-player/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/Irregulaar/lumi-player/total?label=downloads&color=FF8DBB&style=for-the-badge"></a>
  <img alt="Android API 26+" src="https://img.shields.io/badge/Android-API%2026%2B-E77EA8?style=for-the-badge">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.0.21-F8A8C8?style=for-the-badge&labelColor=57313E">
  <img alt="GPLv3 license" src="https://img.shields.io/badge/License-GPLv3-57313E?style=for-the-badge">
</p>

<p>
  <a href="#-download--install"><b>📥 Download & install</b></a> ·
  <a href="#-features"><b>✨ Features</b></a> ·
  <a href="#-build-from-source"><b>🛠️ Build</b></a> ·
  <a href="#-tech-stack"><b>💻 Tech stack</b></a>
</p>

</div>

---

## 📸 Screenshots

<div align="center">

| | |
|:---:|:---:|
| ![Library](docs/screenshots/library.png) | ![Player](docs/screenshots/player.png) |
| *Your library, beautifully organized* | *The player, with a live wave* |
| ![YouTube](docs/screenshots/youtube.png) | ![Settings](docs/screenshots/settings.png) |
| *Search & download from the app* | *8 themes and tons of options* |
| ![Stats](docs/screenshots/stats.png) | ![Welcome](docs/screenshots/onboarding.png) |
| *Your listening stats* | *First launch, your way* |

</div>

---

## ✨ Features

### 🎵 Local library
- Sub-tabs **Songs / Artist / Tags / Playlists / Favorites**.
  - *Artist:* grid with photo (tap to change it from storage) and a
    playlist-style detail with its song count.
  - *Tags:* user tags with name and color, created from the **+** button.
  - *Playlists:* your own playlists with background (color or image),
    name and description.
- **Multi-select**: long-press to select, ⋮ menu with favorite, tag, playlist,
  select/deselect all, delete and details (size, duration, path…). The queue
  follows where you tap: a playlist queues that playlist, a tag queues that tag, etc.
- Drag to reorder songs (playlist handle ☰ and the playback queue).
- Noise filters: minimum/maximum duration, "real music only" (hides voice
  notes and messenger audios without artist/album) and folder exclusion by name.
- Scroll position is kept when switching tabs or opening the player.

### 🎧 Player
- Live audio visualizer (microphone permission; records nothing) under the
  transport controls, with swappable styles.
- Cover gestures: **double-tap ±10 s** on audio and video, single-tap
  play/pause on video. Cover/video carousel and a fullscreen button with
  YouTube-style controls (progress bar, ±10 s, prev/next).
- **Synchronized lyrics** (LRCLIB) with a cascading search: cleans the title
  ("feat.", "(Official Video)", "- Topic"…), tries several query shapes,
  scores candidates by duration and sync, with a plain-text fallback and a
  "Search again" button.
- Equalizer, configurable crossfade (0/3/6/12 s), sleep timer by **minutes or
  by number of songs**, ⋮ menu with favorite/playlist/tag/details.
- Dynamic palette: the player tints itself with the cover's dominant color.

### 📺 YouTube (search & download)
- Search **videos, Shorts and playlists**; the Playlists tab loads only when
  you tap its chip (cached per search) and videos load infinitely as you
  scroll. Each tab shows only its own kind.
- Tapping a playlist opens its contents inside the app: pick the songs you
  want and download the selection (or everything) through the usual quality sheet.
- Downloads to MP3 (embedded artwork) or H.264+AAC MP4, saved to
  `Music/Lumi` / `Movies/Lumi`.
- Exhaustive yt-dlp engine: if a download fails, it tries up to 6 strategies
  (default clients, Android, android_sdkless and a generic selector, with
  automatic engine updates on 403) before showing a categorized, explained error.
- Bulk actions in Downloads: stop all, pause/resume all (resume restarts the
  file), and for problems, retry all or delete all. "Wi-Fi only" option.

### 🌈 Personalization & extras
- **8 themes** (Dark, Light, Pink, Purple, Blue, Red, Yellow, Green) plus
  automatic day/night mode and cover-based dynamic palette.
- **Languages**: English (default), Español, Português and 한국어 across the
  whole UI — also in the first-run onboarding, alongside theme and permissions.
- **Widgets** on the home screen in 3 sizes (small, medium and large with artwork).
- **Battery saver**: dedicated section with a master switch and 7 independent
  sub-options (visualizer on-screen only, clean background audio for low-power
  mode, audio-only video when locked, efficient timer, download care on low
  battery, pause on headphone disconnect, and an optional long-idle-session
  fade-out limit).
- **In-app updates**: automatic daily check (also manual in Settings) with SHA-256-verified download and one-tap install.
- **Volume normalization** (per-song loudness analysis), **duplicate finder**, **A–Z index bar**, **global text-size scaling**, **sleep-timer fade-out** and **clean stats** (ignore listens under 20 s).
- Listening stats with CSV export, JSON backup/restore (settings, favorites,
  tags, playlists, artists), "continue listening" on launch and in-app
  yt-dlp engine updates from Settings.

---

## 📥 Download & install

1. Download the APK of the latest version from
   [**Releases**](https://github.com/Irregulaar/lumi-player/releases):
   - `Lumi-1.9.7-arm64.apk` — most current phones.
   - `Lumi-1.9.7-armv7.apk` — older 32-bit devices.
2. On your phone, allow installs from unknown sources for the downloaded
   file and open the APK.
3. Updates install on top of older versions (same signature, nothing lost).

> Requirements: **Android 8.0 or higher (API 26+)**.

---

## 🛠️ Build from source

Requirements:

- JDK 17 or higher
- Android SDK with platform 35 and build-tools 35.0.0
- A signing keystore for release builds (see below)

```bash
git clone https://github.com/Irregulaar/lumi-player.git
cd lumi-player

# Release signing: create keystore.properties (NOT versioned) like:
#   storeFile=/path/to/your-key.jks
#   storePassword=your-password
#   keyAlias=lumi
#   keyPassword=your-password

./gradlew :app:assembleRelease   # signed APKs in app/build/outputs/apk/release/
./gradlew :app:assembleDebug     # development build, no own key needed
./gradlew :app:testDebugUnitTest # unit tests + JVM screenshots (Robolectric)
```

> Without `keystore.properties` release builds don't sign; for working on the
> code `:app:assembleDebug` is enough.

---

## 💻 Tech stack

| Piece | Technology |
|---|---|
| 🎨 Language / build | Kotlin 2.0.21, Gradle 8.9, AGP 8.7.3 |
| 🧩 UI | Jetpack Compose + Material 3 |
| ▶️ Playback | Media3 ExoPlayer + MediaSessionService |
| 💾 Data | Room (SQLite, additive v2 migration), WorkManager |
| 🖼️ Images | Coil |
| 📺 YouTube downloads | youtubedl-android (yt-dlp + Python + FFmpeg), updatable in-app |
| 🎤 Lyrics | LRCLIB (synchronized) + lyrics.ovh fallback |

---

## 📜 License & notice

<div align="center">

Lumi is released under the **GNU GPLv3** (see [`LICENSE`](LICENSE)).
yt-dlp, FFmpeg and the other components keep their own licenses
(see [`NOTICE.md`](NOTICE.md)).

> 💡 Download only content you own, that is in the public domain, or that you
> are authorized to download. YouTube usage is governed by its Terms of
> Service; Lumi is not affiliated with YouTube or Google.

🌸 *Made with 💗 to listen without friction* 🌸

</div>
