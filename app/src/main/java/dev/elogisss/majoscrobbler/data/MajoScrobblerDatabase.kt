package dev.elogisss.majoscrobbler.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PendingScrobble::class, CachedResponse::class],
    version = 4,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class MajoScrobblerDatabase : RoomDatabase() {
    abstract fun pendingScrobbleDao(): PendingScrobbleDao
    abstract fun cachedResponseDao(): CachedResponseDao

    companion object {
        private const val DATABASE_NAME = "majoscrobbler.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cached_responses` (" +
                        "`cacheKey` TEXT NOT NULL, " +
                        "`kind` TEXT NOT NULL, " +
                        "`payloadJson` TEXT NOT NULL, " +
                        "`fetchedAt` INTEGER NOT NULL, " +
                        "`sizeBytes` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`cacheKey`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_responses_fetchedAt` " +
                        "ON `cached_responses` (`fetchedAt`)",
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `pending_scrobbles` ADD COLUMN `albumArtists` " +
                        "TEXT NOT NULL DEFAULT '[]'",
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `pending_scrobbles` ADD COLUMN `profileId` " +
                        "TEXT NOT NULL DEFAULT 'default'",
                )
            }
        }

        @Volatile
        private var instance: MajoScrobblerDatabase? = null

        fun getInstance(context: Context): MajoScrobblerDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MajoScrobblerDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
    }
}
