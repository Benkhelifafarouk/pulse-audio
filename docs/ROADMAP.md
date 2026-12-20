# Roadmap

Phase 1 (`v0.1.0-mvp`) is the offline foundation. The interfaces below already exist in the
codebase so later versions can be added without refactoring Phase 1 code.

## v0.1.0-mvp — Phase 1 (delivered)
- Private SAF import (files + folder trees), private storage, metadata extraction, artwork cache.
- Duplicate detection with skip/keep, clean delete, fallbacks for bad metadata.
- Media3 playback service, notification, queue, shuffle/repeat, sleep timer, mini-player.
- Home, Library, Search, Playlists, Smart playlists, Favorites, Settings.
- Audio safety controller with five profiles.
- English / Arabic (RTL) / German localization, dynamic artwork accents.
- Room schema v1 exported; 23 JVM unit tests.

## v0.2.0 — Device Audio Control, folders & widget (delivered)
- In-player Device Volume slider + Mute / `-` / `+` wired to `AudioManager` (`STREAM_MUSIC`),
  live-synced with hardware volume keys, with a mini-player quick-adjust sheet.
- Safety presets renamed/retuned to Day / Night / Stealth / Headphone Comfort with estimated
  software ceiling and bass trim readouts, plus the Android-limitation note.
- Subfolder grouping on folder import (`folderPath`, Room migration 1→2, Folders tab).
- Home-screen widget: Play, Pause, Play/Pause toggle, Previous, Next, Repeat.

## v0.3.0 — Optional cloud backup (opt-in)
- Implement `CloudSyncRepository` with a user-supplied Google Drive app folder (OAuth only when
  the user explicitly connects).
- Sync playlists, favorites, play counts, and settings; audio files remain local unless the user
  opts in to uploading.
- `NoOpCloudSyncRepository` remains the default when unconfigured; the app stays fully functional
  offline.

## v0.4.0 — Diagnostics & automation hooks
- Observe `PlaybackConnection` and `AudioSafetyState` for user-facing diagnostics (audio session
  info, effect status, playback errors).
- Optional automation triggers (e.g. "night mode after 22:00") built on `AudioProfile`.
- Still zero analytics/telemetry; any export is user-initiated and local.

## v0.5.0+ — Library enhancements
- Additional import formats and metadata editing.
- ReplayGain / per-track normalization metadata.
- Playlist import/export (local files only).
- Tablet / landscape layouts and widgets.

## Later (v1.x)
- Optional encrypted backup, multi-device library transfer over local network.
- Equalizer UI beyond presets (requires careful safety limits).
- Wear OS / Android Auto media browsing via Media3 session (already service-based).

## Non-goals
- No ads, no accounts, no telemetry, no streaming catalog, no background network activity.
