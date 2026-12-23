package com.expensetracker.app.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Schema changes between database versions. Each one only adds; existing expense rows are kept as they are. */
object DatabaseMigrations {

    /** Adds the assistant's tasks, lists and list items. The expenses table is untouched. */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Copied from Room's generated schema (schemas/.../2.json), so Room's check after migrating passes.
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`title` TEXT NOT NULL, `notes` TEXT NOT NULL, `dueAt` INTEGER, `priority` TEXT NOT NULL, " +
                    "`category` TEXT NOT NULL, `repeat` TEXT NOT NULL, `nagMinutes` INTEGER NOT NULL, " +
                    "`phone` TEXT NOT NULL, `address` TEXT NOT NULL, `done` INTEGER NOT NULL, `completedAt` INTEGER, " +
                    "`lastNotifiedAt` INTEGER, `snoozedUntil` INTEGER, `createdAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `personal_lists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `list_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`listId` INTEGER NOT NULL, `text` TEXT NOT NULL, `done` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_list_items_listId` ON `list_items` (`listId`)")
        }
    }

    /** Adds monthly budgets. */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `budgets` (`category` TEXT NOT NULL, `monthlyAgorot` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`category`))"
            )
        }
    }

    /** Adds the "ממתין לתשובה" list. */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `waiting_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`who` TEXT NOT NULL, `what` TEXT NOT NULL, `notes` TEXT NOT NULL, `checkAt` INTEGER, " +
                    "`done` INTEGER NOT NULL, `doneAt` INTEGER, `createdAt` INTEGER NOT NULL)"
            )
        }
    }

    /** Version 5: meetings kept on the phone. Two columns are added to tasks; nothing else changes. */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `kind` TEXT NOT NULL DEFAULT 'TASK'")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `endAt` INTEGER")
        }
    }

    /** Version 6: "remind until I acknowledge" on tasks, and amount/next-step on tasks and waiting items. */
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `confirmUntilAck` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `ackedAt` INTEGER")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `amountAgorot` INTEGER")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `nextStep` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `waiting_items` ADD COLUMN `amountAgorot` INTEGER")
            db.execSQL("ALTER TABLE `waiting_items` ADD COLUMN `nextStep` TEXT NOT NULL DEFAULT ''")
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
}
