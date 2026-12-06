package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

@Database(
    entities = [
        BrowserTabEntity::class,
        BookmarkEntity::class,
        HistoryEntity::class,
        DownloadEntity::class,
        SearchHistoryEntity::class,
        BrowserSettingsEntity::class,
        WebsitePermissionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NarayanDatabase : RoomDatabase() {
    abstract fun browserTabDao(): BrowserTabDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun browserSettingsDao(): BrowserSettingsDao
    abstract fun websitePermissionDao(): WebsitePermissionDao

    companion object {
        private const val DATABASE_NAME = "narayan_browser.db"

        /**
         * Explicit migrations registry for future schema upgrades without losing user data.
         */
        val ALL_MIGRATIONS: Array<Migration> = emptyArray()

        @Volatile
        private var instance: NarayanDatabase? = null

        fun getInstance(context: Context): NarayanDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NarayanDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
