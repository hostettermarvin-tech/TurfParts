package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    version = 2,
    exportSchema = false
)
abstract class TurfPartsDatabase : RoomDatabase() {
    abstract fun dao(): TurfPartsDao

    companion object {
        @Volatile
        private var INSTANCE: TurfPartsDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE equipment_profiles ADD COLUMN isTemporary INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE equipment_profiles ADD COLUMN tempPurpose TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE equipment_profiles ADD COLUMN tempOwnerOrVendor TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE equipment_profiles ADD COLUMN tempReturnOrDueDate INTEGER")
                db.execSQL("ALTER TABLE equipment_profiles ADD COLUMN sourceManualUrl TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): TurfPartsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TurfPartsDatabase::class.java,
                    "turfparts_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
