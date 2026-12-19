package com.example.data.repository

import android.net.Uri
import com.example.data.local.EquipmentCategoryEntity
import com.example.data.local.EquipmentProfileEntity
import com.example.data.local.PartCatalogEntity
import com.example.data.local.PartPurchaseEntity
import com.example.data.local.PdfDocumentEntity
import com.example.data.local.ProfilePartEntity
import com.example.data.local.ProfilePdfEntity
import com.example.data.local.ProfileServiceScheduleEntity
import com.example.data.local.RulePartEntity
import com.example.data.local.RulePdfEntity
import com.example.data.local.RuleServiceScheduleEntity
import com.example.data.local.RuleTemplateEntity
import com.example.data.local.ServiceLogEntity
import com.example.data.pdf.StoredPdfMetadata
import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * v2-READY DATA-SOURCE BOUNDARY
 *
 * In v1, [LocalRoomDataSource] is active (100% offline on-device storage).
 *
 * In v2 (self-hosted company / boss's PC server), a RemoteServerDataSource implementing
 * this contract can slot in beneath EquipmentRepository with zero UI changes:
 *   - GET  /api/v1/sync/pull?since=<updatedAt>     (delta pull including isDeleted tombstones)
 *   - POST /api/v1/sync/push                        (upload PENDING_UPLOAD records by syncId UUID)
 *   - GET  /api/v1/pdfs/{sha256Checksum}            (fetch missing PDFs deduplicated by SHA-256)
 *   - PUT  /api/v1/pdfs/{sha256Checksum}            (upload new local PDF manuals)
 *   - POST /api/v1/import-snapshot                  (seed server from v1 JSON Snapshot Export)
 */
interface EquipmentDataSource {
    fun observeCategories(): Flow<List<EquipmentCategoryEntity>>
    fun observePartsCatalog(): Flow<List<PartCatalogEntity>>
    fun observePdfDocuments(): Flow<List<PdfDocumentEntity>>
    fun observeRuleTemplates(): Flow<List<RuleTemplateEntity>>
    fun observeAllRuleParts(): Flow<List<RulePartEntity>>
    fun observeAllRulePdfs(): Flow<List<RulePdfEntity>>
    fun observeAllRuleSchedules(): Flow<List<RuleServiceScheduleEntity>>
    fun observeProfiles(): Flow<List<EquipmentProfileEntity>>
    fun observeProfileById(id: Long): Flow<EquipmentProfileEntity?>
    fun observeAllProfileParts(): Flow<List<ProfilePartEntity>>
    fun observeProfileParts(profileId: Long): Flow<List<ProfilePartEntity>>
    fun observeAllProfilePdfs(): Flow<List<ProfilePdfEntity>>
    fun observeProfilePdfs(profileId: Long): Flow<List<ProfilePdfEntity>>
    fun observeAllPurchases(): Flow<List<PartPurchaseEntity>>
    fun observePurchasesForProfile(profileId: Long): Flow<List<PartPurchaseEntity>>
    fun observeAllProfileSchedules(): Flow<List<ProfileServiceScheduleEntity>>
    fun observeSchedulesForProfile(profileId: Long): Flow<List<ProfileServiceScheduleEntity>>
    fun observeAllServiceLogs(): Flow<List<ServiceLogEntity>>
    fun observeServiceLogsForProfile(profileId: Long): Flow<List<ServiceLogEntity>>

    suspend fun getAllCategories(): List<EquipmentCategoryEntity>
    suspend fun getAllCatalogParts(): List<PartCatalogEntity>
    suspend fun getAllPdfDocuments(): List<PdfDocumentEntity>
    suspend fun getPdfDocumentById(id: Long): PdfDocumentEntity?
    suspend fun getPdfByChecksum(checksum: String): PdfDocumentEntity?
    suspend fun getAllRuleTemplates(): List<RuleTemplateEntity>
    suspend fun getRuleTemplateById(id: Long): RuleTemplateEntity?
    suspend fun getRuleParts(ruleId: Long): List<RulePartEntity>
    suspend fun getRulePdfs(ruleId: Long): List<RulePdfEntity>
    suspend fun getRuleSchedules(ruleId: Long): List<RuleServiceScheduleEntity>
    suspend fun getAllProfiles(): List<EquipmentProfileEntity>
    suspend fun getProfileById(id: Long): EquipmentProfileEntity?
    suspend fun getProfileByUnitNumber(unitNumber: String): EquipmentProfileEntity?
    suspend fun getProfilesByRuleId(ruleId: Long): List<EquipmentProfileEntity>
    suspend fun getAllActiveUnitNumbers(): List<String>
    suspend fun getProfileParts(profileId: Long): List<ProfilePartEntity>
    suspend fun getProfilePdfs(profileId: Long): List<ProfilePdfEntity>
    suspend fun getPurchasesForProfile(profileId: Long): List<PartPurchaseEntity>
    suspend fun getSchedulesForProfile(profileId: Long): List<ProfileServiceScheduleEntity>
    suspend fun getScheduleById(id: Long): ProfileServiceScheduleEntity?
    suspend fun getServiceLogsForProfile(profileId: Long): List<ServiceLogEntity>

    suspend fun saveCategory(entity: EquipmentCategoryEntity): Long
    suspend fun deleteCategory(id: Long)

    suspend fun saveCatalogPart(entity: PartCatalogEntity): Long
    suspend fun deleteCatalogPart(id: Long)

    suspend fun savePdfDocument(entity: PdfDocumentEntity): Long
    suspend fun deletePdfDocument(id: Long)

    suspend fun saveRuleTemplate(entity: RuleTemplateEntity): Long
    suspend fun deleteRuleTemplate(id: Long)
    suspend fun replaceRuleParts(ruleId: Long, parts: List<RulePartEntity>)
    suspend fun linkRulePdf(ruleId: Long, pdfId: Long, sortOrder: Int)
    suspend fun unlinkRulePdf(ruleId: Long, pdfId: Long)
    suspend fun replaceRuleSchedules(ruleId: Long, schedules: List<RuleServiceScheduleEntity>)

    suspend fun saveProfile(entity: EquipmentProfileEntity): Long
    suspend fun touchProfileLookup(id: Long)
    suspend fun deleteProfile(id: Long)

    suspend fun saveProfilePart(entity: ProfilePartEntity): Long
    suspend fun deleteProfilePart(id: Long)
    suspend fun deleteInheritedProfileParts(profileId: Long)

    suspend fun linkProfilePdf(profileId: Long, pdfId: Long, isCustomOverride: Boolean, sortOrder: Int)
    suspend fun unlinkProfilePdf(profileId: Long, pdfId: Long)
    suspend fun deleteInheritedProfilePdfs(profileId: Long)

    suspend fun savePurchase(entity: PartPurchaseEntity): Long
    suspend fun deletePurchase(id: Long)

    suspend fun saveProfileSchedule(entity: ProfileServiceScheduleEntity): Long
    suspend fun deleteProfileSchedule(id: Long)

    suspend fun saveServiceLog(entity: ServiceLogEntity): Long
    suspend fun deleteServiceLog(id: Long)

    suspend fun <T> runInTransaction(block: suspend () -> T): T
    suspend fun wipeAllData()

    suspend fun getAllRuleParts(): List<RulePartEntity>
    suspend fun getAllRulePdfs(): List<RulePdfEntity>
    suspend fun getAllRuleSchedules(): List<RuleServiceScheduleEntity>
    suspend fun getAllProfileParts(): List<ProfilePartEntity>
    suspend fun getAllProfilePdfs(): List<ProfilePdfEntity>
    suspend fun getAllPurchases(): List<PartPurchaseEntity>
    suspend fun getAllProfileSchedules(): List<ProfileServiceScheduleEntity>
    suspend fun getAllServiceLogs(): List<ServiceLogEntity>
}

interface PdfAssetProvider {
    fun resolveLocalFile(relativePath: String): File
    fun existsLocally(relativePath: String): Boolean
    suspend fun importFromDocumentUri(uri: Uri, customTitle: String? = null): Result<StoredPdfMetadata>
    suspend fun saveGeneratedPdf(suggestedBaseName: String, title: String, writer: (File) -> Unit): StoredPdfMetadata
    fun deleteLocalAsset(relativePath: String)
    fun clearAllAssets()
}
