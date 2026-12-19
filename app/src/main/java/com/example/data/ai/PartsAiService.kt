package com.example.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "PartsAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = partsSchema
        maxOutputTokens = 4096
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

        val (jsonText, usedModel) = runWithFallback { model, name ->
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
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                block(primaryModel, "gemini-4-hydrogen")
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; trying fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(TAG, "Non-transient Firebase AI error", e)
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; trying fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            block(fallbackModel, "gemini-3.5-flash-lite")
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
}
