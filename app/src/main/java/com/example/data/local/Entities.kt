package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.SyncState
import java.util.UUID

fun newSyncId(): String = UUID.randomUUID().toString()

@Entity(
    tableName = "categories",
    indices = [Index(value = ["syncId"], unique = true)]
)
data class EquipmentCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncId: String = newSyncId(),
    val name: String,
    val iconKey: String,
    val rangeStart: Int,
    val rangeEnd: Int,
    val sortOrder: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncState: String = SyncState.LOCAL_ONLY.name
)

@Entity(
    tableName = "parts_catalog",
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["oemNumber"])
    ]
)
data class PartCatalogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncId: String = newSyncId(),
    val oemNumber: String,
    val altNumber: String = "",
    val name: String,
    val partType: String,
    val supplier: String = "",
    val unitCost: Double = 0.0,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncState: String = SyncState.LOCAL_ONLY.name
)

@Entity(
    tableName = "pdf_documents",
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["sha256Checksum"])
    ]
)
data class PdfDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncId: String = newSyncId(),
    val title: String,
    val relativePath: String,
    val pageCount: Int,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
    val source: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncState: String = SyncState.LOCAL_ONLY.name
)

@Entity(
    tableName = "rule_templates",
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["categoryId"])
    ]
)
data class RuleTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncId: String = newSyncId(),
    val categoryId: Long,
    val brand: String,
    val model: String,
    val engineSpec: String = "",
    val oilSpec: String = "",
    val fuelSpec: String = "",
    val defaultMeterUnit: String = "HOURS",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncState: String = SyncState.LOCAL_ONLY.name
)

@Entity(
    tableName = "rule_parts",
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["ruleId"]),
        Index(value = ["partId"])
    ]
)
data class RulePartEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncId: String = newSyncId(),
    val ruleId: Long,
    val partId: Long,
    val quantity: Int = 1,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncState: String = SyncState.LOCAL_ONLY.name
)

@Entity(
    tableName = "rule_pdfs",
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["ruleId"]),
        Index(value = ["pdfDocumentId"])
    ]
)
data class RulePdfEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncId: String = newSyncId(),
    val ruleId: Long,
    val pdfDocumentId: Long,
    val sortOrder: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncState: String = SyncState.LOCAL_ONLY.name
)

@Entity(
    tableName = "rule_service_schedules",
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["ruleId"])
    ]
)
data class RuleServiceScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncId: String = newSyncId(),
    val ruleId: Long,
    val serviceName: String,
    val intervalValue: Double,
    val intervalUnit: String,
    val warningThreshold: Double,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncState: String = SyncState.LOCAL_ONLY.name
)

@Entity(
    tableName = "equipment_profiles",
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["unitNumber"]),
        Index(value = ["categoryId"]),
        Index(value = ["ruleId"])
    ]
)
data class EquipmentProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncId: String = newSyncId(),
    val unitNumber: String,
    val categoryId: Long,
    val ruleId: Long? = null,
    val brand: String,
    val model: String,
    val serialNumber: String = "",
    val modelYear: Int? = null,
    val status: String = "ACTIVE",
    val currentMeterReading: Double = 0.0,
    val meterUnit: String = "HOURS",
    val engineSpec: String = "",
    val oilSpec: String = "",
    val fuelSpec: String = "",
    val customNotes: String = "",
    val isAutoGenerated: Boolean = true,
    val lastLookedUpAt: Long? = null,
    val isTemporary: Boolean = false,
    val tempPurpose: String = "",
    val tempOwnerOrVendor: String = "",
    val tempReturnOrDueDate: Long? = null,
    val sourceManualUrl: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncState: String = SyncState.LOCAL_ONLY.name
)

@Entity(
    tableName = "profile_parts",
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["profileId"]),
        Index(value = ["catalogPartId"])
    ]
)
data class ProfilePartEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncId: String = newSyncId(),
    val profileId: Long,
    val catalogPartId: Long? = null,
    val oemNumber: String,
    val altNumber: String = "",
    val name: String,
    val partType: String,
    val supplier: String = "",
    val unitCost: Double = 0.0,
    val quantity: Int = 1,
    val notes: String = "",
    val isCustomOverride: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncState: String = SyncState.LOCAL_ONLY.name
)

@Entity(
    tableName = "profile_pdfs",
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["profileId"]),
        Index(value = ["pdfDocumentId"])
    ]
)
data class ProfilePdfEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncId: String = newSyncId(),
    val profileId: Long,
    val pdfDocumentId: Long,
    val isCustomOverride: Boolean = false,
    val sortOrder: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncState: String = SyncState.LOCAL_ONLY.name
)

@Entity(
    tableName = "part_purchases",
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["profileId"])
    ]
)
data class PartPurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncId: String = newSyncId(),
    val profileId: Long,
    val catalogPartId: Long? = null,
    val oemNumber: String,
    val partName: String,
    val quantity: Int = 1,
    val unitCost: Double = 0.0,
    val totalCost: Double = 0.0,
    val supplier: String = "",
    val invoiceOrPoNumber: String = "",
    val purchaseDate: Long = System.currentTimeMillis(),
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncState: String = SyncState.LOCAL_ONLY.name
)

@Entity(
    tableName = "profile_service_schedules",
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["profileId"])
    ]
)
data class ProfileServiceScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncId: String = newSyncId(),
    val profileId: Long,
    val ruleScheduleId: Long? = null,
    val serviceName: String,
    val intervalValue: Double,
    val intervalUnit: String,
    val warningThreshold: Double,
    val lastCompletedAt: Long? = null,
    val lastCompletedMeter: Double? = null,
    val isCustomOverride: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncState: String = SyncState.LOCAL_ONLY.name
)

@Entity(
    tableName = "service_logs",
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["profileId"]),
        Index(value = ["scheduleId"])
    ]
)
data class ServiceLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncId: String = newSyncId(),
    val profileId: Long,
    val scheduleId: Long? = null,
    val serviceName: String,
    val serviceDate: Long = System.currentTimeMillis(),
    val meterReading: Double = 0.0,
    val technician: String = "",
    val partsUsedSummary: String = "",
    val laborAndPartsCost: Double = 0.0,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncState: String = SyncState.LOCAL_ONLY.name
)
