package com.pulseaudio.app.domain

import com.pulseaudio.app.domain.model.SmartPlaylist
import com.pulseaudio.app.domain.model.SmartPlaylistResolver
import com.pulseaudio.app.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartPlaylistResolverTest {

    private fun track(
        id: Long,
        title: String = "Track $id",
        dateAdded: Long = id,
        favorite: Boolean = false,
        playCount: Int = 0,
        lastPlayedAt: Long? = null,
        missingMetadata: Boolean = false,
    ) = Track(
        id = id,
        title = title,
        artist = "Artist",
        album = "Album",
        durationMs = 180_000L,
        fileName = "$id.mp3",
        dateAdded = dateAdded,
        isFavorite = favorite,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt,
        missingMetadata = missingMetadata,
    )

    private val library = listOf(
        track(1, dateAdded = 100L, favorite = true, playCount = 2, lastPlayedAt = 500L),
        track(2, dateAdded = 300L, playCount = 5, lastPlayedAt = 900L),
        track(3, dateAdded = 200L, favorite = true, playCount = 0, lastPlayedAt = null, missingMetadata = true),
        track(4, dateAdded = 400L, favorite = false, playCount = 1, lastPlayedAt = 700L, missingMetadata = true),
    )

    @Test
    fun recentlyAdded_returnsNewestFirstAndRespectsLimit() {
        val result = SmartPlaylistResolver.resolve(SmartPlaylist.RECENTLY_ADDED, library)
        assertEquals(listOf(4L, 2L, 3L, 1L), result.map { it.id })

        val limited = SmartPlaylistResolver.resolve(SmartPlaylist.RECENTLY_ADDED, library, limit = 2)
        assertEquals(listOf(4L, 2L), limited.map { it.id })
    }

    @Test
    fun favorites_returnsOnlyHeartedTracksNewestFirst() {
        val result = SmartPlaylistResolver.resolve(SmartPlaylist.FAVORITES, library)
        assertEquals(listOf(3L, 1L), result.map { it.id })
    }

    @Test
    fun mostPlayed_returnsOnlyPlayedTracksOrderedByCountThenRecency() {
        val result = SmartPlaylistResolver.resolve(SmartPlaylist.MOST_PLAYED, library)
        assertEquals(listOf(2L, 1L, 4L), result.map { it.id })
        assertTrue(result.none { it.playCount == 0 })
    }

    @Test
    fun recentlyPlayed_returnsOnlyPlayedTracksNewestPlayFirst() {
        val result = SmartPlaylistResolver.resolve(SmartPlaylist.RECENTLY_PLAYED, library)
        assertEquals(listOf(2L, 4L, 1L), result.map { it.id })
    }

    @Test
    fun needsAttention_returnsOnlyTracksWithMissingMetadata() {
        val result = SmartPlaylistResolver.resolve(SmartPlaylist.NEEDS_ATTENTION, library)
        assertEquals(listOf(4L, 3L), result.map { it.id })
    }

    @Test
    fun emptyLibrary_returnsEmptyForEveryBucket() {
        SmartPlaylist.entries.forEach { bucket ->
            assertTrue(SmartPlaylistResolver.resolve(bucket, emptyList()).isEmpty())
        }
    }

    @Test
    fun bucketKeys_roundTrip() {
        SmartPlaylist.entries.forEach { bucket ->
            assertEquals(bucket, SmartPlaylist.fromKey(bucket.key))
        }
        assertEquals(null, SmartPlaylist.fromKey("does_not_exist"))
    }
}
