package dev.elogisss.majoscrobbler.data

import android.content.Context
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MajoScrobblerDatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        MajoScrobblerDatabase::class.java,
    )

    @Test
    fun migrate1To2CreatesCacheTableAndPreservesPendingScrobbles() {
        val dbName = "migration-1-2-test.db"
        ApplicationProvider.getApplicationContext<Context>().deleteDatabase(dbName)

        helper.createDatabase(dbName, 1).apply {
            execSQL(
                "INSERT INTO pending_scrobbles " +
                    "(artists, title, album, durationSeconds, lengthSeconds, time, status, " +
                    "lastError, lastAttemptAt, attempts) VALUES " +
                    "('Artist', 'Title', 'Album', 60, 120, 1700000000, 'PENDING', NULL, NULL, 0)",
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            dbName,
            2,
            true,
            MajoScrobblerDatabase.MIGRATION_1_2,
        )

        migrated.query("SELECT COUNT(*) FROM pending_scrobbles").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
        migrated.query("SELECT title, artists FROM pending_scrobbles").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Title", cursor.getString(0))
            assertEquals("Artist", cursor.getString(1))
        }

        migrated.execSQL(
            "INSERT INTO cached_responses " +
                "(cacheKey, kind, payloadJson, fetchedAt, sizeBytes) " +
                "VALUES ('charts/artists?in=alltime', 'CHARTS', '{}', 1700000000000, 2)",
        )
        migrated.query(
            "SELECT kind, payloadJson, sizeBytes FROM cached_responses " +
                "WHERE cacheKey = 'charts/artists?in=alltime'",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("CHARTS", cursor.getString(0))
            assertEquals("{}", cursor.getString(1))
            assertEquals(2L, cursor.getLong(2))
        }
        migrated.close()
    }

    @Test
    fun migrate2To3AddsAlbumArtistsWithEmptyListDefaultAndPreservesRows() {
        val dbName = "migration-2-3-test.db"
        ApplicationProvider.getApplicationContext<Context>().deleteDatabase(dbName)

        helper.createDatabase(dbName, 2).apply {
            execSQL(
                "INSERT INTO pending_scrobbles " +
                    "(artists, title, album, durationSeconds, lengthSeconds, time, status, " +
                    "lastError, lastAttemptAt, attempts) VALUES " +
                    "('[\"Artist\"]', 'Title', 'Album', 60, 120, 1700000000, 'PENDING', NULL, NULL, 0)",
            )
            execSQL(
                "INSERT INTO cached_responses " +
                    "(cacheKey, kind, payloadJson, fetchedAt, sizeBytes) " +
                    "VALUES ('charts/artists?in=alltime', 'CHARTS', '{}', 1700000000000, 2)",
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            dbName,
            3,
            true,
            MajoScrobblerDatabase.MIGRATION_2_3,
        )

        migrated.query(
            "SELECT artists, title, album, albumArtists FROM pending_scrobbles",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Title", cursor.getString(1))
            assertEquals("Album", cursor.getString(2))
            assertEquals("[]", cursor.getString(3))
        }
        migrated.query("SELECT COUNT(*) FROM cached_responses").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
        migrated.close()
    }

    @Test
    fun migrate3To4AddsProfileIdDefaultAndPreservesRows() {
        val dbName = "migration-3-4-test.db"
        ApplicationProvider.getApplicationContext<Context>().deleteDatabase(dbName)

        helper.createDatabase(dbName, 3).apply {
            execSQL(
                "INSERT INTO pending_scrobbles " +
                    "(artists, title, album, durationSeconds, lengthSeconds, time, status, " +
                    "lastError, lastAttemptAt, attempts, albumArtists) VALUES " +
                    "('[\"Artist\"]', 'Title', 'Album', 60, 120, 1700000000, 'PENDING', " +
                    "NULL, NULL, 0, '[]')",
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            dbName,
            4,
            true,
            MajoScrobblerDatabase.MIGRATION_3_4,
        )

        migrated.query("SELECT title, profileId FROM pending_scrobbles").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Title", cursor.getString(0))
            assertEquals("default", cursor.getString(1))
        }
        migrated.close()
    }

    @Test
    fun migrate1To4ChainsAllMigrationsAndDefaultsAlbumArtistsAndProfileId() {
        val dbName = "migration-1-4-test.db"
        ApplicationProvider.getApplicationContext<Context>().deleteDatabase(dbName)

        helper.createDatabase(dbName, 1).apply {
            execSQL(
                "INSERT INTO pending_scrobbles " +
                    "(artists, title, album, durationSeconds, lengthSeconds, time, status, " +
                    "lastError, lastAttemptAt, attempts) VALUES " +
                    "('[\"Artist\"]', 'Title', 'Album', 60, 120, 1700000000, 'PENDING', NULL, NULL, 0)",
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            dbName,
            4,
            true,
            MajoScrobblerDatabase.MIGRATION_1_2,
            MajoScrobblerDatabase.MIGRATION_2_3,
            MajoScrobblerDatabase.MIGRATION_3_4,
        )

        migrated.query("SELECT title, albumArtists, profileId FROM pending_scrobbles").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Title", cursor.getString(0))
            assertEquals("[]", cursor.getString(1))
            assertEquals("default", cursor.getString(2))
        }
        migrated.close()
    }

    @Test
    fun migrate1To3ChainsBothMigrationsAndDefaultsAlbumArtists() {
        val dbName = "migration-1-3-test.db"
        ApplicationProvider.getApplicationContext<Context>().deleteDatabase(dbName)

        helper.createDatabase(dbName, 1).apply {
            execSQL(
                "INSERT INTO pending_scrobbles " +
                    "(artists, title, album, durationSeconds, lengthSeconds, time, status, " +
                    "lastError, lastAttemptAt, attempts) VALUES " +
                    "('[\"Artist\"]', 'Title', 'Album', 60, 120, 1700000000, 'PENDING', NULL, NULL, 0)",
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            dbName,
            3,
            true,
            MajoScrobblerDatabase.MIGRATION_1_2,
            MajoScrobblerDatabase.MIGRATION_2_3,
        )

        migrated.query("SELECT title, albumArtists FROM pending_scrobbles").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Title", cursor.getString(0))
            assertEquals("[]", cursor.getString(1))
        }
        migrated.close()
    }
}
