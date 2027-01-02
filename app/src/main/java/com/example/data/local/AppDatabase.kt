package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        DownloadEntity::class,
        NotificationEntity::class,
        LocalFileEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        RecentPlayedEntity::class,
        ImportedMediaEntity::class,
        CachedChannelMediaEntity::class,
        ReelCommentEntity::class,
        ReelLikeEntity::class,
        FeaturedPreferenceEntity::class
    ],
    version = 17,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE imported_media ADD COLUMN channelName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE imported_media ADD COLUMN channelHandle TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cached_channel_media ADD COLUMN channelName TEXT NOT NULL DEFAULT 'Rahma Riad | رحمة رياض'")
                db.execSQL("ALTER TABLE cached_channel_media ADD COLUMN channelHandle TEXT NOT NULL DEFAULT '@RahmaRiad'")
                db.execSQL("ALTER TABLE cached_channel_media ADD COLUMN isOfficialChannel INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_files ADD COLUMN mediaType TEXT NOT NULL DEFAULT 'AUDIO'")
                db.execSQL("ALTER TABLE local_files ADD COLUMN folderName TEXT NOT NULL DEFAULT 'موسيقى جهازي'")
                db.execSQL("ALTER TABLE local_files ADD COLUMN sizeBytes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE local_files ADD COLUMN dateModified INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notifications ADD COLUMN thumbnailUrl TEXT")
                db.execSQL("ALTER TABLE notifications ADD COLUMN linkedUrl TEXT")
                db.execSQL("ALTER TABLE imported_media ADD COLUMN categoryName TEXT NOT NULL DEFAULT 'IMPORTED'")
                db.execSQL("ALTER TABLE imported_media ADD COLUMN mediaType TEXT NOT NULL DEFAULT 'ALL'")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reel_likes` (`reelId` TEXT NOT NULL, `likedAt` INTEGER NOT NULL, PRIMARY KEY(`reelId`))"
                )
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_channel_media ADD COLUMN channelAvatarUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cached_channel_media ADD COLUMN durationText TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cached_channel_media ADD COLUMN likesCount TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_files ADD COLUMN publisherName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE local_files ADD COLUMN durationMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE local_files ADD COLUMN widthPx INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE local_files ADD COLUMN heightPx INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE local_files ADD COLUMN frameRateFps REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE local_files ADD COLUMN folderPath TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE favorites ADD COLUMN titleSnapshot TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE favorites ADD COLUMN thumbnailUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE favorites ADD COLUMN youtubeVideoId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE favorites ADD COLUMN externalUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE favorites ADD COLUMN durationFormatted TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE favorites ADD COLUMN viewsCount TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE favorites ADD COLUMN channelName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE favorites ADD COLUMN channelHandle TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE favorites ADD COLUMN isShort INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE favorites ADD COLUMN mediaType TEXT NOT NULL DEFAULT 'VIDEO'")
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recent_played ADD COLUMN titleSnapshot TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE recent_played ADD COLUMN thumbnailUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE recent_played ADD COLUMN youtubeVideoId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE recent_played ADD COLUMN externalUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE recent_played ADD COLUMN durationFormatted TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE recent_played ADD COLUMN viewsCount TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE recent_played ADD COLUMN channelName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE recent_played ADD COLUMN channelHandle TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE recent_played ADD COLUMN isShort INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE recent_played ADD COLUMN mediaType TEXT NOT NULL DEFAULT 'VIDEO'")
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN status TEXT NOT NULL DEFAULT 'COMPLETED'")
                db.execSQL("ALTER TABLE downloads ADD COLUMN progressPercent INTEGER NOT NULL DEFAULT 100")
                db.execSQL("ALTER TABLE downloads ADD COLUMN downloadedBytes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN totalBytes INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE downloads ADD COLUMN sourceUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE downloads ADD COLUMN youtubeVideoId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE downloads ADD COLUMN thumbnailUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE downloads ADD COLUMN thumbnailLocalPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE downloads ADD COLUMN downloadQuality TEXT NOT NULL DEFAULT 'HIGH'")
                db.execSQL("ALTER TABLE downloads ADD COLUMN errorMessage TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE local_files ADD COLUMN thumbnailLocalPath TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN isShort INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN channelName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE downloads ADD COLUMN folderName TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_channel_media ADD COLUMN isUpcomingPremiere INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cached_channel_media ADD COLUMN premiereStartTimeMs INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN widthPx INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN heightPx INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN frameRateFps REAL NOT NULL DEFAULT 0.0")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rahma_riad_db"
                )
                    .addMigrations(
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17
                    )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
