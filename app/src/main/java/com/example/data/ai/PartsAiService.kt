package com.example.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONException
import org.json.JSONObject
import java.net.URLEncoder

private const val TAG = "PartsAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val SEARCH_GROUNDING_TIMEOUT_MS = 18_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AiPartSuggestion(
    val partName: String,
    val oemNumber: String,
    val altNumber: String,
    val partType: String,
    val estimatedLowUsd: Double,
    val estimatedHighUsd: Double,
    val typicalUnitCostUsd: Double,
    val availabilityStatus: String,
    val availabilityNotes: String,
    val recommendedSuppliers: List<String>,
    val fitmentNotes: String
)

data class AiPartsSearchResult(
    val querySummary: String,
    val suggestions: List<AiPartSuggestion>,
    val marketTip: String,
    val modelUsed: String
)

data class AssemblyBreakdownPart(
    val calloutNumber: Int,
    val oemNumber: String,
    val altNumber: String,
    val partName: String,
    val quantity: Int,
    val estimatedCostUsd: Double,
    val notes: String
)

data class AssemblyBreakdownSection(
    val sectionName: String,
    val description: String,
    val parts: List<AssemblyBreakdownPart>
)

data class ManufacturerManualResult(
    val manufacturerName: String,
    val manualTitle: String,
    val officialPortalUrl: String,
    val candidatePdfUrls: List<String>,
    val engineSpec: String,
    val oilSpec: String,
    val fuelSpec: String,
    val confidenceNote: String,
    val sections: List<AssemblyBreakdownSection>,
    val modelUsed: String
)

data class GroundedPdfLinks(
    val pdfUrls: List<String> = emptyList(),
    val portalUrl: String = "",
    val searchFallbackUrl: String = ""
)

data class SerialDecodeAiResult(
    val brand: String,
    val model: String,
    val modelYear: Int?,
    val categoryName: String,
    val engineSpec: String,
    val oilSpec: String,
    val fuelSpec: String,
    val meterUnit: String,
    val officialPortalUrl: String,
    val confidence: String,
    val notes: String
)

sealed interface AiLookupState {
    data object Idle : AiLookupState
    data object Loading : AiLookupState
    data class Success(val result: AiPartsSearchResult) : AiLookupState
    data class Error(val message: String) : AiLookupState
}

class PartsAiService {

    private val partsSchema = Schema.obj(
        properties = mapOf(
            "querySummary" to Schema.string(
                description = "Brief 1-sentence summary of the parts lookup request and matched equipment."
            ),
            "marketTip" to Schema.string(
                description = "Practical sourcing or compatibility tip for commercial landscaping fleets."
            ),
            "suggestions" to Schema.array(
                description = "Up to 5 matching OEM or aftermarket replacement parts.",
                items = Schema.obj(
                    properties = mapOf(
                        "partName" to Schema.string(description = "Clear part name"),
                        "oemNumber" to Schema.string(description = "OEM part number or 'Verify OEM #' if uncertain"),
                        "altNumber" to Schema.string(description = "Common aftermarket cross-reference part number or empty string"),
                        "partType" to Schema.enumeration(
                            values = listOf(
                                "Filter",
                                "Blade",
                                "Engine",
                                "Drivetrain",
                                "Fuel",
                                "Brakes",
                                "Wear Item",
                                "Electrical",
                                "Other"
                            ),
                            description = "Part category"
                        ),
                        "estimatedLowUsd" to Schema.double(description = "Estimated low retail USD price"),
                        "estimatedHighUsd" to Schema.double(description = "Estimated high retail USD price"),
                        "typicalUnitCostUsd" to Schema.double(description = "Typical single-unit commercial price in USD"),
                        "availabilityStatus" to Schema.enumeration(
                            values = listOf(
                                "Widely In Stock",
                                "Common Dealer Item",
                                "Seasonal / Check Stock",
                                "Special Order"
                            ),
                            description = "General commercial parts availability guidance"
                        ),
                        "availabilityNotes" to Schema.string(description = "Short note on lead time or seasonal stocking"),
                        "recommendedSuppliers" to Schema.array(
                            items = Schema.string(),
                            description = "2 to 3 typical US suppliers or dealer channels"
                        ),
                        "fitmentNotes" to Schema.string(description = "Compatibility, serial break, or installation tip")
                    )
                )
            )
        )
    )

