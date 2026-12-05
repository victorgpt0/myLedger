package com.finance.myledger.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * App Room database — the single source of truth for persisted transactions.
 *
 * v2 → v3 adds `kind`; v3 → v4 adds `reversesId`; v4 → v5 adds `needsReview` and the local
 * `user_rules` table (see [Migrations.ALL]). Older versions still use destructive fallback
 * (re-scan SMS after upgrade).
 */
@Database(
    entities = [TransactionEntity::class, UserRuleEntity::class],
    version = 5,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun userRuleDao(): UserRuleDao
}
