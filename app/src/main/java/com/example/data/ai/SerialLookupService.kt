package com.example.data.ai

import android.util.Log
import com.example.data.model.MeterUnit
import com.example.data.pdf.ManufacturerPortals
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private const val TAG = "SerialLookupService"
private val STANDARD_VIN_REGEX = Regex("^[A-HJ-NPR-Z0-9]{17}$")

data class SerialDecodeResult(
    val serialNormalized: String,
    val brand: String,
    val model: String,
    val modelYear: Int?,
    val categoryName: String,
    val engineSpec: String,
    val oilSpec: String,
    val fuelSpec: String,
    val meterUnit: MeterUnit,
    val officialPortalUrl: String,
    val sourceLabel: String,
    val confidence: String,
    val notes: String,
    val duplicateUnitNumber: String? = null
)

data class NhtsaVinData(
    val make: String,
    val model: String,
    val modelYear: Int?,
    val engineSpec: String,
    val fuelSpec: String,
    val bodyClass: String
)

/**
 * Decodes 17-character vehicle VINs via the free official NHTSA vPIC API
 * and commercial landscaping equipment serial numbers via Firebase AI Logic.
 * Transparently merges both sources and never fabricates exact details on low-confidence serials.
 */
class SerialLookupService(
    private val partsAiService: PartsAiService
) {
    suspend fun decodeSerial(
        rawSerial: String,
        availableCategoryNames: List<String>,
        hintBrand: String = "",
        hintModel: String = "",
        duplicateUnitNumber: String? = null
    ): Result<SerialDecodeResult> = runCatching {
        val cleanSerial = rawSerial.trim().uppercase(Locale.US).replace(Regex("[\\s-]"), "")
        require(cleanSerial.length >= 4) { "Enter at least 4 characters of a serial number or VIN." }

        val isVin = STANDARD_VIN_REGEX.matches(cleanSerial)
        val nhtsaData = if (isVin) fetchNhtsaVin(cleanSerial) else null

        if (nhtsaData != null) {
            Log.d(TAG, "Decoded VIN via NHTSA: ${nhtsaData.modelYear} ${nhtsaData.make} ${nhtsaData.model}")
            // Enrich oil spec & official portal URL with AI; if AI fails, still return exact NHTSA result cleanly.
            val aiEnrich = try {
                partsAiService.decodeEquipmentSerial(
                    serialNumber = cleanSerial,
                    categoryNames = availableCategoryNames,
                    hintBrand = nhtsaData.make.ifBlank { hintBrand },
                    hintModel = nhtsaData.model.ifBlank { hintModel },
                    hintYear = nhtsaData.modelYear,
                    hintEngine = nhtsaData.engineSpec
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "AI VIN enrichment unavailable; returning NHTSA decode only", e)
                null
            }

            val resolvedCategory = aiEnrich?.categoryName?.takeIf { it.isNotBlank() }
                ?: inferVehicleCategory(nhtsaData.bodyClass, availableCategoryNames)

            val resolvedBrand = nhtsaData.make.ifBlank { aiEnrich?.brand.orEmpty() }
            val verifiedPortal = ManufacturerPortals.officialPortalFor(resolvedBrand)
                .ifBlank { ManufacturerPortals.buildOfficialPartsSearchUrl(resolvedBrand, nhtsaData.model.ifBlank { aiEnrich?.model.orEmpty() }, nhtsaData.modelYear ?: aiEnrich?.modelYear) }

            return@runCatching SerialDecodeResult(
                serialNormalized = cleanSerial,
                brand = resolvedBrand,
                model = nhtsaData.model.ifBlank { aiEnrich?.model.orEmpty() },
                modelYear = nhtsaData.modelYear ?: aiEnrich?.modelYear,
                categoryName = resolvedCategory,
                engineSpec = nhtsaData.engineSpec.ifBlank { aiEnrich?.engineSpec.orEmpty() },
                oilSpec = aiEnrich?.oilSpec.orEmpty(),
                fuelSpec = nhtsaData.fuelSpec.ifBlank { aiEnrich?.fuelSpec.orEmpty() },
                meterUnit = MeterUnit.MILES,
                officialPortalUrl = verifiedPortal,
                sourceLabel = if (aiEnrich != null) "NHTSA VIN + AI Specs" else "NHTSA vPIC VIN Registry",
                confidence = "HIGH",
                notes = buildString {
                    if (nhtsaData.bodyClass.isNotBlank()) append("Body: ${nhtsaData.bodyClass}. ")
                    if (duplicateUnitNumber != null) append("Already saved on Unit #$duplicateUnitNumber. ")
                    if (aiEnrich?.notes?.isNotBlank() == true) append(aiEnrich.notes)
                }.trim(),
                duplicateUnitNumber = duplicateUnitNumber
            )
        }

        // Commercial equipment serial number (mowers, handheld tools, compact loaders, tractors)
        val ai = partsAiService.decodeEquipmentSerial(
            serialNumber = cleanSerial,
            categoryNames = availableCategoryNames,
            hintBrand = hintBrand,
            hintModel = hintModel
        )
        val resolvedMeter = if (ai.meterUnit == "MILES") MeterUnit.MILES else MeterUnit.HOURS

        val resolvedBrand = ai.brand.ifBlank { hintBrand.trim() }
        val resolvedModel = ai.model.ifBlank { hintModel.trim() }
        val verifiedPortal = ManufacturerPortals.officialPortalFor(resolvedBrand)
            .ifBlank { ManufacturerPortals.buildOfficialPartsSearchUrl(resolvedBrand, resolvedModel, ai.modelYear) }

        SerialDecodeResult(
            serialNormalized = cleanSerial,
            brand = resolvedBrand,
            model = resolvedModel,
            modelYear = ai.modelYear,
            categoryName = ai.categoryName,
            engineSpec = ai.engineSpec,
            oilSpec = ai.oilSpec,
            fuelSpec = ai.fuelSpec,
            meterUnit = resolvedMeter,
            officialPortalUrl = verifiedPortal,
            sourceLabel = "AI Serial Lookup",
            confidence = ai.confidence,
            notes = buildString {
                if (duplicateUnitNumber != null) append("Already saved on Unit #$duplicateUnitNumber. ")
                append(ai.notes)
            }.trim(),
            duplicateUnitNumber = duplicateUnitNumber
        )
    }

    private suspend fun fetchNhtsaVin(vin: String): NhtsaVinData? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL("https://vpic.nhtsa.dot.gov/api/vehicles/DecodeVinValues/$vin?format=json")
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val results = JSONObject(body).optJSONArray("Results") ?: return@withContext null
            if (results.length() == 0) return@withContext null
            val row = results.getJSONObject(0)

            val rawMake = row.optString("Make", "").trim()
            val rawModel = row.optString("Model", "").trim()
            if (rawMake.isBlank() && rawModel.isBlank()) return@withContext null

            val year = row.optString("ModelYear", "").trim().toIntOrNull()?.takeIf { it in 1960..2035 }
            val disp = row.optString("DisplacementL", "").trim().takeIf { it.isNotBlank() && it != "null" }
            val cyl = row.optString("EngineCylinders", "").trim().takeIf { it.isNotBlank() && it != "null" }
            val engineSpec = buildString {
                if (disp != null) {
                    val formatted = disp.toDoubleOrNull()?.let { String.format(Locale.US, "%.1fL", it) } ?: "${disp}L"
                    append(formatted)
                }
                if (cyl != null) {
                    if (isNotEmpty()) append(' ')
                    append(if (cyl == "8" || cyl == "6") "V$cyl" else "$cyl-Cyl")
                }
            }
            val fuel = row.optString("FuelTypePrimary", "").trim().takeIf { it != "null" }.orEmpty()
            val bodyClass = row.optString("BodyClass", "").trim().takeIf { it != "null" }.orEmpty()

            NhtsaVinData(
                make = titleCaseBrand(rawMake),
                model = rawModel,
                modelYear = year,
                engineSpec = engineSpec,
                fuelSpec = fuel,
                bodyClass = bodyClass
            )
        } catch (e: Exception) {
            Log.w(TAG, "NHTSA VIN lookup failed for $vin", e)
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun titleCaseBrand(raw: String): String {
        if (raw.isBlank()) return ""
        return raw.lowercase(Locale.US).split(' ', '-').joinToString(" ") { part ->
            part.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
        }.trim()
    }

    private fun inferVehicleCategory(bodyClass: String, categories: List<String>): String {
        val truckMatch = categories.firstOrNull {
            it.contains("truck", ignoreCase = true) || it.contains("vehicle", ignoreCase = true)
        }
        return truckMatch ?: if (bodyClass.contains("truck", ignoreCase = true) || bodyClass.contains("pickup", ignoreCase = true)) {
            "Trucks"
        } else {
            categories.firstOrNull().orEmpty()
        }
    }
}
