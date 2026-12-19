package com.example.data.repository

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
import com.example.data.model.EquipmentStatus
import com.example.data.model.IntervalUnit
import com.example.data.model.MeterUnit
import com.example.data.model.PdfSource
import com.example.data.pdf.PdfSheetGenerator
import com.example.data.pdf.SheetPartRow
import com.example.data.pdf.SheetScheduleRow
import java.util.concurrent.TimeUnit

object SeedDataFactory {

    suspend fun seedInitialFleet(
        dataSource: EquipmentDataSource,
        pdfAssets: PdfAssetProvider
    ) {
        val now = System.currentTimeMillis()
        fun daysAgo(days: Long) = now - TimeUnit.DAYS.toMillis(days)

        // 1. Categories with optional default number ranges
        val trucksId = dataSource.saveCategory(
            EquipmentCategoryEntity(name = "Trucks", iconKey = "truck", rangeStart = 100, rangeEnd = 199, sortOrder = 0)
        )
        val mowersId = dataSource.saveCategory(
            EquipmentCategoryEntity(name = "Zero-Turn Mowers", iconKey = "mower", rangeStart = 200, rangeEnd = 299, sortOrder = 1)
        )
        val blowersId = dataSource.saveCategory(
            EquipmentCategoryEntity(name = "Backpack Blowers", iconKey = "blower", rangeStart = 300, rangeEnd = 399, sortOrder = 2)
        )
        val hedgeId = dataSource.saveCategory(
            EquipmentCategoryEntity(name = "Hedge Shears", iconKey = "hedge", rangeStart = 400, rangeEnd = 499, sortOrder = 3)
        )
        val trimmersId = dataSource.saveCategory(
            EquipmentCategoryEntity(name = "String Trimmers", iconKey = "trimmer", rangeStart = 500, rangeEnd = 599, sortOrder = 4)
        )
        val chainsawsId = dataSource.saveCategory(
            EquipmentCategoryEntity(name = "Chainsaws", iconKey = "chainsaw", rangeStart = 600, rangeEnd = 699, sortOrder = 5)
        )

        // 2. Master Parts Catalog
        suspend fun addPart(
            oem: String, alt: String, name: String, type: String,
            supplier: String, cost: Double, notes: String = ""
        ): Long = dataSource.saveCatalogPart(
            PartCatalogEntity(
                oemNumber = oem, altNumber = alt, name = name, partType = type,
                supplier = supplier, unitCost = cost, notes = notes
            )
        )

        // Ford F-350 parts
        val pFordOilFilter = addPart("FL-820-S", "WIX 51372", "Motorcraft Oil Filter", "Filter", "AutoZone Commercial", 8.95, "7.3L V8 gas")
        val pFordAirFilter = addPart("FA-1927", "WIX WA10339", "Engine Air Filter Element", "Filter", "NAPA Fleet", 26.50)
        val pFordBrakePads = addPart("BRF-1896", "DG1680", "Front Heavy-Duty Brake Pads", "Brakes", "NAPA Fleet", 79.00, "Inspect rotors at change")
        val pFordWipers = addPart("WW-2201-PF", "Bosch 22A", "22\" All-Weather Wiper Blades", "Wear Item", "O'Reilly Fleet", 16.40)

        // Scag Turf Tiger II parts
        val pScagBlade = addPart("482879", "Oregon 91-626", "21\" Advantage Mower Blade (61\" Deck)", "Blade", "Greenline Supply", 24.50, "Torque bolt to 75 ft-lbs")
        val pScagDeckBelt = addPart("483241", "Rotary 13448", "Deck Drive Belt (61\" Velocity)", "Drivetrain", "Greenline Supply", 88.00)
        val pScagAirFilter = addPart("481755", "WIX 46489", "Inner/Outer Air Filter Kit", "Filter", "Greenline Supply", 34.25)
        val pScagOilFilter = addPart("481207", "Kohler 12-050-01", "Engine Oil Filter", "Filter", "Turf Depot", 12.80)
        val pScagHydroFilter = addPart("48462-01", "Stens 120-291", "Hydraulic Oil Filter", "Filter", "Greenline Supply", 22.90, "Use 20W-50 hydraulic fluid")
        val pScagPlug = addPart("92070-2112", "NGK BPR4ES", "Resistor Spark Plug", "Engine", "Turf Depot", 5.25)

        // Exmark Lazer Z parts
        val pExmarkBlade = addPart("103-6403-S", "Oregon 92-210", "20.5\" Low-Lift Blade (60\" Deck)", "Blade", "Turf Depot", 22.75)
        val pExmarkBelt = addPart("109-8073", "Stens 265-862", "60\" Lazer Deck Belt", "Drivetrain", "Turf Depot", 76.50)

        // Stihl BR 800 C-E parts
        val pBr800Air = addPart("4283-141-0300", "Stens 605-419", "Pleated Paper Air Filter", "Filter", "Stihl Dealer", 14.50)
        val pBr800Plug = addPart("0000-400-7011", "NGK CMR6H", "Spark Plug (4-MIX)", "Engine", "Stihl Dealer", 7.50)
        val pBr800Fuel = addPart("0000-350-3500", "Oregon 07-214", "Fuel Pickup Body Filter", "Fuel", "Stihl Dealer", 6.25)
        val pBr800Rope = addPart("4283-190-2900", "", "Side-Start Recoil Starter Rope", "Wear Item", "Stihl Dealer", 18.95)

        // Stihl HS 82 R parts
        val pHs82Blade = addPart("4237-710-6052", "", "24\" Double-Sided Hedge Blade Set", "Blade", "Stihl Dealer", 118.00, "Keep lubricated after each job")
        val pHs82Air = addPart("4237-141-0300", "Rotary 14390", "Foam Air Filter Insert", "Filter", "Stihl Dealer", 6.95)
        val pHs82Grease = addPart("0781-120-1117", "", "Superlub FS Gearbox Grease Tube", "Wear Item", "Stihl Dealer", 14.25)

        // Echo SRM-2620 parts
        val pEchoHead = addPart("99944200907", "Speed-Feed 400", "Speed-Feed 400 Trimmer Head", "Wear Item", "Echo Pro Dealer", 36.99)
        val pEchoAir = addPart("A226002030", "Stens 605-321", "Main Air Filter Element", "Filter", "Echo Pro Dealer", 8.40)
        val pEchoFuel = addPart("13120519830", "Oregon 07-220", "Weighted Fuel Filter", "Fuel", "Echo Pro Dealer", 5.80)
        val pEchoPlug = addPart("A425000000", "NGK BPMR8Y", "Spark Plug", "Engine", "Echo Pro Dealer", 6.20)

        // Husqvarna 562 XP parts
        val pHusqBar = addPart("595972172", "Oregon 200VXLHD", "20\" Bar & 3/8\" Chain Combo", "Blade", "Husqvarna Dealer", 84.50)
        val pHusqAir = addPart("577851501", "", "Felt Air Filter Assembly", "Filter", "Husqvarna Dealer", 19.75)
        val pHusqSprocket = addPart("501598002", "", "3/8\" 7-Tooth Rim Sprocket", "Drivetrain", "Husqvarna Dealer", 12.60)

        // Helper to save rule, parts, schedules, AND generate a real offline PDF breakdown!
        suspend fun createRuleWithPdf(
            categoryId: Long,
            categoryName: String,
            categoryIcon: String,
            brand: String,
            model: String,
            engineSpec: String,
            oilSpec: String,
            fuelSpec: String,
            meterUnit: MeterUnit,
            notes: String,
            partPairs: List<Pair<Long, Int>>,
            schedules: List<Triple<String, Double, Pair<IntervalUnit, Double>>>
        ): Long {
            val ruleId = dataSource.saveRuleTemplate(
                RuleTemplateEntity(
                    categoryId = categoryId,
                    brand = brand,
                    model = model,
                    engineSpec = engineSpec,
                    oilSpec = oilSpec,
                    fuelSpec = fuelSpec,
                    defaultMeterUnit = meterUnit.name,
                    notes = notes
                )
            )
            dataSource.replaceRuleParts(
                ruleId,
                partPairs.map { (pId, qty) -> RulePartEntity(ruleId = ruleId, partId = pId, quantity = qty) }
            )
            dataSource.replaceRuleSchedules(
                ruleId,
                schedules.map { (sName, interval, unitWarn) ->
                    RuleServiceScheduleEntity(
                        ruleId = ruleId,
                        serviceName = sName,
                        intervalValue = interval,
                        intervalUnit = unitWarn.first.name,
                        warningThreshold = unitWarn.second
                    )
                }
            )

            // Build real offline PDF breakdown sheet
            val allParts = dataSource.getAllCatalogParts().associateBy { it.id }
            val sheetParts = partPairs.mapNotNull { (pid, qty) ->
                allParts[pid]?.let {
                    SheetPartRow(
                        oemNumber = it.oemNumber,
                        altNumber = it.altNumber,
                        name = it.name,
                        partType = it.partType,
                        supplier = it.supplier,
                        qty = qty,
                        unitCost = it.unitCost,
                        notes = it.notes
                    )
                }
            }
            val sheetSchedules = schedules.map { (name, interval, unitWarn) ->
                SheetScheduleRow(name, "${interval.toInt()} ${unitWarn.first.shortLabel}")
            }

            val meta = pdfAssets.saveGeneratedPdf(
                suggestedBaseName = "${brand}_${model}_ipl",
                title = "$brand $model — Illustrated Parts Breakdown"
            ) { file ->
                PdfSheetGenerator.writeBreakdownPdf(
                    outputFile = file,
                    title = "$brand $model Parts Breakdown",
                    subtitle = "$categoryName · Exploded Reference & Service Intervals",
                    categoryName = categoryName,
                    categoryIconKey = categoryIcon,
                    brand = brand,
                    model = model,
                    engineSpec = engineSpec,
                    oilSpec = oilSpec,
                    fuelSpec = fuelSpec,
                    parts = sheetParts,
                    schedules = sheetSchedules
                )
            }

            val pdfId = dataSource.savePdfDocument(
                PdfDocumentEntity(
                    title = meta.title,
                    relativePath = meta.relativePath,
                    pageCount = meta.pageCount,
                    fileSizeBytes = meta.fileSizeBytes,
                    sha256Checksum = meta.sha256Checksum,
                    source = PdfSource.GENERATED.name
                )
            )
            dataSource.linkRulePdf(ruleId, pdfId, sortOrder = 0)
            return ruleId
        }

        val rFord = createRuleWithPdf(
            trucksId, "Trucks", "truck", "Ford", "F-350 Super Duty",
            "7.3L V8 Gas · 10-Spd", "5W-30 Full Synthetic (8 qt)", "87 Unleaded",
            MeterUnit.MILES, "Primary crew dump & trailer tow rig",
            listOf(pFordOilFilter to 1, pFordAirFilter to 1, pFordBrakePads to 1, pFordWipers to 2),
            listOf(
                Triple("Engine Oil & Filter", 5000.0, IntervalUnit.MILES to 500.0),
                Triple("Tire Rotation & Brake Check", 10000.0, IntervalUnit.MILES to 1000.0),
                Triple("Air Filter Inspection", 15000.0, IntervalUnit.MILES to 1500.0)
            )
        )

        val rScag = createRuleWithPdf(
            mowersId, "Zero-Turn Mowers", "mower", "Scag", "Turf Tiger II (61\")",
            "Kawasaki FX850V · 27 HP", "10W-40 (2.1 qt)", "91+ Ethanol-Free",
            MeterUnit.HOURS, "Commercial 61\" Velocity Plus deck",
            listOf(pScagBlade to 3, pScagDeckBelt to 1, pScagAirFilter to 1, pScagOilFilter to 1, pScagHydroFilter to 2, pScagPlug to 2),
            listOf(
                Triple("Deck Blades Sharpen / Swap", 25.0, IntervalUnit.HOURS to 5.0),
                Triple("Engine Oil & Filter", 100.0, IntervalUnit.HOURS to 15.0),
                Triple("Hydro Oil & Filter Service", 250.0, IntervalUnit.HOURS to 25.0)
            )
        )

        val rExmark = createRuleWithPdf(
            mowersId, "Zero-Turn Mowers", "mower", "Exmark", "Lazer Z X-Series (60\")",
            "Kohler ECV850 EFI", "10W-30 Synthetic", "87+ Unleaded",
            MeterUnit.HOURS, "60\" UltraCut Series 4 deck",
            listOf(pExmarkBlade to 3, pExmarkBelt to 1, pScagOilFilter to 1, pScagPlug to 2),
            listOf(
                Triple("Deck Blades Service", 25.0, IntervalUnit.HOURS to 5.0),
                Triple("Engine Oil & Filter", 100.0, IntervalUnit.HOURS to 15.0)
            )
        )

        val rBlower = createRuleWithPdf(
            blowersId, "Backpack Blowers", "blower", "Stihl", "BR 800 C-E",
            "79.9cc 4-MIX", "50:1 Stihl MotoMix", "50:1 Mix",
            MeterUnit.HOURS, "Side-start commercial backpack blower",
            listOf(pBr800Air to 1, pBr800Plug to 1, pBr800Fuel to 1, pBr800Rope to 1),
            listOf(
                Triple("Air Filter Clean / Replace", 50.0, IntervalUnit.HOURS to 10.0),
                Triple("Spark Plug & Valve Check", 100.0, IntervalUnit.HOURS to 15.0)
            )
        )

        val rHedge = createRuleWithPdf(
            hedgeId, "Hedge Shears", "hedge", "Stihl", "HS 82 R",
            "22.7cc 2-Mix", "Gearbox Grease", "50:1 Mix",
            MeterUnit.HOURS, "24\" high-torque pruning blade model",
            listOf(pHs82Blade to 1, pHs82Air to 1, pHs82Grease to 1),
            listOf(
                Triple("Blade Sharpen & Lube", 20.0, IntervalUnit.HOURS to 4.0),
                Triple("Gearbox Grease Service", 50.0, IntervalUnit.HOURS to 10.0)
            )
        )

        val rTrimmer = createRuleWithPdf(
            trimmersId, "String Trimmers", "trimmer", "Echo", "SRM-2620",
            "25.4cc Pro X-Series", "50:1 Red Armor", "50:1 Mix",
            MeterUnit.HOURS, "Straight shaft trimmer w/ Speed-Feed 400",
            listOf(pEchoHead to 1, pEchoAir to 1, pEchoFuel to 1, pEchoPlug to 1),
            listOf(
                Triple("Air Filter & Spark Arrestor", 40.0, IntervalUnit.HOURS to 8.0),
                Triple("Fuel Filter Replacement", 90, IntervalUnit.DAYS to 14.0)
            )
        )

        val rChainsaw = createRuleWithPdf(
            chainsawsId, "Chainsaws", "chainsaw", "Husqvarna", "562 XP",
            "59.8cc X-Torq", "Bar & Chain Oil", "50:1 Mix",
            MeterUnit.HOURS, "20\" bar professional felling saw",
            listOf(pHusqBar to 1, pHusqAir to 1, pHusqSprocket to 1),
            listOf(
                Triple("Chain Sharpen & Bar Dress", 15.0, IntervalUnit.HOURS to 3.0),
                Triple("Air Filter & Sprocket Check", 50.0, IntervalUnit.HOURS to 10.0)
            )
        )

        // Helper to spawn a profile from a rule with optional starting meter & history
        suspend fun spawnProfile(
            unitNumber: String,
            ruleId: Long,
            serial: String,
            year: Int,
            status: EquipmentStatus,
            meter: Double,
            notes: String = "",
            scheduleHistoryOffset: Map<String, Pair<Double, Long>> = emptyMap()
        ): Long {
            val rule = dataSource.getRuleTemplateById(ruleId)!!
            val profileId = dataSource.saveProfile(
                EquipmentProfileEntity(
                    unitNumber = unitNumber,
                    categoryId = rule.categoryId,
                    ruleId = rule.id,
                    brand = rule.brand,
                    model = rule.model,
                    serialNumber = serial,
                    modelYear = year,
                    status = status.name,
                    currentMeterReading = meter,
                    meterUnit = rule.defaultMeterUnit,
                    engineSpec = rule.engineSpec,
                    oilSpec = rule.oilSpec,
                    fuelSpec = rule.fuelSpec,
                    customNotes = notes,
                    isAutoGenerated = true
                )
            )
            val catalogMap = dataSource.getAllCatalogParts().associateBy { it.id }
            dataSource.getRuleParts(rule.id).forEach { link ->
                catalogMap[link.partId]?.let { part ->
                    dataSource.saveProfilePart(
                        ProfilePartEntity(
                            profileId = profileId,
                            catalogPartId = part.id,
                            oemNumber = part.oemNumber,
                            altNumber = part.altNumber,
                            name = part.name,
                            partType = part.partType,
                            supplier = part.supplier,
                            unitCost = part.unitCost,
                            quantity = link.quantity,
                            notes = part.notes,
                            isCustomOverride = false
                        )
                    )
                }
            }
            dataSource.getRulePdfs(rule.id).forEach { link ->
                dataSource.linkProfilePdf(profileId, link.pdfDocumentId, isCustomOverride = false, sortOrder = link.sortOrder)
            }
            dataSource.getRuleSchedules(rule.id).forEach { sched ->
                val hist = scheduleHistoryOffset[sched.serviceName]
                dataSource.saveProfileSchedule(
                    ProfileServiceScheduleEntity(
                        profileId = profileId,
                        ruleScheduleId = sched.id,
                        serviceName = sched.serviceName,
                        intervalValue = sched.intervalValue,
                        intervalUnit = sched.intervalUnit,
                        warningThreshold = sched.warningThreshold,
                        lastCompletedMeter = hist?.first,
                        lastCompletedAt = hist?.second,
                        isCustomOverride = false
                    )
                )
            }
            return profileId
        }

        // Seed numbered units
        val u101 = spawnProfile(
            "101", rFord, "1FT8W3BN4NED41022", 2022, EquipmentStatus.ACTIVE, 48420.0,
            "Crew A dump truck · Hitch Class V",
            mapOf(
                "Engine Oil & Filter" to (43800.0 to daysAgo(44)),
                "Tire Rotation & Brake Check" to (38900.0 to daysAgo(120)),
                "Air Filter Inspection" to (38900.0 to daysAgo(120))
            )
        )
        spawnProfile(
            "102", rFord, "1FT8W3BN1PED55210", 2023, EquipmentStatus.ACTIVE, 26150.0,
            "Crew B utility flatbed",
            mapOf("Engine Oil & Filter" to (23000.0 to daysAgo(32)))
        )

        val u201 = spawnProfile(
            "201", rScag, "R9700412", 2023, EquipmentStatus.ACTIVE, 428.0,
            "Lead commercial zero-turn · Mulligan route",
            mapOf(
                "Deck Blades Sharpen / Swap" to (401.0 to daysAgo(18)), // OVERDUE (due 426!)
                "Engine Oil & Filter" to (342.0 to daysAgo(40)),        // DUE SOON (due 442, within 15)
                "Hydro Oil & Filter Service" to (250.0 to daysAgo(98))  // ON TRACK (due 500)
            )
        )
        val u202 = spawnProfile(
            "202", rScag, "R9700488", 2024, EquipmentStatus.ACTIVE, 188.0,
            "Assigned to Crew B trailer",
            mapOf(
                "Deck Blades Sharpen / Swap" to (175.0 to daysAgo(10)), // ON TRACK
                "Engine Oil & Filter" to (100.0 to daysAgo(55)),        // DUE SOON
                "Hydro Oil & Filter Service" to (0.0 to daysAgo(160))   // ON TRACK
            )
        )
        spawnProfile(
            "203", rExmark, "412894001", 2022, EquipmentStatus.IN_SHOP, 612.0,
            "Waiting on deck idler spring",
            mapOf("Deck Blades Service" to (585.0 to daysAgo(21)))      // OVERDUE
        )

        val u301 = spawnProfile(
            "301", rBlower, "530198412", 2023, EquipmentStatus.ACTIVE, 146.0,
            "Mounted on Truck 101 rack",
            mapOf(
                "Air Filter Clean / Replace" to (102.0 to daysAgo(28)), // DUE SOON
                "Spark Plug & Valve Check" to (100.0 to daysAgo(35))    // ON TRACK
            )
        )
        spawnProfile("302", rBlower, "530198477", 2024, EquipmentStatus.ACTIVE, 62.0)

        spawnProfile(
            "401", rHedge, "52910421", 2023, EquipmentStatus.ACTIVE, 74.0,
            "Shrubs & ornamental crew",
            mapOf(
                "Blade Sharpen & Lube" to (55.0 to daysAgo(15)),
                "Gearbox Grease Service" to (25.0 to daysAgo(45))
            )
        )
        spawnProfile("402", rHedge, "52910499", 2024, EquipmentStatus.ACTIVE, 28.0)

        spawnProfile(
            "501", rTrimmer, "T94100231", 2024, EquipmentStatus.ACTIVE, 42.0,
            "Uses .095\" TwistedLine",
            mapOf("Fuel Filter Replacement" to (10.0 to daysAgo(98))) // OVERDUE by days!
        )

        spawnProfile("601", rChainsaw, "2023190441", 2023, EquipmentStatus.ACTIVE, 31.0)

        // Seed rich Purchase History & Service Logs for immediate demo value
        dataSource.savePurchase(
            PartPurchaseEntity(
                profileId = u201, catalogPartId = pScagBlade, oemNumber = "482879",
                partName = "21\" Advantage Mower Blade (61\" Deck)", quantity = 3, unitCost = 24.50, totalCost = 73.50,
                supplier = "Greenline Supply", invoiceOrPoNumber = "PO-2041",
                purchaseDate = daysAgo(18), notes = "Full 3-blade rotation set"
            )
        )
        dataSource.savePurchase(
            PartPurchaseEntity(
                profileId = u201, catalogPartId = pScagDeckBelt, oemNumber = "483241",
                partName = "Deck Drive Belt (61\" Velocity)", quantity = 1, unitCost = 88.00, totalCost = 88.00,
                supplier = "Greenline Supply", invoiceOrPoNumber = "PO-2018",
                purchaseDate = daysAgo(40), notes = "Replaced frayed primary deck belt"
            )
        )
        dataSource.savePurchase(
            PartPurchaseEntity(
                profileId = u201, catalogPartId = pScagAirFilter, oemNumber = "481755",
                partName = "Inner/Outer Air Filter Kit", quantity = 1, unitCost = 34.25, totalCost = 34.25,
                supplier = "Greenline Supply", invoiceOrPoNumber = "PO-1992",
                purchaseDate = daysAgo(40), notes = "Routine 100-hr service kit"
            )
        )
        dataSource.savePurchase(
            PartPurchaseEntity(
                profileId = u201, catalogPartId = pScagHydroFilter, oemNumber = "48462-01",
                partName = "Hydraulic Oil Filter", quantity = 2, unitCost = 22.90, totalCost = 45.80,
                supplier = "Greenline Supply", invoiceOrPoNumber = "PO-1870",
                purchaseDate = daysAgo(98), notes = "Both left & right hydro units"
            )
        )
        dataSource.savePurchase(
            PartPurchaseEntity(
                profileId = u101, catalogPartId = pFordBrakePads, oemNumber = "BRF-1896",
                partName = "Front Heavy-Duty Brake Pads", quantity = 1, unitCost = 79.00, totalCost = 79.00,
                supplier = "NAPA Fleet", invoiceOrPoNumber = "INV-8812",
                purchaseDate = daysAgo(62), notes = "Installed front axle before heavy haul week"
            )
        )
        dataSource.savePurchase(
            PartPurchaseEntity(
                profileId = u101, catalogPartId = pFordOilFilter, oemNumber = "FL-820-S",
                partName = "Motorcraft Oil Filter", quantity = 2, unitCost = 8.95, totalCost = 17.90,
                supplier = "AutoZone Commercial", invoiceOrPoNumber = "INV-8790",
                purchaseDate = daysAgo(44), notes = "1 installed, 1 spare in glove box"
            )
        )
        dataSource.savePurchase(
            PartPurchaseEntity(
                profileId = u301, catalogPartId = pBr800Rope, oemNumber = "4283-190-2900",
                partName = "Side-Start Recoil Starter Rope", quantity = 1, unitCost = 18.95, totalCost = 18.95,
                supplier = "Stihl Dealer", invoiceOrPoNumber = "SD-4412",
                purchaseDate = daysAgo(28), notes = "Snapped during morning startup"
            )
        )
        dataSource.savePurchase(
            PartPurchaseEntity(
                profileId = u202, catalogPartId = pScagBlade, oemNumber = "482879",
                partName = "21\" Advantage Mower Blade (61\" Deck)", quantity = 3, unitCost = 24.50, totalCost = 73.50,
                supplier = "Greenline Supply", invoiceOrPoNumber = "PO-2055",
                purchaseDate = daysAgo(10), notes = "Balanced new set"
            )
        )

        // Seed previous Service Logs
        dataSource.saveServiceLog(
            ServiceLogEntity(
                profileId = u201, serviceName = "Deck Blades Sharpen / Swap",
                serviceDate = daysAgo(18), meterReading = 401.0, technician = "Carlos M.",
                partsUsedSummary = "3x 482879 Advantage Blades", laborAndPartsCost = 98.50,
                notes = "Deck scraped clean, spindles greased, balanced blades to 75 ft-lbs."
            )
        )
        dataSource.saveServiceLog(
            ServiceLogEntity(
                profileId = u201, serviceName = "Engine Oil & Filter",
                serviceDate = daysAgo(40), meterReading = 342.0, technician = "Dave R.",
                partsUsedSummary = "481207 Oil Filter, 481755 Air Kit, 483241 Belt", laborAndPartsCost = 168.05,
                notes = "Full 100-hour service + preventive deck belt replacement."
            )
        )
        dataSource.saveServiceLog(
            ServiceLogEntity(
                profileId = u201, serviceName = "Hydro Oil & Filter Service",
                serviceDate = daysAgo(98), meterReading = 250.0, technician = "Dave R.",
                partsUsedSummary = "2x 48462-01 Hydro Filter + 20W-50", laborAndPartsCost = 132.80,
                notes = "Purged air from both wheel motors; tested tracking straight."
            )
        )
        dataSource.saveServiceLog(
            ServiceLogEntity(
                profileId = u101, serviceName = "Engine Oil & Filter",
                serviceDate = daysAgo(44), meterReading = 43800.0, technician = "Mike T.",
                partsUsedSummary = "FL-820-S Filter + 8qt 5W-30", laborAndPartsCost = 74.50,
                notes = "Checked trailer brake controller & coolant hoses."
            )
        )
        dataSource.saveServiceLog(
            ServiceLogEntity(
                profileId = u301, serviceName = "Air Filter Clean / Replace",
                serviceDate = daysAgo(28), meterReading = 102.0, technician = "Carlos M.",
                partsUsedSummary = "4283-141-0300 Air Filter, 4283-190-2900 Rope", laborAndPartsCost = 42.00,
                notes = "Replaced snapped starter cord and inspected spark arrestor screen."
            )
        )

        seedTempSampleMachines(dataSource, pdfAssets)
    }

