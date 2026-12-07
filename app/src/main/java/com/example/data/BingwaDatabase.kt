package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        BundleRuleEntity::class,
        PurchaseOrderEntity::class,
        AutomationLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(BingwaConverters::class)
abstract class BingwaDatabase : RoomDatabase() {
    abstract fun bundleRuleDao(): BundleRuleDao
    abstract fun purchaseOrderDao(): PurchaseOrderDao
    abstract fun automationLogDao(): AutomationLogDao

    companion object {
        @Volatile
        private var INSTANCE: BingwaDatabase? = null

        fun getInstance(context: Context): BingwaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BingwaDatabase::class.java,
                    "bingwa_auto_db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
