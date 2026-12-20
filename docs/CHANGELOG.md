# Changelog

## 0.2.0 — Device Audio Control, folders & widget

### Added
- **In-player Device Audio bar** on the full-screen player:
  - Direct **Device Volume** slider with Mute / `-` / `+` wired to `AudioManager`
    (`STREAM_MUSIC`), synced live with hardware volume buttons.
  - Safety toggle paired with the existing `DynamicsProcessing` chain and four presets:
    **Day** (`0 dB`), **Headphone Comfort** (`-6 dB`), **Night** (`-12 dB`), **Stealth**
    (`-18 dB`), showing estimated **software ceiling** and **bass trim**.
  - Concise note: Android controls only this device's media output (`STREAM_MUSIC`) and
    `DynamicsProcessing`; it cannot block other apps' OS-level overrides, sound leakage, or
    guarantee avoiding noise fines.
- **Mini-player quick volume button** opening the same Device Audio controls in a sheet.
- **Subfolder grouping on import:** SAF folder-tree imports store each file's relative
  `folderPath`; new **Folders** tab in Library; subfolder name becomes the album fallback when a
  file has no album tag. Room migration `1 → 2` added (no destructive migration).
- **Home-screen AppWidget** with Play, Pause, classic Play/Pause toggle, Previous, Next, and
  Repeat (off → all → one), showing the current track title and artist.
- New strings in English, Arabic (RTL), and German.
- Unit tests for device volume state, dB formatting, and the new safety presets (32 total).

### Changed
- Safety presets are now Day / Night / Stealth / Headphone Comfort (previously Balanced / Night /
  Voice / Warm / Deep bass). Legacy saved keys (`flat`, `voice`, `warm`, `bass`) map to the
  closest new preset on load.
- Version bumped to `0.2.0` (`versionCode 2`).

### Preserved
- In-app language picker (`en`, `ar` with RTL, `de`), private storage, duplicate handling,
  sleep timer, smart playlists, audio safety, and MIT license remain unchanged in behavior.

## 0.1.0-mvp — Phase 1
- Initial offline-first release: private SAF import, private storage, Media3 playback service,
  Home / Library / Search / Playlists / Settings, dynamic artwork accents, EN/AR/DE localization,
  Room schema v1, 23 unit tests.
