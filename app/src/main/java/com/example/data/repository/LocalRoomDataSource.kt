package com.example.data.repository

import android.net.Uri
import androidx.room.withTransaction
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
import com.example.data.local.TurfPartsDatabase
import com.example.data.pdf.PdfStorageManager
import com.example.data.pdf.StoredPdfMetadata
import kotlinx.coroutines.flow.Flow
import java.io.File

class LocalRoomDataSource(
    private val database: TurfPartsDatabase
) : EquipmentDataSource {

    private val dao = database.dao()

    override fun observeCategories(): Flow<List<EquipmentCategoryEntity>> = dao.observeCategories()
    override fun observePartsCatalog(): Flow<List<PartCatalogEntity>> = dao.observePartsCatalog()
    override fun observePdfDocuments(): Flow<List<PdfDocumentEntity>> = dao.observePdfDocuments()
    override fun observeRuleTemplates(): Flow<List<RuleTemplateEntity>> = dao.observeRuleTemplates()
    override fun observeAllRuleParts(): Flow<List<RulePartEntity>> = dao.observeAllRuleParts()
    override fun observeAllRulePdfs(): Flow<List<RulePdfEntity>> = dao.observeAllRulePdfs()
    override fun observeAllRuleSchedules(): Flow<List<RuleServiceScheduleEntity>> = dao.observeAllRuleSchedules()
    override fun observeProfiles(): Flow<List<EquipmentProfileEntity>> = dao.observeProfiles()
    override fun observeProfileById(id: Long): Flow<EquipmentProfileEntity?> = dao.observeProfileById(id)
    override fun observeAllProfileParts(): Flow<List<ProfilePartEntity>> = dao.observeAllProfileParts()
    override fun observeProfileParts(profileId: Long): Flow<List<ProfilePartEntity>> = dao.observeProfileParts(profileId)
    override fun observeAllProfilePdfs(): Flow<List<ProfilePdfEntity>> = dao.observeAllProfilePdfs()
    override fun observeProfilePdfs(profileId: Long): Flow<List<ProfilePdfEntity>> = dao.observeProfilePdfs(profileId)
    override fun observeAllPurchases(): Flow<List<PartPurchaseEntity>> = dao.observeAllPurchases()
    override fun observePurchasesForProfile(profileId: Long): Flow<List<PartPurchaseEntity>> = dao.observePurchasesForProfile(profileId)
    override fun observeAllProfileSchedules(): Flow<List<ProfileServiceScheduleEntity>> = dao.observeAllProfileSchedules()
    override fun observeSchedulesForProfile(profileId: Long): Flow<List<ProfileServiceScheduleEntity>> = dao.observeSchedulesForProfile(profileId)
    override fun observeAllServiceLogs(): Flow<List<ServiceLogEntity>> = dao.observeAllServiceLogs()
    override fun observeServiceLogsForProfile(profileId: Long): Flow<List<ServiceLogEntity>> = dao.observeServiceLogsForProfile(profileId)

    override suspend fun getAllCategories() = dao.getAllCategories()
    override suspend fun getAllCatalogParts() = dao.getAllCatalogParts()
    override suspend fun getAllPdfDocuments() = dao.getAllPdfDocuments()
    override suspend fun getPdfDocumentById(id: Long) = dao.getPdfDocumentById(id)
    override suspend fun getPdfByChecksum(checksum: String) = dao.getPdfByChecksum(checksum)
    override suspend fun getAllRuleTemplates() = dao.getAllRuleTemplates()
    override suspend fun getRuleTemplateById(id: Long) = dao.getRuleTemplateById(id)
    override suspend fun getRuleParts(ruleId: Long) = dao.getRuleParts(ruleId)
    override suspend fun getRulePdfs(ruleId: Long) = dao.getRulePdfs(ruleId)
    override suspend fun getRuleSchedules(ruleId: Long) = dao.getRuleSchedules(ruleId)
    override suspend fun getAllProfiles() = dao.getAllProfiles()
    override suspend fun getProfileById(id: Long) = dao.getProfileById(id)
    override suspend fun getProfileByUnitNumber(unitNumber: String) = dao.getProfileByUnitNumber(unitNumber)
    override suspend fun getProfilesByRuleId(ruleId: Long) = dao.getProfilesByRuleId(ruleId)
    override suspend fun getAllActiveUnitNumbers() = dao.getAllActiveUnitNumbers()
    override suspend fun getProfileParts(profileId: Long) = dao.getProfileParts(profileId)
    override suspend fun getProfilePdfs(profileId: Long) = dao.getProfilePdfs(profileId)
    override suspend fun getPurchasesForProfile(profileId: Long) = dao.getPurchasesForProfile(profileId)
    override suspend fun getSchedulesForProfile(profileId: Long) = dao.getSchedulesForProfile(profileId)
    override suspend fun getScheduleById(id: Long) = dao.getScheduleById(id)
    override suspend fun getServiceLogsForProfile(profileId: Long) = dao.getServiceLogsForProfile(profileId)

    override suspend fun saveCategory(entity: EquipmentCategoryEntity): Long {
        val stamped = entity.copy(updatedAt = System.currentTimeMillis())
        return if (stamped.id == 0L) dao.insertCategory(stamped)
        else { dao.updateCategory(stamped); stamped.id }
    }

    override suspend fun deleteCategory(id: Long) = dao.softDeleteCategory(id)

    override suspend fun saveCatalogPart(entity: PartCatalogEntity): Long {
        val stamped = entity.copy(updatedAt = System.currentTimeMillis())
        return if (stamped.id == 0L) dao.insertCatalogPart(stamped)
        else { dao.updateCatalogPart(stamped); stamped.id }
    }

    override suspend fun deleteCatalogPart(id: Long) = dao.softDeleteCatalogPart(id)

    override suspend fun savePdfDocument(entity: PdfDocumentEntity): Long {
        val stamped = entity.copy(updatedAt = System.currentTimeMillis())
        return if (stamped.id == 0L) dao.insertPdfDocument(stamped)
        else { dao.updatePdfDocument(stamped); stamped.id }
    }

    override suspend fun deletePdfDocument(id: Long) = dao.softDeletePdfDocument(id)

    override suspend fun saveRuleTemplate(entity: RuleTemplateEntity): Long {
        val stamped = entity.copy(updatedAt = System.currentTimeMillis())
        return if (stamped.id == 0L) dao.insertRuleTemplate(stamped)
        else { dao.updateRuleTemplate(stamped); stamped.id }
    }

    override suspend fun deleteRuleTemplate(id: Long) = dao.softDeleteRuleTemplate(id)

    override suspend fun replaceRuleParts(ruleId: Long, parts: List<RulePartEntity>) {
        database.withTransaction {
            dao.softDeleteRulePartsForRule(ruleId)
            parts.forEach { dao.insertRulePart(it.copy(ruleId = ruleId, updatedAt = System.currentTimeMillis())) }
        }
    }

    override suspend fun linkRulePdf(ruleId: Long, pdfId: Long, sortOrder: Int) {
        val existing = dao.getRulePdfs(ruleId).firstOrNull { it.pdfDocumentId == pdfId }
        if (existing == null) {
            dao.insertRulePdf(RulePdfEntity(ruleId = ruleId, pdfDocumentId = pdfId, sortOrder = sortOrder))
        }
    }

    override suspend fun unlinkRulePdf(ruleId: Long, pdfId: Long) = dao.softDeleteRulePdfLink(ruleId, pdfId)

    override suspend fun replaceRuleSchedules(ruleId: Long, schedules: List<RuleServiceScheduleEntity>) {
        database.withTransaction {
            dao.softDeleteRuleSchedulesForRule(ruleId)
            schedules.forEach { dao.insertRuleSchedule(it.copy(ruleId = ruleId, updatedAt = System.currentTimeMillis())) }
        }
    }

    override suspend fun saveProfile(entity: EquipmentProfileEntity): Long {
        val stamped = entity.copy(updatedAt = System.currentTimeMillis())
        return if (stamped.id == 0L) dao.insertProfile(stamped)
        else { dao.updateProfile(stamped); stamped.id }
    }

    override suspend fun touchProfileLookup(id: Long) = dao.touchProfileLookup(id)
    override suspend fun deleteProfile(id: Long) = dao.softDeleteProfile(id)

    override suspend fun saveProfilePart(entity: ProfilePartEntity): Long {
        val stamped = entity.copy(updatedAt = System.currentTimeMillis())
        return if (stamped.id == 0L) dao.insertProfilePart(stamped)
        else { dao.updateProfilePart(stamped); stamped.id }
    }

    override suspend fun deleteProfilePart(id: Long) = dao.softDeleteProfilePart(id)
    override suspend fun deleteInheritedProfileParts(profileId: Long) = dao.softDeleteInheritedProfileParts(profileId)

    override suspend fun linkProfilePdf(profileId: Long, pdfId: Long, isCustomOverride: Boolean, sortOrder: Int) {
        val existing = dao.getProfilePdfs(profileId).firstOrNull { it.pdfDocumentId == pdfId }
        if (existing == null) {
            dao.insertProfilePdf(
                ProfilePdfEntity(
                    profileId = profileId,
                    pdfDocumentId = pdfId,
                    isCustomOverride = isCustomOverride,
                    sortOrder = sortOrder
                )
            )
        }
    }

    override suspend fun unlinkProfilePdf(profileId: Long, pdfId: Long) =
        dao.softDeleteProfilePdfLink(profileId, pdfId)

    override suspend fun deleteInheritedProfilePdfs(profileId: Long) =
        dao.softDeleteInheritedProfilePdfs(profileId)

    override suspend fun savePurchase(entity: PartPurchaseEntity): Long {
        val stamped = entity.copy(updatedAt = System.currentTimeMillis())
        return if (stamped.id == 0L) dao.insertPurchase(stamped)
        else { dao.updatePurchase(stamped); stamped.id }
    }

    override suspend fun deletePurchase(id: Long) = dao.softDeletePurchase(id)

    override suspend fun saveProfileSchedule(entity: ProfileServiceScheduleEntity): Long {
        val stamped = entity.copy(updatedAt = System.currentTimeMillis())
        return if (stamped.id == 0L) dao.insertProfileSchedule(stamped)
        else { dao.updateProfileSchedule(stamped); stamped.id }
    }

    override suspend fun deleteProfileSchedule(id: Long) = dao.softDeleteProfileSchedule(id)

    override suspend fun saveServiceLog(entity: ServiceLogEntity): Long =
        dao.insertServiceLog(entity.copy(updatedAt = System.currentTimeMillis()))

    override suspend fun deleteServiceLog(id: Long) = dao.softDeleteServiceLog(id)

    override suspend fun <T> runInTransaction(block: suspend () -> T): T =
        database.withTransaction { block() }

    override suspend fun wipeAllData() {
        database.withTransaction {
            dao.wipeServiceLogs()
            dao.wipeProfileSchedules()
            dao.wipePurchases()
            dao.wipeProfilePdfs()
            dao.wipeProfileParts()
            dao.wipeProfiles()
            dao.wipeRuleSchedules()
            dao.wipeRulePdfs()
            dao.wipeRuleParts()
            dao.wipeRuleTemplates()
            dao.wipePdfDocuments()
            dao.wipePartsCatalog()
            dao.wipeCategories()
        }
    }

    override suspend fun getAllRuleParts() = dao.getAllRuleParts()
    override suspend fun getAllRulePdfs() = dao.getAllRulePdfs()
    override suspend fun getAllRuleSchedules() = dao.getAllRuleSchedules()
    override suspend fun getAllProfileParts() = dao.getAllProfileParts()
    override suspend fun getAllProfilePdfs() = dao.getAllProfilePdfs()
    override suspend fun getAllPurchases() = dao.getAllPurchases()
    override suspend fun getAllProfileSchedules() = dao.getAllProfileSchedules()
    override suspend fun getAllServiceLogs() = dao.getAllServiceLogs()
}

class LocalPdfAssetProvider(
    private val storageManager: PdfStorageManager
) : PdfAssetProvider {
    override fun resolveLocalFile(relativePath: String): File = storageManager.resolveFile(relativePath)
    override fun existsLocally(relativePath: String): Boolean = storageManager.fileExists(relativePath)
    override suspend fun importFromDocumentUri(uri: Uri, customTitle: String?): Result<StoredPdfMetadata> =
        storageManager.importFromUri(uri, customTitle)
    override suspend fun saveGeneratedPdf(
        suggestedBaseName: String,
        title: String,
        writer: (File) -> Unit
    ): StoredPdfMetadata = storageManager.saveGeneratedPdf(suggestedBaseName, title, writer)
    override fun deleteLocalAsset(relativePath: String) = storageManager.deleteFile(relativePath)
    override fun clearAllAssets() = storageManager.clearAllPdfs()
}
