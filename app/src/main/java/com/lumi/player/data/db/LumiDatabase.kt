package com.lumi.player.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        PlayEventEntity::class,
        DownloadEntity::class,
        ArtistProfileEntity::class,
        TagEntity::class,
        SongTagEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        TrackGainEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class LumiDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun playEventDao(): PlayEventDao
    abstract fun downloadDao(): DownloadDao
    abstract fun artistProfileDao(): ArtistProfileDao
    abstract fun tagDao(): TagDao
    abstract fun songTagDao(): SongTagDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun playlistTrackDao(): PlaylistTrackDao
    abstract fun trackGainDao(): TrackGainDao

    companion object {
        /**
         * Additive 1 -> 2 migration: creates the artist / tag / playlist tables.
         * SQL mirrors the Room-generated schema exactly (table names, columns,
         * primary keys, indices) so the exported 2.json validates.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `artist_profiles` (" +
                        "`artistKey` TEXT NOT NULL, " +
                        "`displayName` TEXT NOT NULL, " +
                        "`imageUri` TEXT, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`artistKey`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tags` (" +
                        "`id` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`color` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `song_tags` (" +
                        "`trackKey` TEXT NOT NULL, " +
                        "`tagId` TEXT NOT NULL, " +
                        "`addedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`trackKey`, `tagId`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_song_tags_tagId` " +
                        "ON `song_tags` (`tagId`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlists` (" +
                        "`id` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`description` TEXT NOT NULL, " +
                        "`color` INTEGER NOT NULL, " +
                        "`imageUri` TEXT, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlist_tracks` (" +
                        "`playlistId` TEXT NOT NULL, " +
                        "`trackKey` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`addedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`playlistId`, `trackKey`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId_position` " +
                        "ON `playlist_tracks` (`playlistId`, `position`)",
                )
            }
        }

        /** Additive 2 -> 3 migration: creates the loudness / gain table. */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `track_gains` (" +
                        "`trackKey` TEXT NOT NULL, " +
                        "`gainDb` REAL NOT NULL, " +
                        "`loudnessLufs` REAL NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`trackKey`))",
                )
            }
        }

        fun build(context: Context): LumiDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                LumiDatabase::class.java,
                "lumi.db",
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
