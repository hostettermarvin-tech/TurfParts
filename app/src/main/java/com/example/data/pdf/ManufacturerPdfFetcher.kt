package com.example.data.pdf

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "ManufacturerPdfFetcher"
private const val MAX_HTML_BYTES = 512 * 1024 // 512 KB cap for 1-hop PDF link scanning

data class DiscoveredWebSource(
    val title: String,
    val url: String,
    val isDirectPdf: Boolean = false,
    val note: String = ""
)

sealed interface PdfDownloadResult {
    data class Downloaded(val metadata: StoredPdfMetadata, val sourceUrl: String) : PdfDownloadResult
    data class Unavailable(val reason: String) : PdfDownloadResult
}

data class PdfDiscoveryReport(
    val downloaded: PdfDownloadResult.Downloaded? = null,
    val checkedSources: List<DiscoveredWebSource> = emptyList(),
    val discoveredPdfLinks: List<DiscoveredWebSource> = emptyList(),
    val failureSummary: String = "No direct public manufacturer PDF link was downloadable."
)

/**
 * Fetches public manufacturer parts-breakdown PDFs over HTTP(S):
 * 1. Follows grounding/CDN redirects with browser-compatible headers.
 * 2. Accepts real PDFs verified by %PDF- magic bytes + PdfRenderer page count.
 * 3. When a link resolves to an HTML manuals/parts page, performs a safe 1-hop scan
 *    for linked .pdf files, ranks them for parts/IPL/model relevance, and downloads
 *    the top matches with Referer set to the HTML page URL.
 */
