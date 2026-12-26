# SnapMedia Architecture & SnapTube Analysis

## 1. How SnapTube Works

SnapTube operates as an all-in-one Android media discovery, extraction, download, and offline playback application:

| Layer | SnapTube Capability | SnapMedia Implementation |
| --- | --- | --- |
| **Discovery & Search** | Unified search bar + platform shortcut grid + recent searches | `HomeScreen` + `ytsearch20:` via `YtDlpEngine` + Room `SearchHistoryEntity` |
| **Link Capture** | Clipboard detection + Android share sheet + in-app browser sniffing | `MainActivity` (`ACTION_SEND`) + Clipboard banner + `BrowserScreen` (`WebViewClient.shouldInterceptRequest`) |
| **Extraction Engine** | Server/local extractors resolving pages into direct stream manifests | On-device `yt-dlp` (`io.github.junkfood02.youtubedl-android:0.18.1`) with `--dump-single-json` + `YtDlpJsonParser` |
| **Format & Conversion** | Selectable 144p–4K video & MP3/M4A audio conversion | `FormatPickerSheet` + bundled **FFmpeg** (`--extract-audio`, `--embed-thumbnail`, `--embed-metadata`) |
| **Download Engine** | Background multi-threaded queue with notifications & pause/retry | `WorkManager` `DownloadWorker` (`ForegroundInfo`, `dataSync`) + **Aria2c** + Room `DownloadEntity` |
| **Storage Integration** | Accessible files in device Downloads/Music folders | `StorageUtils` using Scoped Storage `MediaStore` (`IS_PENDING`) on API 29+ & legacy fallback on API 24–28 |
| **Playback & Library** | Built-in video/audio player, background playback, playlists, private folder | **Media3 ExoPlayer** + `AudioPlaybackService` (`MediaSessionService`) + PiP + Playlists + PIN-locked Vault |

## 2. Clean Architecture / MVVM Overview

```mermaid
flowchart TD
    UI["Jetpack Compose UI (Home, Browser, Downloads, Library, Player, Vault, Settings)"]
    VM["ViewModels (StateFlow + Coroutines)"]
    REPO["Repositories (Media, Download, Library, Settings)"]
    ENGINE["YtDlpEngine + FFmpeg + Aria2c"]
    DB["Room Database (Downloads, Playlists, History, Bookmarks)"]
    DS["DataStore Preferences"]
    WM["WorkManager DownloadWorker (Foreground Service)"]
    MS["MediaStore & Private Vault Storage"]
    M3["Media3 ExoPlayer + AudioPlaybackService"]

    UI --> VM
    VM --> REPO
    REPO --> ENGINE
    REPO --> DB
    REPO --> DS
    REPO --> WM
    WM --> ENGINE
    WM --> DB
    WM --> MS
    UI --> M3
    M3 --> MS
```

## 3. Data Flow for a Download Request

1. User pastes a URL, shares from another app (`ACTION_SEND`), searches by keyword, or taps the floating Download FAB in the built-in browser.
2. `MediaRepository.inspectUrl()` executes `yt-dlp --dump-single-json --no-warnings` via `YtDlpEngine`.
3. `YtDlpJsonParser` decodes raw JSON (single video or playlist entries) into typed Kotlin models (`MediaInfo`, `FormatOption`, `SubtitleOption`).
4. `FormatPickerSheet` displays video resolutions, audio presets (MP3/M4A/FLAC/WAV/OPUS), subtitle options, and playlist checkboxes.
5. `DownloadRepository.enqueue()` inserts a `DownloadEntity` (`QUEUED`) into Room and schedules a `DownloadWorker` via `DownloadScheduler`.
6. `DownloadWorker` promotes to a `dataSync` foreground notification, executes `yt-dlp` into app-private temp storage (`getExternalFilesDir/work`), streams live progress/speed/ETA to Room, then publishes the finished file to `MediaStore.Downloads/SnapMedia` or `MediaStore.Audio/SnapMedia` (API 29+) or legacy storage (API 24–28).
7. Once complete, the user can play immediately in `PlayerScreen` (with PiP or background `AudioPlaybackService`), share via `FileProvider`, organize into playlists, or move into the PIN-locked Private Vault.

## 4. Security & Privacy Notes

- No third-party analytics, trackers, or ad SDKs.
- Built-in WebView optionally blocks common ad/tracking domains.
- Private Vault files reside inside app-private storage (`filesDir/vault`) and are gated by a SHA-256 salted PIN hash stored in DataStore.
- Release signing credentials are injected exclusively via GitHub Actions Secrets — never committed to git.
