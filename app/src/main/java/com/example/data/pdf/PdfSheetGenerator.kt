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

    fun writeFullAssemblyBreakdownPdf(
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
        officialPortalUrl: String,
        confidenceNote: String,
        sections: List<com.example.data.ai.AssemblyBreakdownSection>,
        schedules: List<SheetScheduleRow> = emptyList()
    ) {
        val document = PdfDocument()
        val currency = NumberFormat.getCurrencyInstance(Locale.US)
        val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.US)
        val dateText = dateFormat.format(Date())

        // Flatten sections into paginated pages (~13 rows + header per page, cleanly separated by assembly)
        data class PageContent(val items: List<com.example.data.ai.AssemblyBreakdownSection>)
        val pages = mutableListOf<PageContent>()
        var currentSections = mutableListOf<com.example.data.ai.AssemblyBreakdownSection>()
        var estimatedHeight = 0f
        val maxBodyHeight = 590f

        sections.forEach { sec ->
            val secHeight = 46f + (sec.parts.size * 26f) + 18f
            if (currentSections.isNotEmpty() && estimatedHeight + secHeight > maxBodyHeight) {
                pages.add(PageContent(currentSections))
                currentSections = mutableListOf()
                estimatedHeight = 0f
            }
            if (sec.parts.size > 14) {
                sec.parts.chunked(12).forEachIndexed { idx, chunk ->
                    pages.add(
                        PageContent(
                            listOf(
                                sec.copy(
                                    sectionName = if (idx == 0) sec.sectionName else "${sec.sectionName} (cont.)",
                                    parts = chunk
                                )
                            )
                        )
                    )
                }
            } else {
                currentSections.add(sec)
                estimatedHeight += secHeight
            }
        }
        if (currentSections.isNotEmpty()) pages.add(PageContent(currentSections))
        val totalPages = 1 + pages.size.coerceAtLeast(1)

        // --- PAGE 1: Cover Sheet, Specs, Schematic, Official Portal & Assembly Index ---
        val cover = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val cc = cover.canvas
        drawHeaderBanner(cc, title, subtitle, categoryName, dateText)
        drawSpecStrip(cc, y = 114f, brand = brand, model = model, engine = engineSpec, oil = oilSpec, fuel = fuelSpec)

        val schematicParts = sections.flatMap { it.parts }.take(8).map {
            SheetPartRow(it.oemNumber, it.altNumber, it.partName, "Assembly", "", it.quantity, it.estimatedCostUsd, it.notes)
        }
        drawSchematicDiagram(
            canvas = cc,
            bounds = RectF(MARGIN, 178f, PAGE_WIDTH - MARGIN, 456f),
            categoryIconKey = categoryIconKey,
            brand = brand,
            model = model,
            parts = schematicParts
        )

        // Assembly index table
        var iy = 474f
        cc.drawText(
            "ASSEMBLY INDEX (${sections.size} SUBSYSTEMS · ${sections.sumOf { it.parts.size }} PARTS)",
            MARGIN,
            iy + 12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = forestColor
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        iy += 22f
        val colW = (PAGE_WIDTH - MARGIN * 2) / 2f
        sections.take(8).forEachIndexed { idx, sec ->
            val col = idx % 2
            val row = idx / 2
            val x = MARGIN + col * colW
            val ry = iy + row * 34f
            val card = RectF(x, ry, x + colW - 8f, ry + 28f)
            cc.drawRoundRect(card, 6f, 6f, Paint().apply { color = surfaceTint })
            cc.drawRoundRect(card, 6f, 6f, Paint().apply {
                color = borderColor
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            })
            cc.drawText(
                "${idx + 1}. ${sec.sectionName.take(26)}",
                x + 10f,
                ry + 17.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkColor
                    textSize = 9f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
            )
            cc.drawText(
                "${sec.parts.size} parts",
                x + colW - 18f,
                ry + 17.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = emeraldColor
                    textSize = 8f
                    textAlign = Paint.Align.RIGHT
                    typeface = Typeface.MONOSPACE
                }
            )
        }

        // Official Manufacturer Source & Transparency Note
        val noteTop = 640f
        val noteBox = RectF(MARGIN, noteTop, PAGE_WIDTH - MARGIN, 738f)
        cc.drawRoundRect(noteBox, 8f, 8f, Paint().apply { color = sageTint })
        cc.drawRoundRect(noteBox, 8f, 8f, Paint().apply {
            color = forestColor
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        })
        cc.drawText(
            "OFFLINE BREAKDOWN & OFFICIAL MANUFACTURER PORTAL",
            MARGIN + 12f,
            noteTop + 18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = forestColor
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        val portalText = officialPortalUrl.ifBlank { "Check manufacturer dealer lookup portal" }
        cc.drawText(
            "Portal: ${portalText.take(78)}",
            MARGIN + 12f,
            noteTop + 34f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkColor
                textSize = 8.5f
                typeface = Typeface.MONOSPACE
            }
        )
        val cleanNote = confidenceNote.ifBlank {
            "Generated offline reference because the manufacturer website did not expose a direct public PDF."
        }
        val wrappedLines = wrapText(cleanNote, 84)
        var ny = noteTop + 52f
        wrappedLines.take(3).forEach { line ->
            cc.drawText(
                line,
                MARGIN + 12f,
                ny,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = subInkColor
                    textSize = 8.2f
                }
            )
            ny += 13f
        }

        drawFooter(cc, pageNumber = 1, totalPages = totalPages)
        document.finishPage(cover)

        // --- PAGES 2..N: Multi-Section Assembly Parts Tables ---
        pages.forEachIndexed { pageIdx, pageContent ->
            val pageNum = pageIdx + 2
            val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            val c = page.canvas
            drawHeaderBanner(
                c,
                "$brand $model — Assemblies",
                "Subsystem Parts Breakdown · Sheet ${pageIdx + 1} of ${pages.size}",
                categoryName,
                dateText
            )
            var y = 116f
            pageContent.items.forEach { section ->
                y = drawAssemblySectionTable(c, y, section, currency)
                y += 18f
            }
            if (pageIdx == pages.lastIndex && schedules.isNotEmpty() && y < 650f) {
                drawScheduleBox(c, startY = y, schedules = schedules)
            }
            drawFooter(c, pageNumber = pageNum, totalPages = totalPages)
            document.finishPage(page)
        }

        if (pages.isEmpty()) {
            val emptyPage = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 2).create())
            drawHeaderBanner(emptyPage.canvas, "$brand $model — Assemblies", "No assembly items returned", categoryName, dateText)
            drawFooter(emptyPage.canvas, 2, 2)
            document.finishPage(emptyPage)
        }

        FileOutputStream(outputFile).use { out ->
            document.writeTo(out)
        }
        document.close()
    }

    private fun drawAssemblySectionTable(
        canvas: Canvas,
        startY: Float,
        section: com.example.data.ai.AssemblyBreakdownSection,
        currency: NumberFormat
    ): Float {
        val tableWidth = PAGE_WIDTH - MARGIN * 2
        val header = RectF(MARGIN, startY, MARGIN + tableWidth, startY + 24f)
        canvas.drawRoundRect(header, 6f, 6f, Paint().apply { color = forestColor })
        canvas.drawText(
            section.sectionName.uppercase(Locale.US).take(46),
            MARGIN + 10f,
            startY + 15.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 9.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        canvas.drawText(
            "${section.parts.size} ITEMS",
            MARGIN + tableWidth - 10f,
            startY + 15.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = sageTint
                textSize = 7.8f
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.MONOSPACE
            }
        )

        var y = startY + 26f
        if (section.description.isNotBlank()) {
            canvas.drawText(
                section.description.take(94),
                MARGIN + 6f,
                y + 11f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = subInkColor
                    textSize = 7.8f
                }
            )
            y += 16f
        }

        val colHeader = RectF(MARGIN, y, MARGIN + tableWidth, y + 17f)
        canvas.drawRect(colHeader, Paint().apply { color = sageTint })
        val chPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestColor
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("#", MARGIN + 6f, y + 11.5f, chPaint)
        canvas.drawText("OEM #", MARGIN + 24f, y + 11.5f, chPaint)
        canvas.drawText("PART NAME & NOTES", MARGIN + 122f, y + 11.5f, chPaint)
        canvas.drawText("ALT #", MARGIN + 344f, y + 11.5f, chPaint)
        canvas.drawText("QTY", MARGIN + 432f, y + 11.5f, chPaint)
        canvas.drawText("EST. USD", MARGIN + 474f, y + 11.5f, chPaint)
        y += 17f

        val rowText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = inkColor; textSize = 8.4f }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestColor
            textSize = 8.1f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = subInkColor; textSize = 7.2f }

        section.parts.forEachIndexed { idx, part ->
            val rect = RectF(MARGIN, y, MARGIN + tableWidth, y + 26f)
            if (idx % 2 == 0) {
                canvas.drawRect(rect, Paint().apply { color = surfaceTint })
            }
            canvas.drawLine(MARGIN, y + 26f, MARGIN + tableWidth, y + 26f, Paint().apply {
                color = borderColor
                strokeWidth = 0.6f
            })
            canvas.drawText("${part.calloutNumber}", MARGIN + 6f, y + 16f, rowText)
            canvas.drawText(part.oemNumber.take(16), MARGIN + 24f, y + 16f, monoPaint)
            canvas.drawText(part.partName.take(36), MARGIN + 122f, y + 11.5f, rowText)
            if (part.notes.isNotBlank()) {
                canvas.drawText(part.notes.take(46), MARGIN + 122f, y + 21.5f, subPaint)
            }
            canvas.drawText(part.altNumber.ifBlank { "—" }.take(15), MARGIN + 344f, y + 16f, subPaint)
            canvas.drawText("x${part.quantity}", MARGIN + 432f, y + 16f, rowText)
            canvas.drawText(if (part.estimatedCostUsd > 0.0) currency.format(part.estimatedCostUsd) else "—", MARGIN + 474f, y + 16f, rowText)
            y += 26f
        }
        return y
    }

    private fun wrapText(text: String, maxCharsPerLine: Int): List<String> {
        val words = text.trim().split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        words.forEach { w ->
            if (current.isEmpty()) {
                current.append(w)
            } else if (current.length + 1 + w.length <= maxCharsPerLine) {
                current.append(' ').append(w)
            } else {
                lines.add(current.toString())
                current = StringBuilder(w)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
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
                val bed = RectF(cx - 122f, cy - 46f, cx + 6f, cy + 28f)
                val cab = RectF(cx + 10f, cy - 72f, cx + 82f, cy + 28f)
                val hood = RectF(cx + 80f, cy - 30f, cx + 124f, cy + 28f)
                canvas.drawRoundRect(bed, 6f, 6f, fillPaint)
                canvas.drawRoundRect(bed, 6f, 6f, linePaint)
                canvas.drawRoundRect(cab, 8f, 8f, fillPaint)
                canvas.drawRoundRect(cab, 8f, 8f, linePaint)
                canvas.drawRoundRect(hood, 6f, 6f, fillPaint)
                canvas.drawRoundRect(hood, 6f, 6f, linePaint)
                canvas.drawRect(RectF(cx + 22f, cy - 60f, cx + 70f, cy - 28f), Paint().apply { color = Color.WHITE })
                canvas.drawRect(RectF(cx + 22f, cy - 60f, cx + 70f, cy - 28f), linePaint)
                canvas.drawCircle(cx - 72f, cy + 32f, 26f, Paint().apply { color = Color.WHITE })
                canvas.drawCircle(cx - 72f, cy + 32f, 26f, linePaint)
                canvas.drawCircle(cx + 72f, cy + 32f, 26f, Paint().apply { color = Color.WHITE })
                canvas.drawCircle(cx + 72f, cy + 32f, 26f, linePaint)
                canvas.drawCircle(cx - 72f, cy + 32f, 11f, linePaint)
                canvas.drawCircle(cx + 72f, cy + 32f, 11f, linePaint)
            }
            "blower" -> {
                val housing = RectF(cx - 90f, cy - 52f, cx + 10f, cy + 52f)
                canvas.drawRoundRect(housing, 44f, 44f, fillPaint)
                canvas.drawRoundRect(housing, 44f, 44f, linePaint)
                val tube = RectF(cx + 4f, cy + 8f, cx + 148f, cy + 34f)
                canvas.drawRoundRect(tube, 8f, 8f, fillPaint)
                canvas.drawRoundRect(tube, 8f, 8f, linePaint)
                canvas.drawCircle(cx - 40f, cy, 28f, Paint().apply { color = Color.WHITE })
                canvas.drawCircle(cx - 40f, cy, 28f, linePaint)
                canvas.drawLine(cx - 40f, cy - 20f, cx - 40f, cy + 20f, dashPaint)
                canvas.drawLine(cx - 60f, cy, cx - 20f, cy, dashPaint)
            }
            "hedge" -> {
                val motor = RectF(cx - 110f, cy - 36f, cx - 26f, cy + 36f)
                canvas.drawRoundRect(motor, 12f, 12f, fillPaint)
                canvas.drawRoundRect(motor, 12f, 12f, linePaint)
                val bladeBar = RectF(cx - 26f, cy - 12f, cx + 148f, cy + 12f)
                canvas.drawRect(bladeBar, fillPaint)
                canvas.drawRect(bladeBar, linePaint)
                var tx = cx - 10f
                while (tx < cx + 140f) {
                    canvas.drawRect(RectF(tx, cy - 22f, tx + 10f, cy - 12f), linePaint)
                    canvas.drawRect(RectF(tx, cy + 12f, tx + 10f, cy + 22f), linePaint)
                    tx += 20f
                }
            }
            "trimmer" -> {
                val engine = RectF(cx - 134f, cy - 72f, cx - 70f, cy - 24f)
                canvas.drawRoundRect(engine, 10f, 10f, fillPaint)
                canvas.drawRoundRect(engine, 10f, 10f, linePaint)
                canvas.drawLine(cx - 72f, cy - 42f, cx + 88f, cy + 44f, Paint(linePaint).apply { strokeWidth = 8f })
                val head = RectF(cx + 68f, cy + 34f, cx + 122f, cy + 62f)
                canvas.drawRoundRect(head, 12f, 12f, fillPaint)
                canvas.drawRoundRect(head, 12f, 12f, linePaint)
                canvas.drawLine(cx + 32f, cy + 50f, cx + 152f, cy + 50f, dashPaint)
            }
            "chainsaw" -> {
                val powerhead = RectF(cx - 116f, cy - 38f, cx - 22f, cy + 38f)
                canvas.drawRoundRect(powerhead, 14f, 14f, fillPaint)
                canvas.drawRoundRect(powerhead, 14f, 14f, linePaint)
                val bar = RectF(cx - 22f, cy - 20f, cx + 146f, cy + 20f)
                canvas.drawRoundRect(bar, 20f, 20f, fillPaint)
                canvas.drawRoundRect(bar, 20f, 20f, linePaint)
                canvas.drawLine(cx - 22f, cy, cx + 124f, cy, dashPaint)
            }
            else -> {
                // Zero-turn mower top-down deck schematic (with front swivel casters + rear drive tires + ROPS bar)
                val deck = RectF(cx - 98f, cy - 68f, cx + 98f, cy + 16f)
                canvas.drawRoundRect(deck, 16f, 16f, fillPaint)
                canvas.drawRoundRect(deck, 16f, 16f, linePaint)
                listOf(cx - 56f, cx, cx + 56f).forEach { bx ->
                    canvas.drawCircle(bx, cy - 26f, 23f, Paint().apply { color = Color.WHITE })
                    canvas.drawCircle(bx, cy - 26f, 23f, dashPaint)
                    canvas.drawLine(bx - 18f, cy - 34f, bx + 18f, cy - 18f, linePaint)
                    canvas.drawCircle(bx, cy - 26f, 4.5f, Paint().apply { color = forestColor })
                }
                // Front swivel caster wheels
                canvas.drawRoundRect(RectF(cx - 76f, cy - 96f, cx - 54f, cy - 72f), 5f, 5f, fillPaint)
                canvas.drawRoundRect(RectF(cx - 76f, cy - 96f, cx - 54f, cy - 72f), 5f, 5f, linePaint)
                canvas.drawRoundRect(RectF(cx + 54f, cy - 96f, cx + 76f, cy - 72f), 5f, 5f, fillPaint)
                canvas.drawRoundRect(RectF(cx + 54f, cy - 96f, cx + 76f, cy - 72f), 5f, 5f, linePaint)
                // Operator frame + rear engine bay
                canvas.drawRoundRect(RectF(cx - 54f, cy + 20f, cx + 54f, cy + 84f), 10f, 10f, fillPaint)
                canvas.drawRoundRect(RectF(cx - 54f, cy + 20f, cx + 54f, cy + 84f), 10f, 10f, linePaint)
                // Rear turf drive tires
                canvas.drawRoundRect(RectF(cx - 94f, cy + 24f, cx - 60f, cy + 82f), 8f, 8f, fillPaint)
                canvas.drawRoundRect(RectF(cx - 94f, cy + 24f, cx - 60f, cy + 82f), 8f, 8f, linePaint)
                canvas.drawRoundRect(RectF(cx + 60f, cy + 24f, cx + 94f, cy + 82f), 8f, 8f, fillPaint)
                canvas.drawRoundRect(RectF(cx + 60f, cy + 24f, cx + 94f, cy + 82f), 8f, 8f, linePaint)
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
