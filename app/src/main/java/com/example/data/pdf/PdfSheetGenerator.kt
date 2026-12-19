package com.example.data.pdf

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.model.PartPurchase
import com.example.data.model.ServiceLog
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SheetPartRow(
    val oemNumber: String,
    val altNumber: String,
    val name: String,
    val partType: String,
    val supplier: String,
    val qty: Int,
    val unitCost: Double,
    val notes: String
)

data class SheetScheduleRow(
    val serviceName: String,
    val intervalLabel: String
)

object PdfSheetGenerator {

    private const val PAGE_WIDTH = 612 // US Letter 8.5 x 11 in @ 72dpi
    private const val PAGE_HEIGHT = 792
    private const val MARGIN = 36f

    private val forestColor = Color.rgb(30, 86, 49)
    private val emeraldColor = Color.rgb(46, 125, 50)
    private val sageTint = Color.rgb(220, 236, 224)
    private val surfaceTint = Color.rgb(245, 247, 244)
    private val borderColor = Color.rgb(208, 218, 206)
    private val inkColor = Color.rgb(22, 32, 25)
    private val subInkColor = Color.rgb(82, 98, 88)
    private val amberColor = Color.rgb(194, 109, 0)

    fun writeBreakdownPdf(
        outputFile: File,
        title: String,
        subtitle: String,
        categoryName: String,
        categoryIconKey: String,
        brand: String,
        model: String,
        engineSpec: String,
        oilSpec: String,
        fuelSpec: String,
        parts: List<SheetPartRow>,
        schedules: List<SheetScheduleRow>,
        recentPurchases: List<PartPurchase> = emptyList(),
        recentServices: List<ServiceLog> = emptyList()
    ) {
        val document = PdfDocument()
        val currency = NumberFormat.getCurrencyInstance(Locale.US)
        val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.US)

        // --- PAGE 1: Illustrated Exploded Parts Breakdown Diagram & Spec Header ---
        val page1 = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val c1 = page1.canvas
        drawHeaderBanner(c1, title, subtitle, categoryName, dateFormat.format(Date()))
        drawSpecStrip(c1, y = 114f, brand = brand, model = model, engine = engineSpec, oil = oilSpec, fuel = fuelSpec)
        drawSchematicDiagram(
            canvas = c1,
            bounds = RectF(MARGIN, 180f, PAGE_WIDTH - MARGIN, 520f),
            categoryIconKey = categoryIconKey,
            brand = brand,
            model = model,
            parts = parts.take(8)
        )
        drawLegendStrip(c1, y = 536f, parts = parts.take(8))
        drawFooter(c1, pageNumber = 1, totalPages = if (recentPurchases.isNotEmpty() || recentServices.isNotEmpty()) 3 else 2)
        document.finishPage(page1)

