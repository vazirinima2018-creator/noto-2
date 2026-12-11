package com.nimavaziri.noto.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProjectEntity::class,
        NoteEntity::class,
        NoteFtsEntity::class,
        TaskEntity::class,
        TaskFtsEntity::class,
        InterestItemEntity::class,
        FinanceTransactionEntity::class,
        PodcastFeedEntity::class,
        PodcastEpisodeEntity::class,
        SweetThoughtEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class NotoDatabase : RoomDatabase() {
    abstract fun notoDao(): NotoDao

    companion object {
        @Volatile
        private var instance: NotoDatabase? = null

        /** Preserves all existing v1 user tasks/notes/projects when upgrading to v2 on-device. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `interest_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `rating` INTEGER NOT NULL,
                        `metric_minutes` INTEGER NOT NULL,
                        `date_iso` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_interest_items_category` ON `interest_items` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_interest_items_updated_at` ON `interest_items` (`updated_at`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `finance_transactions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `type` TEXT NOT NULL,
                        `amount_toman` INTEGER NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `date_iso` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_finance_transactions_type` ON `finance_transactions` (`type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_finance_transactions_date_iso` ON `finance_transactions` (`date_iso`)")
            }
        }

        /** Additive v2->v3 migration only: preserve existing Room user data and cache editorial content metadata. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `podcast_feeds` ADD COLUMN `cover_image_url` TEXT")
                db.execSQL("ALTER TABLE `podcast_feeds` ADD COLUMN `website_url` TEXT")
                db.execSQL("ALTER TABLE `podcast_episodes` ADD COLUMN `duration_seconds` INTEGER")
                db.execSQL("ALTER TABLE `podcast_episodes` ADD COLUMN `artwork_url` TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sweet_thoughts_cache` (
                        `content_id` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `published_at` TEXT NOT NULL,
                        `thumbnail_url` TEXT,
                        `thumbnail_local_path` TEXT,
                        `content_url` TEXT NOT NULL,
                        `content_type` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `cached_body` TEXT,
                        `downloaded_file_path` TEXT,
                        `downloaded_file_bytes` INTEGER NOT NULL,
                        `manifest_url` TEXT NOT NULL,
                        `synced_at` INTEGER NOT NULL,
                        PRIMARY KEY(`content_id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sweet_thoughts_cache_status` ON `sweet_thoughts_cache` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sweet_thoughts_cache_published_at` ON `sweet_thoughts_cache` (`published_at`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sweet_thoughts_cache_manifest_url` ON `sweet_thoughts_cache` (`manifest_url`)")
            }
        }

        fun getInstance(context: Context): NotoDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NotoDatabase::class.java,
                    "noto_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
    }
}
