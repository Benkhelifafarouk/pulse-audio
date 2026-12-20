package com.pulseaudio.app.core

/**
 * Single place for storage names, limits, and notification identifiers.
 * Phase 1 is intentionally offline-only: there are no endpoint URLs here.
 */
object AppConstants {
    const val MUSIC_DIR = "music"
    const val ARTWORK_DIR = "artwork"

    const val DATABASE_NAME = "pulse-audio.db"
    const val SETTINGS_DATASTORE = "pulse_settings"
    const val LANGUAGE_PREFS = "pulse_language"

    const val NOTIFICATION_CHANNEL_ID = "pulse_playback"
    const val NOTIFICATION_ID = 1001

    const val MAX_ARTWORK_PX = 640
    const val ARTWORK_JPEG_QUALITY = 88

    const val SMART_LIST_LIMIT = 50
    const val HOME_SONG_PREVIEW = 6

    val SUPPORTED_AUDIO_EXTENSIONS = setOf("mp3", "m4a", "ogg", "flac", "wav")
}
