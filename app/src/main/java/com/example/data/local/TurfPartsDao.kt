package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TurfPartsDao {

    // --- Categories ---
    @Query("SELECT * FROM categories WHERE isDeleted = 0 ORDER BY sortOrder ASC, name ASC")
    fun observeCategories(): Flow<List<EquipmentCategoryEntity>>

    @Query("SELECT * FROM categories WHERE isDeleted = 0 ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllCategories(): List<EquipmentCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: EquipmentCategoryEntity): Long

    @Update
    suspend fun updateCategory(category: EquipmentCategoryEntity)

    @Query("UPDATE categories SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteCategory(id: Long, now: Long = System.currentTimeMillis())

    // --- Master Parts Catalog ---
    @Query("SELECT * FROM parts_catalog WHERE isDeleted = 0 ORDER BY partType ASC, name ASC")
    fun observePartsCatalog(): Flow<List<PartCatalogEntity>>

    @Query("SELECT * FROM parts_catalog WHERE isDeleted = 0 ORDER BY partType ASC, name ASC")
    suspend fun getAllCatalogParts(): List<PartCatalogEntity>

    @Query("SELECT * FROM parts_catalog WHERE id = :id AND isDeleted = 0")
    suspend fun getCatalogPartById(id: Long): PartCatalogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCatalogPart(part: PartCatalogEntity): Long

    @Update
    suspend fun updateCatalogPart(part: PartCatalogEntity)

    @Query("UPDATE parts_catalog SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteCatalogPart(id: Long, now: Long = System.currentTimeMillis())

    // --- PDF Documents ---
    @Query("SELECT * FROM pdf_documents WHERE isDeleted = 0 ORDER BY createdAt DESC")
    fun observePdfDocuments(): Flow<List<PdfDocumentEntity>>

    @Query("SELECT * FROM pdf_documents WHERE isDeleted = 0 ORDER BY createdAt DESC")
    suspend fun getAllPdfDocuments(): List<PdfDocumentEntity>

    @Query("SELECT * FROM pdf_documents WHERE id = :id AND isDeleted = 0")
    suspend fun getPdfDocumentById(id: Long): PdfDocumentEntity?

    @Query("SELECT * FROM pdf_documents WHERE sha256Checksum = :checksum AND isDeleted = 0 LIMIT 1")
    suspend fun getPdfByChecksum(checksum: String): PdfDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPdfDocument(doc: PdfDocumentEntity): Long

    @Update
    suspend fun updatePdfDocument(doc: PdfDocumentEntity)

    @Query("UPDATE pdf_documents SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeletePdfDocument(id: Long, now: Long = System.currentTimeMillis())

    // --- Rule Templates ---
    @Query("SELECT * FROM rule_templates WHERE isDeleted = 0 ORDER BY brand ASC, model ASC")
    fun observeRuleTemplates(): Flow<List<RuleTemplateEntity>>

    @Query("SELECT * FROM rule_templates WHERE isDeleted = 0 ORDER BY brand ASC, model ASC")
    suspend fun getAllRuleTemplates(): List<RuleTemplateEntity>

    @Query("SELECT * FROM rule_templates WHERE id = :id AND isDeleted = 0")
    suspend fun getRuleTemplateById(id: Long): RuleTemplateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRuleTemplate(rule: RuleTemplateEntity): Long

    @Update
    suspend fun updateRuleTemplate(rule: RuleTemplateEntity)

    @Query("UPDATE rule_templates SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteRuleTemplate(id: Long, now: Long = System.currentTimeMillis())

    // --- Rule Links (Parts, PDFs, Schedules) ---
    @Query("SELECT * FROM rule_parts WHERE isDeleted = 0")
    fun observeAllRuleParts(): Flow<List<RulePartEntity>>

    @Query("SELECT * FROM rule_parts WHERE ruleId = :ruleId AND isDeleted = 0")
    suspend fun getRuleParts(ruleId: Long): List<RulePartEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRulePart(link: RulePartEntity): Long

    @Query("UPDATE rule_parts SET isDeleted = 1, updatedAt = :now WHERE ruleId = :ruleId")
    suspend fun softDeleteRulePartsForRule(ruleId: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE rule_parts SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteRulePart(id: Long, now: Long = System.currentTimeMillis())

    @Query("SELECT * FROM rule_pdfs WHERE isDeleted = 0 ORDER BY sortOrder ASC, id ASC")
    fun observeAllRulePdfs(): Flow<List<RulePdfEntity>>

    @Query("SELECT * FROM rule_pdfs WHERE ruleId = :ruleId AND isDeleted = 0 ORDER BY sortOrder ASC, id ASC")
    suspend fun getRulePdfs(ruleId: Long): List<RulePdfEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRulePdf(link: RulePdfEntity): Long

    @Query("UPDATE rule_pdfs SET isDeleted = 1, updatedAt = :now WHERE ruleId = :ruleId AND pdfDocumentId = :pdfId")
    suspend fun softDeleteRulePdfLink(ruleId: Long, pdfId: Long, now: Long = System.currentTimeMillis())

    @Query("SELECT * FROM rule_service_schedules WHERE isDeleted = 0 ORDER BY id ASC")
    fun observeAllRuleSchedules(): Flow<List<RuleServiceScheduleEntity>>

    @Query("SELECT * FROM rule_service_schedules WHERE ruleId = :ruleId AND isDeleted = 0 ORDER BY id ASC")
    suspend fun getRuleSchedules(ruleId: Long): List<RuleServiceScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRuleSchedule(schedule: RuleServiceScheduleEntity): Long

    @Query("UPDATE rule_service_schedules SET isDeleted = 1, updatedAt = :now WHERE ruleId = :ruleId")
    suspend fun softDeleteRuleSchedulesForRule(ruleId: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE rule_service_schedules SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteRuleSchedule(id: Long, now: Long = System.currentTimeMillis())

    // --- Equipment Profiles ---
    @Query("SELECT * FROM equipment_profiles WHERE isDeleted = 0 ORDER BY unitNumber ASC")
    fun observeProfiles(): Flow<List<EquipmentProfileEntity>>

    @Query("SELECT * FROM equipment_profiles WHERE isDeleted = 0 ORDER BY unitNumber ASC")
    suspend fun getAllProfiles(): List<EquipmentProfileEntity>

    @Query("SELECT * FROM equipment_profiles WHERE id = :id AND isDeleted = 0")
    fun observeProfileById(id: Long): Flow<EquipmentProfileEntity?>

    @Query("SELECT * FROM equipment_profiles WHERE id = :id AND isDeleted = 0")
    suspend fun getProfileById(id: Long): EquipmentProfileEntity?

    @Query("SELECT * FROM equipment_profiles WHERE unitNumber = :unitNumber AND isDeleted = 0 LIMIT 1")
    suspend fun getProfileByUnitNumber(unitNumber: String): EquipmentProfileEntity?

    @Query("SELECT * FROM equipment_profiles WHERE ruleId = :ruleId AND isDeleted = 0")
    suspend fun getProfilesByRuleId(ruleId: Long): List<EquipmentProfileEntity>

    @Query("SELECT unitNumber FROM equipment_profiles WHERE isDeleted = 0")
    suspend fun getAllActiveUnitNumbers(): List<String>

    @Query("SELECT COUNT(*) FROM equipment_profiles WHERE isDeleted = 0")
    suspend fun countActiveProfiles(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: EquipmentProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: EquipmentProfileEntity)

    @Query("UPDATE equipment_profiles SET lastLookedUpAt = :timestamp WHERE id = :id")
    suspend fun touchProfileLookup(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE equipment_profiles SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteProfile(id: Long, now: Long = System.currentTimeMillis())

    // --- Profile Parts ---
    @Query("SELECT * FROM profile_parts WHERE isDeleted = 0")
    fun observeAllProfileParts(): Flow<List<ProfilePartEntity>>

    @Query("SELECT * FROM profile_parts WHERE profileId = :profileId AND isDeleted = 0 ORDER BY isCustomOverride ASC, partType ASC, name ASC")
    fun observeProfileParts(profileId: Long): Flow<List<ProfilePartEntity>>

    @Query("SELECT * FROM profile_parts WHERE profileId = :profileId AND isDeleted = 0")
    suspend fun getProfileParts(profileId: Long): List<ProfilePartEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfilePart(part: ProfilePartEntity): Long

    @Update
    suspend fun updateProfilePart(part: ProfilePartEntity)

    @Query("UPDATE profile_parts SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteProfilePart(id: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE profile_parts SET isDeleted = 1, updatedAt = :now WHERE profileId = :profileId AND isCustomOverride = 0")
    suspend fun softDeleteInheritedProfileParts(profileId: Long, now: Long = System.currentTimeMillis())

    // --- Profile PDFs ---
    @Query("SELECT * FROM profile_pdfs WHERE isDeleted = 0 ORDER BY sortOrder ASC, id ASC")
    fun observeAllProfilePdfs(): Flow<List<ProfilePdfEntity>>

    @Query("SELECT * FROM profile_pdfs WHERE profileId = :profileId AND isDeleted = 0 ORDER BY isCustomOverride ASC, sortOrder ASC, id ASC")
    fun observeProfilePdfs(profileId: Long): Flow<List<ProfilePdfEntity>>

    @Query("SELECT * FROM profile_pdfs WHERE profileId = :profileId AND isDeleted = 0")
    suspend fun getProfilePdfs(profileId: Long): List<ProfilePdfEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfilePdf(link: ProfilePdfEntity): Long

    @Query("UPDATE profile_pdfs SET isDeleted = 1, updatedAt = :now WHERE profileId = :profileId AND pdfDocumentId = :pdfId")
    suspend fun softDeleteProfilePdfLink(profileId: Long, pdfId: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE profile_pdfs SET isDeleted = 1, updatedAt = :now WHERE profileId = :profileId AND isCustomOverride = 0")
    suspend fun softDeleteInheritedProfilePdfs(profileId: Long, now: Long = System.currentTimeMillis())

    // --- Part Purchases Ledger ---
    @Query("SELECT * FROM part_purchases WHERE isDeleted = 0 ORDER BY purchaseDate DESC, id DESC")
    fun observeAllPurchases(): Flow<List<PartPurchaseEntity>>

    @Query("SELECT * FROM part_purchases WHERE profileId = :profileId AND isDeleted = 0 ORDER BY purchaseDate DESC, id DESC")
    fun observePurchasesForProfile(profileId: Long): Flow<List<PartPurchaseEntity>>

    @Query("SELECT * FROM part_purchases WHERE profileId = :profileId AND isDeleted = 0 ORDER BY purchaseDate DESC, id DESC")
    suspend fun getPurchasesForProfile(profileId: Long): List<PartPurchaseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchase(purchase: PartPurchaseEntity): Long

    @Update
    suspend fun updatePurchase(purchase: PartPurchaseEntity)

    @Query("UPDATE part_purchases SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeletePurchase(id: Long, now: Long = System.currentTimeMillis())

    // --- Profile Service Schedules ---
    @Query("SELECT * FROM profile_service_schedules WHERE isDeleted = 0 ORDER BY id ASC")
    fun observeAllProfileSchedules(): Flow<List<ProfileServiceScheduleEntity>>

    @Query("SELECT * FROM profile_service_schedules WHERE profileId = :profileId AND isDeleted = 0 ORDER BY id ASC")
    fun observeSchedulesForProfile(profileId: Long): Flow<List<ProfileServiceScheduleEntity>>

    @Query("SELECT * FROM profile_service_schedules WHERE profileId = :profileId AND isDeleted = 0")
    suspend fun getSchedulesForProfile(profileId: Long): List<ProfileServiceScheduleEntity>

    @Query("SELECT * FROM profile_service_schedules WHERE id = :id AND isDeleted = 0")
    suspend fun getScheduleById(id: Long): ProfileServiceScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfileSchedule(schedule: ProfileServiceScheduleEntity): Long

    @Update
    suspend fun updateProfileSchedule(schedule: ProfileServiceScheduleEntity)

    @Query("UPDATE profile_service_schedules SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteProfileSchedule(id: Long, now: Long = System.currentTimeMillis())

    // --- Service Logs ---
    @Query("SELECT * FROM service_logs WHERE isDeleted = 0 ORDER BY serviceDate DESC, id DESC")
    fun observeAllServiceLogs(): Flow<List<ServiceLogEntity>>

    @Query("SELECT * FROM service_logs WHERE profileId = :profileId AND isDeleted = 0 ORDER BY serviceDate DESC, id DESC")
    fun observeServiceLogsForProfile(profileId: Long): Flow<List<ServiceLogEntity>>

    @Query("SELECT * FROM service_logs WHERE profileId = :profileId AND isDeleted = 0 ORDER BY serviceDate DESC, id DESC")
    suspend fun getServiceLogsForProfile(profileId: Long): List<ServiceLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServiceLog(log: ServiceLogEntity): Long

    @Query("UPDATE service_logs SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteServiceLog(id: Long, now: Long = System.currentTimeMillis())

    // --- Snapshot Export Queries (Active Records) ---
    @Query("SELECT * FROM rule_parts WHERE isDeleted = 0")
    suspend fun getAllRuleParts(): List<RulePartEntity>

    @Query("SELECT * FROM rule_pdfs WHERE isDeleted = 0")
    suspend fun getAllRulePdfs(): List<RulePdfEntity>

    @Query("SELECT * FROM rule_service_schedules WHERE isDeleted = 0")
    suspend fun getAllRuleSchedules(): List<RuleServiceScheduleEntity>

    @Query("SELECT * FROM profile_parts WHERE isDeleted = 0")
    suspend fun getAllProfileParts(): List<ProfilePartEntity>

    @Query("SELECT * FROM profile_pdfs WHERE isDeleted = 0")
    suspend fun getAllProfilePdfs(): List<ProfilePdfEntity>

    @Query("SELECT * FROM part_purchases WHERE isDeleted = 0")
    suspend fun getAllPurchases(): List<PartPurchaseEntity>

    @Query("SELECT * FROM profile_service_schedules WHERE isDeleted = 0")
    suspend fun getAllProfileSchedules(): List<ProfileServiceScheduleEntity>

    @Query("SELECT * FROM service_logs WHERE isDeleted = 0")
    suspend fun getAllServiceLogs(): List<ServiceLogEntity>

    // --- Clear Tables (Reset / Wipe in Admin Settings) ---
    @Query("DELETE FROM service_logs")
    suspend fun wipeServiceLogs()

    @Query("DELETE FROM profile_service_schedules")
    suspend fun wipeProfileSchedules()

    @Query("DELETE FROM part_purchases")
    suspend fun wipePurchases()

    @Query("DELETE FROM profile_pdfs")
    suspend fun wipeProfilePdfs()

    @Query("DELETE FROM profile_parts")
    suspend fun wipeProfileParts()

    @Query("DELETE FROM equipment_profiles")
    suspend fun wipeProfiles()

    @Query("DELETE FROM rule_service_schedules")
    suspend fun wipeRuleSchedules()

    @Query("DELETE FROM rule_pdfs")
    suspend fun wipeRulePdfs()

    @Query("DELETE FROM rule_parts")
    suspend fun wipeRuleParts()

    @Query("DELETE FROM rule_templates")
    suspend fun wipeRuleTemplates()

    @Query("DELETE FROM pdf_documents")
    suspend fun wipePdfDocuments()

    @Query("DELETE FROM parts_catalog")
    suspend fun wipePartsCatalog()

    @Query("DELETE FROM categories")
    suspend fun wipeCategories()
}