    suspend fun seedTempSampleMachines(
        dataSource: EquipmentDataSource,
        pdfAssets: PdfAssetProvider
    ) {
        val now = System.currentTimeMillis()
        fun daysAgo(days: Long) = now - TimeUnit.DAYS.toMillis(days)
        fun daysAhead(days: Long) = now + TimeUnit.DAYS.toMillis(days)

        val categories = dataSource.getAllCategories()
        val specialtyCat = categories.firstOrNull {
            it.name.contains("Specialty", ignoreCase = true) || it.name.contains("Winter", ignoreCase = true)
        } ?: run {
            val id = dataSource.saveCategory(
                EquipmentCategoryEntity(
                    name = "Rentals & Specialty",
                    iconKey = "mower",
                    rangeStart = 900,
                    rangeEnd = 999,
                    sortOrder = categories.size
                )
            )
            dataSource.getAllCategories().first { it.id == id }
        }

        // Unit 901 — Short-term rental loader
        if (dataSource.getProfileByUnitNumber("901") == null) {
            val p901 = dataSource.saveProfile(
                EquipmentProfileEntity(
                    unitNumber = "901",
                    categoryId = specialtyCat.id,
                    brand = "Bobcat",
                    model = "MT100 Mini Track Loader",
                    serialNumber = "B52P14802",
                    modelYear = 2024,
                    status = EquipmentStatus.ACTIVE.name,
                    currentMeterReading = 184.0,
                    meterUnit = MeterUnit.HOURS.name,
                    engineSpec = "24.8 HP Kubota D902 Diesel",
                    oilSpec = "10W-30 CJ-4 (3.8 qt)",
                    fuelSpec = "Ultra-Low Sulfur Diesel",
                    customNotes = "Mulch & drainage install rental. Confirm return inspection.",
                    isAutoGenerated = false,
                    isTemporary = true,
                    tempPurpose = com.example.data.model.TempPurpose.RENTAL.name,
                    tempOwnerOrVendor = "Sunbelt Rentals",
                    tempReturnOrDueDate = daysAhead(7),
                    sourceManualUrl = "https://www.bobcat.com/na/en/parts-service/parts"
                )
            )
            val mtParts = listOf(
                SheetPartRow("6675517", "WIX 51334", "Engine Oil Filter", "Filter", "Bobcat Dealer", 1, 16.50, "Kubota D902"),
                SheetPartRow("6672467", "Donaldson P821575", "Outer Air Filter", "Filter", "Bobcat Dealer", 1, 28.00, "Inspect daily in dust"),
                SheetPartRow("6667352", "WIX 33390", "Fuel Filter Element", "Fuel", "Bobcat Dealer", 1, 18.75, "Bleed air after swap"),
                SheetPartRow("6677652", "", "Hydraulic Case Drain Filter", "Filter", "Bobcat Dealer", 1, 41.20, "Every 500 hrs")
            )
            mtParts.forEach { sp ->
                dataSource.saveProfilePart(
                    ProfilePartEntity(
                        profileId = p901, oemNumber = sp.oemNumber, altNumber = sp.altNumber,
                        name = sp.name, partType = sp.partType, supplier = sp.supplier,
                        unitCost = sp.unitCost, quantity = sp.qty, notes = sp.notes, isCustomOverride = true
                    )
                )
            }
            val meta901 = pdfAssets.saveGeneratedPdf(
                suggestedBaseName = "bobcat_mt100_rental_ipl",
                title = "Bobcat MT100 — Rental Parts Reference"
            ) { file ->
                PdfSheetGenerator.writeBreakdownPdf(
                    outputFile = file,
                    title = "Bobcat MT100 Mini Track Loader",
                    subtitle = "Rental Unit #901 · Sunbelt Rentals · Quick Reference",
                    categoryName = "Rental",
                    categoryIconKey = "truck",
                    brand = "Bobcat",
                    model = "MT100",
                    engineSpec = "24.8 HP Kubota D902",
                    oilSpec = "10W-30 CJ-4",
                    fuelSpec = "Diesel",
                    parts = mtParts,
                    schedules = listOf(SheetScheduleRow("Daily Grease & Track Tension", "10 hrs"))
                )
            }
            val pdf901 = dataSource.savePdfDocument(
                PdfDocumentEntity(
                    title = meta901.title, relativePath = meta901.relativePath,
                    pageCount = meta901.pageCount, fileSizeBytes = meta901.fileSizeBytes,
                    sha256Checksum = meta901.sha256Checksum, source = PdfSource.GENERATED.name
                )
            )
            dataSource.linkProfilePdf(p901, pdf901, isCustomOverride = true, sortOrder = 0)
        }

        // Unit 902 — Winter custom servicing machine (Father's shop)
        if (dataSource.getProfileByUnitNumber("902") == null) {
            val p902 = dataSource.saveProfile(
                EquipmentProfileEntity(
                    unitNumber = "902",
                    categoryId = specialtyCat.id,
                    brand = "John Deere",
                    model = "X590 Lawn Tractor w/ 44\" Snowblower",
                    serialNumber = "1M0X590ALNM140219",
                    modelYear = 2021,
                    status = EquipmentStatus.IN_SHOP.name,
                    currentMeterReading = 312.0,
                    meterUnit = MeterUnit.HOURS.name,
                    engineSpec = "25.5 HP Kawasaki FS730V EFI",
                    oilSpec = "10W-30 Turf-Gard (2.1 qt)",
                    fuelSpec = "87+ Unleaded w/ Stabilizer",
                    customNotes = "Winter service project with Dad: fluid change, snowblower shear pins, belt check, battery tender.",
                    isAutoGenerated = false,
                    isTemporary = true,
                    tempPurpose = com.example.data.model.TempPurpose.WINTER_SERVICE.name,
                    tempOwnerOrVendor = "Father's Shop",
                    tempReturnOrDueDate = daysAhead(21),
                    sourceManualUrl = "https://partscatalog.deere.com/"
                )
            )
            val jdParts = listOf(
                SheetPartRow("AM125424", "WIX 51394", "Engine Oil Filter", "Filter", "JD Dealer", 1, 13.95, "Kawasaki FS730V"),
                SheetPartRow("MIU12555", "Stens 102-713", "Air Filter & Pre-Cleaner", "Filter", "JD Dealer", 1, 21.40, "Replace annually"),
                SheetPartRow("M158620", "", "Snowblower Drive Belt (44\")", "Drivetrain", "JD Dealer", 1, 58.75, "Check idler tension"),
                SheetPartRow("AM136809", "", "Auger Shear Pin & Nut Kit (6-pk)", "Wear Item", "JD Dealer", 6, 14.50, "Keep spares on frame"),
                SheetPartRow("M805856", "NGK BPR4ES", "Resistor Spark Plug", "Engine", "NAPA Fleet", 2, 5.40, "Gap 0.030 in")
            )
            jdParts.forEach { sp ->
                dataSource.saveProfilePart(
                    ProfilePartEntity(
                        profileId = p902, oemNumber = sp.oemNumber, altNumber = sp.altNumber,
                        name = sp.name, partType = sp.partType, supplier = sp.supplier,
                        unitCost = sp.unitCost, quantity = sp.qty, notes = sp.notes, isCustomOverride = true
                    )
                )
            }
            dataSource.saveProfileSchedule(
                ProfileServiceScheduleEntity(
                    profileId = p902, serviceName = "Winter Oil, Filter & Stabilizer",
                    intervalValue = 100.0, intervalUnit = IntervalUnit.HOURS.name,
                    warningThreshold = 15.0, lastCompletedMeter = 220.0, lastCompletedAt = daysAgo(180),
                    isCustomOverride = true
                )
            )
            dataSource.saveProfileSchedule(
                ProfileServiceScheduleEntity(
                    profileId = p902, serviceName = "Auger Gearbox & Shear Pin Check",
                    intervalValue = 365.0, intervalUnit = IntervalUnit.DAYS.name,
                    warningThreshold = 30.0, lastCompletedMeter = 215.0, lastCompletedAt = daysAgo(350),
                    isCustomOverride = true
                )
            )
            dataSource.savePurchase(
                PartPurchaseEntity(
                    profileId = p902, oemNumber = "AM136809",
                    partName = "Auger Shear Pin & Nut Kit (6-pk)", quantity = 1, unitCost = 14.50, totalCost = 14.50,
                    supplier = "JD Dealer", invoiceOrPoNumber = "WINTER-01",
                    purchaseDate = daysAgo(5), notes = "Spares for winter snowblower prep"
                )
            )
            val meta902 = pdfAssets.saveGeneratedPdf(
                suggestedBaseName = "john_deere_x590_winter_ipl",
                title = "John Deere X590 — Winter Service Breakdown"
            ) { file ->
                PdfSheetGenerator.writeBreakdownPdf(
                    outputFile = file,
                    title = "John Deere X590 w/ 44\" Snowblower",
                    subtitle = "Winter Service Unit #902 · Father's Shop",
                    categoryName = "Winter Service",
                    categoryIconKey = "mower",
                    brand = "John Deere",
                    model = "X590",
                    engineSpec = "25.5 HP Kawasaki EFI",
                    oilSpec = "10W-30 Turf-Gard",
                    fuelSpec = "87+ w/ Stabilizer",
                    parts = jdParts,
                    schedules = listOf(
                        SheetScheduleRow("Winter Oil, Filter & Stabilizer", "100 hrs"),
                        SheetScheduleRow("Auger Gearbox & Shear Pin Check", "365 days")
                    )
                )
            }
            val pdf902 = dataSource.savePdfDocument(
                PdfDocumentEntity(
                    title = meta902.title, relativePath = meta902.relativePath,
                    pageCount = meta902.pageCount, fileSizeBytes = meta902.fileSizeBytes,
                    sha256Checksum = meta902.sha256Checksum, source = PdfSource.GENERATED.name
                )
            )
            dataSource.linkProfilePdf(p902, pdf902, isCustomOverride = true, sortOrder = 0)
        }
    }

    private fun Triple(name: String, interval: Double, unitWarn: Pair<IntervalUnit, Double>) =
        kotlin.Triple(name, interval, unitWarn)

    private fun Triple(name: String, interval: Int, unitWarn: Pair<IntervalUnit, Double>) =
        kotlin.Triple(name, interval.toDouble(), unitWarn)
}
