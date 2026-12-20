package com.pulseaudio.app.domain.model

/**
 * Local-only smart buckets. They are computed from track facts, never stored as playlists,
 * so they stay correct after imports, favorites, and playback without any sync.
 */
enum class SmartPlaylist(val key: String) {
    RECENTLY_ADDED("recently_added"),
    FAVORITES("favorites"),
    MOST_PLAYED("most_played"),
    RECENTLY_PLAYED("recently_played"),
    NEEDS_ATTENTION("needs_attention");

    companion object {
        fun fromKey(key: String?): SmartPlaylist? = entries.firstOrNull { it.key == key }
    }
}

object SmartPlaylistResolver {

    fun resolve(
        bucket: SmartPlaylist,
        tracks: List<Track>,
        limit: Int = 50,
    ): List<Track> {
        val ordered = when (bucket) {
            SmartPlaylist.RECENTLY_ADDED -> tracks.sortedWith(
                compareByDescending<Track> { it.dateAdded }.thenByDescending { it.id },
            )

            SmartPlaylist.FAVORITES -> tracks
                .filter { it.isFavorite }
                .sortedWith(compareByDescending<Track> { it.dateAdded }.thenByDescending { it.id })

            SmartPlaylist.MOST_PLAYED -> tracks
                .filter { it.playCount > 0 }
                .sortedWith(
                    compareByDescending<Track> { it.playCount }
                        .thenByDescending { it.lastPlayedAt ?: 0L }
                        .thenBy { it.title.lowercase() },
                )

            SmartPlaylist.RECENTLY_PLAYED -> tracks
                .filter { it.lastPlayedAt != null }
                .sortedByDescending { it.lastPlayedAt }

            SmartPlaylist.NEEDS_ATTENTION -> tracks
                .filter { it.missingMetadata }
                .sortedWith(compareByDescending<Track> { it.dateAdded }.thenByDescending { it.id })
        }
        return ordered.take(limit)
    }
}
