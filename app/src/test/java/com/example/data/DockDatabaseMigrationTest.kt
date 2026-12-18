package com.example.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.example.data.local.DockAlarmEntity
import com.example.data.local.DockDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Builds databases exactly as older app versions left them, then opens them with the current
 * code. Room checks the migrated schema against the v4 schema and throws if they differ, so
 * these tests fail if a migration is missing or wrong, instead of users losing their alarms.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DockDatabaseMigrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "migration-test.db"
    private var db: DockDatabase? = null

    @After fun tearDown() {
        db?.close()
        context.deleteDatabase(name)
    }

    private val v2Tables = listOf(
        "CREATE TABLE `dock_notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `category` TEXT NOT NULL, `isPinned` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
        "CREATE TABLE `dock_agenda_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `providerType` TEXT NOT NULL, `startTimeMillis` INTEGER NOT NULL, `endTimeMillis` INTEGER NOT NULL, `locationOrSender` TEXT NOT NULL, `isCompleted` INTEGER NOT NULL)",
        "CREATE TABLE `agent_messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `role` TEXT NOT NULL, `text` TEXT NOT NULL, `sourceBadge` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL)",
        "CREATE TABLE `connected_accounts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `emailAddress` TEXT NOT NULL, `displayName` TEXT NOT NULL, `providerType` TEXT NOT NULL, `isSyncEnabled` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
        "CREATE TABLE `dock_alarms` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `hour` INTEGER NOT NULL, `minute` INTEGER NOT NULL, `label` TEXT NOT NULL, `isEnabled` INTEGER NOT NULL, `snoozedUntilMillis` INTEGER, `lastTriggeredMinuteKey` INTEGER NOT NULL)"
    )

    private val v3AlarmExtras = listOf(
        "ALTER TABLE dock_alarms ADD COLUMN repeatDaysMask INTEGER NOT NULL DEFAULT 127",
        "ALTER TABLE dock_alarms ADD COLUMN skipUntilMillis INTEGER",
        "ALTER TABLE dock_alarms ADD COLUMN vibrateOnly INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE dock_alarms ADD COLUMN dismissChallenge INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE dock_alarms ADD COLUMN soundUri TEXT"
    )

    private fun createLegacy(version: Int, statements: List<String>, seed: (SQLiteDatabase) -> Unit) {
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { raw ->
            statements.forEach(raw::execSQL)
            seed(raw)
            raw.version = version
        }
    }

    private fun openCurrent(): DockDatabase =
        Room.databaseBuilder(context, DockDatabase::class.java, name)
            .addMigrations(*DockDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
            .also { db = it }

    private fun seedAlarm(raw: SQLiteDatabase) {
        raw.insert("dock_alarms", null, ContentValues().apply {
            put("hour", 6); put("minute", 45); put("label", "Gym")
            put("isEnabled", 1); put("lastTriggeredMinuteKey", 0L)
        })
    }

    @Test fun v2AlarmsSurviveUpgrade() = runBlocking {
        createLegacy(2, v2Tables, ::seedAlarm)
        val alarm = openCurrent().dockDao().getAlarm(1)
        assertNotNull("alarm lost during migration", alarm)
        assertEquals(6, alarm!!.hour)
        assertEquals("Gym", alarm.label)
        assertEquals(DockAlarmEntity.ALL_DAYS_MASK, alarm.repeatDaysMask)
        assertFalse(alarm.vibrateOnly)
        assertNull(alarm.soundUri)
    }

    @Test fun v3UpgradeAddsWellnessTables() = runBlocking {
        createLegacy(3, v2Tables + v3AlarmExtras, ::seedAlarm)
        val database = openCurrent()
        assertNotNull(database.dockDao().getAlarm(1))
        database.openHelper.writableDatabase.query("SELECT COUNT(*) FROM wellness_log").use { c ->
            c.moveToFirst(); assertEquals(0, c.getInt(0))
        }
        database.openHelper.writableDatabase.query("SELECT COUNT(*) FROM daily_priorities").use { c ->
            c.moveToFirst(); assertEquals(0, c.getInt(0))
        }
    }

    @Test fun migrationsCoverEveryVersionFromTwo() {
        val steps = DockDatabase.ALL_MIGRATIONS.map { it.startVersion to it.endVersion }.sortedBy { it.first }
        val current = openCurrent().openHelper.readableDatabase.version
        var v = 2
        steps.forEach { (from, to) -> assertEquals(v, from); v = to }
        assertEquals(current, v)
    }
}
