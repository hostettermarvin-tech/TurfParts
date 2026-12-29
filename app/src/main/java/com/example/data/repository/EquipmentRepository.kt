package com.example.data.repository

import android.content.Intent
import android.net.Uri
import com.example.data.local.AdminPreferences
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
import com.example.data.model.DataModeStatus
import com.example.data.model.EquipmentCategory
import com.example.data.model.EquipmentProfileDetail
import com.example.data.model.EquipmentProfileSummary
import com.example.data.model.EquipmentStatus
import com.example.data.model.IntervalUnit
import com.example.data.model.MeterUnit
import com.example.data.model.PartCatalogItem
import com.example.data.model.PartPurchase
import com.example.data.model.PdfDocumentInfo
import com.example.data.model.PdfSource
import com.example.data.model.PdfVaultSummary
import com.example.data.model.ProfilePartItem
import com.example.data.model.ProfileServiceSchedule
import com.example.data.model.RulePartItem
import com.example.data.model.RuleScheduleItem
import com.example.data.model.RuleTemplate
import com.example.data.model.ServiceLog
import com.example.data.model.ServiceScheduleStatus
import com.example.data.ai.PartsAiService
import com.example.data.ai.SerialDecodeResult
import com.example.data.ai.SerialLookupService
import com.example.data.model.TempPurpose
import com.example.data.pdf.DiscoveredWebSource
import com.example.data.pdf.ManufacturerPdfFetcher
import com.example.data.pdf.ManufacturerPortals
import com.example.data.pdf.PdfDownloadResult
import com.example.data.pdf.PdfSheetGenerator
import com.example.data.pdf.PdfStorageManager
import com.example.data.pdf.SheetPartRow
import com.example.data.pdf.SheetScheduleRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File

sealed interface ManualFetchOutcome {
    data class DownloadedOfficialPdf(
        val pdf: PdfDocumentInfo,
        val sourceUrl: String,
        val portalUrl: String,
        val discoveredSources: List<DiscoveredWebSource> = emptyList(),
        val groundingNote: String? = null
    ) : ManualFetchOutcome

    data class GeneratedFullOfflinePdf(
        val pdf: PdfDocumentInfo,
        val fallbackReason: String,
        val portalUrl: String,
        val sectionCount: Int,
        val partCount: Int,
        val discoveredSources: List<DiscoveredWebSource> = emptyList(),
        val groundingNote: String? = null
    ) : ManualFetchOutcome

    data class Failed(
        val message: String,
        val searchUrl: String = "",
        val discoveredSources: List<DiscoveredWebSource> = emptyList(),
        val groundingNote: String? = null
    ) : ManualFetchOutcome
}