    private val manualBreakdownSchema = Schema.obj(
        properties = mapOf(
            "manufacturerName" to Schema.string(description = "Official manufacturer name"),
            "manualTitle" to Schema.string(description = "Concise title for the Illustrated Parts List / breakdown manual"),
            "officialPortalUrl" to Schema.string(
                description = "Real official manufacturer parts lookup or manuals webpage URL (https://...) where the owner can verify/download diagrams. Use empty string if unsure."
            ),
            "candidatePdfUrls" to Schema.array(
                items = Schema.string(),
                description = "Up to 3 direct HTTPS .pdf URLs if known with high confidence from the manufacturer's site. Do NOT invent fake URLs; return an empty array if unsure."
            ),
            "engineSpec" to Schema.string(description = "Typical engine / displacement / power spec"),
            "oilSpec" to Schema.string(description = "Typical engine oil or lubrication spec"),
            "fuelSpec" to Schema.string(description = "Typical fuel or mix ratio spec"),
            "confidenceNote" to Schema.string(
                description = "Short transparent note reminding user to verify serial number breaks against the manufacturer decal/portal."
            ),
            "sections" to Schema.array(
                description = "4 to 5 subsystem assembly sections covering the whole machine (Engine & Cooling, Fuel & Intake, Deck / Attachment, Drive & Hydraulics, Wear & Service Items).",
                items = Schema.obj(
                    properties = mapOf(
                        "sectionName" to Schema.string(description = "Subsystem assembly name"),
                        "description" to Schema.string(description = "Short assembly overview"),
                        "parts" to Schema.array(
                            description = "4 to 5 key parts in this assembly",
                            items = Schema.obj(
                                properties = mapOf(
                                    "calloutNumber" to Schema.integer(description = "Sequential callout number starting at 1 inside the section"),
                                    "oemNumber" to Schema.string(description = "OEM part number or 'Verify OEM #' if uncertain"),
                                    "altNumber" to Schema.string(description = "Common aftermarket cross-reference or empty string"),
                                    "partName" to Schema.string(description = "Clear descriptive part name"),
                                    "quantity" to Schema.integer(description = "Quantity per assembly"),
                                    "estimatedCostUsd" to Schema.double(description = "Typical commercial USD unit cost estimate"),
                                    "notes" to Schema.string(description = "Short fitment note")
                                )
                            )
                        )
                    )
                )
            )
        )
    )

