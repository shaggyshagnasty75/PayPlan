package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PaydayRuleEntity::class,
        PaydayBillEntity::class,
        CalendarItemEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class PayPlanDatabase : RoomDatabase() {
    abstract fun payPlanDao(): PayPlanDao

    companion object {
        @Volatile
        private var INSTANCE: PayPlanDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE payday_rules ADD COLUMN ruleKind TEXT NOT NULL DEFAULT 'PAYDAY'")
                db.execSQL("ALTER TABLE payday_rules ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE calendar_items ADD COLUMN quantity REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE calendar_items ADD COLUMN unitCostCents INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE calendar_items ADD COLUMN skipped INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): PayPlanDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PayPlanDatabase::class.java,
                    "payplan_budget.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