class ManufacturerPdfFetcher(
    private val storageManager: PdfStorageManager
) {
    private val browserUa =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    suspend fun downloadFromDirectUrl(
        rawUrl: String,
        suggestedBaseName: String,
        title: String,
        referer: String? = null
    ): PdfDownloadResult = withContext(Dispatchers.IO) {
        val clean = rawUrl.trim()
        if (!clean.startsWith("https://", ignoreCase = true) &&
            !clean.startsWith("http://", ignoreCase = true)
        ) {
            return@withContext PdfDownloadResult.Unavailable("URL must start with https:// or http://")
        }
        val outcome = fetchUrlWithOptionalHtmlScan(
            rawUrl = clean,
            suggestedBaseName = suggestedBaseName,
            title = title,
            referer = referer,
            allowHtmlScan = true,
            brand = "",
            model = ""
        )
        outcome.downloaded ?: PdfDownloadResult.Unavailable(outcome.errorReason)
    }

    /**
     * Checks whether candidate manufacturer URLs return a live page (not HTTP 404/410,
     * soft-404 title/text, or DNS/connection failure). Returns the first live URL, or falls
     * back to the verified manufacturer homepage or a site-scoped Google search URL.
     */
    suspend fun resolveWorkingPortalUrl(
        preferredUrl: String,
        brand: String,
        model: String,
        modelYear: Int? = null
    ): String = withContext(Dispatchers.IO) {
        val candidates = buildList {
            val cleanPreferred = preferredUrl.trim()
            if (cleanPreferred.isNotBlank() &&
                !cleanPreferred.contains("google.com/search", ignoreCase = true) &&
                !cleanPreferred.contains("vertexaisearch.cloud.google.com/grounding-api-redirect", ignoreCase = true)
            ) {
                add(cleanPreferred)
            }
            ManufacturerPortals.officialPortalFor(brand).takeIf { it.isNotBlank() }?.let(::add)
            ManufacturerPortals.officialHomepageFor(brand).takeIf { it.isNotBlank() }?.let(::add)
        }.distinctBy { it.lowercase() }

        for (candidate in candidates) {
            if (checkUrlAlive(candidate)) {
                return@withContext candidate
            }
        }
        ManufacturerPortals.buildOfficialPartsSearchUrl(brand, model, modelYear)
            .ifBlank { ManufacturerPortals.buildDirectPdfSearchUrl(brand, model, modelYear) }
    }

    private fun checkUrlAlive(rawUrl: String): Boolean {
        if (!rawUrl.startsWith("https://", ignoreCase = true) &&
            !rawUrl.startsWith("http://", ignoreCase = true)
        ) return false
        var currentUrl = rawUrl
        var redirects = 0
        while (redirects < 5) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 4_500
                    readTimeout = 4_500
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", browserUa)
                    setRequestProperty("Accept", "text/html,application/xhtml+xml,application/pdf,*/*;q=0.8")
                    setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                    setRequestProperty("Range", "bytes=0-8191")
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location") ?: return false
                    currentUrl = resolveUrl(currentUrl, loc) ?: return false
                    redirects++
                    continue
                }
                // Explicit gone/not found or server error -> try next fallback
                if (code == 404 || code == 410 || code >= 500) return false
                // 403/401 on a real domain often means Cloudflare/WAF bot block that loads fine in Chrome
                if (code == 403 || code == 401 || code == 429) {
                    return currentUrl.substringAfter("://").substringBefore('/').contains('.')
                }
                if (code in 200..299) {
                    val snippet = runCatching {
                        readLimitedText(conn.inputStream, 8192).lowercase()
                    }.getOrDefault("")
                    val looksLikeSoft404 =
                        snippet.contains("<title>404") ||
                            snippet.contains("page not found") ||
                            snippet.contains("couldn't be found") ||
                            snippet.contains("could not be found") ||
                            snippet.contains("error 404")
                    return !looksLikeSoft404
                }
                return false
            } catch (e: Exception) {
                Log.w(TAG, "URL liveness check failed for $currentUrl: ${e.message}")
                return false
            } finally {
                conn?.disconnect()
            }
        }
        return false
    }

    suspend fun tryDownloadWithHtmlDiscovery(
        candidates: List<DiscoveredWebSource>,
        brand: String,
        model: String,
        suggestedBaseName: String,
        title: String
    ): PdfDiscoveryReport = withContext(Dispatchers.IO) {
        val uniqueCandidates = candidates
            .map { it.copy(url = it.url.trim()) }
            .filter {
                it.url.startsWith("https://", ignoreCase = true) ||
                    it.url.startsWith("http://", ignoreCase = true)
            }
            .distinctBy { it.url.lowercase() }

        if (uniqueCandidates.isEmpty()) {
            return@withContext PdfDiscoveryReport(
                failureSummary = "No public manufacturer URLs were found for this machine."
            )
        }

        // Direct .pdf links first, then manuals/parts HTML pages, then redirects
        val ordered = uniqueCandidates.sortedByDescending { src ->
            val u = src.url.lowercase()
            var score = 0
            if (src.isDirectPdf || u.substringBefore('?').endsWith(".pdf")) score += 10
            if (u.contains(".pdf")) score += 6
            if (u.contains("manual") || u.contains("part") || u.contains("ipl")) score += 4
            if (u.contains("vertexaisearch.cloud.google.com/grounding-api-redirect")) score += 2
            score
        }

        val checked = mutableListOf<DiscoveredWebSource>()
        val extraPdfs = mutableListOf<DiscoveredWebSource>()
        var lastReason = "Manufacturer websites did not return a direct downloadable PDF."

        for (candidate in ordered.take(8)) {
            Log.d(TAG, "Checking candidate: ${candidate.url}")
            val single = fetchUrlWithOptionalHtmlScan(
                rawUrl = candidate.url,
                suggestedBaseName = suggestedBaseName,
                title = title,
                referer = null,
                allowHtmlScan = true,
                brand = brand,
                model = model
            )
            val resolvedUrl = single.finalUrl.ifBlank { candidate.url }
            val resolvedTitle = candidate.title.ifBlank { extractHostLabel(resolvedUrl) }

            if (single.downloaded != null) {
                checked.add(
                    DiscoveredWebSource(
                        title = resolvedTitle,
                        url = single.downloaded.sourceUrl,
                        isDirectPdf = true,
                        note = "Downloaded (${single.downloaded.metadata.pageCount} pg)"
                    )
                )
                return@withContext PdfDiscoveryReport(
                    downloaded = single.downloaded,
                    checkedSources = checked,
                    discoveredPdfLinks = (extraPdfs + checked).distinctBy { it.url.lowercase() }
                )
            }

            extraPdfs.addAll(single.foundPdfLinks)
            lastReason = single.errorReason
            checked.add(
                DiscoveredWebSource(
                    title = resolvedTitle,
                    url = resolvedUrl,
                    isDirectPdf = resolvedUrl.substringBefore('?').endsWith(".pdf", ignoreCase = true),
                    note = single.errorReason
                )
            )
        }

        PdfDiscoveryReport(
            downloaded = null,
            checkedSources = checked.distinctBy { it.url.lowercase() },
            discoveredPdfLinks = extraPdfs.distinctBy { it.url.lowercase() }.take(8),
            failureSummary = lastReason
        )
    }

    private data class SingleFetchOutcome(
        val downloaded: PdfDownloadResult.Downloaded? = null,
        val finalUrl: String = "",
        val foundPdfLinks: List<DiscoveredWebSource> = emptyList(),
        val errorReason: String = "Unavailable"
    )

    private suspend fun fetchUrlWithOptionalHtmlScan(
        rawUrl: String,
        suggestedBaseName: String,
        title: String,
        referer: String?,
        allowHtmlScan: Boolean,
        brand: String,
        model: String
    ): SingleFetchOutcome {
        var currentUrl = rawUrl
        var redirects = 0
        while (redirects < 8) {
            if (!currentUrl.startsWith("https://", ignoreCase = true) &&
                !currentUrl.startsWith("http://", ignoreCase = true)
            ) {
                return SingleFetchOutcome(finalUrl = currentUrl, errorReason = "Skipped non-HTTP URL.")
            }

            var connection: HttpURLConnection? = null
            try {
                connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", browserUa)
                    setRequestProperty("Accept", "application/pdf,text/html,application/xhtml+xml,application/octet-stream;q=0.9,*/*;q=0.8")
                    setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                    setRequestProperty("Upgrade-Insecure-Requests", "1")
                    setRequestProperty("Cache-Control", "no-cache")
                    if (!referer.isNullOrBlank()) {
                        setRequestProperty("Referer", referer)
                    }
                }
                val code = connection.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = connection.getHeaderField("Location")
                        ?: return SingleFetchOutcome(finalUrl = currentUrl, errorReason = "Redirect missing location.")
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                    continue
                }
                if (code != HttpURLConnection.HTTP_OK) {
                    val hint = if (code == 403) "HTTP 403 (site blocks automated downloads — open in browser)" else "HTTP $code"
                    return SingleFetchOutcome(finalUrl = currentUrl, errorReason = hint)
                }

                val contentType = connection.contentType.orEmpty().lowercase()
                val disposition = connection.getHeaderField("Content-Disposition").orEmpty().lowercase()
                val isLikelyHtml = (contentType.contains("text/html") || contentType.contains("application/xhtml")) &&
                    !disposition.contains(".pdf")

                if (isLikelyHtml) {
                    if (!allowHtmlScan) {
                        return SingleFetchOutcome(
                            finalUrl = currentUrl,
                            errorReason = "Opened a web page instead of a direct PDF."
                        )
                    }
                    val html = connection.inputStream.use { readLimitedText(it, MAX_HTML_BYTES) }
                    val extracted = extractRankedPdfLinks(html, currentUrl, brand, model)
                    if (extracted.isEmpty()) {
                        return SingleFetchOutcome(
                            finalUrl = currentUrl,
                            errorReason = "Interactive web catalog (no direct PDF links on page — open in browser)."
                        )
                    }
                    Log.d(TAG, "Extracted ${extracted.size} PDF link(s) from HTML page $currentUrl")
                    var lastSubError = "Linked PDFs on page could not be downloaded."
                    for (pdfLink in extracted.take(4)) {
                        val sub = fetchUrlWithOptionalHtmlScan(
                            rawUrl = pdfLink.url,
                            suggestedBaseName = suggestedBaseName,
                            title = title,
                            referer = currentUrl,
                            allowHtmlScan = false,
                            brand = brand,
                            model = model
                        )
                        if (sub.downloaded != null) {
                            return SingleFetchOutcome(
                                downloaded = sub.downloaded,
                                finalUrl = currentUrl,
                                foundPdfLinks = extracted
                            )
                        }
                        lastSubError = sub.errorReason
                    }
                    return SingleFetchOutcome(
                        finalUrl = currentUrl,
                        foundPdfLinks = extracted,
                        errorReason = "Found ${extracted.size} PDF link(s) on page, but download failed: $lastSubError"
                    )
                }

                val saved = connection.inputStream.use { stream ->
                    storageManager.saveFromStream(
                        input = stream,
                        suggestedBaseName = suggestedBaseName,
                        title = title
                    )
                }
                return saved.fold(
                    onSuccess = { meta ->
                        SingleFetchOutcome(
                            downloaded = PdfDownloadResult.Downloaded(meta, currentUrl),
                            finalUrl = currentUrl
                        )
                    },
                    onFailure = { err ->
                        SingleFetchOutcome(
                            finalUrl = currentUrl,
                            errorReason = err.message ?: "Downloaded file was not a valid PDF."
                        )
                    }
                )
            } catch (e: Exception) {
                return SingleFetchOutcome(
                    finalUrl = currentUrl,
                    errorReason = e.message ?: "Could not connect to server."
                )
            } finally {
                connection?.disconnect()
            }
        }
        return SingleFetchOutcome(finalUrl = currentUrl, errorReason = "Too many redirects.")
    }

    private fun readLimitedText(input: java.io.InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (total < maxBytes) {
            val read = input.read(buf, 0, minOf(buf.size, maxBytes - total))
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun extractRankedPdfLinks(
        html: String,
        baseUrl: String,
        brand: String,
        model: String
    ): List<DiscoveredWebSource> {
        val tokens = ManufacturerPortals.modelMatchTokens(brand, model)
        val unescaped = html.replace("\\/", "/")
        val seen = linkedSetOf<String>()
        val scored = mutableListOf<Pair<Int, DiscoveredWebSource>>()

        // 1. Anchor tags with label text for better relevance ranking
        ANCHOR_PDF_REGEX.findAll(unescaped).forEach { match ->
            val rawHref = match.groupValues[1].trim()
            val anchorText = match.groupValues[2]
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            val resolved = resolveUrl(baseUrl, rawHref) ?: return@forEach
            if (!seen.add(resolved.lowercase())) return@forEach
            val score = scorePdfLink(resolved, anchorText, tokens)
            val label = anchorText.takeIf { it.length in 3..70 }
                ?: resolved.substringAfterLast('/').substringBefore('?').ifBlank { "Parts PDF" }
            scored.add(score to DiscoveredWebSource(title = label, url = resolved, isDirectPdf = true))
        }

        // 2. Attributes / inline script URLs containing .pdf
        RAW_PDF_ATTR_REGEX.findAll(unescaped).forEach { match ->
            val rawUrl = match.groupValues[1].ifBlank { match.groupValues[2] }.trim()
            val resolved = resolveUrl(baseUrl, rawUrl) ?: return@forEach
            if (!seen.add(resolved.lowercase())) return@forEach
            val score = scorePdfLink(resolved, "", tokens)
            val label = resolved.substringAfterLast('/').substringBefore('?').ifBlank { "Parts PDF" }
            scored.add(score to DiscoveredWebSource(title = label, url = resolved, isDirectPdf = true))
        }

        // If we have specific model tokens, prefer matches with >= 1 relevant hit; still return top few otherwise
        val sorted = scored.sortedByDescending { it.first }
        return if (sorted.any { it.first >= 4 }) {
            sorted.filter { it.first >= 1 }.map { it.second }.take(6)
        } else {
            sorted.map { it.second }.take(5)
        }
    }

    private fun scorePdfLink(url: String, anchorText: String, tokens: List<String>): Int {
        val hay = "$url $anchorText".lowercase()
        var score = 0
        if (hay.contains("parts")) score += 6
        if (hay.contains("ipl") || hay.contains("illustrated") || hay.contains("breakdown")) score += 6
        if (hay.contains("diagram") || hay.contains("catalog") || hay.contains("manual")) score += 3
        tokens.forEach { tok ->
            if (tok.isNotBlank() && hay.contains(tok)) score += 5
        }
        if (hay.contains("warranty") || hay.contains("sds") || hay.contains("brochure") || hay.contains("safety")) score -= 4
        if (hay.contains("spec-sheet") || hay.contains("quick-start") || hay.contains("privacy")) score -= 4
        return score
    }

    private fun resolveUrl(baseUrl: String, raw: String): String? {
        if (raw.isBlank() || raw.startsWith("javascript:", ignoreCase = true) || raw.startsWith("mailto:", ignoreCase = true)) {
            return null
        }
        val clean = raw.replace("&amp;", "&").trim()
        return runCatching {
            val resolved = URL(URL(baseUrl), clean).toString()
            if (resolved.startsWith("https://", ignoreCase = true) || resolved.startsWith("http://", ignoreCase = true)) {
                resolved
            } else null
        }.getOrNull()
    }

    private fun extractHostLabel(url: String): String =
        runCatching { URL(url).host.removePrefix("www.") }.getOrDefault("Manufacturer Link")

    companion object {
        private val ANCHOR_PDF_REGEX = Regex(
            """<a\b[^>]*href\s*=\s*["']([^"']*\.pdf[^"']*)["'][^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        private val RAW_PDF_ATTR_REGEX = Regex(
            """(?:href|src|data-url|data-href|data-file)\s*=\s*["']([^"']*\.pdf[^"']*)["']|["'](https?://[^"'\s<>]*\.pdf(?:\?[^"'\s<>]*)?)["']""",
            RegexOption.IGNORE_CASE
        )
    }
}