    private val serialDecodeSchema = Schema.obj(
        properties = mapOf(
            "brand" to Schema.string(description = "Identified manufacturer brand name, or empty string if unknown"),
            "model" to Schema.string(description = "Identified model name/number, or empty string if unknown"),
            "modelYear" to Schema.integer(description = "Estimated model year (e.g. 2022) or 0 if cannot be determined"),
            "categoryName" to Schema.string(description = "Best matching equipment category name from the provided list"),
            "engineSpec" to Schema.string(description = "Engine displacement / horsepower / type spec if known, else empty string"),
            "oilSpec" to Schema.string(description = "Recommended engine oil viscosity / capacity if known, else empty string"),
            "fuelSpec" to Schema.string(description = "Fuel type or 2-stroke mix ratio if known, else empty string"),
            "meterUnit" to Schema.enumeration(values = listOf("HOURS", "MILES"), description = "Typical meter tracking unit"),
            "officialPortalUrl" to Schema.string(description = "Official manufacturer parts lookup or serial lookup HTTPS URL, else empty string"),
            "confidence" to Schema.enumeration(values = listOf("HIGH", "MEDIUM", "LOW"), description = "Confidence in serial decoding"),
            "notes" to Schema.string(description = "Transparent explanation of what the serial prefix indicates and what to verify on the data plate")
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are a commercial landscaping equipment parts specialist helping fleet mechanics and shop managers.
            Given an equipment category, brand, model, and a part query (part name, symptom, or OEM number),
            return accurate structured replacement part suggestions including OEM numbers, common aftermarket
            cross-references, realistic USD estimated price ranges, typical stock/availability guidance,
            common US commercial suppliers, and fitment notes.
            Be transparent: never fabricate exact live retailer inventory counts, and mark uncertain part numbers
            clearly in fitmentNotes (e.g., "Verify serial number break on deck decal before ordering").
            """.trimIndent()
        )
    }

    private val manualSystemPrompt = content {
        text(
            """
            You are a commercial equipment parts manual specialist compiling concise, complete Illustrated Parts
            Breakdowns (IPL) for landscaping fleets, rentals, and winter servicing equipment.
            1. Provide the real, official manufacturer parts lookup/manuals HTTPS portal URL (never fabricate deep URLs).
            2. Only include direct .pdf URLs in candidatePdfUrls if you are confident they are genuine public
               manufacturer PDFs; otherwise return an empty array.
            3. Build 4 to 5 concise subsystem sections covering the machine (Engine & Cooling, Fuel & Intake,
               Deck / Attachment, Drive / Hydraulics / Chassis, Controls & Service Items) with 4 to 5 key parts each.
               Keep descriptions and notes brief so the full JSON fits cleanly. Use 'Verify OEM #' when serial-dependent.
            """.trimIndent()
        )
    }

    private val serialSystemPrompt = content {
        text(
            """
            You are a commercial landscaping equipment and work-truck serial/VIN specialist.
            Given a serial number or VIN (plus optional known brand/model/year hints), identify as many accurate
            details as possible: brand, model, estimated model year, category, engine/oil/fuel specs, meter unit
            (MILES for trucks/pickups/vans, HOURS for mowers/loaders/tractors/handheld tools), and the official
            manufacturer serial lookup/parts portal URL.
            Be strictly honest: NEVER invent fake exact model details when a serial prefix is ambiguous. Mark
            confidence as LOW or MEDIUM and explain clearly in notes what the user should verify on the machine decal.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = partsSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildManualConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = manualBreakdownSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildSerialConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = serialDecodeSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val manualPrimaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildManualConfig(ThinkingLevel.LOW),
            systemInstruction = manualSystemPrompt
        )
    }

