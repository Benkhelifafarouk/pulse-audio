package com.pulseaudio.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import com.pulseaudio.app.core.AppConstants

/**
 * Schema history:
 *  - v1 (0.1.0-mvp): tracks, playlists, playlist_tracks.
 *
 * Rules for future phases:
 *  - Never call fallbackToDestructiveMigration(). Missing migrations must fail loudly.
 *  - Bump [version], add a Migration to [PulseMigrations.ALL], export the schema JSON, and
 *    cover it with a migration test.
 */
@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class PulseDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao

    abstract fun playlistDao(): PlaylistDao

    companion object {
        @Volatile
        private var instance: PulseDatabase? = null

        fun getInstance(context: Context): PulseDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PulseDatabase::class.java,
                    AppConstants.DATABASE_NAME,
                )
                    .addMigrations(*PulseMigrations.ALL)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

object PulseMigrations {
    /**
     * Example for the next schema change:
     * val MIGRATION_1_2 = object : Migration(1, 2) { override fun migrate(db: SupportSQLiteDatabase) { ... } }
     */
    val ALL: Array<Migration> = emptyArray()
}
