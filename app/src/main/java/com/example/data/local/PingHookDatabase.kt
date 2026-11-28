package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [GameEntity::class, CustomDnsEntity::class, RelayProfileEntity::class],
    version = 2,
    exportSchema = false
)
abstract class PingHookDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao
    abstract fun customDnsDao(): CustomDnsDao
    abstract fun relayProfileDao(): RelayProfileDao

    companion object {
        @Volatile
        private var INSTANCE: PingHookDatabase? = null

        @Volatile
        private var instanceAppIdentity: Int = 0

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN splitDnsEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE games ADD COLUMN relayProfileId INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS relay_profiles (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        type TEXT NOT NULL,
                        host TEXT NOT NULL,
                        port INTEGER NOT NULL,
                        username TEXT NOT NULL,
                        password TEXT NOT NULL,
                        rawConfig TEXT NOT NULL,
                        lastPingMs INTEGER,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): PingHookDatabase {
            val app = context.applicationContext
            val appIdentity = System.identityHashCode(app)
            val existing = INSTANCE
            if (existing != null && instanceAppIdentity == appIdentity) {
                return existing
            }
            return synchronized(this) {
                val syncedExisting = INSTANCE
                if (syncedExisting != null && instanceAppIdentity == appIdentity) {
                    syncedExisting
                } else {
                    try {
                        syncedExisting?.close()
                    } catch (_: Exception) {
                    }
                    Room.databaseBuilder(
                        app,
                        PingHookDatabase::class.java,
                        "pinghook_local.db"
                    )
                        .addMigrations(MIGRATION_1_2)
                        .build()
                        .also {
                            INSTANCE = it
                            instanceAppIdentity = appIdentity
                        }
                }
            }
        }
    }
}
