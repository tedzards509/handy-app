package eu.edzards.handyapp.core.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun migrate1To2KeepsNotesWithTitleAsBodyAndOtherTables() {
        helper.createDatabase("migration-test", 1).use { db ->
            db.execSQL("INSERT INTO notes VALUES ('a', NULL, 'Shopping', 1, 2, 0)")
            db.execSQL("INSERT INTO notes VALUES ('b', 'f', '  ', 3, 4, 1)")
            db.execSQL("INSERT INTO note_widgets VALUES ('w', 'a', 0, 'text', '{}', 2, 0)")
            db.execSQL("INSERT INTO folders VALUES ('f', NULL, 'Folder', 5, 0)")
        }
        val db = helper.runMigrationsAndValidate("migration-test", 2, true, MIGRATION_1_2)
        db.query("SELECT id, folderId, body, createdAt, updatedAt, deleted FROM notes ORDER BY id").use {
            assertTrue(it.moveToNext())
            assertEquals(listOf("a", null, "Shopping", "1", "2", "0"), (0..5).map { i -> it.getString(i) })
            assertTrue(it.moveToNext())
            assertEquals(listOf("b", "f", "", "3", "4", "1"), (0..5).map { i -> it.getString(i) })
        }
        db.query("SELECT name FROM folders").use { assertTrue(it.moveToNext()) }
        db.query("SELECT name FROM sqlite_master WHERE name = 'note_widgets'").use { assertEquals(0, it.count) }
        db.close()
    }
}
