package com.marketwear.indices.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [IndexQuoteEntity::class, DailyPerformanceEntity::class],
    version = 3,
    exportSchema = false
)
abstract class MarketDatabase : RoomDatabase() {

    abstract fun indexQuoteDao(): IndexQuoteDao
    abstract fun dailyPerformanceDao(): DailyPerformanceDao

    companion object {
        const val CREATE_DAILY_PERFORMANCE_TABLE_SQL = """
            CREATE TABLE IF NOT EXISTS `daily_performance` (
                `dateIso` TEXT NOT NULL,
                `normalizedPercentChange` REAL NOT NULL,
                `rawPercentChange` REAL NOT NULL,
                `normalizedScore` REAL NOT NULL,
                `rawScore` REAL NOT NULL,
                `lastUpdatedMillis` INTEGER NOT NULL,
                PRIMARY KEY(`dateIso`)
            )
        """

        /**
         * Non-destructive migration from schema v2 to v3.
         * Preserves all existing `index_quotes` rows while adding the `daily_performance` ledger table
         * used to compute cumulative YTD and Since-Inception gains/losses.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(CREATE_DAILY_PERFORMANCE_TABLE_SQL)
            }
        }

        @Volatile
        private var INSTANCE: MarketDatabase? = null

        fun getInstance(context: Context): MarketDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MarketDatabase::class.java,
                    "market_wear.db"
                )
                    .addMigrations(MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
