package com.example.data.pdf

import android.content.Context
import android.content.Intent
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

data class StoredPdfMetadata(
    val title: String,
    val relativePath: String,
    val pageCount: Int,
    val fileSizeBytes: Long,
    val sha256Checksum: String
)

class PdfStorageManager(private val context: Context) {

    val pdfDir: File
        get() = File(context.filesDir, "pdfs").apply { if (!exists()) mkdirs() }

    fun resolveFile(relativePath: String): File = File(context.filesDir, relativePath)

    fun fileExists(relativePath: String): Boolean {
        val file = resolveFile(relativePath)
        return file.exists() && file.length() > 0L
    }

    suspend fun importFromUri(uri: Uri, customTitle: String? = null): Result<StoredPdfMetadata> =
        withContext(Dispatchers.IO) {
            runCatching {
                val fileName = "${UUID.randomUUID()}.pdf"
                val destFile = File(pdfDir, fileName)
                val digest = MessageDigest.getInstance("SHA-256")
                var bytesWritten = 0L

                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            bytesWritten += read
                        }
                        output.flush()
                    }
                } ?: error("Unable to open selected PDF file.")

                if (bytesWritten == 0L) {
                    destFile.delete()
                    error("Selected file is empty.")
                }

                val pageCount = try {
                    inspectPageCount(destFile)
                } catch (e: Exception) {
                    destFile.delete()
                    throw IllegalStateException("File is not a valid readable PDF document.", e)
                }

                if (pageCount <= 0) {
                    destFile.delete()
                    error("PDF contains zero readable pages.")
                }

                val checksum = digest.digest().joinToString("") { "%02x".format(it) }
                val resolvedTitle = customTitle?.takeIf { it.isNotBlank() }
                    ?: queryDisplayName(uri)
                        ?.removeSuffix(".pdf")
                        ?.removeSuffix(".PDF")
                        ?.replace('_', ' ')
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                    ?: "Parts Breakdown Manual"

                StoredPdfMetadata(
                    title = resolvedTitle,
                    relativePath = "pdfs/$fileName",
                    pageCount = pageCount,
                    fileSizeBytes = bytesWritten,
                    sha256Checksum = checksum
                )
            }
        }

    suspend fun saveGeneratedPdf(
        suggestedBaseName: String,
        title: String,
        writer: (File) -> Unit
    ): StoredPdfMetadata = withContext(Dispatchers.IO) {
        val safeName = suggestedBaseName.replace(Regex("[^a-zA-Z0-9_-]"), "_").lowercase()
        val fileName = "${safeName}_${UUID.randomUUID().toString().take(8)}.pdf"
        val destFile = File(pdfDir, fileName)
        writer(destFile)
        val checksum = computeSha256(destFile)
        val pageCount = inspectPageCount(destFile)
        StoredPdfMetadata(
            title = title,
            relativePath = "pdfs/$fileName",
            pageCount = pageCount.coerceAtLeast(1),
            fileSizeBytes = destFile.length(),
            sha256Checksum = checksum
        )
    }

    fun inspectPageCount(file: File): Int {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                return renderer.pageCount
            }
        }
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun deleteFile(relativePath: String) {
        runCatching {
            val file = resolveFile(relativePath)
            if (file.exists()) file.delete()
        }
    }

    fun clearAllPdfs() {
        runCatching {
            pdfDir.listFiles()?.forEach { it.delete() }
        }
    }

    fun buildShareIntent(relativePath: String, title: String): Intent? {
        val file = resolveFile(relativePath)
        if (!file.exists()) return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildExternalViewIntent(relativePath: String): Intent? {
        val file = resolveFile(relativePath)
        if (!file.exists()) return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }
}
