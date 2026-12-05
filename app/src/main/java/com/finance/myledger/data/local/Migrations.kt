package com.finance.myledger.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migrations {

    /** Every migration, in order — register these with the database builder. */
    val ALL: Array<Migration> by lazy { arrayOf(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5) }

    /**
     * Adds `kind` and backfills it from the stored SMS text, so existing users keep their data.
     * The LIKE checks mirror which [com.finance.myledger.data.parser.MpesaParser] pattern would
     * have matched; SQLite LIKE is case-insensitive for ASCII.
     */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `kind` TEXT NOT NULL DEFAULT 'OTHER'")
            db.execSQL(
                """
                UPDATE `transactions` SET `kind` = CASE
                    WHEN rawMessage LIKE '%withdrawn from%' THEN 'WITHDRAWAL'
                    WHEN rawMessage LIKE '%of airtime%' THEN 'AIRTIME'
                    WHEN rawMessage LIKE '%you have received%' THEN 'RECEIVED'
                    WHEN rawMessage LIKE '%paid to%' THEN 'BUY_GOODS'
                    WHEN rawMessage LIKE '%sent to%for account%' THEN 'PAYBILL'
                    WHEN rawMessage LIKE '%sent to%' THEN 'SEND_MONEY'
                    ELSE 'OTHER'
                END
                """.trimIndent()
            )
        }
    }

    /**
     * Adds `reversesId` (set on reversal rows). No backfill: reversal messages were not parsed
     * before v4, and the parser-version re-import picks them up afterwards.
     */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `reversesId` TEXT")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_reversesId` ON `transactions` (`reversesId`)")
        }
    }

    /**
     * Adds the review flag and the table of locally taught rules. Existing rows are treated as
     * reviewed so upgrades never hide historical totals; the parser-version re-import records
     * newly recognised messages as needing review instead.
     */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `needsReview` INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_needsReview` ON `transactions` (`needsReview`)"
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `user_rules` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `kind` TEXT NOT NULL,
                    `matchKey` TEXT NOT NULL,
                    `transactionType` TEXT,
                    `category` TEXT,
                    `display` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_user_rules_kind_matchKey` ON `user_rules` (`kind`, `matchKey`)"
            )
        }
    }
}