class EquipmentRepository(
    private val dataSource: EquipmentDataSource,
    private val pdfAssets: PdfAssetProvider,
    val pdfStorageManager: PdfStorageManager,
    private val snapshotExporter: DataSnapshotExporter,
    val adminPreferences: AdminPreferences,
    private val partsAiService: PartsAiService,
    private val manufacturerPdfFetcher: ManufacturerPdfFetcher = ManufacturerPdfFetcher(pdfStorageManager),
    private val serialLookupService: SerialLookupService = SerialLookupService(partsAiService)
) {

    suspend fun ensureSeeded() {
        adminPreferences.ensureInitialized()
        val seeded = adminPreferences.hasSeededFlow.first()
        if (!seeded && dataSource.getAllCategories().isEmpty()) {
            SeedDataFactory.seedInitialFleet(dataSource, pdfAssets)
            adminPreferences.markSeeded()
            adminPreferences.markTempSeeded()
        } else {
            val tempSeeded = adminPreferences.hasSeededTempV2Flow.first()
            if (!tempSeeded) {
                SeedDataFactory.seedTempSampleMachines(dataSource, pdfAssets)
                adminPreferences.markTempSeeded()
            }
        }
    }

    // --- Reactive Domain Flows ---

    val categoriesFlow: Flow<List<EquipmentCategory>> = dataSource.observeCategories().map { list ->
        list.map { it.toDomain() }
    }

    val partsCatalogFlow: Flow<List<PartCatalogItem>> = dataSource.observePartsCatalog().map { list ->
        list.map { it.toDomain() }
    }

    val pdfDocumentsFlow: Flow<List<PdfDocumentInfo>> = dataSource.observePdfDocuments().map { list ->
        list.map { it.toDomain(fileExists = pdfAssets.existsLocally(it.relativePath)) }
    }

    val ruleTemplatesFlow: Flow<List<RuleTemplate>> = combine(
        dataSource.observeRuleTemplates(),
        dataSource.observeCategories(),
        dataSource.observeAllRuleParts(),
        dataSource.observePartsCatalog(),
        dataSource.observeAllRulePdfs(),
        dataSource.observePdfDocuments(),
        dataSource.observeAllRuleSchedules(),
        dataSource.observeProfiles()
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val rules = values[0] as List<RuleTemplateEntity>
        @Suppress("UNCHECKED_CAST")
        val categories = (values[1] as List<EquipmentCategoryEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val ruleParts = values[2] as List<RulePartEntity>
        @Suppress("UNCHECKED_CAST")
        val catalogParts = (values[3] as List<PartCatalogEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val rulePdfs = values[4] as List<RulePdfEntity>
        @Suppress("UNCHECKED_CAST")
        val pdfDocs = (values[5] as List<PdfDocumentEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val ruleSchedules = values[6] as List<RuleServiceScheduleEntity>
        @Suppress("UNCHECKED_CAST")
        val profiles = values[7] as List<EquipmentProfileEntity>

        val partsByRule = ruleParts.groupBy { it.ruleId }
        val pdfsByRule = rulePdfs.groupBy { it.ruleId }
        val schedByRule = ruleSchedules.groupBy { it.ruleId }
        val countByRule = profiles.mapNotNull { it.ruleId }.groupingBy { it }.eachCount()

        rules.map { rule ->
            val cat = categories[rule.categoryId]
            RuleTemplate(
                id = rule.id,
                syncId = rule.syncId,
                categoryId = rule.categoryId,
                categoryName = cat?.name ?: "Equipment",
                categoryIconKey = cat?.iconKey ?: "mower",
                brand = rule.brand,
                model = rule.model,
                engineSpec = rule.engineSpec,
                oilSpec = rule.oilSpec,
                fuelSpec = rule.fuelSpec,
                defaultMeterUnit = MeterUnit.fromStored(rule.defaultMeterUnit),
                notes = rule.notes,
                parts = partsByRule[rule.id].orEmpty().mapNotNull { rp ->
                    catalogParts[rp.partId]?.let { cp ->
                        RulePartItem(part = cp.toDomain(), quantity = rp.quantity)
                    }
                },
                pdfs = pdfsByRule[rule.id].orEmpty()
                    .sortedBy { it.sortOrder }
                    .mapNotNull { link ->
                        pdfDocs[link.pdfDocumentId]?.toDomain(
                            fileExists = pdfAssets.existsLocally(pdfDocs[link.pdfDocumentId]!!.relativePath)
                        )
                    },
                schedules = schedByRule[rule.id].orEmpty().map { it.toDomain() },
                matchingProfileCount = countByRule[rule.id] ?: 0
            )
        }
    }

    val profileSummariesFlow: Flow<List<EquipmentProfileSummary>> = combine(
        dataSource.observeProfiles(),
        dataSource.observeCategories(),
        dataSource.observeAllProfileParts(),
        dataSource.observeAllProfilePdfs(),
        dataSource.observePdfDocuments(),
        dataSource.observeAllProfileSchedules()
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val profiles = values[0] as List<EquipmentProfileEntity>
        @Suppress("UNCHECKED_CAST")
        val categories = (values[1] as List<EquipmentCategoryEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val allParts = values[2] as List<ProfilePartEntity>
        @Suppress("UNCHECKED_CAST")
        val allPdfs = values[3] as List<ProfilePdfEntity>
        @Suppress("UNCHECKED_CAST")
        val pdfDocs = (values[4] as List<PdfDocumentEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val allSchedules = values[5] as List<ProfileServiceScheduleEntity>

        val partsByProfile = allParts.groupBy { it.profileId }
        val pdfsByProfile = allPdfs.groupBy { it.profileId }
        val schedByProfile = allSchedules.groupBy { it.profileId }

        profiles.map { p ->
            val cat = categories[p.categoryId]
            val linkedPdfs = pdfsByProfile[p.id].orEmpty()
                .sortedWith(compareBy({ it.isCustomOverride }, { it.sortOrder }))
                .mapNotNull { pdfDocs[it.pdfDocumentId] }
            val primaryPdf = linkedPdfs.firstOrNull()
            val computedSchedules = schedByProfile[p.id].orEmpty()
                .map { it.toDomain(p.currentMeterReading) }
            val overdue = computedSchedules.count { it.status == ServiceScheduleStatus.OVERDUE }
            val dueSoon = computedSchedules.count { it.status == ServiceScheduleStatus.DUE_SOON }
            val worst = when {
                overdue > 0 -> ServiceScheduleStatus.OVERDUE
                dueSoon > 0 -> ServiceScheduleStatus.DUE_SOON
                else -> ServiceScheduleStatus.ON_TRACK
            }

            EquipmentProfileSummary(
                id = p.id,
                syncId = p.syncId,
                unitNumber = p.unitNumber,
                categoryId = p.categoryId,
                categoryName = cat?.name ?: "Equipment",
                categoryIconKey = cat?.iconKey ?: "mower",
                ruleId = p.ruleId,
                brand = p.brand,
                model = p.model,
                serialNumber = p.serialNumber,
                modelYear = p.modelYear,
                status = EquipmentStatus.fromStored(p.status),
                currentMeterReading = p.currentMeterReading,
                meterUnit = MeterUnit.fromStored(p.meterUnit),
                partCount = partsByProfile[p.id].orEmpty().size,
                pdfCount = linkedPdfs.size,
                primaryPdfId = primaryPdf?.id,
                primaryPdfTitle = primaryPdf?.title,
                primaryPdfPages = primaryPdf?.pageCount ?: 0,
                worstServiceStatus = worst,
                overdueCount = overdue,
                dueSoonCount = dueSoon,
                isAutoGenerated = p.isAutoGenerated,
                lastLookedUpAt = p.lastLookedUpAt,
                isTemporary = p.isTemporary,
                tempPurpose = p.tempPurpose,
                tempOwnerOrVendor = p.tempOwnerOrVendor,
                tempReturnOrDueDate = p.tempReturnOrDueDate,
                sourceManualUrl = p.sourceManualUrl
            )
        }
    }

    // Reverse search map: profileId -> searchable text of parts & PDFs
    val profileSearchIndexFlow: Flow<Map<Long, String>> = combine(
        dataSource.observeAllProfileParts(),
        dataSource.observeAllProfilePdfs(),
        dataSource.observePdfDocuments()
    ) { parts, pdfLinks, docs ->
        val docMap = docs.associateBy { it.id }
        val partsText = parts.groupBy { it.profileId }.mapValues { (_, list) ->
            list.joinToString(" ") { "${it.oemNumber} ${it.altNumber} ${it.name} ${it.supplier} ${it.partType}" }
        }
        val pdfText = pdfLinks.groupBy { it.profileId }.mapValues { (_, list) ->
            list.mapNotNull { docMap[it.pdfDocumentId]?.title }.joinToString(" ")
        }
        val ids = partsText.keys + pdfText.keys
        ids.associateWith { id -> "${partsText[id].orEmpty()} ${pdfText[id].orEmpty()}".lowercase() }
    }

    // profileId -> parts, used to show the matching part number in Fleet search results
    val profilePartsByProfileFlow: Flow<Map<Long, List<ProfilePartItem>>> =
        dataSource.observeAllProfileParts().map { parts ->
            parts.groupBy { it.profileId }.mapValues { (_, list) -> list.map { it.toDomain() } }
        }

    fun observeProfileDetail(profileId: Long): Flow<EquipmentProfileDetail?> = combine(
        dataSource.observeProfileById(profileId),
        dataSource.observeCategories(),
        dataSource.observeProfileParts(profileId),
        dataSource.observeProfilePdfs(profileId),
        dataSource.observePdfDocuments(),
        dataSource.observePurchasesForProfile(profileId),
        dataSource.observeSchedulesForProfile(profileId),
        dataSource.observeServiceLogsForProfile(profileId)
    ) { values ->
        val profile = values[0] as EquipmentProfileEntity? ?: return@combine null
        @Suppress("UNCHECKED_CAST")
        val categories = (values[1] as List<EquipmentCategoryEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val parts = values[2] as List<ProfilePartEntity>
        @Suppress("UNCHECKED_CAST")
        val pdfLinks = values[3] as List<ProfilePdfEntity>
        @Suppress("UNCHECKED_CAST")
        val pdfDocs = (values[4] as List<PdfDocumentEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val purchases = values[5] as List<PartPurchaseEntity>
        @Suppress("UNCHECKED_CAST")
        val schedules = values[6] as List<ProfileServiceScheduleEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = values[7] as List<ServiceLogEntity>

        val cat = categories[profile.categoryId]
        EquipmentProfileDetail(
            id = profile.id,
            syncId = profile.syncId,
            unitNumber = profile.unitNumber,
            categoryId = profile.categoryId,
            categoryName = cat?.name ?: "Equipment",
            categoryIconKey = cat?.iconKey ?: "mower",
            ruleId = profile.ruleId,
            brand = profile.brand,
            model = profile.model,
            serialNumber = profile.serialNumber,
            modelYear = profile.modelYear,
            status = EquipmentStatus.fromStored(profile.status),
            currentMeterReading = profile.currentMeterReading,
            meterUnit = MeterUnit.fromStored(profile.meterUnit),
            engineSpec = profile.engineSpec,
            oilSpec = profile.oilSpec,
            fuelSpec = profile.fuelSpec,
            customNotes = profile.customNotes,
            isAutoGenerated = profile.isAutoGenerated,
            lastLookedUpAt = profile.lastLookedUpAt,
            createdAt = profile.createdAt,
            parts = parts.map { it.toDomain() },
            pdfs = pdfLinks.mapNotNull { link ->
                pdfDocs[link.pdfDocumentId]?.let { doc ->
                    doc.toDomain(
                        isCustomOverride = link.isCustomOverride,
                        fileExists = pdfAssets.existsLocally(doc.relativePath)
                    )
                }
            },
            purchases = purchases.map { it.toDomain() },
            schedules = schedules.map { it.toDomain(profile.currentMeterReading) },
            serviceLogs = logs.map { it.toDomain() },
            isTemporary = profile.isTemporary,
            tempPurpose = profile.tempPurpose,
            tempOwnerOrVendor = profile.tempOwnerOrVendor,
            tempReturnOrDueDate = profile.tempReturnOrDueDate,
            sourceManualUrl = profile.sourceManualUrl
        )
    }

    val dataModeStatusFlow: Flow<DataModeStatus> = combine(
        dataSource.observeCategories(),
        dataSource.observeRuleTemplates(),
        dataSource.observePartsCatalog(),
        dataSource.observeProfiles(),
        dataSource.observeAllPurchases(),
        dataSource.observeAllServiceLogs(),
        dataSource.observePdfDocuments()
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val cats = values[0] as List<EquipmentCategoryEntity>
        @Suppress("UNCHECKED_CAST")
        val rules = values[1] as List<RuleTemplateEntity>
        @Suppress("UNCHECKED_CAST")
        val catalog = values[2] as List<PartCatalogEntity>
        @Suppress("UNCHECKED_CAST")
        val profiles = values[3] as List<EquipmentProfileEntity>
        @Suppress("UNCHECKED_CAST")
        val purchases = values[4] as List<PartPurchaseEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = values[5] as List<ServiceLogEntity>
        @Suppress("UNCHECKED_CAST")
        val pdfs = values[6] as List<PdfDocumentEntity>

        val missing = pdfs.count { !pdfAssets.existsLocally(it.relativePath) }
        DataModeStatus(
            categoryCount = cats.size,
            ruleCount = rules.size,
            catalogPartCount = catalog.size,
            profileCount = profiles.size,
            purchaseCount = purchases.size,
            serviceLogCount = logs.size,
            pdfVault = PdfVaultSummary(
                totalDocuments = pdfs.size,
                importedCount = pdfs.count { PdfSource.fromStored(it.source) == PdfSource.IMPORTED },
                generatedCount = pdfs.count { PdfSource.fromStored(it.source) == PdfSource.GENERATED },
                totalBytes = pdfs.sumOf { it.fileSizeBytes },
                missingFilesCount = missing
            )
        )
    }

    // --- Profile Lookup & Actions ---

    suspend fun recordUnitLookup(profile: EquipmentProfileSummary) {
        dataSource.touchProfileLookup(profile.id)
        adminPreferences.recordRecentUnit(profile.unitNumber)
    }

    /** Applies a change to the stored row as it is now, so slow callers cannot overwrite newer edits. */
    private suspend fun updateLatestProfile(
        profileId: Long,
        change: (EquipmentProfileEntity) -> EquipmentProfileEntity
    ): EquipmentProfileEntity? = dataSource.runInTransaction {
        dataSource.getProfileById(profileId)?.let(change)?.also { dataSource.saveProfile(it) }
    }

    suspend fun updateProfileStatus(profileId: Long, status: EquipmentStatus) {
        updateLatestProfile(profileId) { it.copy(status = status.name) }
    }

    suspend fun updateProfileMeter(profileId: Long, newReading: Double) {
        updateLatestProfile(profileId) { it.copy(currentMeterReading = newReading.coerceAtLeast(0.0)) }
    }

    suspend fun updateProfileNotes(profileId: Long, notes: String, serial: String) {
        updateLatestProfile(profileId) { it.copy(customNotes = notes.trim(), serialNumber = serial.trim()) }
    }

    suspend fun saveCustomProfilePart(
        profileId: Long,
        partId: Long = 0L,
        oemNumber: String,
        altNumber: String,
        name: String,
        partType: String,
        supplier: String,
        unitCost: Double,
        quantity: Int,
        notes: String
    ) {
        val existing = if (partId == 0L) null else dataSource.getProfileParts(profileId).firstOrNull { it.id == partId }
        val base = existing ?: ProfilePartEntity(
            id = partId, profileId = profileId, oemNumber = "", name = "", partType = partType
        )
        dataSource.saveProfilePart(
            base.copy(
                oemNumber = oemNumber.trim(),
                altNumber = altNumber.trim(),
                name = name.trim(),
                partType = partType,
                supplier = supplier.trim(),
                unitCost = unitCost.coerceAtLeast(0.0),
                quantity = quantity.coerceAtLeast(1),
                notes = notes.trim(),
                isCustomOverride = true
            )
        )
    }

    suspend fun deleteProfilePart(partId: Long) = dataSource.deleteProfilePart(partId)

    suspend fun deleteProfile(profileId: Long) = dataSource.deleteProfile(profileId)

    // --- Temporary Machines (Rentals, Winter Service, Custom Jobs) ---

    suspend fun suggestNextTempUnitNumber(): Int {
        val existing = dataSource.getAllActiveUnitNumbers()
            .mapNotNull { it.toIntOrNull() }
            .toSet()
        for (candidate in 901..999) {
            if (candidate !in existing) return candidate
        }
        return (existing.maxOrNull() ?: 999) + 1
    }

    // --- Serial Number / VIN Lookup ---

    suspend fun decodeSerialNumber(
        rawSerial: String,
        hintBrand: String = "",
        hintModel: String = ""
    ): Result<SerialDecodeResult> {
        val clean = rawSerial.trim().uppercase().replace(Regex("[\\s-]"), "")
        val duplicateUnit = if (clean.length >= 4) {
            dataSource.getAllProfiles().firstOrNull {
                it.serialNumber.trim().uppercase().replace(Regex("[\\s-]"), "") == clean
            }?.unitNumber
        } else null
        val categories = dataSource.getAllCategories().map { it.name }
        return serialLookupService.decodeSerial(
            rawSerial = clean,
            availableCategoryNames = categories,
            hintBrand = hintBrand,
            hintModel = hintModel,
            duplicateUnitNumber = duplicateUnit
        )
    }

    suspend fun createTempMachine(
        unitNumber: String,
        categoryId: Long?,
        brand: String,
        model: String,
        modelYear: Int?,
        serialNumber: String,
        meterReading: Double,
        meterUnit: MeterUnit,
        purpose: TempPurpose,
        ownerOrVendor: String,
        returnOrDueDate: Long?,
        notes: String,
        engineSpec: String = "",
        oilSpec: String = "",
        fuelSpec: String = "",
        sourceManualUrl: String = ""
    ): Long {
        val cleanUnit = unitNumber.trim()
        require(cleanUnit.isNotEmpty()) { "Unit number is required." }
        require(dataSource.getProfileByUnitNumber(cleanUnit) == null) {
            "Unit #$cleanUnit already exists."
        }
        val resolvedCategory = categoryId
            ?: dataSource.getAllCategories().firstOrNull {
                it.name.contains("Specialty", ignoreCase = true) || it.name.contains("Rental", ignoreCase = true)
            }?.id
            ?: dataSource.getAllCategories().firstOrNull()?.id
            ?: dataSource.saveCategory(
                EquipmentCategoryEntity(
                    name = "Rentals & Specialty",
                    iconKey = "mower",
                    rangeStart = 900,
                    rangeEnd = 999,
                    sortOrder = 0
                )
            )
        return dataSource.saveProfile(
            EquipmentProfileEntity(
                unitNumber = cleanUnit,
                categoryId = resolvedCategory,
                brand = brand.trim(),
                model = model.trim(),
                serialNumber = serialNumber.trim().uppercase(),
                modelYear = modelYear,
                status = if (purpose == TempPurpose.WINTER_SERVICE || purpose == TempPurpose.CUSTOMER_REPAIR) {
                    EquipmentStatus.IN_SHOP.name
                } else {
                    EquipmentStatus.ACTIVE.name
                },
                currentMeterReading = meterReading.coerceAtLeast(0.0),
                meterUnit = meterUnit.name,
                engineSpec = engineSpec.trim(),
                oilSpec = oilSpec.trim(),
                fuelSpec = fuelSpec.trim(),
                customNotes = notes.trim(),
                isAutoGenerated = false,
                isTemporary = true,
                tempPurpose = purpose.name,
                tempOwnerOrVendor = ownerOrVendor.trim(),
                tempReturnOrDueDate = returnOrDueDate,
                sourceManualUrl = sourceManualUrl.trim()
            )
        )
    }

    suspend fun createDirectFleetProfile(
        unitNumber: String,
        categoryId: Long,
        brand: String,
        model: String,
        modelYear: Int?,
        serialNumber: String,
        meterReading: Double,
        meterUnit: MeterUnit,
        engineSpec: String,
        oilSpec: String,
        fuelSpec: String,
        notes: String,
        sourceManualUrl: String
    ): Long {
        val cleanUnit = unitNumber.trim()
        require(cleanUnit.isNotEmpty()) { "Unit number is required." }
        require(dataSource.getProfileByUnitNumber(cleanUnit) == null) {
            "Unit #$cleanUnit already exists."
        }
        return dataSource.saveProfile(
            EquipmentProfileEntity(
                unitNumber = cleanUnit,
                categoryId = categoryId,
                brand = brand.trim(),
                model = model.trim(),
                serialNumber = serialNumber.trim().uppercase(),
                modelYear = modelYear,
                status = EquipmentStatus.ACTIVE.name,
                currentMeterReading = meterReading.coerceAtLeast(0.0),
                meterUnit = meterUnit.name,
                engineSpec = engineSpec.trim(),
                oilSpec = oilSpec.trim(),
                fuelSpec = fuelSpec.trim(),
                customNotes = notes.trim(),
                isAutoGenerated = true,
                isTemporary = false,
                sourceManualUrl = sourceManualUrl.trim()
            )
        )
    }

    suspend fun promoteTempToFleet(profileId: Long) {
        val current = dataSource.getProfileById(profileId) ?: return
        dataSource.saveProfile(
            current.copy(
                isTemporary = false,
                tempPurpose = "",
                tempReturnOrDueDate = null
            )
        )
    }

    // --- Manufacturer Full Parts Breakdown Auto-Fetch ---

    /**
     * 1. Runs Google Search grounding (gemini-4-hydrogen + fallback) to locate real
     *    manufacturer parts breakdown PDFs (filetype:pdf) and official manuals pages.
     * 2. Downloads direct PDFs or performs a safe 1-hop HTML scan on manuals pages to
     *    extract and download linked factory PDFs (%PDF- magic + PdfRenderer validated).
     * 3. Otherwise compiles a clearly labeled offline AI Parts Breakdown PDF AND returns
     *    all real discovered online links so the user can open or retry downloading them.
     * 4. If AI is unreachable, builds a local fallback sheet from saved unit data (when any)
     *    or returns Failed with discovered links and a direct Web PDF Search URL.
     */
    suspend fun fetchAndAttachFullBreakdownPdf(profileId: Long): ManualFetchOutcome {
        val profile = dataSource.getProfileById(profileId)
            ?: return ManualFetchOutcome.Failed("Profile not found.")
        val category = dataSource.getAllCategories().firstOrNull { it.id == profile.categoryId }
        val categoryName = category?.name ?: "Equipment"
        val categoryIconKey = category?.iconKey ?: "mower"
        val cleanModel = ManufacturerPortals.cleanModelForSearch(profile.model)
        val safeBase = "${profile.brand}_${cleanModel}_full_ipl"
        val factoryPdfTitle = "${profile.brand} $cleanModel — Factory Parts PDF".trim()
        val aiPdfTitle = "${profile.brand} $cleanModel — AI Parts Breakdown".trim()
        val knownPortal = ManufacturerPortals.officialPortalFor(profile.brand)
        val fallbackSearchUrl = ManufacturerPortals.buildDirectPdfSearchUrl(profile.brand, profile.model, profile.modelYear)

        // Step 1: Grounded web search for real manufacturer PDFs and manual pages
        val grounded = partsAiService.findManufacturerPdfLinksViaSearch(
            categoryName = categoryName,
            brand = profile.brand,
            modelName = profile.model,
            modelYear = profile.modelYear
        )

        val initialCandidates = buildList {
            addAll(grounded.candidates)
            val saved = profile.sourceManualUrl.trim()
            if (saved.isNotBlank() && !saved.contains("google.com/search", ignoreCase = true)) {
                add(
                    DiscoveredWebSource(
                        title = "Saved Manufacturer Portal",
                        url = saved,
                        isDirectPdf = saved.substringBefore('?').endsWith(".pdf", ignoreCase = true)
                    )
                )
            }
            if (knownPortal.isNotBlank()) {
                add(
                    DiscoveredWebSource(
                        title = "${profile.brand} Official Manuals",
                        url = knownPortal,
                        isDirectPdf = false
                    )
                )
            }
        }.distinctBy { it.url.lowercase() }

        val bestInitialPortal = grounded.portalUrl
            .ifBlank { profile.sourceManualUrl.takeUnless { it.contains("google.com/search", ignoreCase = true) }.orEmpty() }
            .ifBlank { knownPortal }
            .ifBlank { grounded.searchFallbackUrl.ifBlank { fallbackSearchUrl } }
        if (bestInitialPortal.isNotBlank() && bestInitialPortal != profile.sourceManualUrl) {
            updateLatestProfile(profileId) { it.copy(sourceManualUrl = bestInitialPortal) }
        }

        // Step 2: Try downloading direct PDFs or 1-hop HTML manuals pages immediately
        val collectedSources = mutableListOf<DiscoveredWebSource>()
        var downloadFailureReason = "Manufacturer website does not offer a direct public PDF download."
        if (initialCandidates.isNotEmpty()) {
            val report = manufacturerPdfFetcher.tryDownloadWithHtmlDiscovery(
                candidates = initialCandidates,
                brand = profile.brand,
                model = profile.model,
                suggestedBaseName = safeBase,
                title = factoryPdfTitle
            )
            if (report.downloaded != null) {
                val docInfo = attachDownloadedPdf(profileId, report.downloaded.metadata)
                return ManualFetchOutcome.DownloadedOfficialPdf(
                    pdf = docInfo,
                    sourceUrl = report.downloaded.sourceUrl,
                    portalUrl = bestInitialPortal,
                    discoveredSources = report.checkedSources,
                    groundingNote = grounded.groundingError
                )
            }
            downloadFailureReason = report.failureSummary
            collectedSources.addAll(report.discoveredPdfLinks)
            collectedSources.addAll(report.checkedSources)
        } else if (grounded.groundingError != null) {
            downloadFailureReason = "No downloadable PDF link was found online."
        }

        // Step 3: Compile structured multi-section AI breakdown (+ check any extra suggested URLs)
        val manualResult = try {
            partsAiService.findManufacturerManualsAndBreakdown(
                categoryName = categoryName,
                brand = profile.brand,
                modelName = profile.model,
                modelYear = profile.modelYear,
                serialNumber = profile.serialNumber
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val errMsg = e.localizedMessage ?: "Could not reach parts lookup service."
            val finalSources = rankAndDedupeSources(collectedSources, bestInitialPortal, profile.brand)
            val existingParts = dataSource.getProfileParts(profileId)
            val existingSchedules = dataSource.getSchedulesForProfile(profileId)
            if (existingParts.isNotEmpty() || existingSchedules.isNotEmpty()) {
                val fallbackSections = listOf(
                    com.example.data.ai.AssemblyBreakdownSection(
                        sectionName = "Saved Unit Parts",
                        description = "Compiled from on-device parts list because online manual fetch failed ($errMsg).",
                        parts = existingParts.mapIndexed { idx, p ->
                            com.example.data.ai.AssemblyBreakdownPart(
                                calloutNumber = idx + 1,
                                oemNumber = p.oemNumber,
                                altNumber = p.altNumber,
                                partName = p.name,
                                quantity = p.quantity,
                                estimatedCostUsd = p.unitCost,
                                notes = p.notes
                            )
                        }
                    )
                )
                val schedRows = existingSchedules.map {
                    SheetScheduleRow(it.serviceName, "${it.intervalValue.toInt()} ${IntervalUnit.fromStored(it.intervalUnit).shortLabel}")
                }
                val meta = pdfAssets.saveGeneratedPdf(
                    suggestedBaseName = "${safeBase}_local",
                    title = "$aiPdfTitle (Local Fallback)"
                ) { file ->
                    PdfSheetGenerator.writeFullAssemblyBreakdownPdf(
                        outputFile = file,
                        title = "${profile.brand} ${profile.model}",
                        subtitle = "Offline Saved Parts Sheet · Unit #${profile.unitNumber}",
                        categoryName = categoryName,
                        categoryIconKey = categoryIconKey,
                        brand = profile.brand,
                        model = profile.model,
                        engineSpec = profile.engineSpec,
                        oilSpec = profile.oilSpec,
                        fuelSpec = profile.fuelSpec,
                        officialPortalUrl = bestInitialPortal,
                        confidenceNote = "Online fetch failed: $errMsg. Open a found link below or paste a direct PDF URL to save the factory manual.",
                        sections = fallbackSections,
                        schedules = schedRows
                    )
                }
                val docId = dataSource.savePdfDocument(
                    PdfDocumentEntity(
                        title = meta.title,
                        relativePath = meta.relativePath,
                        pageCount = meta.pageCount,
                        fileSizeBytes = meta.fileSizeBytes,
                        sha256Checksum = meta.sha256Checksum,
                        source = PdfSource.GENERATED.name
                    )
                )
                dataSource.linkProfilePdf(profileId, docId, isCustomOverride = true, sortOrder = dataSource.getProfilePdfs(profileId).size)
                removeOlderGeneratedCopies(profileId, meta.title, docId)
                val docInfo = dataSource.getPdfDocumentById(docId)!!.toDomain(isCustomOverride = true, fileExists = true)
                return ManualFetchOutcome.GeneratedFullOfflinePdf(
                    pdf = docInfo,
                    fallbackReason = "Online breakdown unavailable ($errMsg) — built from saved unit parts.",
                    portalUrl = bestInitialPortal,
                    sectionCount = fallbackSections.size,
                    partCount = existingParts.size,
                    discoveredSources = finalSources,
                    groundingNote = grounded.groundingError
                )
            }
            return ManualFetchOutcome.Failed(
                message = errMsg,
                searchUrl = bestInitialPortal,
                discoveredSources = finalSources,
                groundingNote = grounded.groundingError
            )
        }

        // Persist verified live official portal URL (never save a 404 AI-invented path) and fill blank specs
        val candidatePortal = grounded.portalUrl
            .takeUnless { it.contains("google.com/search", ignoreCase = true) || it.contains("vertexaisearch.cloud.google.com", ignoreCase = true) }
            .orEmpty()
            .ifBlank { knownPortal }
            .ifBlank {
                manualResult.officialPortalUrl
                    .takeUnless { it.contains("google.com/search", ignoreCase = true) }
                    .orEmpty()
            }
            .ifBlank { profile.sourceManualUrl }
        val resolvedPortal = manufacturerPdfFetcher.resolveWorkingPortalUrl(
            preferredUrl = candidatePortal,
            brand = profile.brand,
            model = profile.model,
            modelYear = profile.modelYear
        ).ifBlank { fallbackSearchUrl }
        val updatedProfile = updateLatestProfile(profileId) {
            it.copy(
                sourceManualUrl = resolvedPortal,
                engineSpec = it.engineSpec.ifBlank { manualResult.engineSpec },
                oilSpec = it.oilSpec.ifBlank { manualResult.oilSpec },
                fuelSpec = it.fuelSpec.ifBlank { manualResult.fuelSpec }
            )
        } ?: return ManualFetchOutcome.Failed("This unit was removed before the PDF finished.")

        // Step 4: Try any additional candidate PDF URLs returned by the structured lookup
        val triedLower = initialCandidates.map { it.url.lowercase() }.toSet()
        val extraCandidates = manualResult.candidatePdfUrls
            .filter { it.lowercase() !in triedLower }
            .map {
                DiscoveredWebSource(
                    title = "Suggested Manual PDF",
                    url = it,
                    isDirectPdf = it.substringBefore('?').endsWith(".pdf", ignoreCase = true)
                )
            }
        if (extraCandidates.isNotEmpty()) {
            val secondReport = manufacturerPdfFetcher.tryDownloadWithHtmlDiscovery(
                candidates = extraCandidates,
                brand = profile.brand,
                model = profile.model,
                suggestedBaseName = safeBase,
                title = factoryPdfTitle
            )
            if (secondReport.downloaded != null) {
                val docInfo = attachDownloadedPdf(profileId, secondReport.downloaded.metadata)
                return ManualFetchOutcome.DownloadedOfficialPdf(
                    pdf = docInfo,
                    sourceUrl = secondReport.downloaded.sourceUrl,
                    portalUrl = resolvedPortal,
                    discoveredSources = secondReport.checkedSources,
                    groundingNote = grounded.groundingError
                )
            }
            downloadFailureReason = secondReport.failureSummary
            collectedSources.addAll(secondReport.discoveredPdfLinks)
            collectedSources.addAll(secondReport.checkedSources)
        }

        val finalSources = rankAndDedupeSources(collectedSources, resolvedPortal, profile.brand)

        // Step 5: Compile clearly labeled offline AI Parts Breakdown PDF
        val existingSchedules = dataSource.getSchedulesForProfile(profileId).map {
            SheetScheduleRow(
                serviceName = it.serviceName,
                intervalLabel = "${it.intervalValue.toInt()} ${IntervalUnit.fromStored(it.intervalUnit).shortLabel}"
            )
        }
        val meta = pdfAssets.saveGeneratedPdf(
            suggestedBaseName = safeBase,
            title = aiPdfTitle
        ) { file ->
            PdfSheetGenerator.writeFullAssemblyBreakdownPdf(
                outputFile = file,
                title = "${profile.brand} ${profile.model}",
                subtitle = "AI-Compiled Parts Breakdown (Not Factory PDF) · Unit #${profile.unitNumber}",
                categoryName = categoryName,
                categoryIconKey = categoryIconKey,
                brand = profile.brand,
                model = profile.model,
                engineSpec = updatedProfile.engineSpec,
                oilSpec = updatedProfile.oilSpec,
                fuelSpec = updatedProfile.fuelSpec,
                officialPortalUrl = resolvedPortal,
                confidenceNote = "$downloadFailureReason ${manualResult.confidenceNote}".trim(),
                sections = manualResult.sections,
                schedules = existingSchedules
            )
        }
        val docId = dataSource.savePdfDocument(
            PdfDocumentEntity(
                title = meta.title,
                relativePath = meta.relativePath,
                pageCount = meta.pageCount,
                fileSizeBytes = meta.fileSizeBytes,
                sha256Checksum = meta.sha256Checksum,
                source = PdfSource.GENERATED.name
            )
        )
        val sortOrder = dataSource.getProfilePdfs(profileId).size
        dataSource.linkProfilePdf(profileId, docId, isCustomOverride = true, sortOrder = sortOrder)
        removeOlderGeneratedCopies(profileId, meta.title, docId)
        val docInfo = dataSource.getPdfDocumentById(docId)!!.toDomain(isCustomOverride = true, fileExists = true)
        return ManualFetchOutcome.GeneratedFullOfflinePdf(
            pdf = docInfo,
            fallbackReason = downloadFailureReason,
            portalUrl = resolvedPortal,
            sectionCount = manualResult.sections.size,
            partCount = manualResult.sections.sumOf { it.parts.size },
            discoveredSources = finalSources,
            groundingNote = grounded.groundingError
        )
    }

    suspend fun resolveAndSaveWorkingManufacturerUrl(profileId: Long): String {
        val profile = dataSource.getProfileById(profileId) ?: return ""
        val workingUrl = manufacturerPdfFetcher.resolveWorkingPortalUrl(
            preferredUrl = profile.sourceManualUrl,
            brand = profile.brand,
            model = profile.model,
            modelYear = profile.modelYear
        )
        if (workingUrl.isNotBlank() && workingUrl != profile.sourceManualUrl) {
            updateLatestProfile(profileId) { it.copy(sourceManualUrl = workingUrl) }
        }
        return workingUrl
    }

    suspend fun importPdfFromDirectUrl(
        profileId: Long,
        rawUrl: String,
        customTitle: String? = null
    ): Result<PdfDocumentInfo> {
        val profile = dataSource.getProfileById(profileId)
            ?: return Result.failure(IllegalArgumentException("Profile not found."))
        val cleanModel = ManufacturerPortals.cleanModelForSearch(profile.model)
        val title = customTitle?.takeIf { it.isNotBlank() }
            ?: "${profile.brand} $cleanModel — Factory Parts PDF".trim()
        val safeBase = "${profile.brand}_${cleanModel}_url_pdf"
        return when (val res = manufacturerPdfFetcher.downloadFromDirectUrl(rawUrl, safeBase, title)) {
            is PdfDownloadResult.Downloaded -> {
                val docInfo = attachDownloadedPdf(profileId, res.metadata)
                Result.success(docInfo)
            }
            is PdfDownloadResult.Unavailable -> Result.failure(IllegalStateException(res.reason))
        }
    }

    private fun rankAndDedupeSources(
        rawSources: List<DiscoveredWebSource>,
        portalUrl: String,
        brand: String
    ): List<DiscoveredWebSource> {
        val combined = buildList {
            addAll(rawSources)
            if (portalUrl.isNotBlank() && !portalUrl.contains("google.com/search", ignoreCase = true)) {
                add(
                    DiscoveredWebSource(
                        title = "${brand.ifBlank { "Manufacturer" }} Official Manuals",
                        url = portalUrl,
                        isDirectPdf = portalUrl.substringBefore('?').endsWith(".pdf", ignoreCase = true)
                    )
                )
            }
        }
        return combined
            .filter {
                val u = it.url.lowercase()
                (u.startsWith("https://") || u.startsWith("http://")) &&
                    !u.contains("vertexaisearch.cloud.google.com/grounding-api-redirect")
            }
            .distinctBy { it.url.lowercase() }
            .sortedByDescending { src ->
                val u = src.url.lowercase()
                var s = 0
                if (src.isDirectPdf || u.substringBefore('?').endsWith(".pdf")) s += 10
                if (u.contains("parts") || u.contains("ipl") || u.contains("manual")) s += 4
                s
            }
            .take(6)
    }

    private suspend fun attachDownloadedPdf(
        profileId: Long,
        meta: com.example.data.pdf.StoredPdfMetadata
    ): PdfDocumentInfo {
        val existing = dataSource.getPdfByChecksum(meta.sha256Checksum)
        val docId = if (existing != null && pdfAssets.existsLocally(existing.relativePath)) {
            pdfAssets.deleteLocalAsset(meta.relativePath)
            existing.id
        } else {
            dataSource.savePdfDocument(
                PdfDocumentEntity(
                    title = meta.title,
                    relativePath = meta.relativePath,
                    pageCount = meta.pageCount,
                    fileSizeBytes = meta.fileSizeBytes,
                    sha256Checksum = meta.sha256Checksum,
                    source = PdfSource.IMPORTED.name
                )
            )
        }
        val sortOrder = dataSource.getProfilePdfs(profileId).size
        dataSource.linkProfilePdf(profileId, docId, isCustomOverride = true, sortOrder = sortOrder)
        return dataSource.getPdfDocumentById(docId)!!.toDomain(isCustomOverride = true, fileExists = true)
    }

    // --- Purchase History CRUD ---

    suspend fun savePurchase(
        id: Long = 0L,
        profileId: Long,
        catalogPartId: Long?,
        oemNumber: String,
        partName: String,
        quantity: Int,
        unitCost: Double,
        supplier: String,
        invoiceOrPoNumber: String,
        purchaseDate: Long,
        notes: String
    ) {
        val qty = quantity.coerceAtLeast(1)
        val unit = unitCost.coerceAtLeast(0.0)
        val existing = if (id == 0L) null else dataSource.getPurchasesForProfile(profileId).firstOrNull { it.id == id }
        val base = existing ?: PartPurchaseEntity(id = id, profileId = profileId, oemNumber = "", partName = "")
        dataSource.savePurchase(
            base.copy(
                catalogPartId = catalogPartId,
                oemNumber = oemNumber.trim(),
                partName = partName.trim(),
                quantity = qty,
                unitCost = unit,
                totalCost = qty * unit,
                supplier = supplier.trim(),
                invoiceOrPoNumber = invoiceOrPoNumber.trim(),
                purchaseDate = purchaseDate,
                notes = notes.trim()
            )
        )
    }

    suspend fun deletePurchase(id: Long) = dataSource.deletePurchase(id)

    // --- Service Schedules & History CRUD ---

    suspend fun saveProfileSchedule(
        id: Long = 0L,
        profileId: Long,
        serviceName: String,
        intervalValue: Double,
        intervalUnit: IntervalUnit,
        warningThreshold: Double,
        lastCompletedMeter: Double?,
        lastCompletedAt: Long?
    ) {
        dataSource.saveProfileSchedule(
            ProfileServiceScheduleEntity(
                id = id,
                profileId = profileId,
                serviceName = serviceName.trim(),
                intervalValue = intervalValue.coerceAtLeast(1.0),
                intervalUnit = intervalUnit.name,
                warningThreshold = warningThreshold.coerceAtLeast(0.0),
                lastCompletedMeter = lastCompletedMeter,
                lastCompletedAt = lastCompletedAt,
                isCustomOverride = true
            ).withStartingPoint(lastCompletedMeter ?: 0.0)
        )
    }

    /** New schedules count from today (or the current meter) instead of from zero. */
    private fun ProfileServiceScheduleEntity.withStartingPoint(currentMeter: Double) =
        if (IntervalUnit.fromStored(intervalUnit) == IntervalUnit.DAYS) {
            copy(lastCompletedAt = lastCompletedAt ?: System.currentTimeMillis())
        } else {
            copy(lastCompletedMeter = lastCompletedMeter ?: currentMeter)
        }

    suspend fun deleteProfileSchedule(id: Long) = dataSource.deleteProfileSchedule(id)

    suspend fun logServiceEvent(
        profileId: Long,
        scheduleId: Long?,
        serviceName: String,
        serviceDate: Long,
        meterReading: Double,
        technician: String,
        partsUsedSummary: String,
        cost: Double,
        notes: String,
        updateUnitMeter: Boolean
    ) {
        dataSource.runInTransaction {
            dataSource.saveServiceLog(
                ServiceLogEntity(
                    profileId = profileId,
                    scheduleId = scheduleId,
                    serviceName = serviceName.trim(),
                    serviceDate = serviceDate,
                    meterReading = meterReading.coerceAtLeast(0.0),
                    technician = technician.trim(),
                    partsUsedSummary = partsUsedSummary.trim(),
                    laborAndPartsCost = cost.coerceAtLeast(0.0),
                    notes = notes.trim()
                )
            )
            if (scheduleId != null) {
                dataSource.getScheduleById(scheduleId)?.let { sched ->
                    dataSource.saveProfileSchedule(
                        sched.copy(
                            lastCompletedAt = serviceDate,
                            lastCompletedMeter = meterReading.coerceAtLeast(0.0)
                        )
                    )
                }
            }
            if (updateUnitMeter) {
                dataSource.getProfileById(profileId)?.let { prof ->
                    if (meterReading > prof.currentMeterReading) {
                        dataSource.saveProfile(prof.copy(currentMeterReading = meterReading))
                    }
                }
            }
        }
    }

    suspend fun deleteServiceLog(profileId: Long, id: Long) = dataSource.runInTransaction<Unit> {
        val logs = dataSource.getServiceLogsForProfile(profileId)
        dataSource.deleteServiceLog(id)
        val removed = logs.firstOrNull { it.id == id } ?: return@runInTransaction
        val schedule = removed.scheduleId?.let { dataSource.getScheduleById(it) } ?: return@runInTransaction
        if (schedule.lastCompletedAt != removed.serviceDate) return@runInTransaction
        // Logs are newest first, so this falls back to the completion before the deleted one
        val previous = logs.firstOrNull { it.id != id && it.scheduleId == schedule.id }
        dataSource.saveProfileSchedule(
            schedule.copy(
                lastCompletedAt = previous?.serviceDate,
                lastCompletedMeter = previous?.meterReading
            )
        )
    }

    // --- PDF Import, Generation & Viewer Support ---

    fun resolvePdfFile(relativePath: String): File = pdfAssets.resolveLocalFile(relativePath)

    suspend fun getPdfDocument(pdfId: Long): PdfDocumentInfo? {
        val entity = dataSource.getPdfDocumentById(pdfId) ?: return null
        return entity.toDomain(fileExists = pdfAssets.existsLocally(entity.relativePath))
    }

    suspend fun importPdfToRule(ruleId: Long, uri: Uri, customTitle: String? = null): Result<PdfDocumentInfo> {
        val imported = pdfAssets.importFromDocumentUri(uri, customTitle)
        return imported.map { meta ->
            val existing = dataSource.getPdfByChecksum(meta.sha256Checksum)
            val docId = if (existing != null && pdfAssets.existsLocally(existing.relativePath)) {
                pdfAssets.deleteLocalAsset(meta.relativePath)
                existing.id
            } else {
                dataSource.savePdfDocument(
                    PdfDocumentEntity(
                        title = meta.title,
                        relativePath = meta.relativePath,
                        pageCount = meta.pageCount,
                        fileSizeBytes = meta.fileSizeBytes,
                        sha256Checksum = meta.sha256Checksum,
                        source = PdfSource.IMPORTED.name
                    )
                )
            }
            val sortOrder = dataSource.getRulePdfs(ruleId).size
            dataSource.linkRulePdf(ruleId, docId, sortOrder)
            dataSource.getPdfDocumentById(docId)!!.toDomain(fileExists = true)
        }
    }

    suspend fun importPdfToProfile(profileId: Long, uri: Uri, customTitle: String? = null): Result<PdfDocumentInfo> {
        val imported = pdfAssets.importFromDocumentUri(uri, customTitle)
        return imported.map { meta ->
            val existing = dataSource.getPdfByChecksum(meta.sha256Checksum)
            val docId = if (existing != null && pdfAssets.existsLocally(existing.relativePath)) {
                pdfAssets.deleteLocalAsset(meta.relativePath)
                existing.id
            } else {
                dataSource.savePdfDocument(
                    PdfDocumentEntity(
                        title = meta.title,
                        relativePath = meta.relativePath,
                        pageCount = meta.pageCount,
                        fileSizeBytes = meta.fileSizeBytes,
                        sha256Checksum = meta.sha256Checksum,
                        source = PdfSource.IMPORTED.name
                    )
                )
            }
            val sortOrder = dataSource.getProfilePdfs(profileId).size
            dataSource.linkProfilePdf(profileId, docId, isCustomOverride = true, sortOrder = sortOrder)
            dataSource.getPdfDocumentById(docId)!!.toDomain(isCustomOverride = true, fileExists = true)
        }
    }

    suspend fun unlinkPdfFromRule(ruleId: Long, pdfId: Long) {
        dataSource.unlinkRulePdf(ruleId, pdfId)
        discardPdfIfUnused(pdfId)
    }

    suspend fun unlinkPdfFromProfile(profileId: Long, pdfId: Long) {
        dataSource.unlinkProfilePdf(profileId, pdfId)
        discardPdfIfUnused(pdfId)
    }

    private suspend fun discardPdfIfUnused(pdfId: Long) {
        val inUse = dataSource.getAllProfilePdfs().any { it.pdfDocumentId == pdfId } ||
            dataSource.getAllRulePdfs().any { it.pdfDocumentId == pdfId }
        if (inUse) return
        val doc = dataSource.getPdfDocumentById(pdfId) ?: return
        dataSource.deletePdfDocument(pdfId)
        pdfAssets.deleteLocalAsset(doc.relativePath)
    }

    /** Removes older generated copies of the same sheet so repeated taps do not pile up files. */
    private suspend fun removeOlderGeneratedCopies(profileId: Long, title: String, keepPdfId: Long) {
        dataSource.getProfilePdfs(profileId)
            .filter { it.isCustomOverride && it.pdfDocumentId != keepPdfId }
            .forEach { link ->
                val doc = dataSource.getPdfDocumentById(link.pdfDocumentId)
                if (doc != null && doc.title == title && PdfSource.fromStored(doc.source) == PdfSource.GENERATED) {
                    unlinkPdfFromProfile(profileId, doc.id)
                }
            }
    }

    suspend fun generatePrintableUnitPdf(profile: EquipmentProfileDetail): PdfDocumentInfo {
        val sheetParts = profile.parts.map {
            SheetPartRow(it.oemNumber, it.altNumber, it.name, it.partType, it.supplier, it.quantity, it.unitCost, it.notes)
        }
        val sheetSchedules = profile.schedules.map {
            SheetScheduleRow(it.serviceName, "${it.intervalValue.toInt()} ${it.intervalUnit.shortLabel}")
        }
        val meta = pdfAssets.saveGeneratedPdf(
            suggestedBaseName = "unit_${profile.unitNumber}_sheet",
            title = "Unit #${profile.unitNumber} Parts & History Sheet"
        ) { file ->
            PdfSheetGenerator.writeBreakdownPdf(
                outputFile = file,
                title = "Unit #${profile.unitNumber} — ${profile.brand} ${profile.model}",
                subtitle = "${profile.categoryName} · ${profile.currentMeterReading.toInt()} ${profile.meterUnit.shortLabel} · Printable Sheet",
                categoryName = profile.categoryName,
                categoryIconKey = profile.categoryIconKey,
                brand = profile.brand,
                model = profile.model,
                engineSpec = profile.engineSpec,
                oilSpec = profile.oilSpec,
                fuelSpec = profile.fuelSpec,
                parts = sheetParts,
                schedules = sheetSchedules,
                recentPurchases = profile.purchases,
                recentServices = profile.serviceLogs
            )
        }
        val docId = dataSource.savePdfDocument(
            PdfDocumentEntity(
                title = meta.title,
                relativePath = meta.relativePath,
                pageCount = meta.pageCount,
                fileSizeBytes = meta.fileSizeBytes,
                sha256Checksum = meta.sha256Checksum,
                source = PdfSource.GENERATED.name
            )
        )
        dataSource.linkProfilePdf(profile.id, docId, isCustomOverride = true, sortOrder = profile.pdfs.size)
        removeOlderGeneratedCopies(profile.id, meta.title, docId)
        return dataSource.getPdfDocumentById(docId)!!.toDomain(isCustomOverride = true, fileExists = true)
    }

    // --- Admin: Categories, Catalog Parts, Rules, Auto-Generator & Sync ---

    suspend fun saveCategory(
        id: Long = 0L,
        name: String,
        iconKey: String,
        rangeStart: Int,
        rangeEnd: Int
    ) {
        val categories = dataSource.getAllCategories()
        val base = categories.firstOrNull { it.id == id && id != 0L } ?: EquipmentCategoryEntity(
            id = id, name = "", iconKey = iconKey, rangeStart = 1, rangeEnd = 1,
            sortOrder = (categories.maxOfOrNull { it.sortOrder } ?: -1) + 1
        )
        dataSource.saveCategory(
            base.copy(
                name = name.trim(),
                iconKey = iconKey,
                rangeStart = rangeStart.coerceAtLeast(1),
                rangeEnd = rangeEnd.coerceAtLeast(rangeStart.coerceAtLeast(1))
            )
        )
    }

    suspend fun saveCatalogPart(
        id: Long = 0L,
        oemNumber: String,
        altNumber: String,
        name: String,
        partType: String,
        supplier: String,
        unitCost: Double,
        notes: String
    ): Long {
        val existing = if (id == 0L) null else dataSource.getAllCatalogParts().firstOrNull { it.id == id }
        val base = existing ?: PartCatalogEntity(id = id, oemNumber = "", name = "", partType = partType)
        return dataSource.saveCatalogPart(
            base.copy(
                oemNumber = oemNumber.trim(),
                altNumber = altNumber.trim(),
                name = name.trim(),
                partType = partType,
                supplier = supplier.trim(),
                unitCost = unitCost.coerceAtLeast(0.0),
                notes = notes.trim()
            )
        )
    }

    suspend fun deleteCatalogPart(id: Long) = dataSource.deleteCatalogPart(id)

    suspend fun saveRuleTemplate(
        id: Long = 0L,
        categoryId: Long,
        brand: String,
        model: String,
        engineSpec: String,
        oilSpec: String,
        fuelSpec: String,
        defaultMeterUnit: MeterUnit,
        notes: String,
        partsWithQty: List<Pair<Long, Int>>,
        schedules: List<Triple<String, Double, Pair<IntervalUnit, Double>>>
    ): Long = dataSource.runInTransaction {
        val previous = if (id == 0L) null else dataSource.getRuleTemplateById(id)
        val base = previous ?: RuleTemplateEntity(id = id, categoryId = categoryId, brand = "", model = "")
        val updated = base.copy(
            categoryId = categoryId,
            brand = brand.trim(),
            model = model.trim(),
            engineSpec = engineSpec.trim(),
            oilSpec = oilSpec.trim(),
            fuelSpec = fuelSpec.trim(),
            defaultMeterUnit = defaultMeterUnit.name,
            notes = notes.trim()
        )
        val ruleId = dataSource.saveRuleTemplate(updated)
        // Units still holding the rule's old values follow the edit; units with their own values keep them
        if (previous != null) {
            fun follow(current: String, old: String, new: String) = if (current == old) new else current
            dataSource.getProfilesByRuleId(ruleId).forEach { unit ->
                val next = unit.copy(
                    engineSpec = follow(unit.engineSpec, previous.engineSpec, updated.engineSpec),
                    oilSpec = follow(unit.oilSpec, previous.oilSpec, updated.oilSpec),
                    fuelSpec = follow(unit.fuelSpec, previous.fuelSpec, updated.fuelSpec),
                    meterUnit = follow(unit.meterUnit, previous.defaultMeterUnit, updated.defaultMeterUnit)
                )
                if (next != unit) dataSource.saveProfile(next)
            }
        }
        dataSource.replaceRuleParts(
            ruleId,
            partsWithQty.map { (partId, qty) ->
                RulePartEntity(ruleId = ruleId, partId = partId, quantity = qty.coerceAtLeast(1))
            }
        )
        dataSource.replaceRuleSchedules(
            ruleId,
            schedules.map { (sName, interval, unitWarn) ->
                RuleServiceScheduleEntity(
                    ruleId = ruleId,
                    serviceName = sName.trim(),
                    intervalValue = interval.coerceAtLeast(1.0),
                    intervalUnit = unitWarn.first.name,
                    warningThreshold = unitWarn.second.coerceAtLeast(0.0)
                )
            }
        )
        ruleId
    }

    suspend fun deleteRuleTemplate(ruleId: Long) = dataSource.deleteRuleTemplate(ruleId)

    suspend fun suggestNextUnitNumber(category: EquipmentCategory): Int {
        val existing = dataSource.getAllActiveUnitNumbers()
            .mapNotNull { it.toIntOrNull() }
            .toSet()
        for (candidate in category.rangeStart..category.rangeEnd) {
            if (candidate !in existing) return candidate
        }
        return (existing.maxOrNull() ?: category.rangeEnd) + 1
    }

    suspend fun generateProfilesFromRule(
        ruleId: Long,
        startUnitNumber: Int,
        count: Int,
        initialMeterReading: Double,
        modelYear: Int?
    ): List<String> = generateProfilesWithIdsFromRule(
        ruleId = ruleId,
        startUnitNumber = startUnitNumber,
        count = count,
        initialMeterReading = initialMeterReading,
        modelYear = modelYear
    ).map { it.second }

    suspend fun generateProfilesWithIdsFromRule(
        ruleId: Long,
        startUnitNumber: Int,
        count: Int,
        initialMeterReading: Double,
        modelYear: Int?,
        serialNumber: String = "",
        engineSpecOverride: String = "",
        oilSpecOverride: String = "",
        fuelSpecOverride: String = "",
        sourceManualUrlOverride: String = ""
    ): List<Pair<Long, String>> = dataSource.runInTransaction {
        val rule = dataSource.getRuleTemplateById(ruleId) ?: return@runInTransaction emptyList()
        val existingUnits = dataSource.getAllActiveUnitNumbers().toMutableSet()
        val catalogMap = dataSource.getAllCatalogParts().associateBy { it.id }
        val ruleParts = dataSource.getRuleParts(rule.id)
        val rulePdfs = dataSource.getRulePdfs(rule.id)
        val ruleSchedules = dataSource.getRuleSchedules(rule.id)

        val created = mutableListOf<Pair<Long, String>>()
        var currentNum = startUnitNumber.coerceAtLeast(1)
        val safeCount = count.coerceIn(1, 20)

        while (created.size < safeCount) {
            val unitStr = currentNum.toString()
            currentNum++
            if (unitStr in existingUnits) continue
            existingUnits.add(unitStr)

            val profileId = dataSource.saveProfile(
                EquipmentProfileEntity(
                    unitNumber = unitStr,
                    categoryId = rule.categoryId,
                    ruleId = rule.id,
                    brand = rule.brand,
                    model = rule.model,
                    serialNumber = if (safeCount == 1) serialNumber.trim().uppercase() else "",
                    modelYear = modelYear,
                    status = EquipmentStatus.ACTIVE.name,
                    currentMeterReading = initialMeterReading.coerceAtLeast(0.0),
                    meterUnit = rule.defaultMeterUnit,
                    engineSpec = engineSpecOverride.trim().ifBlank { rule.engineSpec },
                    oilSpec = oilSpecOverride.trim().ifBlank { rule.oilSpec },
                    fuelSpec = fuelSpecOverride.trim().ifBlank { rule.fuelSpec },
                    sourceManualUrl = sourceManualUrlOverride.trim(),
                    isAutoGenerated = true
                )
            )
            ruleParts.forEach { rp ->
                catalogMap[rp.partId]?.let { cp ->
                    dataSource.saveProfilePart(
                        ProfilePartEntity(
                            profileId = profileId,
                            catalogPartId = cp.id,
                            oemNumber = cp.oemNumber,
                            altNumber = cp.altNumber,
                            name = cp.name,
                            partType = cp.partType,
                            supplier = cp.supplier,
                            unitCost = cp.unitCost,
                            quantity = rp.quantity,
                            notes = cp.notes,
                            isCustomOverride = false
                        )
                    )
                }
            }
            rulePdfs.forEach { link ->
                dataSource.linkProfilePdf(profileId, link.pdfDocumentId, isCustomOverride = false, sortOrder = link.sortOrder)
            }
            ruleSchedules.forEach { rs ->
                dataSource.saveProfileSchedule(
                    ProfileServiceScheduleEntity(
                        profileId = profileId,
                        ruleScheduleId = rs.id,
                        serviceName = rs.serviceName,
                        intervalValue = rs.intervalValue,
                        intervalUnit = rs.intervalUnit,
                        warningThreshold = rs.warningThreshold,
                        isCustomOverride = false
                    ).withStartingPoint(initialMeterReading.coerceAtLeast(0.0))
                )
            }
            created.add(profileId to unitStr)
        }
        created
    }

    /**
     * Non-destructive rule sync: fills blank specs and pushes inherited parts, newly linked PDFs,
     * and default service schedules to all matching units while preserving per-unit specs, purchase
     * logs, service history, and custom overrides.
     */
    suspend fun syncRuleToMatchingProfiles(ruleId: Long): Int = dataSource.runInTransaction {
        val rule = dataSource.getRuleTemplateById(ruleId) ?: return@runInTransaction 0
        val profiles = dataSource.getProfilesByRuleId(ruleId)
        val catalogMap = dataSource.getAllCatalogParts().associateBy { it.id }
        val ruleParts = dataSource.getRuleParts(ruleId)
        val rulePdfs = dataSource.getRulePdfs(ruleId)
        val ruleSchedules = dataSource.getRuleSchedules(ruleId)

        profiles.forEach { profile ->
            dataSource.saveProfile(
                profile.copy(
                    categoryId = rule.categoryId,
                    brand = rule.brand,
                    model = rule.model,
                    engineSpec = profile.engineSpec.ifBlank { rule.engineSpec },
                    oilSpec = profile.oilSpec.ifBlank { rule.oilSpec },
                    fuelSpec = profile.fuelSpec.ifBlank { rule.fuelSpec }
                )
            )
            // Refresh inherited parts without touching custom overrides
            dataSource.deleteInheritedProfileParts(profile.id)
            ruleParts.forEach { rp ->
                catalogMap[rp.partId]?.let { cp ->
                    dataSource.saveProfilePart(
                        ProfilePartEntity(
                            profileId = profile.id,
                            catalogPartId = cp.id,
                            oemNumber = cp.oemNumber,
                            altNumber = cp.altNumber,
                            name = cp.name,
                            partType = cp.partType,
                            supplier = cp.supplier,
                            unitCost = cp.unitCost,
                            quantity = rp.quantity,
                            notes = cp.notes,
                            isCustomOverride = false
                        )
                    )
                }
            }
            // Refresh inherited PDFs without touching custom unit PDFs
            dataSource.deleteInheritedProfilePdfs(profile.id)
            rulePdfs.forEach { link ->
                dataSource.linkProfilePdf(profile.id, link.pdfDocumentId, isCustomOverride = false, sortOrder = link.sortOrder)
            }
            // Update inherited schedules and add missing ones without resetting existing progress
            val existingByName = dataSource.getSchedulesForProfile(profile.id)
                .associateBy { it.serviceName.lowercase() }
            ruleSchedules.forEach { rs ->
                val existing = existingByName[rs.serviceName.lowercase()]
                if (existing == null) {
                    dataSource.saveProfileSchedule(
                        ProfileServiceScheduleEntity(
                            profileId = profile.id,
                            ruleScheduleId = rs.id,
                            serviceName = rs.serviceName,
                            intervalValue = rs.intervalValue,
                            intervalUnit = rs.intervalUnit,
                            warningThreshold = rs.warningThreshold,
                            isCustomOverride = false
                        ).withStartingPoint(profile.currentMeterReading)
                    )
                } else if (!existing.isCustomOverride) {
                    val updated = existing.copy(
                        ruleScheduleId = rs.id,
                        intervalValue = rs.intervalValue,
                        intervalUnit = rs.intervalUnit,
                        warningThreshold = rs.warningThreshold
                    )
                    dataSource.saveProfileSchedule(
                        if (existing.intervalUnit == rs.intervalUnit) updated
                        else updated.withStartingPoint(profile.currentMeterReading)
                    )
                }
            }
        }
        profiles.size
    }

    // --- Backup, Reset & Wipe ---

    suspend fun createJsonSnapshotIntent(): Intent = snapshotExporter.createShareSnapshotIntent()

    suspend fun resetToSampleFleet() {
        dataSource.wipeAllData()
        pdfAssets.clearAllAssets()
        adminPreferences.clearRecentUnits()
        SeedDataFactory.seedInitialFleet(dataSource, pdfAssets)
        adminPreferences.markSeeded()
        adminPreferences.markTempSeeded()
    }

    suspend fun clearAllData() {
        dataSource.wipeAllData()
        pdfAssets.clearAllAssets()
        adminPreferences.clearRecentUnits()
        // Rules and units need a category, and the app has no screen for creating one
        SeedDataFactory.defaultCategories().forEach { dataSource.saveCategory(it) }
        dataSource.saveCategory(
            EquipmentCategoryEntity(
                name = "Rentals & Specialty", iconKey = "mower", rangeStart = 900, rangeEnd = 999, sortOrder = 6
            )
        )
    }

    // --- Mappers ---

    private fun EquipmentCategoryEntity.toDomain() = EquipmentCategory(
        id = id, syncId = syncId, name = name, iconKey = iconKey,
        rangeStart = rangeStart, rangeEnd = rangeEnd, sortOrder = sortOrder
    )

    private fun PartCatalogEntity.toDomain() = PartCatalogItem(
        id = id, syncId = syncId, oemNumber = oemNumber, altNumber = altNumber,
        name = name, partType = partType, supplier = supplier, unitCost = unitCost, notes = notes
    )

    private fun PdfDocumentEntity.toDomain(
        isCustomOverride: Boolean = false,
        fileExists: Boolean = true
    ) = PdfDocumentInfo(
        id = id, syncId = syncId, title = title, relativePath = relativePath,
        pageCount = pageCount, fileSizeBytes = fileSizeBytes, sha256Checksum = sha256Checksum,
        source = PdfSource.fromStored(source), createdAt = createdAt,
        isCustomOverride = isCustomOverride, fileExists = fileExists
    )

    private fun RuleServiceScheduleEntity.toDomain() = RuleScheduleItem(
        id = id, syncId = syncId, serviceName = serviceName,
        intervalValue = intervalValue, intervalUnit = IntervalUnit.fromStored(intervalUnit),
        warningThreshold = warningThreshold
    )

    private fun ProfilePartEntity.toDomain() = ProfilePartItem(
        id = id, syncId = syncId, profileId = profileId, catalogPartId = catalogPartId,
        oemNumber = oemNumber, altNumber = altNumber, name = name, partType = partType,
        supplier = supplier, unitCost = unitCost, quantity = quantity, notes = notes,
        isCustomOverride = isCustomOverride
    )

    private fun PartPurchaseEntity.toDomain() = PartPurchase(
        id = id, syncId = syncId, profileId = profileId, catalogPartId = catalogPartId,
        oemNumber = oemNumber, partName = partName, quantity = quantity, unitCost = unitCost,
        totalCost = totalCost, supplier = supplier, invoiceOrPoNumber = invoiceOrPoNumber,
        purchaseDate = purchaseDate, notes = notes
    )

    private fun ServiceLogEntity.toDomain() = ServiceLog(
        id = id, syncId = syncId, profileId = profileId, scheduleId = scheduleId,
        serviceName = serviceName, serviceDate = serviceDate, meterReading = meterReading,
        technician = technician, partsUsedSummary = partsUsedSummary,
        laborAndPartsCost = laborAndPartsCost, notes = notes
    )

    private fun ProfileServiceScheduleEntity.toDomain(currentMeter: Double): ProfileServiceSchedule {
        val unit = IntervalUnit.fromStored(intervalUnit)
        val computed = computeScheduleProgress(
            intervalUnit = unit,
            intervalValue = intervalValue,
            warningThreshold = warningThreshold,
            lastCompletedAt = lastCompletedAt,
            lastCompletedMeter = lastCompletedMeter,
            currentMeter = currentMeter,
            now = System.currentTimeMillis()
        )
        return ProfileServiceSchedule(
            id = id, syncId = syncId, profileId = profileId, ruleScheduleId = ruleScheduleId,
            serviceName = serviceName, intervalValue = intervalValue, intervalUnit = unit,
            warningThreshold = warningThreshold, lastCompletedAt = lastCompletedAt,
            lastCompletedMeter = lastCompletedMeter, isCustomOverride = isCustomOverride,
            nextDueValue = computed.nextDue, remainingValue = computed.remaining,
            progressFraction = computed.progress, status = computed.status
        )
    }
}
