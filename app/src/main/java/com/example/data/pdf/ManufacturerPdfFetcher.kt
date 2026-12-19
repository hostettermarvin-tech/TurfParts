package com.example.data.pdf

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "ManufacturerPdfFetcher"

sealed interface PdfDownloadResult {
    data class Downloaded(val metadata: StoredPdfMetadata, val sourceUrl: String) : PdfDownloadResult
    data class Unavailable(val reason: String) : PdfDownloadResult
}

/**
 * Fetches public manufacturer parts-breakdown PDFs directly over HTTP(S),
 * following grounding/CDN redirects, sending browser-compatible headers, and verifying
 * %PDF- magic bytes + readable page count via PdfRenderer.
 * Never treats HTML/login gates as a valid PDF.
 */
class ManufacturerPdfFetcher(
    private val storageManager: PdfStorageManager
) {
    suspend fun tryDownloadFirstValidPdf(
        candidateUrls: List<String>,
        suggestedBaseName: String,
        title: String
    ): PdfDownloadResult = withContext(Dispatchers.IO) {
        val cleaned = candidateUrls
            .map { it.trim() }
            .filter { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
            .distinct()

        if (cleaned.isEmpty()) {
            return@withContext PdfDownloadResult.Unavailable(
                "No direct public manufacturer PDF link was found."
            )
        }

        // Prioritize explicit .pdf links first
        val ordered = cleaned.sortedByDescending { url ->
            url.substringBefore('?').endsWith(".pdf", ignoreCase = true) ||
                url.contains(".pdf", ignoreCase = true)
        }

        var lastReason = "Manufacturer website did not return a downloadable PDF."
        for (rawUrl in ordered.take(6)) {
            Log.d(TAG, "Trying candidate PDF URL: $rawUrl")
            val result = downloadSingle(rawUrl, suggestedBaseName, title)
            if (result is PdfDownloadResult.Downloaded) {
                Log.d(TAG, "Successfully downloaded PDF (${result.metadata.pageCount}p) from ${result.sourceUrl}")
                return@withContext result
            } else if (result is PdfDownloadResult.Unavailable) {
                Log.w(TAG, "Candidate failed ($rawUrl): ${result.reason}")
                lastReason = result.reason
            }
        }
        PdfDownloadResult.Unavailable(lastReason)
    }

    private suspend fun downloadSingle(
        rawUrl: String,
        suggestedBaseName: String,
        title: String
    ): PdfDownloadResult {
        var currentUrl = rawUrl
        var redirects = 0
        while (redirects < 8) {
            if (!currentUrl.startsWith("https://", ignoreCase = true) &&
                !currentUrl.startsWith("http://", ignoreCase = true)
            ) {
                return PdfDownloadResult.Unavailable("Skipped non-HTTP URL.")
            }

            var connection: HttpURLConnection? = null
            try {
                connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    requestMethod = "GET"
                    setRequestProperty(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                    )
                    setRequestProperty("Accept", "application/pdf,application/octet-stream,*/*;q=0.8")
                    setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                    setRequestProperty("Cache-Control", "no-cache")
                }
                val code = connection.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = connection.getHeaderField("Location")
                        ?: return PdfDownloadResult.Unavailable("Redirect missing location header.")
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                    continue
                }
                if (code != HttpURLConnection.HTTP_OK) {
                    return PdfDownloadResult.Unavailable("Manufacturer server returned HTTP $code.")
                }

                val contentType = connection.contentType.orEmpty().lowercase()
                val disposition = connection.getHeaderField("Content-Disposition").orEmpty().lowercase()
                val looksHtml = (contentType.contains("text/html") || contentType.contains("application/json")) &&
                    !disposition.contains(".pdf")
                if (looksHtml) {
                    return PdfDownloadResult.Unavailable("Manufacturer link opened a web page instead of a direct PDF.")
                }

                val saved = connection.inputStream.use { stream ->
                    storageManager.saveFromStream(
                        input = stream,
                        suggestedBaseName = suggestedBaseName,
                        title = title
                    )
                }
                return saved.fold(
                    onSuccess = { meta -> PdfDownloadResult.Downloaded(meta, currentUrl) },
                    onFailure = { err ->
                        PdfDownloadResult.Unavailable(
                            err.message ?: "Downloaded file was not a readable PDF."
                        )
                    }
                )
            } catch (e: Exception) {
                return PdfDownloadResult.Unavailable(
                    e.message ?: "Could not connect to manufacturer website."
                )
            } finally {
                connection?.disconnect()
            }
        }
        return PdfDownloadResult.Unavailable("Too many redirects from manufacturer website.")
    }
}
