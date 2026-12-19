package com.example.data.pdf

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

sealed interface PdfDownloadResult {
    data class Downloaded(val metadata: StoredPdfMetadata, val sourceUrl: String) : PdfDownloadResult
    data class Unavailable(val reason: String) : PdfDownloadResult
}

/**
 * Fetches public manufacturer parts-breakdown PDFs directly over HTTP(S),
 * verifying HTTP 200 status, %PDF- magic bytes, 25 MB size cap, and readable page count.
 * Never treats HTML/login redirects as a valid PDF.
 */
class ManufacturerPdfFetcher(
    private val storageManager: PdfStorageManager
) {
    suspend fun tryDownloadFirstValidPdf(
        candidateUrls: List<String>,
        suggestedBaseName: String,
        title: String
    ): PdfDownloadResult = withContext(Dispatchers.IO) {
        if (candidateUrls.isEmpty()) {
            return@withContext PdfDownloadResult.Unavailable(
                "No direct public manufacturer PDF link was available."
            )
        }

        var lastReason = "Manufacturer website did not return a downloadable PDF."
        for (rawUrl in candidateUrls.take(3)) {
            val result = downloadSingle(rawUrl.trim(), suggestedBaseName, title)
            if (result is PdfDownloadResult.Downloaded) {
                return@withContext result
            } else if (result is PdfDownloadResult.Unavailable) {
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
        while (redirects < 5) {
            if (!currentUrl.startsWith("https://", ignoreCase = true) &&
                !currentUrl.startsWith("http://", ignoreCase = true)
            ) {
                return PdfDownloadResult.Unavailable("Skipped non-HTTP URL.")
            }

            var connection: HttpURLConnection? = null
            try {
                connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 12_000
                    readTimeout = 12_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "TurfParts-Android/1.0")
                    setRequestProperty("Accept", "application/pdf,*/*;q=0.5")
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
                if (contentType.contains("text/html") || contentType.contains("application/json")) {
                    return PdfDownloadResult.Unavailable("Manufacturer link returned a web page instead of a PDF.")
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
