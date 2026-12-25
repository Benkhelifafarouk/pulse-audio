package com.pulseaudio.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pulseaudio.app.core.AppConstants

/**
 * Schema history:
 *  - v1 (0.1.0-mvp): tracks, playlists, playlist_tracks.
 *  - v2 (0.2.0): tracks.folderPath for subfolder grouping of SAF tree imports.
 *  - v3 (0.3.0): tracks.gainDb for optional per-track gain trim applied by the playback service.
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
    version = 3,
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
     * Adds the nullable subfolder path column. Existing rows keep null, which means
     * "imported as a single file" (no folder grouping).
     */
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE tracks ADD COLUMN folderPath TEXT")
        }
    }

    /**
     * Adds the per-track gain trim column. Existing rows default to 0 dB (no extra trim).
     */
    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE tracks ADD COLUMN gainDb REAL NOT NULL DEFAULT 0.0")
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}
