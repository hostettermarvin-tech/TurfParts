package com.example.data.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

class PdfRenderController(private val file: File) : Closeable {

    private val mutex = Mutex()
    @Volatile private var closed = false
    private var fileDescriptor: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null

    private val cache = object : LruCache<String, Bitmap>(6) {}

    var pageCount: Int = 0
        private set

    suspend fun open(): Result<Int> = withContext(Dispatchers.IO) {
        withRenderer {
            runCatching {
                check(!closed) { "PDF was closed." }
                if (renderer != null) return@runCatching pageCount
                if (!file.exists()) error("PDF file not found on device.")
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val pdfRenderer = PdfRenderer(pfd)
                fileDescriptor = pfd
                renderer = pdfRenderer
                pageCount = pdfRenderer.pageCount
                pageCount
            }
        }
    }

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            withRenderer {
                if (closed) return@withRenderer null
                val safeWidth = targetWidthPx.coerceIn(240, 2200)
                val key = "$pageIndex@$safeWidth"
                cache.get(key)?.let { if (!it.isRecycled) return@withRenderer it }

                val pdfRenderer = renderer ?: return@withRenderer null
                if (pageIndex < 0 || pageIndex >= pdfRenderer.pageCount) return@withRenderer null

                pdfRenderer.openPage(pageIndex).use { page ->
                    val scale = safeWidth.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                    val outWidth = (page.width * scale).toInt().coerceAtLeast(1)
                    val outHeight = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    canvas.drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    cache.put(key, bitmap)
                    bitmap
                }
            }
        }

    private suspend fun <T> withRenderer(block: () -> T): T = try {
        mutex.withLock { block() }
    } finally {
        if (closed) releaseIfIdle()
    }

    /** Safe to call mid-render: whichever call finishes last releases the renderer. */
    override fun close() {
        closed = true
        releaseIfIdle()
    }

    private fun releaseIfIdle() {
        if (!mutex.tryLock()) return
        try {
            release()
        } finally {
            mutex.unlock()
        }
    }

    private fun release() {
        runCatching { cache.evictAll() }
        runCatching { renderer?.close() }
        runCatching { fileDescriptor?.close() }
        renderer = null
        fileDescriptor = null
        pageCount = 0
    }
}
