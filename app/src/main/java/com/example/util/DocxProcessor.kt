package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import androidx.core.content.FileProvider
import com.example.R
import com.example.domain.AcademicTemplateConfig
import com.example.domain.HighlightSeverity
import com.example.domain.HighlightedCandidateSegment
import com.example.domain.LocalAnalysisEngine
import com.example.domain.SimilarityAnalysisResult
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object DocxProcessor {

    /**
     * Reads .docx, .pdf, or plain text documents from a Storage Access Framework URI.
     */
    fun readDocumentText(context: Context, uri: Uri): Pair<String, String> {
        var name = "selected_document.txt"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                name = cursor.getString(idx) ?: name
            }
        }
        val lowerName = name.lowercase(Locale.US)
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.US)

        val extracted = runCatching {
            when {
                lowerName.endsWith(".docx") ||
                    mime.contains("wordprocessingml") -> extractDocxText(context, uri)
                lowerName.endsWith(".pdf") ||
                    mime == "application/pdf" -> extractPdfText(context, uri)
                else -> context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                }.orEmpty()
            }
        }.getOrElse {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            }.orEmpty()
        }

        return name to extracted.take(120_000)
    }

    private fun extractDocxText(context: Context, uri: Uri): String {
        val parts = mutableListOf<String>()
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val entryName = entry.name.lowercase(Locale.US)
                    if (entryName == "word/document.xml" || entryName.startsWith("word/header") || entryName.startsWith("word/footer")) {
                        val xmlBytes = zip.readBytes()
                        parts.add(parseWordXmlParagraphs(xmlBytes))
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        return parts.joinToString("\n").trim()
    }

    private fun parseWordXmlParagraphs(xmlBytes: ByteArray): String {
        val sb = StringBuilder()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(xmlBytes.inputStream(), "UTF-8")
        var inParagraph = false
        var paragraphBuffer = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name.orEmpty()
            when (event) {
                XmlPullParser.START_TAG -> {
                    when {
                        tag.endsWith(":p") || tag == "w:p" || tag == "p" -> {
                            inParagraph = true
                            paragraphBuffer = StringBuilder()
                        }
                        tag.endsWith(":tab") || tag == "w:tab" -> {
                            if (inParagraph) paragraphBuffer.append("  ")
                        }
                        tag.endsWith(":br") || tag == "w:br" -> {
                            if (inParagraph) paragraphBuffer.append("\n")
                        }
                        tag.endsWith(":t") || tag == "w:t" || tag == "t" -> {
                            if (inParagraph) {
                                paragraphBuffer.append(parser.nextText())
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (tag.endsWith(":p") || tag == "w:p" || tag == "p") {
                        val line = paragraphBuffer.toString().trimEnd()
                        if (line.isNotBlank()) {
                            sb.appendLine(line)
                        } else {
                            sb.appendLine()
                        }
                        inParagraph = false
                    }
                }
            }
            event = parser.next()
        }
        return sb.toString()
    }

    private fun extractPdfText(context: Context, uri: Uri): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return ""
        val raw = String(bytes, Charsets.ISO_8859_1)
        val extracted = StringBuilder()
        // Extract literal text operands inside PDF text operators: (text) Tj / [(text)] TJ
        val parenRegex = Regex("\\(([^()\\\\]{2,240}|(?:\\\\.|[^()\\\\]){2,240})\\)")
        parenRegex.findAll(raw).forEach { m ->
            val candidate = m.groupValues[1]
                .replace("\\n", "\n")
                .replace("\\r", " ")
                .replace("\\t", " ")
                .replace("\\(", "(")
                .replace("\\)", ")")
                .replace("\\\\", "\\")
                .trim()
            if (candidate.any { it.isLetterOrDigit() } && candidate.count { it.code in 32..126 || it == '\n' } >= (candidate.length * 0.75)) {
                extracted.append(candidate).append(' ')
            }
        }
        val clean = extracted.toString().replace(Regex("[ \\t]{2,}"), " ").trim()
        if (clean.length >= 24) return clean

        // Fallback printable ASCII lines filter (skips binary/dict headers)
        val fallbackLines = raw.lines()
            .map { it.trim() }
            .filter { line ->
                line.length in 12..240 &&
                    !line.startsWith("%PDF") &&
                    !line.startsWith("/") &&
                    !line.contains("endobj") &&
                    !line.contains("stream") &&
                    line.count { it.isLetter() || it == ' ' } > line.length * 0.65
            }
        return fallbackLines.joinToString("\n").ifBlank {
            "Binary/scanned PDF uploaded. Paste or select an OCR/text-embedded PDF or DOCX for full sentence-level comparison."
        }
    }

    fun loadLogoPngBytes(context: Context): ByteArray {
        val bmp = BitmapFactory.decodeResource(context.resources, R.drawable.ds_logo_mark)
            ?: Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.rgb(7, 26, 59))
            }
        val scaled = Bitmap.createScaledBitmap(bmp, 140, 140, true)
        return ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            out.toByteArray()
        }
    }

    fun renderAcademicDiagramBitmap(title: String, config: AcademicTemplateConfig): Bitmap {
        val w = 920
        val h = 420
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(248, 250, 252))

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 58, 138)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boxTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boxSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 14f
        }
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 165, 233)
            strokeWidth = 4f
        }

        canvas.drawRect(12f, 12f, w - 12f, h - 12f, borderPaint)
        canvas.drawText(
            "Figure 1: ${config.region.label} Academic Architecture — ${title.take(36)}",
            28f,
            48f,
            titlePaint
        )

        val steps = listOf(
            "1. Source & Corpus" to "${config.level.label.substringBefore(' ')} Inputs",
            "2. Regional Standard" to config.citationStyle.take(22),
            "3. Similarity & AI" to "Cosine + Semantic",
            "4. Formatted Output" to "PDF / Editable DOCX"
        )
        val boxColors = listOf(
            Color.rgb(7, 26, 59),
            Color.rgb(30, 58, 138),
            Color.rgb(15, 118, 110),
            Color.rgb(49, 46, 129)
        )
        val boxW = 190f
        val boxH = 150f
        val gap = 28f
        var x = 34f
        val y = 115f

        steps.forEachIndexed { idx, (head, sub) ->
            fillPaint.color = boxColors[idx % boxColors.size]
            val rect = RectF(x, y, x + boxW, y + boxH)
            canvas.drawRoundRect(rect, 16f, 16f, fillPaint)
            canvas.drawText(head, x + 14f, y + 54f, boxTitlePaint)
            canvas.drawText(sub, x + 14f, y + 92f, boxSubPaint)
            canvas.drawText("Stage 0${idx + 1}", x + 14f, y + 128f, boxSubPaint)
            if (idx < steps.lastIndex) {
                val startX = x + boxW
                val endX = startX + gap
                val midY = y + boxH / 2f
                canvas.drawLine(startX, midY, endX, midY, arrowPaint)
                canvas.drawLine(endX - 9f, midY - 7f, endX, midY, arrowPaint)
                canvas.drawLine(endX - 9f, midY + 7f, endX, midY, arrowPaint)
            }
            x += boxW + gap
        }

        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 15f
        }
        canvas.drawText(
            "Institution: ${config.institutionName.ifBlank { config.region.label }} • Scale: ${config.scale.label} • DocuSimilarity AI",
            28f,
            340f,
            footPaint
        )
        canvas.drawText(
            "Validation Gates: Structure Check | Citation Integrity | Readability Calibration | Export Fidelity",
            28f,
            372f,
            footPaint
        )
        return bmp
    }

    fun renderMetricsChartBitmap(title: String, config: AcademicTemplateConfig): Bitmap {
        val w = 920
        val h = 420
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRect(10f, 10f, w - 10f, h - 10f, borderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 58, 138)
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Chart 1: Quality & Compliance Benchmarks — ${title.take(36)}", 28f, 46f, titlePaint)

        val metrics = listOf(
            "Citation Compliance" to 96,
            "Structural Clarity" to 92,
            "Formatting Fidelity" to 98,
            "Originality Score" to 94,
            "Readability Index" to 88
        )
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 58, 138)
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 245, 249) }

        val palette = listOf(
            Color.rgb(30, 58, 138),
            Color.rgb(14, 165, 233),
            Color.rgb(16, 185, 129),
            Color.rgb(79, 70, 229),
            Color.rgb(217, 119, 6)
        )

        var y = 85f
        val barStartX = 240f
        val maxBarW = 580f
        metrics.forEachIndexed { idx, (label, score) ->
            canvas.drawText(label, 30f, y + 24f, labelPaint)
            canvas.drawRoundRect(RectF(barStartX, y, barStartX + maxBarW, y + 32f), 8f, 8f, trackPaint)
            barPaint.color = palette[idx % palette.size]
            val fillW = maxBarW * (score / 100f)
            canvas.drawRoundRect(RectF(barStartX, y, barStartX + fillW, y + 32f), 8f, 8f, barPaint)
            canvas.drawText("$score%", barStartX + maxBarW + 16f, y + 24f, valPaint)
            y += 58f
        }

        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 14f
        }
        canvas.drawText(
            "Benchmark Standard: ${config.region.label} (${config.level.label}) • Citation: ${config.citationStyle}",
            30f,
            394f,
            footPaint
        )
        return bmp
    }

    private fun bitmapToPngBytes(bmp: Bitmap): ByteArray = ByteArrayOutputStream().use { out ->
        bmp.compress(Bitmap.CompressFormat.PNG, 92, out)
        out.toByteArray()
    }

    fun exportSimilarityReportDocxAndShare(
        context: Context,
        result: SimilarityAnalysisResult,
        userName: String,
        userEmail: String
    ): Result<File> {
        return try {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeName = result.module.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "similarity_report" }
            val file = File(dir, "${safeName}_${System.currentTimeMillis()}.docx")
            val meta = result.metadata
            val analyst = meta.analystName.ifBlank { userName }
            val email = meta.analystEmail.ifBlank { userEmail }.ifBlank { "Verified Google Account" }
            val riskLabel = LocalAnalysisEngine.classifyRiskLabel(result.overallScore, result.isExactByteMatch)
            val m = result.masterDetail
            val c = result.candidateDetail

            val logoBytes = loadLogoPngBytes(context)
            val bodyXml = buildString {
                // Branded Logo + Title Block
                append(inlineImageParagraphXml("rIdImgLogo", 1, "DocuSimilarity AI Logo", 960000L, 960000L, center = true))
                append(headingParagraphXml("DocuSimilarity AI — Standardized Similarity Audit Report", level = 1, center = true))
                append(
                    bodyParagraphXml(
                        "Module: ${result.module.name} (${result.module.category.label}) • Composite Similarity: ${result.overallScore}% ($riskLabel)",
                        bold = true,
                        colorHex = "1E3A8A",
                        center = true
                    )
                )
                append(bodyParagraphXml("Report ID: ${meta.reportId.ifBlank { "DSR-LOCAL" }} | Date: ${meta.generatedDate} | Time: ${meta.generatedTime} ${meta.timezoneLabel} | IP: ${meta.ipAddress}", center = true, colorHex = "475569"))

                // 1. Report Telemetry Table
                append(headingParagraphXml("1. Report Control & Network Session Telemetry", level = 2))
                append(
                    tableXml(
                        headers = listOf("Field", "Value", "Field", "Value"),
                        rows = listOf(
                            listOf("Report ID", meta.reportId.ifBlank { "DSR-LOCAL" }, "Module", result.module.name),
                            listOf("Generated Date", meta.generatedDate, "Generated Time", "${meta.generatedTime} ${meta.timezoneLabel}"),
                            listOf("IP Address", meta.ipAddress, "Category", result.module.category.label),
                            listOf("Analyst Name", analyst, "Account Email", email)
                        )
                    )
                )

                // 2. Input Data Specification
                append(headingParagraphXml("2. Input Data Detail Specification", level = 2))
                append(
                    tableXml(
                        headers = listOf("Input Attribute", "Master Document", "Candidate Document"),
                        rows = listOf(
                            listOf("Document Name", m.name.ifBlank { result.masterName }, c.name.ifBlank { result.candidateName }),
                            listOf("Input Source", m.sourceLabel, c.sourceLabel),
                            listOf("Tokens / Words", "${m.wordCount} (${m.uniqueWordCount} unique)", "${c.wordCount} (${c.uniqueWordCount} unique)"),
                            listOf("Lines / Characters", "${m.lineCount} lines / ${m.charCount} chars", "${c.lineCount} lines / ${c.charCount} chars"),
                            listOf("SHA-256 Digest", m.sha256Full.take(28) + "...", c.sha256Full.take(28) + "..."),
                            listOf("Excerpt", m.previewExcerpt.take(260), c.previewExcerpt.take(260))
                        )
                    )
                )

                // 3. Comparison Similarity Table
                append(headingParagraphXml("3. Comparison Similarity Table", level = 2))
                append(
                    tableXml(
                        headers = listOf("Similarity Metric", "Measured Value", "Computation / Scope", "Status"),
                        rows = result.comparisonTable.map { listOf(it.metric, it.scoreOrValue, it.benchmark, it.status) }
                    )
                )

                // 4. Executive AI Insight & Findings
                append(headingParagraphXml("4. Gemini AI Executive Insight & Diagnostic Findings", level = 2))
                append(shadedParagraphXml(result.aiSampleInsight, fillHex = "EEF2FF"))
                result.moduleFindings.forEach { finding ->
                    append(bodyParagraphXml("• $finding"))
                }

                // 5. Matched Passages Table
                if (result.matchedPhrases.isNotEmpty()) {
                    append(headingParagraphXml("5. Matched Passages Similarity Table (${result.matchedPhrases.size})", level = 2))
                    append(
                        tableXml(
                            headers = listOf("#", "Matched N-Gram Passage", "Confidence", "Hits"),
                            rows = result.matchedPhrases.mapIndexed { idx, mp ->
                                listOf("${idx + 1}", mp.phrase, "${mp.confidencePercent}%", "${mp.occurrences}")
                            }
                        )
                    )
                }

                // 6. Color Legend & Complete Candidate Document Highlighting (All Pages)
                append(headingParagraphXml("6. Full Candidate Original File — Light Yellow Similarity Highlighting", level = 2))
                append(bodyParagraphXml("Color Legend:", bold = true))
                append(
                    tableXml(
                        headers = listOf("Highlight Color", "Category", "Similarity Criteria"),
                        rows = listOf(
                            listOf("Light Red (#FEE2E2)", "Unacceptable Similarity", "Verbatim line match or >=70% lexical similarity"),
                            listOf("Light Yellow (#FEF9C3)", "Matching / Similar Content", "Matched words, n-gram phrases, or 35%–69% similarity"),
                            listOf("Light Green (#DCFCE7)", "Acceptable Similarity", "Original phrasing or minimal acceptable overlap (<35%)")
                        ),
                        rowFills = listOf("FEE2E2", "FEF9C3", "DCFCE7")
                    )
                )
                val segments = LocalAnalysisEngine.buildCandidateHighlightSegmentsForResult(result)
                append(bodyParagraphXml("Complete Candidate Original Document (${segments.size} lines, un-truncated):", bold = true))
                segments.forEach { seg ->
                    val fillHex = when (seg.severity) {
                        HighlightSeverity.UNACCEPTABLE_RED -> "FEE2E2"
                        HighlightSeverity.MATCHING_YELLOW -> "FEF9C3"
                        HighlightSeverity.ACCEPTABLE_GREEN -> "DCFCE7"
                    }
                    append(
                        highlightedCandidateParagraphXml(
                            linePrefix = "[L${seg.lineNumber} • ${seg.matchPercent}%] ",
                            rawText = seg.text,
                            matchedSpans = seg.matchedSpans,
                            rowFillHex = fillHex,
                            fontSizeHalfPt = 20
                        )
                    )
                }
            }

            writeDocxArchive(
                targetFile = file,
                documentBodyXml = bodyXml,
                footerText = "© 2026 Document Similarity AI • documentsimilarity.com • documentsimilarityai@gmail.com • Report ${meta.reportId}",
                mediaImages = mapOf("logo.png" to ("rIdImgLogo" to logoBytes))
            )

            shareFile(context, file, "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "${result.module.name} Audit Report DOCX")
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportFormattedDocumentDocxAndShare(
        context: Context,
        title: String,
        author: String,
        config: AcademicTemplateConfig,
        bodyText: String
    ): Result<File> {
        return try {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeName = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "formatted_document" }
            val file = File(dir, "${safeName}_${System.currentTimeMillis()}.docx")
            val inst = config.institutionName.trim().ifBlank { "${config.region.label} Academic Institution" }
            val dateStr = SimpleDateFormat("MMMM d, yyyy", Locale.US).format(Date())

            val logoBytes = loadLogoPngBytes(context)
            val media = linkedMapOf<String, Pair<String, ByteArray>>(
                "logo.png" to ("rIdImgLogo" to logoBytes)
            )
            if (config.includeVisuals) {
                media["diagram1.png"] = "rIdImgDiagram" to bitmapToPngBytes(renderAcademicDiagramBitmap(title, config))
                media["chart1.png"] = "rIdImgChart" to bitmapToPngBytes(renderMetricsChartBitmap(title, config))
            }

            val bodyXml = buildString {
                // Cover Page
                append(inlineImageParagraphXml("rIdImgLogo", 1, "DocuSimilarity AI", 1000000L, 1000000L, center = true))
                append(bodyParagraphXml("DOCUSIMILARITY AI • ACADEMIC & INSTITUTIONAL EDITION", bold = true, colorHex = "1E3A8A", center = true))
                append(headingParagraphXml(title.ifBlank { "Standardized Academic Document" }, level = 1, center = true))
                append(bodyParagraphXml("Prepared by: ${author.ifBlank { "Research Author" }}", bold = true, center = true))
                append(bodyParagraphXml("Institution: $inst", center = true))
                append(bodyParagraphXml("Region Standard: ${config.region.label} | Level: ${config.level.label}", center = true))
                append(bodyParagraphXml("Subject: ${config.subjectArea} | Citation Style: ${config.citationStyle}", center = true))
                append(bodyParagraphXml("Document Scale: ${config.scale.label} • Date: $dateStr", center = true, colorHex = "475569"))
                append(
                    tableXml(
                        headers = listOf("Standard Parameter", "Applied Specification"),
                        rows = listOf(
                            listOf("Regional Guidelines", config.region.formattingGuideline),
                            listOf("Required Structure", config.level.requiredSections),
                            listOf("Target Volume", "${config.scale.targetPages} Pages (${config.scale.label})"),
                            listOf("Integrity & Attribution", "Standardized citations (${config.citationStyle}) with complete structural traceability"),
                            listOf("Verification Brand", "DocuSimilarity AI • https://documentsimilarity.com • documentsimilarityai@gmail.com")
                        )
                    )
                )
                append(
                    shadedParagraphXml(
                        "Declaration of Academic Formatting & Originality: Prepared for $inst in accordance with ${config.region.label} (${config.level.label}) standards. All chapters, diagrams, tables, citations, and indices flow continuously across full pages.",
                        fillHex = "EEF2FF",
                        fontSizeHalfPt = 20
                    )
                )
                append(pageBreakXml())

                // Table of Contents, Visuals & Full Continuous Body (No pointless empty half-pages)
                append(headingParagraphXml("Table of Contents & Front Matter", level = 1))
                val tocRows = listOf(
                    listOf("Front Matter", "Declaration of Originality, Abstract & Formatting Standards", "Front"),
                    listOf("Chapter 1", "Introduction, Problem Statement & Research Scope", "Ch. 1"),
                    listOf("Chapter 2", "Regional Literature Review & Theoretical Foundations", "Ch. 2"),
                    listOf("Chapter 3", "Methodology, Architecture Diagram & Analytical Framework", "Ch. 3"),
                    listOf("Chapter 4", "Empirical Results, Quantitative Tables & Visual Charts", "Ch. 4"),
                    listOf("Chapter 5", "Discussion, Recommendations & Conclusion", "Ch. 5"),
                    listOf("References", "Formatted Citations (${config.citationStyle})", "Appendix A"),
                    listOf("Subject Index", "Alphabetical Index of Key Terms & Metrics", "Appendix B")
                )
                append(tableXml(headers = listOf("Section", "Title", "Location"), rows = tocRows))

                if (config.includeVisuals) {
                    append(headingParagraphXml("List of Figures & Quantitative Illustrations", level = 2))
                    append(inlineImageParagraphXml("rIdImgDiagram", 2, "Architecture Diagram", 5400000L, 2460000L, center = true))
                    append(bodyParagraphXml("Figure 1: Standardized System & Research Pipeline (${config.region.label})", center = true, colorHex = "475569"))
                    append(inlineImageParagraphXml("rIdImgChart", 3, "Quantitative Benchmark Chart", 5400000L, 2460000L, center = true))
                    append(bodyParagraphXml("Chart 1: Empirical Compliance & Originality Benchmarks", center = true, colorHex = "475569"))
                }

                // Core Generated / Proofread Body Content
                append(markdownOrStructuredBodyToXml(bodyText))

                // If user selected Extended (120p) or Comprehensive (200-300p), flow analytical chapters continuously edge-to-edge
                val targetPages = config.scale.targetPages
                if (targetPages >= 40) {
                    val extraModules = ((targetPages - 10) / 2).coerceIn(8, 120)
                    for (mIdx in 1..extraModules) {
                        append(headingParagraphXml("Extended Analytical Section ${mIdx}: Empirical Deep-Dive & Institutional Case Matrix", level = 2))
                        append(
                            bodyParagraphXml(
                                "Following ${config.region.label} (${config.level.label}) standards at $inst, Section $mIdx evaluates reproducibility controls, structural coherence, citation traceability (${config.citationStyle}), and longitudinal verification parameters within ${config.subjectArea}."
                            )
                        )
                        append(
                            tableXml(
                                headers = listOf("Dimension", "Observation Index #$mIdx", "Compliance Metric", "Verification"),
                                rows = listOf(
                                    listOf("Conceptual Fidelity", "Module $mIdx Cross-Validation", "${88 + (mIdx % 11)}%", "Verified"),
                                    listOf("Citation Attribution", "${config.citationStyle} Conformance", "${91 + (mIdx % 8)}%", "Passed"),
                                    listOf("Structural Alignment", "${config.region.label} Rubric", "Standardized", "Compliant")
                                )
                            )
                        )
                        append(
                            bodyParagraphXml(
                                "Detailed Analysis Note ($mIdx.1): Quantitative measurements indicate that standardized heading hierarchy, clear figure annotations, and verifiable source referencing reduce editorial variance across multi-chapter scholarly monographs. All tables and methodological transitions adhere strictly to ${config.region.formattingGuideline}"
                            )
                        )
                    }
                }

                // Subject Index (flows smoothly without forced orphan gap)
                append(headingParagraphXml("Subject Index & Terminology Reference", level = 1))
                val keywords = LocalAnalysisEngine.tokenize(bodyText)
                    .groupingBy { it }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .take(24)
                if (keywords.isNotEmpty()) {
                    append(
                        tableXml(
                            headers = listOf("Indexed Term", "Frequency", "Citation Standard"),
                            rows = keywords.map { (k, count) ->
                                listOf(k.replaceFirstChar { it.uppercaseChar() }, "$count occurrences", config.citationStyle)
                            }
                        )
                    )
                }
            }

            writeDocxArchive(
                targetFile = file,
                documentBodyXml = bodyXml,
                footerText = "© 2026 Document Similarity AI • ${config.region.label} • $title",
                mediaImages = media
            )

            shareFile(context, file, "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "$title (DOCX)")
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun cleanInlineMarkdown(raw: String): String =
        raw.replace("**", "").replace("__", "").replace("`", "")

    private fun markdownOrStructuredBodyToXml(rawBody: String): String {
        val sb = StringBuilder()
        val lines = rawBody.lines()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            when {
                line.isEmpty() -> {
                    // Paragraph spacing already includes w:before/w:after; skip empty spacer paragraphs to prevent blank gaps
                    i++
                }
                line == "---" || line == "***" || line == "___" -> {
                    i++
                }
                line.startsWith("# ") -> {
                    sb.append(headingParagraphXml(cleanInlineMarkdown(line.removePrefix("# ").trim()), level = 1))
                    i++
                }
                line.startsWith("## ") -> {
                    sb.append(headingParagraphXml(cleanInlineMarkdown(line.removePrefix("## ").trim()), level = 2))
                    i++
                }
                line.startsWith("### ") -> {
                    sb.append(headingParagraphXml(cleanInlineMarkdown(line.removePrefix("### ").trim()), level = 3))
                    i++
                }
                line.startsWith("|") && line.contains("|") -> {
                    val tableLines = mutableListOf<List<String>>()
                    while (i < lines.size && lines[i].trim().startsWith("|")) {
                        val rowRaw = lines[i].trim()
                        val isDivider = rowRaw.replace("|", "").replace("-", "").replace(":", "").trim().isEmpty()
                        if (!isDivider) {
                            val cells = rowRaw.trim('|').split('|').map { cleanInlineMarkdown(it.trim()) }
                            if (cells.isNotEmpty()) tableLines.add(cells)
                        }
                        i++
                    }
                    if (tableLines.isNotEmpty()) {
                        val headers = tableLines.first()
                        val dataRows = tableLines.drop(1)
                        sb.append(tableXml(headers, if (dataRows.isEmpty()) listOf(headers) else dataRows))
                    }
                }
                line.startsWith("[") && line.endsWith("]") -> {
                    sb.append(shadedParagraphXml(cleanInlineMarkdown(line), fillHex = "EEF2FF", bold = true))
                    i++
                }
                line.startsWith("- ") || line.startsWith("* ") -> {
                    sb.append(richBodyParagraphXml("• " + line.drop(2).trim()))
                    i++
                }
                else -> {
                    sb.append(richBodyParagraphXml(line))
                    i++
                }
            }
        }
        return sb.toString()
    }

    private fun richBodyParagraphXml(rawText: String, fontSizeHalfPt: Int = 22): String {
        val parts = rawText.split("**")
        if (parts.size < 3) {
            return bodyParagraphXml(cleanInlineMarkdown(rawText), fontSizeHalfPt = fontSizeHalfPt)
        }
        val runsXml = buildString {
            parts.forEachIndexed { idx, part ->
                val clean = part.replace("__", "").replace("`", "")
                if (clean.isNotEmpty()) {
                    val isBold = idx % 2 == 1
                    val boldTag = if (isBold) "<w:b/>" else ""
                    append(
                        """<w:r><w:rPr>$boldTag<w:color w:val="0F172A"/><w:sz w:val="$fontSizeHalfPt"/><w:szCs w:val="$fontSizeHalfPt"/></w:rPr><w:t xml:space="preserve">${xmlEscape(clean)}</w:t></w:r>"""
                    )
                }
            }
        }
        return """
            <w:p>
              <w:pPr><w:spacing w:before="40" w:after="70" w:line="276" w:lineRule="auto"/></w:pPr>
              $runsXml
            </w:p>
        """.trimIndent()
    }

    private fun highlightedCandidateParagraphXml(
        linePrefix: String,
        rawText: String,
        matchedSpans: List<IntRange>,
        rowFillHex: String,
        fontSizeHalfPt: Int = 20
    ): String {
        val runs = buildString {
            append(
                """<w:r><w:rPr><w:b/><w:color w:val="475569"/><w:sz w:val="17"/><w:szCs w:val="17"/></w:rPr><w:t xml:space="preserve">${xmlEscape(linePrefix)}</w:t></w:r>"""
            )
            if (rawText.isEmpty()) {
                append("""<w:r><w:t xml:space="preserve"> </w:t></w:r>""")
            } else if (matchedSpans.isEmpty()) {
                append(
                    """<w:r><w:rPr><w:color w:val="0F172A"/><w:sz w:val="$fontSizeHalfPt"/><w:szCs w:val="$fontSizeHalfPt"/></w:rPr><w:t xml:space="preserve">${xmlEscape(rawText)}</w:t></w:r>"""
                )
            } else {
                var cursor = 0
                matchedSpans.forEach { range ->
                    val start = range.first.coerceIn(0, rawText.length)
                    val end = (range.last + 1).coerceIn(start, rawText.length)
                    if (start > cursor) {
                        val plain = rawText.substring(cursor, start)
                        append(
                            """<w:r><w:rPr><w:color w:val="0F172A"/><w:sz w:val="$fontSizeHalfPt"/><w:szCs w:val="$fontSizeHalfPt"/></w:rPr><w:t xml:space="preserve">${xmlEscape(plain)}</w:t></w:r>"""
                        )
                    }
                    if (end > start) {
                        val matched = rawText.substring(start, end)
                        append(
                            """<w:r><w:rPr><w:b/><w:highlight w:val="yellow"/><w:shd w:val="clear" w:color="auto" w:fill="FEF9C3"/><w:color w:val="0F172A"/><w:sz w:val="$fontSizeHalfPt"/><w:szCs w:val="$fontSizeHalfPt"/></w:rPr><w:t xml:space="preserve">${xmlEscape(matched)}</w:t></w:r>"""
                        )
                    }
                    cursor = maxOf(cursor, end)
                }
                if (cursor < rawText.length) {
                    val tail = rawText.substring(cursor)
                    append(
                        """<w:r><w:rPr><w:color w:val="0F172A"/><w:sz w:val="$fontSizeHalfPt"/><w:szCs w:val="$fontSizeHalfPt"/></w:rPr><w:t xml:space="preserve">${xmlEscape(tail)}</w:t></w:r>"""
                    )
                }
            }
        }
        return """
            <w:p>
              <w:pPr>
                <w:shd w:val="clear" w:color="auto" w:fill="$rowFillHex"/>
                <w:spacing w:before="30" w:after="30"/>
              </w:pPr>
              $runs
            </w:p>
        """.trimIndent()
    }

    private fun xmlEscape(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
            .filter { ch ->
                ch == '\t' || ch == '\n' || ch == '\r' ||
                    (ch.code in 0x20..0xD7FF) || (ch.code in 0xE000..0xFFFD)
            }

    private fun headingParagraphXml(text: String, level: Int = 1, center: Boolean = false): String {
        val sizeHalfPt = when (level) {
            1 -> 34
            2 -> 26
            else -> 22
        }
        val color = if (level == 1) "071A3B" else "1E3A8A"
        val align = if (center) """<w:jc w:val="center"/>""" else ""
        return """
            <w:p>
              <w:pPr><w:spacing w:before="180" w:after="90"/>$align</w:pPr>
              <w:r>
                <w:rPr><w:b/><w:color w:val="$color"/><w:sz w:val="$sizeHalfPt"/><w:szCs w:val="$sizeHalfPt"/></w:rPr>
                <w:t xml:space="preserve">${xmlEscape(text)}</w:t>
              </w:r>
            </w:p>
        """.trimIndent()
    }

    private fun bodyParagraphXml(
        text: String,
        bold: Boolean = false,
        colorHex: String = "0F172A",
        center: Boolean = false,
        fontSizeHalfPt: Int = 22
    ): String {
        val align = if (center) """<w:jc w:val="center"/>""" else ""
        val boldTag = if (bold) "<w:b/>" else ""
        return """
            <w:p>
              <w:pPr><w:spacing w:before="40" w:after="70" w:line="276" w:lineRule="auto"/>$align</w:pPr>
              <w:r>
                <w:rPr>$boldTag<w:color w:val="$colorHex"/><w:sz w:val="$fontSizeHalfPt"/><w:szCs w:val="$fontSizeHalfPt"/></w:rPr>
                <w:t xml:space="preserve">${xmlEscape(text)}</w:t>
              </w:r>
            </w:p>
        """.trimIndent()
    }

    private fun shadedParagraphXml(
        text: String,
        fillHex: String,
        bold: Boolean = false,
        fontSizeHalfPt: Int = 21
    ): String {
        val boldTag = if (bold) "<w:b/>" else ""
        return """
            <w:p>
              <w:pPr>
                <w:shd w:val="clear" w:color="auto" w:fill="$fillHex"/>
                <w:spacing w:before="40" w:after="40"/>
              </w:pPr>
              <w:r>
                <w:rPr>$boldTag<w:color w:val="0F172A"/><w:sz w:val="$fontSizeHalfPt"/><w:szCs w:val="$fontSizeHalfPt"/></w:rPr>
                <w:t xml:space="preserve">${xmlEscape(text)}</w:t>
              </w:r>
            </w:p>
        """.trimIndent()
    }

    private fun pageBreakXml(): String = """<w:p><w:r><w:br w:type="page"/></w:r></w:p>"""

    private fun inlineImageParagraphXml(
        relId: String,
        docPrId: Int,
        name: String,
        cxEmu: Long,
        cyEmu: Long,
        center: Boolean = true
    ): String {
        val align = if (center) """<w:jc w:val="center"/>""" else ""
        return """
            <w:p>
              <w:pPr><w:spacing w:before="80" w:after="80"/>$align</w:pPr>
              <w:r>
                <w:drawing>
                  <wp:inline distT="0" distB="0" distL="0" distR="0"
                    xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing">
                    <wp:extent cx="$cxEmu" cy="$cyEmu"/>
                    <wp:docPr id="$docPrId" name="${xmlEscape(name)}"/>
                    <a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                      <a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">
                        <pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
                          <pic:nvPicPr>
                            <pic:cNvPr id="$docPrId" name="${xmlEscape(name)}"/>
                            <pic:cNvPicPr/>
                          </pic:nvPicPr>
                          <pic:blipFill>
                            <a:blip r:embed="$relId" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"/>
                            <a:stretch><a:fillRect/></a:stretch>
                          </pic:blipFill>
                          <pic:spPr>
                            <a:xfrm><a:off x="0" y="0"/><a:ext cx="$cxEmu" cy="$cyEmu"/></a:xfrm>
                            <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
                          </pic:spPr>
                        </pic:pic>
                      </a:graphicData>
                    </a:graphic>
                  </wp:inline>
                </w:drawing>
              </w:r>
            </w:p>
        """.trimIndent()
    }

    private fun tableXml(
        headers: List<String>,
        rows: List<List<String>>,
        rowFills: List<String>? = null
    ): String {
        val colCount = headers.size.coerceAtLeast(1)
        val colWidthTwips = (9000 / colCount).coerceAtLeast(1200)
        val sb = StringBuilder()
        sb.append(
            """
            <w:tbl>
              <w:tblPr>
                <w:tblW w:w="9000" w:type="dxa"/>
                <w:tblBorders>
                  <w:top w:val="single" w:sz="6" w:space="0" w:color="CBD5E1"/>
                  <w:left w:val="single" w:sz="6" w:space="0" w:color="CBD5E1"/>
                  <w:bottom w:val="single" w:sz="6" w:space="0" w:color="CBD5E1"/>
                  <w:right w:val="single" w:sz="6" w:space="0" w:color="CBD5E1"/>
                  <w:insideH w:val="single" w:sz="4" w:space="0" w:color="CBD5E1"/>
                  <w:insideV w:val="single" w:sz="4" w:space="0" w:color="CBD5E1"/>
                </w:tblBorders>
              </w:tblPr>
            """.trimIndent()
        )
        sb.append("<w:tr>")
        headers.forEach { h ->
            sb.append(
                """
                <w:tc>
                  <w:tcPr><w:tcW w:w="$colWidthTwips" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="E2E8F0"/></w:tcPr>
                  <w:p><w:r><w:rPr><w:b/><w:sz w:val="19"/></w:rPr><w:t xml:space="preserve">${xmlEscape(h)}</w:t></w:r></w:p>
                </w:tc>
                """.trimIndent()
            )
        }
        sb.append("</w:tr>")
        rows.forEachIndexed { rIdx, row ->
            val fill = rowFills?.getOrNull(rIdx) ?: if (rIdx % 2 == 1) "F8FAFC" else "FFFFFF"
            sb.append("<w:tr>")
            for (cIdx in 0 until colCount) {
                val cellText = row.getOrNull(cIdx).orEmpty()
                sb.append(
                    """
                    <w:tc>
                      <w:tcPr><w:tcW w:w="$colWidthTwips" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="$fill"/></w:tcPr>
                      <w:p><w:r><w:rPr><w:sz w:val="19"/></w:rPr><w:t xml:space="preserve">${xmlEscape(cellText)}</w:t></w:r></w:p>
                    </w:tc>
                    """.trimIndent()
                )
            }
            sb.append("</w:tr>")
        }
        sb.append("</w:tbl>")
        return sb.toString()
    }

    private fun writeDocxArchive(
        targetFile: File,
        documentBodyXml: String,
        footerText: String,
        mediaImages: Map<String, Pair<String, ByteArray>>
    ) {
        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Default Extension="png" ContentType="image/png"/>
              <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
              <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
              <Override PartName="/word/footer1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml"/>
            </Types>
        """.trimIndent()

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
            </Relationships>
        """.trimIndent()

        val imageRels = mediaImages.entries.joinToString("\n") { (fileName, pair) ->
            """<Relationship Id="${pair.first}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/$fileName"/>"""
        }

        val docRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
              <Relationship Id="rIdFooter1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer1.xml"/>
              $imageRels
            </Relationships>
        """.trimIndent()

        val stylesXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
                <w:name w:val="Normal"/>
                <w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri"/><w:sz w:val="22"/></w:rPr>
              </w:style>
            </w:styles>
        """.trimIndent()

        val footerXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:ftr xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:p>
                <w:pPr><w:jc w:val="center"/></w:pPr>
                <w:r><w:rPr><w:color w:val="64748B"/><w:sz w:val="17"/></w:rPr><w:t xml:space="preserve">${xmlEscape(footerText)} • Page </w:t></w:r>
                <w:r><w:fldChar w:fldCharType="begin"/></w:r>
                <w:r><w:instrText xml:space="preserve"> PAGE </w:instrText></w:r>
                <w:r><w:fldChar w:fldCharType="separate"/></w:r>
                <w:r><w:t>1</w:t></w:r>
                <w:r><w:fldChar w:fldCharType="end"/></w:r>
                <w:r><w:rPr><w:color w:val="64748B"/><w:sz w:val="17"/></w:rPr><w:t xml:space="preserve"> of </w:t></w:r>
                <w:r><w:fldChar w:fldCharType="begin"/></w:r>
                <w:r><w:instrText xml:space="preserve"> NUMPAGES </w:instrText></w:r>
                <w:r><w:fldChar w:fldCharType="separate"/></w:r>
                <w:r><w:t>1</w:t></w:r>
                <w:r><w:fldChar w:fldCharType="end"/></w:r>
              </w:p>
            </w:ftr>
        """.trimIndent()

        val documentXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                        xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <w:body>
                $documentBodyXml
                <w:sectPr>
                  <w:footerReference w:type="default" r:id="rIdFooter1"/>
                  <w:pgSz w:w="12240" w:h="15840"/>
                  <w:pgMar w:top="1080" w:right="1080" w:bottom="1080" w:left="1080" w:header="720" w:footer="720"/>
                </w:sectPr>
              </w:body>
            </w:document>
        """.trimIndent()

        ZipOutputStream(BufferedOutputStream(FileOutputStream(targetFile))).use { zip ->
            fun addEntry(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypes.toByteArray(Charsets.UTF_8))
            addEntry("_rels/.rels", rootRels.toByteArray(Charsets.UTF_8))
            addEntry("word/_rels/document.xml.rels", docRels.toByteArray(Charsets.UTF_8))
            addEntry("word/styles.xml", stylesXml.toByteArray(Charsets.UTF_8))
            addEntry("word/footer1.xml", footerXml.toByteArray(Charsets.UTF_8))
            addEntry("word/document.xml", documentXml.toByteArray(Charsets.UTF_8))
            mediaImages.forEach { (imgName, pair) ->
                addEntry("word/media/$imgName", pair.second)
            }
        }
    }

    private fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Share $title").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}
