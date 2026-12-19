package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        EquipmentCategoryEntity::class,
        PartCatalogEntity::class,
        PdfDocumentEntity::class,
        RuleTemplateEntity::class,
        RulePartEntity::class,
        RulePdfEntity::class,
        RuleServiceScheduleEntity::class,
        EquipmentProfileEntity::class,
        ProfilePartEntity::class,
        ProfilePdfEntity::class,
        PartPurchaseEntity::class,
        ProfileServiceScheduleEntity::class,
        ServiceLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TurfPartsDatabase : RoomDatabase() {
    abstract fun dao(): TurfPartsDao

    companion object {
        @Volatile
        private var INSTANCE: TurfPartsDatabase? = null

        fun getInstance(context: Context): TurfPartsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TurfPartsDatabase::class.java,
                    "turfparts_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