    private val manualFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildManualConfig(ThinkingLevel.MINIMAL),
            systemInstruction = manualSystemPrompt
        )
    }

    private val serialPrimaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildSerialConfig(ThinkingLevel.LOW),
            systemInstruction = serialSystemPrompt
        )
    }

    private val serialFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildSerialConfig(ThinkingLevel.MINIMAL),
            systemInstruction = serialSystemPrompt
        )
    }

    private val pdfSearchGroundedModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            tools = listOf(Tool.googleSearch())
        )
    }

    suspend fun searchParts(
        categoryName: String,
        brand: String,
        modelName: String,
        query: String,
        modelYear: Int? = null
    ): AiPartsSearchResult {
        val equipmentContext = buildString {
            if (modelYear != null) append("$modelYear ")
            if (brand.isNotBlank()) append("$brand ")
            if (modelName.isNotBlank()) append(modelName)
            if (categoryName.isNotBlank()) append(" ($categoryName)")
        }.trim().ifBlank { "Commercial Landscaping Equipment" }

        val prompt = """
            Equipment: $equipmentContext
            Part search query: ${query.trim()}
            Provide up to 5 relevant replacement part options with OEM numbers, aftermarket cross-references,
            estimated USD cost ranges, typical availability, recommended US suppliers, and fitment notes.
        """.trimIndent()

        val (jsonText, usedModel) = runWithFallback(
            primary = primaryModel,
            fallback = fallbackModel,
            primaryTimeoutMs = PRIMARY_TIMEOUT_MS,
            fallbackTimeoutMs = FALLBACK_TIMEOUT_MS
        ) { model, name ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString() to name
        }

        if (jsonText.isBlank()) {
            error("Gemini returned an empty response. Please try a more specific part query.")
        }

        return parseResponse(jsonText, usedModel)
    }

    /**
     * Uses Google Search grounding (when enabled on the Firebase project) to locate real
     * public manufacturer parts breakdown PDF links and official parts lookup portals.
     * Never throws; returns empty lists plus a clean browser search URL on failure.
     */
    suspend fun findManufacturerPdfLinksViaSearch(
        categoryName: String,
        brand: String,
        modelName: String,
        modelYear: Int? = null
    ): GroundedPdfLinks {
        val searchQuery = buildString {
            if (modelYear != null) append("$modelYear ")
            append(brand.trim()).append(' ').append(modelName.trim())
            append(" parts breakdown manual pdf")
        }.trim()
        val encoded = runCatching { URLEncoder.encode(searchQuery, "UTF-8") }.getOrDefault("")
        val searchFallbackUrl = if (encoded.isNotBlank()) {
            "https://www.google.com/search?q=$encoded"
        } else ""

        return try {
            val response = withTimeout(SEARCH_GROUNDING_TIMEOUT_MS) {
                pdfSearchGroundedModel.generateContent(
                    """
                    Find the official manufacturer parts diagram / illustrated parts list (IPL) PDF download links
                    and official manufacturer parts lookup page for:
                    ${if (modelYear != null) "$modelYear " else ""}$brand $modelName ($categoryName).
                    List direct https:// PDF links if found, and the official manufacturer parts portal URL.
                    """.trimIndent()
                )
            }

            val foundUrls = mutableListOf<String>()
            val groundingChunks = response.candidates.firstOrNull()?.groundingMetadata?.groundingChunks.orEmpty()
            groundingChunks.forEach { chunk ->
                val uri = chunk.web?.uri?.let(::sanitizeHttpsUrl).orEmpty()
                if (uri.isNotBlank() && uri !in foundUrls) {
                    foundUrls.add(uri)
                }
            }

            val text = response.text.orEmpty()
            URL_REGEX.findAll(text).forEach { match ->
                val cleaned = sanitizeHttpsUrl(match.value.trimEnd('.', ',', ')', ']', '"', '\''))
                if (cleaned.isNotBlank() && cleaned !in foundUrls) {
                    foundUrls.add(cleaned)
                }
            }

            val pdfUrls = foundUrls.filter {
                it.substringBefore('?').endsWith(".pdf", ignoreCase = true) ||
                    it.contains(".pdf", ignoreCase = true) ||
                    it.contains("vertexaisearch.cloud.google.com/grounding-api-redirect", ignoreCase = true)
            }
            val portalUrl = foundUrls.firstOrNull { url ->
                !url.contains("vertexaisearch.cloud.google.com/grounding-api-redirect", ignoreCase = true) &&
                    !url.substringBefore('?').endsWith(".pdf", ignoreCase = true)
            } ?: foundUrls.firstOrNull().orEmpty()

            Log.d(TAG, "Grounded search found ${pdfUrls.size} candidate PDF/redirect URL(s), portal=$portalUrl")
            GroundedPdfLinks(
                pdfUrls = pdfUrls.take(6),
                portalUrl = portalUrl,
                searchFallbackUrl = searchFallbackUrl
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.w(TAG, "Grounded PDF search timed out after ${SEARCH_GROUNDING_TIMEOUT_MS}ms", e)
                GroundedPdfLinks(searchFallbackUrl = searchFallbackUrl)
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.w(TAG, "Grounded PDF search unavailable; continuing without search tool", e)
            GroundedPdfLinks(searchFallbackUrl = searchFallbackUrl)
        }
    }

    suspend fun findManufacturerManualsAndBreakdown(
        categoryName: String,
        brand: String,
        modelName: String,
        modelYear: Int? = null,
        serialNumber: String = ""
    ): ManufacturerManualResult {
        val equipmentContext = buildString {
            if (modelYear != null) append("$modelYear ")
            if (brand.isNotBlank()) append("$brand ")
            if (modelName.isNotBlank()) append(modelName)
            if (categoryName.isNotBlank()) append(" ($categoryName)")
            if (serialNumber.isNotBlank()) append(" [Serial/VIN: $serialNumber]")
        }.trim().ifBlank { "Commercial Landscaping Equipment" }

        val prompt = """
            Compile the official manufacturer parts lookup reference and a concise Illustrated Parts Breakdown for:
            Machine: $equipmentContext
            Include:
            - The real official manufacturer parts lookup portal URL (https://...)
            - Any genuinely known public direct .pdf parts manual URLs (empty list if unsure — never guess URLs)
            - Engine, oil, and fuel specifications
            - 4 to 5 subsystem assemblies (Engine & Cooling, Fuel & Intake, Deck/Attachment, Drive/Hydraulics, Service & Wear Items)
              with 4 to 5 key parts each. Keep notes concise.
        """.trimIndent()

        // Try primary, and fail over on timeouts, transient errors, truncation, or bad JSON
        return try {
            val rawPrimary = withTimeout(35_000L) {
                streamModelText(manualPrimaryModel, prompt)
            }
            if (rawPrimary.isBlank()) error("Empty response from primary model.")
            parseManualResponse(rawPrimary, brand, modelName, "gemini-4-hydrogen")
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary manual breakdown timed out; trying fallback", e)
            runManualFallback(prompt, brand, modelName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is ResponseStoppedException || e is JSONException || isTransientAiFailure(e)) {
                Log.w(TAG, "Primary manual breakdown failed (${e.javaClass.simpleName}); trying fallback", e)
                runManualFallback(prompt, brand, modelName)
            } else {
                Log.e(TAG, "Non-transient manual breakdown error", e)
                throw e
            }
        }
    }

    private suspend fun runManualFallback(
        prompt: String,
        brand: String,
        modelName: String
    ): ManufacturerManualResult {
        val rawFallback = withTimeout(45_000L) {
            streamModelText(manualFallbackModel, prompt)
        }
        if (rawFallback.isBlank()) {
            error("Unable to compile parts breakdown right now. Please try again.")
        }
        return parseManualResponse(rawFallback, brand, modelName, "gemini-3.5-flash-lite")
    }

    suspend fun decodeEquipmentSerial(
        serialNumber: String,
        categoryNames: List<String>,
        hintBrand: String = "",
        hintModel: String = "",
        hintYear: Int? = null,
        hintEngine: String = ""
    ): SerialDecodeAiResult {
        val categoriesList = categoryNames.joinToString(", ").ifBlank {
            "Trucks, Zero-Turn Mowers, Backpack Blowers, Hedge Shears, String Trimmers, Chainsaws, Rentals & Specialty"
        }
        val prompt = buildString {
            appendLine("Serial / VIN: ${serialNumber.trim()}")
            if (hintBrand.isNotBlank()) appendLine("Known Brand hint: $hintBrand")
            if (hintModel.isNotBlank()) appendLine("Known Model hint: $hintModel")
            if (hintYear != null) appendLine("Known Year hint: $hintYear")
            if (hintEngine.isNotBlank()) appendLine("Known Engine hint: $hintEngine")
            appendLine("Available app categories: $categoriesList")
            appendLine("Decode what can be reliably determined and note any ambiguity transparently.")
        }.trim()

        val (jsonText, _) = runWithFallback(
            primary = serialPrimaryModel,
            fallback = serialFallbackModel,
            primaryTimeoutMs = 18_000L,
            fallbackTimeoutMs = 22_000L
        ) { model, name ->
            streamModelText(model, prompt) to name
        }

        if (jsonText.isBlank()) {
            error("Could not decode serial number. Try adding a Brand hint.")
        }
        val root = extractCleanJsonObject(jsonText)
        val rawYear = root.optInt("modelYear", 0)
        return SerialDecodeAiResult(
            brand = root.optString("brand", "").trim(),
            model = root.optString("model", "").trim(),
            modelYear = rawYear.takeIf { it in 1960..2035 },
            categoryName = root.optString("categoryName", "").trim(),
            engineSpec = root.optString("engineSpec", "").trim(),
            oilSpec = root.optString("oilSpec", "").trim(),
            fuelSpec = root.optString("fuelSpec", "").trim(),
            meterUnit = root.optString("meterUnit", "HOURS").uppercase(),
            officialPortalUrl = sanitizeHttpsUrl(root.optString("officialPortalUrl", "")),
            confidence = root.optString("confidence", "LOW").uppercase(),
            notes = root.optString("notes", "Verify details on the machine data plate.").trim()
        )
    }

    private suspend fun streamModelText(model: GenerativeModel, prompt: String): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString()
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long,
        fallbackTimeoutMs: Long,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) {
                block(primary, "gemini-4-hydrogen")
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; trying fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(TAG, "Non-transient Firebase AI error", e)
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; trying fallback", e)
        }
        return withTimeout(fallbackTimeoutMs) {
            block(fallback, "gemini-3.5-flash-lite")
        }
    }

    private fun parseResponse(rawJson: String, modelUsed: String): AiPartsSearchResult {
        val root = JSONObject(rawJson)
        val summary = root.optString("querySummary", "Parts research complete.")
        val marketTip = root.optString("marketTip", "")
        val suggestionsArray = root.optJSONArray("suggestions")
        val items = mutableListOf<AiPartSuggestion>()

        if (suggestionsArray != null) {
            for (i in 0 until suggestionsArray.length()) {
                val obj = suggestionsArray.getJSONObject(i)
                val suppliersJson = obj.optJSONArray("recommendedSuppliers")
                val suppliers = mutableListOf<String>()
                if (suppliersJson != null) {
                    for (j in 0 until suppliersJson.length()) {
                        suppliersJson.optString(j).takeIf { it.isNotBlank() }?.let { suppliers.add(it) }
                    }
                }
                val low = obj.optDouble("estimatedLowUsd", 0.0).coerceAtLeast(0.0)
                val high = obj.optDouble("estimatedHighUsd", low).coerceAtLeast(low)
                val typical = obj.optDouble("typicalUnitCostUsd", (low + high) / 2.0).coerceAtLeast(0.0)
                items.add(
                    AiPartSuggestion(
                        partName = obj.optString("partName", "Replacement Part"),
                        oemNumber = obj.optString("oemNumber", "Verify OEM #"),
                        altNumber = obj.optString("altNumber", ""),
                        partType = obj.optString("partType", "Other"),
                        estimatedLowUsd = low,
                        estimatedHighUsd = high,
                        typicalUnitCostUsd = typical,
                        availabilityStatus = obj.optString("availabilityStatus", "Common Dealer Item"),
                        availabilityNotes = obj.optString("availabilityNotes", ""),
                        recommendedSuppliers = suppliers,
                        fitmentNotes = obj.optString("fitmentNotes", "")
                    )
                )
            }
        }

        return AiPartsSearchResult(
            querySummary = summary,
            suggestions = items,
            marketTip = marketTip,
            modelUsed = modelUsed
        )
    }

    private fun parseManualResponse(
        rawJson: String,
        fallbackBrand: String,
        fallbackModel: String,
        modelUsed: String
    ): ManufacturerManualResult {
        val root = extractCleanJsonObject(rawJson)
        val portal = sanitizeHttpsUrl(root.optString("officialPortalUrl", ""))
        val candidateArray = root.optJSONArray("candidatePdfUrls")
        val candidateUrls = mutableListOf<String>()
        if (candidateArray != null) {
            for (i in 0 until candidateArray.length()) {
                val clean = sanitizeHttpsUrl(candidateArray.optString(i, ""))
                if (clean.isNotBlank() && clean !in candidateUrls) {
                    candidateUrls.add(clean)
                }
            }
        }

        val sections = mutableListOf<AssemblyBreakdownSection>()
        val sectionsArray = root.optJSONArray("sections")
        if (sectionsArray != null) {
            for (i in 0 until sectionsArray.length()) {
                val secObj = sectionsArray.optJSONObject(i) ?: continue
                val parts = mutableListOf<AssemblyBreakdownPart>()
                val partsArray = secObj.optJSONArray("parts")
                if (partsArray != null) {
                    for (j in 0 until partsArray.length()) {
                        val pObj = partsArray.optJSONObject(j) ?: continue
                        parts.add(
                            AssemblyBreakdownPart(
                                calloutNumber = pObj.optInt("calloutNumber", j + 1).coerceAtLeast(1),
                                oemNumber = pObj.optString("oemNumber", "Verify OEM #").ifBlank { "Verify OEM #" },
                                altNumber = pObj.optString("altNumber", ""),
                                partName = pObj.optString("partName", "Component").ifBlank { "Component" },
                                quantity = pObj.optInt("quantity", 1).coerceAtLeast(1),
                                estimatedCostUsd = pObj.optDouble("estimatedCostUsd", 0.0).coerceAtLeast(0.0),
                                notes = pObj.optString("notes", "")
                            )
                        )
                    }
                }
                if (parts.isNotEmpty()) {
                    sections.add(
                        AssemblyBreakdownSection(
                            sectionName = secObj.optString("sectionName", "Assembly ${i + 1}"),
                            description = secObj.optString("description", ""),
                            parts = parts
                        )
                    )
                }
            }
        }

        val brandLabel = root.optString("manufacturerName", fallbackBrand).ifBlank { fallbackBrand }
        val defaultTitle = "$brandLabel $fallbackModel — Full Parts Breakdown".trim()

        return ManufacturerManualResult(
            manufacturerName = brandLabel,
            manualTitle = root.optString("manualTitle", defaultTitle).ifBlank { defaultTitle },
            officialPortalUrl = portal,
            candidatePdfUrls = candidateUrls,
            engineSpec = root.optString("engineSpec", ""),
            oilSpec = root.optString("oilSpec", ""),
            fuelSpec = root.optString("fuelSpec", ""),
            confidenceNote = root.optString(
                "confidenceNote",
                "Verify serial number breaks against the equipment data plate or official manufacturer portal before ordering."
            ),
            sections = sections,
            modelUsed = modelUsed
        )
    }

    private fun extractCleanJsonObject(raw: String): JSONObject {
        val trimmed = raw.trim()
        try {
            return JSONObject(trimmed)
        } catch (_: JSONException) {
            // Defensively strip accidental markdown fences or outer preamble
            val stripped = trimmed
                .removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = stripped.indexOf('{')
            val end = stripped.lastIndexOf('}')
            if (start >= 0 && end > start) {
                return JSONObject(stripped.substring(start, end + 1))
            }
            throw JSONException("No valid JSON object found in model output.")
        }
    }

    private fun sanitizeHttpsUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            trimmed
        } else {
            ""
        }
    }

    companion object {
        private val URL_REGEX = Regex("""https?://[^\s<>"')\]]+""")

        fun buildWebPdfSearchUrl(brand: String, model: String, modelYear: Int? = null): String {
            val q = buildString {
                if (modelYear != null) append("$modelYear ")
                append(brand.trim()).append(' ').append(model.trim())
                append(" parts breakdown manual pdf")
            }.trim()
            val encoded = runCatching { URLEncoder.encode(q, "UTF-8") }.getOrDefault("")
            return if (encoded.isNotBlank()) "https://www.google.com/search?q=$encoded" else ""
        }
    }
}

