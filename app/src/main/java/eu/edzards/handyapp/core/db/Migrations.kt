package eu.edzards.handyapp.core.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Notes become one markdown body: the old title is its first line; widget contents are dropped. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE `notes_new` (`id` TEXT NOT NULL, `folderId` TEXT, `body` TEXT NOT NULL DEFAULT '', " +
                "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "INSERT INTO `notes_new` (`id`, `folderId`, `body`, `createdAt`, `updatedAt`, `deleted`) " +
                "SELECT `id`, `folderId`, trim(`title`), `createdAt`, `updatedAt`, `deleted` FROM `notes`",
        )
        db.execSQL("DROP TABLE `notes`")
        db.execSQL("ALTER TABLE `notes_new` RENAME TO `notes`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_folderId` ON `notes` (`folderId`)")
        db.execSQL("DROP TABLE `note_widgets`")
    }
}