        // --- PAGE 2: Full OEM / Alternate Parts Table & Default Service Schedule ---
        val totalPages = if (recentPurchases.isNotEmpty() || recentServices.isNotEmpty()) 3 else 2
        val page2 = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 2).create())
        val c2 = page2.canvas
        drawHeaderBanner(c2, "$brand $model — Parts & Schedule", "Complete OEM & Alternate Reference Table", categoryName, dateFormat.format(Date()))
        val afterPartsY = drawPartsTable(c2, startY = 118f, parts = parts, currency = currency)
        if (schedules.isNotEmpty() && afterPartsY < 660f) {
            drawScheduleBox(c2, startY = afterPartsY + 20f, schedules = schedules)
        }
        drawFooter(c2, pageNumber = 2, totalPages = totalPages)
        document.finishPage(page2)

        // --- PAGE 3 (optional): Recent Purchase & Service History Summary ---
        if (totalPages == 3) {
            val page3 = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 3).create())
            val c3 = page3.canvas
            drawHeaderBanner(c3, "$brand $model — History Log", "Parts Bought & Previous Servicing Summary", categoryName, dateFormat.format(Date()))
            var y = 120f
            if (recentPurchases.isNotEmpty()) {
                y = drawPurchaseSummary(c3, y, recentPurchases.take(10), currency, dateFormat)
                y += 22f
            }
            if (recentServices.isNotEmpty() && y < 680f) {
                drawServiceSummary(c3, y, recentServices.take(10), currency, dateFormat)
            }
            drawFooter(c3, pageNumber = 3, totalPages = totalPages)
            document.finishPage(page3)
        }

        FileOutputStream(outputFile).use { out ->
            document.writeTo(out)
        }
        document.close()
    }

    private fun drawHeaderBanner(
        canvas: Canvas,
        title: String,
        subtitle: String,
        category: String,
        dateText: String
    ) {
        val bg = Paint().apply { color = forestColor }
        canvas.drawRoundRect(RectF(MARGIN, 28f, PAGE_WIDTH - MARGIN, 98f), 10f, 10f, bg)

        val badgePaint = Paint().apply { color = sageTint }
        canvas.drawRoundRect(RectF(MARGIN + 14f, 40f, MARGIN + 124f, 58f), 6f, 6f, badgePaint)

        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestColor
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(category.uppercase(Locale.US).take(16), MARGIN + 22f, 52f, badgeText)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(title.take(44), MARGIN + 14f, 76f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(214, 232, 219)
            textSize = 10f
        }
        canvas.drawText(subtitle.take(64), MARGIN + 14f, 90f, subPaint)

        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(214, 232, 219)
            textSize = 8.5f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("TURFPARTS OFFLINE IPL", PAGE_WIDTH - MARGIN - 14f, 50f, rightPaint)
        canvas.drawText(dateText, PAGE_WIDTH - MARGIN - 14f, 64f, rightPaint)
    }

    private fun drawSpecStrip(
        canvas: Canvas,
        y: Float,
        brand: String,
        model: String,
        engine: String,
        oil: String,
        fuel: String
    ) {
        val box = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 52f)
        canvas.drawRoundRect(box, 8f, 8f, Paint().apply { color = surfaceTint })
        canvas.drawRoundRect(box, 8f, 8f, Paint().apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 1f
        })

        val labels = listOf(
            "MAKE / MODEL" to "$brand $model".take(22),
            "ENGINE / DRIVE" to engine.ifBlank { "Standard" }.take(20),
            "OIL SPEC" to oil.ifBlank { "See Manual" }.take(18),
            "FUEL / MIX" to fuel.ifBlank { "Unleaded" }.take(16)
        )
        val colW = (PAGE_WIDTH - MARGIN * 2) / labels.size
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subInkColor
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        labels.forEachIndexed { idx, (k, v) ->
            val x = MARGIN + idx * colW + 10f
            canvas.drawText(k, x, y + 20f, labelPaint)
            canvas.drawText(v, x, y + 38f, valPaint)
        }
    }

    private fun drawSchematicDiagram(
        canvas: Canvas,
        bounds: RectF,
        categoryIconKey: String,
        brand: String,
        model: String,
        parts: List<SheetPartRow>
    ) {
        // Blueprint frame
        canvas.drawRoundRect(bounds, 10f, 10f, Paint().apply { color = Color.rgb(250, 252, 249) })
        canvas.drawRoundRect(bounds, 10f, 10f, Paint().apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        })

        // Subtle engineering grid
        val gridPaint = Paint().apply {
            color = Color.rgb(233, 240, 234)
            strokeWidth = 0.7f
        }
        var gx = bounds.left + 24f
        while (gx < bounds.right) {
            canvas.drawLine(gx, bounds.top + 26f, gx, bounds.bottom - 12f, gridPaint)
            gx += 24f
        }
        var gy = bounds.top + 26f
        while (gy < bounds.bottom - 12f) {
            canvas.drawLine(bounds.left + 12f, gy, bounds.right - 12f, gy, gridPaint)
            gy += 24f
        }

        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestColor
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            "EXPLODED ASSEMBLY REFERENCE · ${brand.uppercase(Locale.US)} ${model.uppercase(Locale.US)}",
            bounds.left + 14f,
            bounds.top + 18f,
            headingPaint
        )

        val cx = bounds.centerX()
        val cy = bounds.centerY() + 10f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestColor
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sageTint
            style = Paint.Style.FILL
        }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 152, 130)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
            pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
        }

        // Draw category-inspired clean technical silhouette
        when (categoryIconKey) {
            "truck" -> {
                val chassis = RectF(cx - 120f, cy - 30f, cx + 115f, cy + 32f)
                val cab = RectF(cx + 20f, cy - 72f, cx + 92f, cy - 28f)
                val bed = RectF(cx - 115f, cy - 52f, cx + 16f, cy - 28f)
                canvas.drawRoundRect(chassis, 8f, 8f, fillPaint)
                canvas.drawRoundRect(chassis, 8f, 8f, linePaint)
                canvas.drawRoundRect(cab, 8f, 8f, fillPaint)
                canvas.drawRoundRect(cab, 8f, 8f, linePaint)
                canvas.drawRoundRect(bed, 4f, 4f, linePaint)
                canvas.drawCircle(cx - 72f, cy + 36f, 28f, Paint().apply { color = Color.WHITE })
                canvas.drawCircle(cx - 72f, cy + 36f, 28f, linePaint)
                canvas.drawCircle(cx + 70f, cy + 36f, 28f, Paint().apply { color = Color.WHITE })
                canvas.drawCircle(cx + 70f, cy + 36f, 28f, linePaint)
                canvas.drawCircle(cx - 72f, cy + 36f, 12f, linePaint)
                canvas.drawCircle(cx + 70f, cy + 36f, 12f, linePaint)
            }
            "blower", "trimmer", "chainsaw", "hedge" -> {
                val housing = RectF(cx - 82f, cy - 54f, cx + 24f, cy + 54f)
                canvas.drawRoundRect(housing, 24f, 24f, fillPaint)
                canvas.drawRoundRect(housing, 24f, 24f, linePaint)
                val tube = RectF(cx + 24f, cy - 14f, cx + 148f, cy + 14f)
                canvas.drawRoundRect(tube, 8f, 8f, fillPaint)
                canvas.drawRoundRect(tube, 8f, 8f, linePaint)
                canvas.drawCircle(cx - 32f, cy, 30f, Paint().apply { color = Color.WHITE })
                canvas.drawCircle(cx - 32f, cy, 30f, linePaint)
                canvas.drawLine(cx - 32f, cy - 22f, cx - 32f, cy + 22f, dashPaint)
                canvas.drawLine(cx - 54f, cy, cx - 10f, cy, dashPaint)
            }
            else -> {
                // Zero-turn mower top-down deck schematic
                val deck = RectF(cx - 94f, cy - 54f, cx + 94f, cy + 54f)
                canvas.drawRoundRect(deck, 18f, 18f, fillPaint)
                canvas.drawRoundRect(deck, 18f, 18f, linePaint)
                listOf(cx - 52f, cx, cx + 52f).forEach { bx ->
                    canvas.drawCircle(bx, cy, 24f, Paint().apply { color = Color.WHITE })
                    canvas.drawCircle(bx, cy, 24f, dashPaint)
                    canvas.drawLine(bx - 20f, cy - 8f, bx + 20f, cy + 8f, linePaint)
                    canvas.drawCircle(bx, cy, 5f, Paint().apply { color = forestColor })
                }
                canvas.drawRect(RectF(cx - 58f, cy + 62f, cx + 58f, cy + 92f), linePaint)
                canvas.drawRoundRect(RectF(cx - 118f, cy + 54f, cx - 96f, cy + 98f), 6f, 6f, fillPaint)
                canvas.drawRoundRect(RectF(cx + 96f, cy + 54f, cx + 118f, cy + 98f), 6f, 6f, fillPaint)
            }
        }

        // Draw numbered callout bubbles mapped around the schematic
        val anchors = listOf(
            Pair(cx - 170f, cy - 88f) to Pair(cx - 64f, cy - 30f),
            Pair(cx + 170f, cy - 88f) to Pair(cx + 52f, cy - 30f),
            Pair(cx - 188f, cy - 10f) to Pair(cx - 88f, cy),
            Pair(cx + 188f, cy - 10f) to Pair(cx + 88f, cy),
            Pair(cx - 170f, cy + 78f) to Pair(cx - 60f, cy + 38f),
            Pair(cx + 170f, cy + 78f) to Pair(cx + 60f, cy + 38f),
            Pair(cx - 48f, cy - 104f) to Pair(cx - 24f, cy - 50f),
            Pair(cx + 56f, cy - 104f) to Pair(cx + 28f, cy - 50f)
        )

        val calloutFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldColor }
        val calloutText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 7.8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        parts.forEachIndexed { idx, part ->
            if (idx < anchors.size) {
                val (bubble, target) = anchors[idx]
                canvas.drawLine(bubble.first, bubble.second, target.first, target.second, dashPaint)
                canvas.drawCircle(target.first, target.second, 3f, Paint().apply { color = forestColor })
                canvas.drawCircle(bubble.first, bubble.second, 11f, calloutFill)
                canvas.drawText("${idx + 1}", bubble.first, bubble.second + 3.5f, calloutText)
                canvas.drawText(part.oemNumber.take(12), bubble.first, bubble.second + 21f, tagPaint)
            }
        }
    }

    private fun drawLegendStrip(canvas: Canvas, y: Float, parts: List<SheetPartRow>) {
        val sectionTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestColor
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("KEY CALLOUT LEGEND (SEE PAGE 2 FOR FULL TABLE)", MARGIN, y + 12f, sectionTitle)

        val colW = (PAGE_WIDTH - MARGIN * 2) / 2f
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subInkColor
            textSize = 8.2f
            typeface = Typeface.MONOSPACE
        }

        parts.forEachIndexed { idx, part ->
            val col = idx % 2
            val row = idx / 2
            val x = MARGIN + col * colW
            val ry = y + 26f + row * 40f
            val card = RectF(x, ry, x + colW - 8f, ry + 34f)
            canvas.drawRoundRect(card, 6f, 6f, Paint().apply { color = surfaceTint })
            canvas.drawRoundRect(card, 6f, 6f, Paint().apply {
                color = borderColor
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            })
            canvas.drawCircle(x + 16f, ry + 17f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = forestColor })
            canvas.drawText("${idx + 1}", x + 16f, ry + 20f, numPaint)
            canvas.drawText(part.name.take(28), x + 31f, ry + 15f, namePaint)
            canvas.drawText("OEM: ${part.oemNumber}  ·  Qty ${part.qty}", x + 31f, ry + 27f, subPaint)
        }
    }

    private fun drawPartsTable(
        canvas: Canvas,
        startY: Float,
        parts: List<SheetPartRow>,
        currency: NumberFormat
    ): Float {
        val tableWidth = PAGE_WIDTH - MARGIN * 2
        val headerRect = RectF(MARGIN, startY, MARGIN + tableWidth, startY + 24f)
        canvas.drawRoundRect(headerRect, 6f, 6f, Paint().apply { color = forestColor })

        val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("#", MARGIN + 8f, startY + 15f, hPaint)
        canvas.drawText("OEM PART #", MARGIN + 26f, startY + 15f, hPaint)
        canvas.drawText("PART NAME", MARGIN + 128f, startY + 15f, hPaint)
        canvas.drawText("ALT #", MARGIN + 306f, startY + 15f, hPaint)
        canvas.drawText("QTY", MARGIN + 394f, startY + 15f, hPaint)
        canvas.drawText("EST.", MARGIN + 432f, startY + 15f, hPaint)
        canvas.drawText("SUPPLIER", MARGIN + 478f, startY + 15f, hPaint)

        var y = startY + 28f
        val rowText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 8.8f
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestColor
            textSize = 8.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subInkColor
            textSize = 7.6f
        }

        parts.take(16).forEachIndexed { idx, part ->
            if (y > 620f) return y
            val rowRect = RectF(MARGIN, y, MARGIN + tableWidth, y + 30f)
            if (idx % 2 == 0) {
                canvas.drawRect(rowRect, Paint().apply { color = surfaceTint })
            }
            canvas.drawLine(MARGIN, y + 30f, MARGIN + tableWidth, y + 30f, Paint().apply {
                color = borderColor
                strokeWidth = 0.7f
            })
            canvas.drawText("${idx + 1}", MARGIN + 8f, y + 18f, rowText)
            canvas.drawText(part.oemNumber.take(16), MARGIN + 26f, y + 18f, monoPaint)
            canvas.drawText(part.name.take(30), MARGIN + 128f, y + 14f, rowText)
            canvas.drawText("${part.partType}${if (part.notes.isNotBlank()) " · ${part.notes.take(22)}" else ""}", MARGIN + 128f, y + 24f, subPaint)
            canvas.drawText(part.altNumber.ifBlank { "—" }.take(13), MARGIN + 306f, y + 18f, subPaint)
            canvas.drawText("x${part.qty}", MARGIN + 394f, y + 18f, rowText)
            canvas.drawText(currency.format(part.unitCost), MARGIN + 432f, y + 18f, rowText)
            canvas.drawText(part.supplier.ifBlank { "—" }.take(12), MARGIN + 478f, y + 18f, subPaint)
            y += 30f
        }
        return y
    }

    private fun drawScheduleBox(canvas: Canvas, startY: Float, schedules: List<SheetScheduleRow>) {
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestColor
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("RECOMMENDED SERVICING SCHEDULE", MARGIN, startY + 12f, headerPaint)
        var y = startY + 20f
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val intPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldColor
            textSize = 9.2f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        schedules.take(6).forEach { sched ->
            if (y > 720f) return
            val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 24f)
            canvas.drawRoundRect(rect, 5f, 5f, Paint().apply { color = sageTint })
            canvas.drawText(sched.serviceName, MARGIN + 10f, y + 15.5f, namePaint)
            canvas.drawText("Every ${sched.intervalLabel}", PAGE_WIDTH - MARGIN - 10f, y + 15.5f, intPaint)
            y += 28f
        }
    }

    private fun drawPurchaseSummary(
        canvas: Canvas,
        startY: Float,
        purchases: List<PartPurchase>,
        currency: NumberFormat,
        dateFormat: SimpleDateFormat
    ): Float {
        canvas.drawText(
            "PARTS PURCHASE HISTORY (${purchases.size} RECENT)",
            MARGIN,
            startY + 10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = forestColor
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        var y = startY + 20f
        val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = inkColor; textSize = 9f }
        val sPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = subInkColor; textSize = 8f }
        val rPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestColor
            textSize = 9f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        purchases.forEach { p ->
            if (y > 420f) return y
            canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 28f), 5f, 5f, Paint().apply { color = surfaceTint })
            canvas.drawText("${dateFormat.format(Date(p.purchaseDate))} · ${p.partName.take(30)} (x${p.quantity})", MARGIN + 8f, y + 13f, tPaint)
            canvas.drawText("OEM: ${p.oemNumber} · ${p.supplier.ifBlank { "Local" }}${if (p.invoiceOrPoNumber.isNotBlank()) " · PO ${p.invoiceOrPoNumber}" else ""}", MARGIN + 8f, y + 23f, sPaint)
            canvas.drawText(currency.format(p.totalCost), PAGE_WIDTH - MARGIN - 8f, y + 17f, rPaint)
            y += 32f
        }
        return y
    }

    private fun drawServiceSummary(
        canvas: Canvas,
        startY: Float,
        logs: List<ServiceLog>,
        currency: NumberFormat,
        dateFormat: SimpleDateFormat
    ) {
        canvas.drawText(
            "PREVIOUS SERVICING LOG (${logs.size} RECENT)",
            MARGIN,
            startY + 10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = amberColor
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        var y = startY + 20f
        val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = inkColor; textSize = 9f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val sPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = subInkColor; textSize = 8f }
        val rPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 8.8f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.MONOSPACE
        }
        logs.forEach { log ->
            if (y > 720f) return
            canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 32f), 5f, 5f, Paint().apply { color = surfaceTint })
            canvas.drawText("${dateFormat.format(Date(log.serviceDate))} — ${log.serviceName.take(36)}", MARGIN + 8f, y + 13f, tPaint)
            canvas.drawText("Tech: ${log.technician.ifBlank { "Shop" }} · Parts: ${log.partsUsedSummary.ifBlank { "Routine" }.take(42)}", MARGIN + 8f, y + 25f, sPaint)
            canvas.drawText("${log.meterReading.toInt()} · ${currency.format(log.laborAndPartsCost)}", PAGE_WIDTH - MARGIN - 8f, y + 19f, rPaint)
            y += 36f
        }
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int, totalPages: Int) {
        canvas.drawLine(MARGIN, PAGE_HEIGHT - 36f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 36f, Paint().apply {
            color = borderColor
            strokeWidth = 0.8f
        })
        val fPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subInkColor
            textSize = 8f
        }
        canvas.drawText("Stored Offline on Device · TurfParts v1 (Sync-Ready Schema for v2)", MARGIN, PAGE_HEIGHT - 22f, fPaint)
        fPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Page $pageNumber of $totalPages", PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 22f, fPaint)
    }
}
