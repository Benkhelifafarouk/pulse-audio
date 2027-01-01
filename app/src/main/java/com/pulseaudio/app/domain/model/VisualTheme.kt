package com.pulseaudio.app.domain.model

/** Stable persisted keys, independent from audio profiles and Android rendering. */
enum class VisualTheme(val key: String) {
    DARK_EMERALD("dark_emerald"),
    MIDNIGHT_NEON("midnight_neon"),
    WARM_AMBER("warm_amber"),
    SLATE_MINIMAL("slate_minimal");

    companion object {
        val DEFAULT = DARK_EMERALD
        fun fromKey(key: String?): VisualTheme = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}
