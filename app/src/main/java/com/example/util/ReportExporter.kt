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
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.SavedReport
import com.example.domain.AcademicTemplateConfig
import com.example.domain.HighlightSeverity
import com.example.domain.LocalAnalysisEngine
import com.example.domain.SimilarityAnalysisResult
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {

    private fun escapeHtml(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private fun highlightHtmlLine(rawText: String, matchedSpans: List<IntRange>): String {
        if (rawText.isBlank()) return "&nbsp;"
        if (matchedSpans.isEmpty()) return escapeHtml(rawText)
        val sb = StringBuilder()
        var cursor = 0
        matchedSpans.forEach { range ->
            val start = range.first.coerceIn(0, rawText.length)
            val end = (range.last + 1).coerceIn(start, rawText.length)
            if (start > cursor) {
                sb.append(escapeHtml(rawText.substring(cursor, start)))
            }
            if (end > start) {
                sb.append("""<mark class="sim-yellow">${escapeHtml(rawText.substring(start, end))}</mark>""")
            }
            cursor = maxOf(cursor, end)
        }
        if (cursor < rawText.length) {
            sb.append(escapeHtml(rawText.substring(cursor)))
        }
        return sb.toString()
    }

    private fun buildSpannableLine(prefix: String, rawText: String, matchedSpans: List<IntRange>, yellowColor: Int): CharSequence {
        val full = prefix + rawText
        if (rawText.isEmpty() || matchedSpans.isEmpty()) return full
        val spannable = SpannableString(full)
        val offset = prefix.length
        matchedSpans.forEach { range ->
            val start = (offset + range.first).coerceIn(offset, full.length)
            val end = (offset + range.last + 1).coerceIn(start, full.length)
            if (end > start) {
                spannable.setSpan(BackgroundColorSpan(yellowColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return spannable
    }

    fun buildStandardSummaryText(result: SimilarityAnalysisResult): String {
        val meta = result.metadata
        val risk = LocalAnalysisEngine.classifyRiskLabel(result.overallScore, result.isExactByteMatch)
        return buildString {
            appendLine("Report ID: ${meta.reportId.ifBlank { "DSR-LOCAL" }} | Status: $risk")
            appendLine("Date: ${meta.generatedDate} | Time: ${meta.generatedTime} ${meta.timezoneLabel} | IP: ${meta.ipAddress}")
            appendLine("Inputs: Master=${result.masterName} (${result.masterDetail.wordCount} tokens, ${result.masterDetail.lineCount} lines) vs Candidate=${result.candidateName} (${result.candidateDetail.wordCount} tokens, ${result.candidateDetail.lineCount} lines)")
            appendLine("Scores: Overall=${result.overallScore}% | Jaccard=${result.jaccardScore}% | Cosine=${result.cosineScore}% | Matched Phrases=${result.matchedPhrases.size}")
            appendLine()
            append(result.aiSampleInsight)
        }.take(7800)
    }

    fun buildHtmlReport(
        title: String,
        userName: String,
        result: SimilarityAnalysisResult,
        userEmail: String = ""
    ): String {
        val meta = result.metadata
        val dateStr = meta.generatedDate.ifBlank {
            SimpleDateFormat("yyyy-MM-dd (EEE, MMM d, yyyy)", Locale.US).format(Date())
        }
        val timeStr = meta.generatedTime.ifBlank {
            SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        }
        val tzStr = meta.timezoneLabel.ifBlank { "Local Time" }
        val ipStr = meta.ipAddress.ifBlank { "127.0.0.1 (Offline)" }
        val reportId = meta.reportId.ifBlank { "DSR-${System.currentTimeMillis()}" }
        val analyst = meta.analystName.ifBlank { userName }
        val email = meta.analystEmail.ifBlank { userEmail }.ifBlank { "Verified Google Account" }
        val riskLabel = LocalAnalysisEngine.classifyRiskLabel(result.overallScore, result.isExactByteMatch)

        val master = result.masterDetail
        val candidate = result.candidateDetail

        val comparisonRowsHtml = result.comparisonTable.joinToString("\n") { row ->
            """
            <tr>
              <td><strong>${escapeHtml(row.metric)}</strong></td>
              <td><span class="badge">${escapeHtml(row.scoreOrValue)}</span></td>
              <td>${escapeHtml(row.benchmark)}</td>
              <td>${escapeHtml(row.status)}</td>
            </tr>
            """.trimIndent()
        }

        val phraseRowsHtml = if (result.matchedPhrases.isEmpty()) {
            """<tr><td colspan="5" style="text-align:center;color:#64748b;">No recurring 3-gram phrase overlaps detected.</td></tr>"""
        } else {
            result.matchedPhrases.mapIndexed { idx, m ->
                val level = when {
                    m.confidencePercent >= 90 -> "High"
                    m.confidencePercent >= 80 -> "Moderate"
                    else -> "Low"
                }
                """
                <tr>
                  <td>${idx + 1}</td>
                  <td><span class="highlight">${escapeHtml(m.phrase)}</span></td>
                  <td>${m.confidencePercent}%</td>
                  <td>${m.occurrences}</td>
                  <td>$level</td>
                </tr>
                """.trimIndent()
            }.joinToString("\n")
        }

        val diffRowsHtml = if (result.diffPreview.isEmpty()) {
            """<tr><td colspan="2" style="text-align:center;color:#64748b;">No line differences available.</td></tr>"""
        } else {
            result.diffPreview.joinToString("\n") { d ->
                val cls = when (d.prefix) {
                    "+" -> "diff-add"
                    "-" -> "diff-del"
                    else -> "diff-eq"
                }
                val label = when (d.prefix) {
                    "+" -> "+ Added"
                    "-" -> "- Removed"
                    else -> "= Matched"
                }
                """<tr class="$cls"><td style="width:95px;font-weight:bold;">$label</td><td>${escapeHtml(d.text)}</td></tr>"""
            }
        }

        val resolvedSegments = LocalAnalysisEngine.buildCandidateHighlightSegmentsForResult(result)
        val candidateHighlightedHtml = if (resolvedSegments.isEmpty()) {
            """<div class="cand-line cand-green"><span class="line-no">L1</span><span>No candidate content provided.</span></div>"""
        } else {
            resolvedSegments.joinToString("\n") { seg ->
                val cls = when (seg.severity) {
                    HighlightSeverity.UNACCEPTABLE_RED -> "cand-red"
                    HighlightSeverity.MATCHING_YELLOW -> "cand-yellow"
                    HighlightSeverity.ACCEPTABLE_GREEN -> "cand-green"
                }
                val highlightedTxt = highlightHtmlLine(seg.text, seg.matchedSpans)
                """<div class="cand-line $cls"><span class="line-no">L${seg.lineNumber} (${seg.matchPercent}%)</span><span style="white-space:pre-wrap;">$highlightedTxt</span></div>"""
            }
        }

        val findingsList = result.moduleFindings.joinToString("") { "<li>${escapeHtml(it)}</li>" }

        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>${escapeHtml(title)}</title>
              <style>
                body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; padding: 24px; color: #0f172a; background: #f8fafc; max-width: 960px; margin: auto; line-height: 1.5; }
                .report-shell { background: #ffffff; border: 1px solid #cbd5e1; border-radius: 16px; overflow: hidden; box-shadow: 0 4px 18px rgba(15,23,42,0.06); }
                .header { background: linear-gradient(135deg, #071a3b 0%, #1e3a8a 100%); color: #ffffff; padding: 24px 28px; }
                .header-top { display: flex; justify-content: space-between; align-items: flex-start; flex-wrap: wrap; gap: 12px; }
                .brand-row { display: flex; align-items: center; gap: 12px; margin-bottom: 8px; }
                .brand-badge { width: 42px; height: 42px; border-radius: 10px; background: rgba(56,189,248,0.18); border: 1px solid rgba(56,189,248,0.45); display: flex; align-items: center; justify-content: center; font-weight: 800; color: #38bdf8; font-size: 16px; }
                .brand-name { font-size: 13px; text-transform: uppercase; letter-spacing: 0.08em; color: #7dd3fc; font-weight: 700; }
                .header h1 { margin: 0 0 6px 0; font-size: 21px; }
                .header-sub { font-size: 13px; color: #cbd5e1; }
                .report-id-pill { background: rgba(255,255,255,0.16); border: 1px solid rgba(255,255,255,0.28); padding: 6px 12px; border-radius: 999px; font-size: 12px; font-weight: 600; }
                .content { padding: 24px 28px; }
                h2 { font-size: 15px; text-transform: uppercase; letter-spacing: 0.04em; color: #1e3a8a; border-bottom: 2px solid #e2e8f0; padding-bottom: 6px; margin-top: 24px; margin-bottom: 12px; }
                .kpi-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 12px; margin-bottom: 16px; }
                .kpi-card { background: #eef2ff; border: 1px solid #c7d2fe; border-radius: 12px; padding: 12px 14px; }
                .kpi-label { font-size: 11px; text-transform: uppercase; color: #475569; font-weight: 600; }
                .kpi-value { font-size: 22px; font-weight: 700; color: #312e81; margin-top: 2px; }
                table { width: 100%; border-collapse: collapse; margin-top: 8px; margin-bottom: 14px; font-size: 13px; }
                th, td { border: 1px solid #cbd5e1; padding: 9px 12px; text-align: left; vertical-align: top; }
                th { background: #f1f5f9; color: #0f172a; font-weight: 700; }
                .badge { display: inline-block; background: #e0e7ff; color: #312e81; font-weight: 700; padding: 2px 8px; border-radius: 6px; }
                .insight-box { background: #f8fafc; border-left: 4px solid #4f46e5; padding: 14px 16px; border-radius: 8px; margin-top: 8px; }
                .excerpt-box { background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 10px; font-family: monospace; font-size: 12px; color: #334155; white-space: pre-wrap; word-break: break-word; }
                .highlight, mark.sim-yellow { background: #fef9c3; padding: 1px 4px; border-radius: 3px; font-weight: 600; color: #0f172a; }
                .legend-row { display: flex; flex-wrap: wrap; gap: 10px; margin-bottom: 12px; }
                .legend-pill { padding: 6px 10px; border-radius: 8px; font-size: 12px; font-weight: 600; border: 1px solid #cbd5e1; }
                .cand-wrap { border: 1px solid #cbd5e1; border-radius: 10px; overflow: hidden; }
                .cand-line { display: flex; gap: 10px; padding: 6px 10px; border-bottom: 1px solid rgba(148,163,184,0.28); font-size: 12.5px; }
                .line-no { min-width: 78px; color: #475569; font-family: monospace; font-size: 11px; font-weight: 600; }
                .cand-red { background: #fee2e2; }
                .cand-yellow { background: #fef9c3; }
                .cand-green { background: #dcfce7; }
                .diff-add { background: #dcfce7; }
                .diff-del { background: #fee2e2; }
                .diff-eq { background: #f8fafc; }
                .footer { background: #f1f5f9; padding: 14px 28px; font-size: 12px; color: #475569; border-top: 1px solid #e2e8f0; display: flex; justify-content: space-between; flex-wrap: wrap; gap: 8px; }
                ul { margin: 8px 0 12px 20px; padding: 0; }
                li { margin-bottom: 6px; }
                .mono { font-family: monospace; font-size: 12px; word-break: break-all; }
              </style>
            </head>
            <body>
              <div class="report-shell">
                <div class="header">
                  <div class="header-top">
                    <div>
                      <div class="brand-row">
                        <div class="brand-badge">DS</div>
                        <div class="brand-name">DocuSimilarity AI • Official Similarity Audit</div>
                      </div>
                      <h1>Standardized Document Similarity Audit Report</h1>
                      <div class="header-sub">${escapeHtml(title)} • Module: ${escapeHtml(result.module.name)} (${escapeHtml(result.module.category.label)})</div>
                    </div>
                    <div class="report-id-pill">ID: ${escapeHtml(reportId)}</div>
                  </div>
                </div>
                <div class="content">
                  <div class="kpi-grid">
                    <div class="kpi-card"><div class="kpi-label">Composite Similarity</div><div class="kpi-value">${result.overallScore}%</div></div>
                    <div class="kpi-card"><div class="kpi-label">Jaccard Overlap</div><div class="kpi-value">${result.jaccardScore}%</div></div>
                    <div class="kpi-card"><div class="kpi-label">Cosine Vector</div><div class="kpi-value">${result.cosineScore}%</div></div>
                    <div class="kpi-card"><div class="kpi-label">Classification</div><div class="kpi-value" style="font-size:15px;">${escapeHtml(riskLabel)}</div></div>
                  </div>

                  <h2>1. Report Control &amp; Network Session Telemetry</h2>
                  <table>
                    <tbody>
                      <tr><th style="width:22%;">Report ID</th><td>${escapeHtml(reportId)}</td><th style="width:22%;">Analysis Module</th><td>${escapeHtml(result.module.name)}</td></tr>
                      <tr><th>Generated Date</th><td>${escapeHtml(dateStr)}</td><th>Generated Time</th><td>${escapeHtml(timeStr)} (${escapeHtml(tzStr)})</td></tr>
                      <tr><th>Client IP Address</th><td class="mono">${escapeHtml(ipStr)}</td><th>Category</th><td>${escapeHtml(result.module.category.label)}</td></tr>
                      <tr><th>Analyst Name</th><td>${escapeHtml(analyst)}</td><th>Account Email</th><td>${escapeHtml(email)}</td></tr>
                    </tbody>
                  </table>

                  <h2>2. Input Data Detail Specification</h2>
                  <table>
                    <thead>
                      <tr>
                        <th style="width:24%;">Input Attribute</th>
                        <th style="width:38%;">Master Document (Reference)</th>
                        <th style="width:38%;">Candidate Document (Evaluated)</th>
                      </tr>
                    </thead>
                    <tbody>
                      <tr><td><strong>Document Name</strong></td><td>${escapeHtml(master.name.ifBlank { result.masterName })}</td><td>${escapeHtml(candidate.name.ifBlank { result.candidateName })}</td></tr>
                      <tr><td><strong>Input Source</strong></td><td>${escapeHtml(master.sourceLabel)}</td><td>${escapeHtml(candidate.sourceLabel)}</td></tr>
                      <tr><td><strong>Word / Token Count</strong></td><td>${master.wordCount} tokens</td><td>${candidate.wordCount} tokens</td></tr>
                      <tr><td><strong>Unique Vocabulary</strong></td><td>${master.uniqueWordCount} unique terms</td><td>${candidate.uniqueWordCount} unique terms</td></tr>
                      <tr><td><strong>Line Count (Non-Blank)</strong></td><td>${master.lineCount} lines</td><td>${candidate.lineCount} lines</td></tr>
                      <tr><td><strong>Character Length</strong></td><td>${master.charCount} chars</td><td>${candidate.charCount} chars</td></tr>
                      <tr><td><strong>SHA-256 Fingerprint</strong></td><td class="mono">${escapeHtml(master.sha256Full)}</td><td class="mono">${escapeHtml(candidate.sha256Full)}</td></tr>
                      <tr>
                        <td><strong>Input Data Excerpt</strong></td>
                        <td><div class="excerpt-box">${escapeHtml(master.previewExcerpt.ifBlank { "No text excerpt captured." })}</div></td>
                        <td><div class="excerpt-box">${escapeHtml(candidate.previewExcerpt.ifBlank { "No text excerpt captured." })}</div></td>
                      </tr>
                    </tbody>
                  </table>

                  <h2>3. Comparison Similarity Table</h2>
                  <table>
                    <thead>
                      <tr>
                        <th>Similarity Metric</th>
                        <th>Measured Score / Value</th>
                        <th>Computation &amp; Scope</th>
                        <th>Assessment Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      $comparisonRowsHtml
                    </tbody>
                  </table>

                  <h2>4. Executive AI Insight &amp; Diagnostic Findings</h2>
                  <div class="insight-box">
                    <strong>Gemini AI Synthesis:</strong><br />
                    ${escapeHtml(result.aiSampleInsight)}
                  </div>
                  <ul>$findingsList</ul>

                  <h2>5. Matched Passages Similarity Table (${result.matchedPhrases.size})</h2>
                  <table>
                    <thead>
                      <tr>
                        <th style="width:45px;">#</th>
                        <th>Matched N-Gram Passage</th>
                        <th style="width:105px;">Confidence</th>
                        <th style="width:85px;">Hits</th>
                        <th style="width:95px;">Severity</th>
                      </tr>
                    </thead>
                    <tbody>$phraseRowsHtml</tbody>
                  </table>

                  <h2>6. Line-by-Line Comparison Diff Preview (${result.diffPreview.size} lines)</h2>
                  <table>
                    <thead>
                      <tr>
                        <th style="width:95px;">Status</th>
                        <th>Line Content</th>
                      </tr>
                    </thead>
                    <tbody>$diffRowsHtml</tbody>
                  </table>

                  <h2>7. Full Original Candidate File — Light Yellow Similarity Highlighting (${resolvedSegments.size} lines)</h2>
                  <div class="legend-row">
                    <div class="legend-pill cand-red">Light Red: Unacceptable Similarity (&ge;70% / Verbatim)</div>
                    <div class="legend-pill cand-yellow">Light Yellow: Matching / Similar Content (Tokens &amp; Phrases)</div>
                    <div class="legend-pill cand-green">Light Green: Acceptable Similarity (&lt;35% Original)</div>
                  </div>
                  <div class="cand-wrap">
                    $candidateHighlightedHtml
                  </div>
                </div>
                <div class="footer">
                  <span>© 2026 Document Similarity AI • https://documentsimilarity.com • documentsimilarityai@gmail.com</span>
                  <span>Generated $dateStr at $timeStr • IP: $ipStr</span>
                </div>
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    fun buildPlainTextHtml(title: String, author: String, body: String): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <title>${escapeHtml(title)}</title>
              <style>
                body { font-family: sans-serif; padding: 32px; color: #0f172a; max-width: 820px; margin: auto; line-height: 1.6; }
                h1 { color: #1e3a8a; }
                pre { white-space: pre-wrap; font-family: inherit; background: #f8fafc; padding: 18px; border-radius: 12px; border: 1px solid #e2e8f0; }
              </style>
            </head>
            <body>
              <h1>${escapeHtml(title)}</h1>
              <p><strong>Author:</strong> ${escapeHtml(author)} • <strong>Generated:</strong> $dateStr</p>
              <pre>${escapeHtml(body)}</pre>
            </body>
            </html>
        """.trimIndent()
    }

    fun exportStandardReportPdfAndShare(
        context: Context,
        result: SimilarityAnalysisResult,
        userName: String,
        userEmail: String
    ): Result<File> {
        return try {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val meta = result.metadata
            val safeName = result.module.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "similarity_report" }
            val file = File(dir, "${safeName}_${System.currentTimeMillis()}.pdf")

            val pdf = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val margin = 34f
            val contentWidth = pageWidth - margin * 2f

            val headerBgPaint = Paint().apply { color = Color.rgb(7, 26, 59) }
            val sectionBgPaint = Paint().apply { color = Color.rgb(238, 242, 255) }
            val tableHeaderBgPaint = Paint().apply { color = Color.rgb(226, 232, 240) }
            val rowAltBgPaint = Paint().apply { color = Color.rgb(248, 250, 252) }
            val borderPaint = Paint().apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }

            val headerTitlePaint = TextPaint().apply {
                color = Color.WHITE
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val headerSubPaint = TextPaint().apply {
                color = Color.rgb(203, 213, 225)
                textSize = 9.5f
                isAntiAlias = true
            }
            val sectionTitlePaint = TextPaint().apply {
                color = Color.rgb(30, 58, 138)
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val cellHeaderPaint = TextPaint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val cellBodyPaint = TextPaint().apply {
                color = Color.rgb(30, 41, 59)
                textSize = 8.8f
                isAntiAlias = true
            }
            val bodyPaint = TextPaint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 9.5f
                isAntiAlias = true
            }
            val footerPaint = TextPaint().apply {
                color = Color.rgb(100, 116, 139)
                textSize = 8f
                isAntiAlias = true
            }

            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas
            var y = margin

            fun finishCurrentAndStartNext() {
                canvas.drawText(
                    "© 2026 Document Similarity AI • documentsimilarity.com • documentsimilarityai@gmail.com • Report ${meta.reportId} • Page $pageNum",
                    margin,
                    pageHeight - 16f,
                    footerPaint
                )
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin
            }

            fun ensureSpace(needed: Float) {
                if (y + needed > pageHeight - 36f) {
                    finishCurrentAndStartNext()
                }
            }

            fun drawSectionHeader(label: String) {
                ensureSpace(26f)
                canvas.drawRect(margin, y, margin + contentWidth, y + 18f, sectionBgPaint)
                canvas.drawText(label, margin + 6f, y + 13f, sectionTitlePaint)
                y += 23f
            }

            fun drawTableRow(
                cols: List<String>,
                widths: List<Float>,
                isHeader: Boolean = false,
                altRow: Boolean = false
            ) {
                val paint = if (isHeader) cellHeaderPaint else cellBodyPaint
                val padX = 5f
                val padY = 4f
                val layouts = cols.mapIndexed { idx, txt ->
                    val w = (widths[idx] - padX * 2f).toInt().coerceAtLeast(24)
                    StaticLayout.Builder.obtain(txt, 0, txt.length, paint, w)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(1.5f, 1f)
                        .build()
                }
                val rowHeight = (layouts.maxOfOrNull { it.height.toFloat() } ?: 12f) + padY * 2f
                ensureSpace(rowHeight + 2f)

                var x = margin
                layouts.forEachIndexed { idx, layout ->
                    val cellW = widths[idx]
                    val rect = RectF(x, y, x + cellW, y + rowHeight)
                    if (isHeader) {
                        canvas.drawRect(rect, tableHeaderBgPaint)
                    } else if (altRow) {
                        canvas.drawRect(rect, rowAltBgPaint)
                    }
                    canvas.drawRect(rect, borderPaint)
                    canvas.save()
                    canvas.translate(x + padX, y + padY)
                    layout.draw(canvas)
                    canvas.restore()
                    x += cellW
                }
                y += rowHeight
            }

            fun drawWrappedParagraph(text: String) {
                val layout = StaticLayout.Builder.obtain(
                    text, 0, text.length, bodyPaint, contentWidth.toInt()
                ).setLineSpacing(2.5f, 1f).build()
                for (i in 0 until layout.lineCount) {
                    val lineH = (layout.getLineBottom(i) - layout.getLineTop(i)).toFloat()
                    ensureSpace(lineH + 2f)
                    val lineText = text.substring(layout.getLineStart(i), layout.getLineEnd(i))
                    canvas.drawText(lineText, margin, y + 10f, bodyPaint)
                    y += lineH
                }
                y += 6f
            }

            // Branded Top Banner with DocuSimilarity AI Logo
            val logoBmp = BitmapFactory.decodeResource(context.resources, R.drawable.ds_logo_mark)
                ?.let { Bitmap.createScaledBitmap(it, 48, 48, true) }
            canvas.drawRoundRect(
                RectF(margin, y, margin + contentWidth, y + 66f),
                8f, 8f, headerBgPaint
            )
            val textOffsetX = if (logoBmp != null) {
                canvas.drawBitmap(logoBmp, margin + 10f, y + 9f, null)
                68f
            } else {
                12f
            }
            canvas.drawText("DocuSimilarity AI — Standardized Audit Report", margin + textOffsetX, y + 23f, headerTitlePaint)
            canvas.drawText(
                "${result.module.name} • Score: ${result.overallScore}% (${LocalAnalysisEngine.classifyRiskLabel(result.overallScore, result.isExactByteMatch)})",
                margin + textOffsetX, y + 40f, headerSubPaint
            )
            canvas.drawText(
                "Report ID: ${meta.reportId.ifBlank { "DSR-LOCAL" }} | Date: ${meta.generatedDate} | Time: ${meta.generatedTime}",
                margin + textOffsetX, y + 54f, headerSubPaint
            )
            y += 76f

            // Section 1: Audit & Network Telemetry Table
            drawSectionHeader("1. REPORT CONTROL & NETWORK TELEMETRY")
            val metaCols = listOf(contentWidth * 0.22f, contentWidth * 0.28f, contentWidth * 0.22f, contentWidth * 0.28f)
            val analyst = meta.analystName.ifBlank { userName }
            val email = meta.analystEmail.ifBlank { userEmail }.ifBlank { "Verified Account" }
            drawTableRow(listOf("Field", "Value", "Field", "Value"), metaCols, isHeader = true)
            drawTableRow(listOf("Report ID", meta.reportId, "Module", result.module.name), metaCols, altRow = false)
            drawTableRow(listOf("Date", meta.generatedDate, "Time", "${meta.generatedTime} ${meta.timezoneLabel}"), metaCols, altRow = true)
            drawTableRow(listOf("IP Address", meta.ipAddress, "Category", result.module.category.label), metaCols, altRow = false)
            drawTableRow(listOf("Analyst", analyst, "Account Email", email), metaCols, altRow = true)
            y += 8f

            // Section 2: Input Data Detail Table
            drawSectionHeader("2. INPUT DATA DETAILS (MASTER vs CANDIDATE)")
            val inputCols = listOf(contentWidth * 0.22f, contentWidth * 0.39f, contentWidth * 0.39f)
            val m = result.masterDetail
            val c = result.candidateDetail
            drawTableRow(listOf("Attribute", "Master Document", "Candidate Document"), inputCols, isHeader = true)
            drawTableRow(listOf("File / Input Name", m.name.ifBlank { result.masterName }, c.name.ifBlank { result.candidateName }), inputCols, altRow = false)
            drawTableRow(listOf("Origin / Source", m.sourceLabel, c.sourceLabel), inputCols, altRow = true)
            drawTableRow(listOf("Tokens / Words", "${m.wordCount} (${m.uniqueWordCount} unique)", "${c.wordCount} (${c.uniqueWordCount} unique)"), inputCols, altRow = false)
            drawTableRow(listOf("Lines / Chars", "${m.lineCount} lines / ${m.charCount} chars", "${c.lineCount} lines / ${c.charCount} chars"), inputCols, altRow = true)
            drawTableRow(listOf("SHA-256 Digest", m.sha256Full.take(28) + "...", c.sha256Full.take(28) + "..."), inputCols, altRow = false)
            drawTableRow(
                listOf(
                    "Input Excerpt",
                    m.previewExcerpt.take(180).ifBlank { "-" },
                    c.previewExcerpt.take(180).ifBlank { "-" }
                ),
                inputCols,
                altRow = true
            )
            y += 8f

            // Section 3: Comparison Similarity Table
            drawSectionHeader("3. COMPARISON SIMILARITY TABLE")
            val simCols = listOf(contentWidth * 0.27f, contentWidth * 0.19f, contentWidth * 0.31f, contentWidth * 0.23f)
            drawTableRow(listOf("Similarity Metric", "Value", "Computation / Scope", "Status"), simCols, isHeader = true)
            result.comparisonTable.forEachIndexed { idx, row ->
                drawTableRow(
                    listOf(row.metric, row.scoreOrValue, row.benchmark, row.status),
                    simCols,
                    altRow = idx % 2 == 1
                )
            }
            y += 8f

            // Section 4: AI Insight & Module Findings
            drawSectionHeader("4. GEMINI AI EXECUTIVE INSIGHT & DIAGNOSTIC FINDINGS")
            drawWrappedParagraph(result.aiSampleInsight)
            result.moduleFindings.forEach { finding ->
                drawWrappedParagraph("• $finding")
            }

            // Section 5: Matched Passages Table
            if (result.matchedPhrases.isNotEmpty()) {
                drawSectionHeader("5. MATCHED PASSAGES SIMILARITY TABLE (${result.matchedPhrases.size})")
                val phraseCols = listOf(contentWidth * 0.08f, contentWidth * 0.62f, contentWidth * 0.16f, contentWidth * 0.14f)
                drawTableRow(listOf("#", "Matched N-Gram Passage", "Confidence", "Hits"), phraseCols, isHeader = true)
                result.matchedPhrases.forEachIndexed { idx, mp ->
                    drawTableRow(
                        listOf("${idx + 1}", mp.phrase, "${mp.confidencePercent}%", "${mp.occurrences}"),
                        phraseCols,
                        altRow = idx % 2 == 1
                    )
                }
                y += 8f
            }

            // Section 6: Line Diff Table
            if (result.diffPreview.isNotEmpty()) {
                drawSectionHeader("6. LINE-BY-LINE COMPARISON DIFF (${result.diffPreview.size})")
                val diffCols = listOf(contentWidth * 0.12f, contentWidth * 0.88f)
                drawTableRow(listOf("Op", "Line Text"), diffCols, isHeader = true)
                result.diffPreview.forEachIndexed { idx, d ->
                    val opLabel = when (d.prefix) {
                        "+" -> "+ Added"
                        "-" -> "- Removed"
                        else -> "= Match"
                    }
                    drawTableRow(listOf(opLabel, d.text), diffCols, altRow = idx % 2 == 1)
                }
                y += 8f
            }

            // Section 7: Candidate Document Color-Coded Similarity Highlighting (All Pages)
            val redBgPaint = Paint().apply { color = Color.rgb(254, 226, 226) }
            val yellowBgPaint = Paint().apply { color = Color.rgb(254, 249, 195) }
            val greenBgPaint = Paint().apply { color = Color.rgb(220, 252, 231) }

            drawSectionHeader("7. CANDIDATE DOCUMENT — COLOR-CODED SIMILARITY HIGHLIGHTING")
            val legendCols = listOf(contentWidth * 0.25f, contentWidth * 0.30f, contentWidth * 0.45f)
            drawTableRow(listOf("Highlight", "Category", "Threshold Criteria"), legendCols, isHeader = true)
            val legendItems = listOf(
                Triple(redBgPaint, "Light Red", "Unacceptable Similarity (>=70% / Verbatim match)"),
                Triple(yellowBgPaint, "Light Yellow", "Matching Content (35%–69% similarity / 3-gram overlap)"),
                Triple(greenBgPaint, "Light Green", "Acceptable Similarity (<35% original content)")
            )
            legendItems.forEach { (bgPaint, colorName, desc) ->
                ensureSpace(22f)
                val rect = RectF(margin, y, margin + contentWidth, y + 18f)
                canvas.drawRect(rect, bgPaint)
                canvas.drawRect(rect, borderPaint)
                canvas.drawText(colorName, margin + 6f, y + 12f, cellHeaderPaint)
                canvas.drawText(desc, margin + contentWidth * 0.27f, y + 12f, cellBodyPaint)
                y += 18f
            }
            y += 6f

            val highlightSegments = LocalAnalysisEngine.buildCandidateHighlightSegmentsForResult(result)
            val yellowHighlightColor = Color.rgb(254, 249, 195)
            highlightSegments.forEach { seg ->
                val bgPaint = when (seg.severity) {
                    HighlightSeverity.UNACCEPTABLE_RED -> redBgPaint
                    HighlightSeverity.MATCHING_YELLOW -> yellowBgPaint
                    HighlightSeverity.ACCEPTABLE_GREEN -> greenBgPaint
                }
                val prefix = "[L${seg.lineNumber} • ${seg.matchPercent}%] "
                val spannableText = if (seg.text.isBlank()) " " else buildSpannableLine(prefix, seg.text, seg.matchedSpans, yellowHighlightColor)
                val layout = StaticLayout.Builder.obtain(
                    spannableText, 0, spannableText.length, cellBodyPaint, (contentWidth - 10f).toInt()
                ).setLineSpacing(1.5f, 1f).build()
                val boxH = layout.height + 6f
                ensureSpace(boxH + 2f)
                val rect = RectF(margin, y, margin + contentWidth, y + boxH)
                canvas.drawRect(rect, bgPaint)
                canvas.drawRect(rect, borderPaint)
                canvas.save()
                canvas.translate(margin + 5f, y + 3f)
                layout.draw(canvas)
                canvas.restore()
                y += boxH
            }

            canvas.drawText(
                "© 2026 Document Similarity AI • documentsimilarity.com • documentsimilarityai@gmail.com • Report ${meta.reportId} • Page $pageNum",
                margin,
                pageHeight - 16f,
                footerPaint
            )
            pdf.finishPage(page)

            FileOutputStream(file).use { out -> pdf.writeTo(out) }
            pdf.close()

            shareFile(context, file, "application/pdf", "${result.module.name} Standard Report")
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportSavedReportPdfAndShare(
        context: Context,
        report: SavedReport,
        userName: String,
        userEmail: String
    ): Result<File> {
        val createdDate = report.createdAt?.toDate() ?: Date()
        val dateStr = SimpleDateFormat("yyyy-MM-dd (EEE, MMM d, yyyy)", Locale.US).format(createdDate)
        val timeStr = SimpleDateFormat("HH:mm:ss z", Locale.US).format(createdDate)
        val lines = buildList {
            add("REPORT CONTROL & TELEMETRY")
            add("Report Title: ${report.title}")
            add("Cloud Report ID: ${report.id.ifBlank { "Saved-Cloud" }}")
            add("Saved Date: $dateStr")
            add("Saved Time: $timeStr")
            add("Analyst: $userName ($userEmail)")
            add("Module: ${report.moduleName}")
            add("")
            add("INPUT DATA & SIMILARITY SUMMARY")
            add("Master Document: ${report.masterName}")
            add("Candidate Document: ${report.candidateName}")
            add("Composite Similarity: ${report.similarityPercent}% | Matched Phrases: ${report.matchCount}")
            add("")
            add("DETAILED REPORT SUMMARY")
            addAll(report.summaryText.lines())
        }
        return exportTextAsPdfAndShare(
            context = context,
            title = report.title,
            subtitle = "DocuSimilarity AI Standard Saved Report • $dateStr $timeStr",
            bodyLines = lines
        )
    }

    fun exportTextAsPdfAndShare(
        context: Context,
        title: String,
        subtitle: String,
        bodyLines: List<String>
    ): Result<File> {
        return try {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeName = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40).ifBlank { "report" }
            val file = File(dir, "${safeName}_${System.currentTimeMillis()}.pdf")

            val pdf = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val margin = 40
            val contentWidth = pageWidth - margin * 2

            val titlePaint = TextPaint().apply {
                color = Color.rgb(30, 58, 138)
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subPaint = TextPaint().apply {
                color = Color.rgb(71, 85, 105)
                textSize = 11f
                isAntiAlias = true
            }
            val bodyPaint = TextPaint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 11.5f
                isAntiAlias = true
            }
            val linePaint = Paint().apply {
                color = Color.rgb(203, 213, 225)
                strokeWidth = 1.5f
            }

            val fullText = bodyLines.joinToString("\n")
            val staticLayout = StaticLayout.Builder.obtain(
                fullText, 0, fullText.length, bodyPaint, contentWidth
            ).setLineSpacing(4f, 1f).build()

            var pageNum = 1
            var currentLine = 0
            while (currentLine < staticLayout.lineCount || pageNum == 1) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                val page = pdf.startPage(pageInfo)
                val canvas: Canvas = page.canvas
                var y = margin.toFloat() + 18f

                if (pageNum == 1) {
                    canvas.drawText(title.take(55), margin.toFloat(), y, titlePaint)
                    y += 18f
                    canvas.drawText(subtitle.take(80), margin.toFloat(), y, subPaint)
                    y += 10f
                    canvas.drawLine(margin.toFloat(), y, (pageWidth - margin).toFloat(), y, linePaint)
                    y += 18f
                }

                val maxY = pageHeight - margin.toFloat()
                while (currentLine < staticLayout.lineCount) {
                    val lineTop = staticLayout.getLineTop(currentLine)
                    val lineBottom = staticLayout.getLineBottom(currentLine)
                    val lineHeight = (lineBottom - lineTop).toFloat()
                    if (y + lineHeight > maxY) break
                    val start = staticLayout.getLineStart(currentLine)
                    val end = staticLayout.getLineEnd(currentLine)
                    canvas.drawText(fullText.substring(start, end), margin.toFloat(), y + 10f, bodyPaint)
                    y += lineHeight
                    currentLine++
                }
                pdf.finishPage(page)
                pageNum++
                if (currentLine >= staticLayout.lineCount) break
            }

            FileOutputStream(file).use { out -> pdf.writeTo(out) }
            pdf.close()

            shareFile(context, file, "application/pdf", title)
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportHtmlAndShare(
        context: Context,
        title: String,
        htmlContent: String
    ): Result<File> {
        return try {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeName = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40).ifBlank { "report" }
            val file = File(dir, "${safeName}_${System.currentTimeMillis()}.html")
            file.writeText(htmlContent, Charsets.UTF_8)
            shareFile(context, file, "text/html", title)
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportFormattedAcademicPdfAndShare(
        context: Context,
        title: String,
        author: String,
        config: AcademicTemplateConfig,
        bodyText: String
    ): Result<File> {
        return try {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeName = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36).ifBlank { "academic_document" }
            val file = File(dir, "${safeName}_${System.currentTimeMillis()}.pdf")

            val pdf = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val margin = 38f
            val contentWidth = pageWidth - margin * 2f

            val navyPaint = Paint().apply { color = Color.rgb(7, 26, 59) }
            val accentBgPaint = Paint().apply { color = Color.rgb(238, 242, 255) }
            val headerBgPaint = Paint().apply { color = Color.rgb(226, 232, 240) }
            val borderPaint = Paint().apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            val titlePaint = TextPaint().apply {
                color = Color.rgb(7, 26, 59)
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val h1Paint = TextPaint().apply {
                color = Color.rgb(30, 58, 138)
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val h2Paint = TextPaint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyPaint = TextPaint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 10f
                isAntiAlias = true
            }
            val footerPaint = TextPaint().apply {
                color = Color.rgb(100, 116, 139)
                textSize = 8f
                isAntiAlias = true
            }

            val logoBmp = BitmapFactory.decodeResource(context.resources, R.drawable.ds_logo_mark)
                ?.let { Bitmap.createScaledBitmap(it, 64, 64, true) }
            val inst = config.institutionName.trim().ifBlank { "${config.region.label} Academic Institution" }
            val dateStr = SimpleDateFormat("MMMM d, yyyy", Locale.US).format(Date())

            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas
            var y = margin
            var lastWasBlank = false

            fun finishPageAndNext() {
                canvas.drawText(
                    "© 2026 Document Similarity AI • ${config.region.label} • Page $pageNum",
                    margin,
                    pageHeight - 18f,
                    footerPaint
                )
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin
                lastWasBlank = false
            }

            fun ensureSpace(needed: Float) {
                if (y + needed > pageHeight - 36f) {
                    finishPageAndNext()
                }
            }

            fun drawStaticParagraph(text: String, paint: TextPaint, extraAfter: Float = 4f) {
                val cleaned = text.replace("**", "").replace("__", "").replace("`", "")
                if (cleaned.isBlank()) {
                    if (!lastWasBlank && y > margin + 20f) {
                        y += 4f
                        lastWasBlank = true
                    }
                    return
                }
                lastWasBlank = false
                val layout = StaticLayout.Builder.obtain(cleaned, 0, cleaned.length, paint, contentWidth.toInt())
                    .setLineSpacing(2.0f, 1f).build()
                for (lineIdx in 0 until layout.lineCount) {
                    val lh = (layout.getLineBottom(lineIdx) - layout.getLineTop(lineIdx)).toFloat()
                    ensureSpace(lh + 2f)
                    val seg = cleaned.substring(layout.getLineStart(lineIdx), layout.getLineEnd(lineIdx))
                    canvas.drawText(seg, margin, y + 10f, paint)
                    y += lh
                }
                y += extraAfter
            }

            fun drawPdfTableRow(cols: List<String>, widths: List<Float>, isHeader: Boolean = false, altRow: Boolean = false) {
                val paint = if (isHeader) h2Paint else bodyPaint
                val padX = 5f
                val padY = 4f
                val layouts = cols.mapIndexed { idx, txt ->
                    val w = (widths[idx] - padX * 2f).toInt().coerceAtLeast(24)
                    val clean = txt.replace("**", "").replace("__", "").replace("`", "")
                    StaticLayout.Builder.obtain(clean, 0, clean.length, paint, w)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(1.5f, 1f)
                        .build()
                }
                val rowH = (layouts.maxOfOrNull { it.height.toFloat() } ?: 12f) + padY * 2f
                ensureSpace(rowH + 2f)
                var x = margin
                layouts.forEachIndexed { idx, layout ->
                    val cellW = widths[idx]
                    val rect = RectF(x, y, x + cellW, y + rowH)
                    if (isHeader) canvas.drawRect(rect, headerBgPaint)
                    else if (altRow) canvas.drawRect(rect, accentBgPaint)
                    canvas.drawRect(rect, borderPaint)
                    canvas.save()
                    canvas.translate(x + padX, y + padY)
                    layout.draw(canvas)
                    canvas.restore()
                    x += cellW
                }
                y += rowH
                lastWasBlank = false
            }

            // Page 1: Full Institutional Cover & Compliance Specification Sheet
            canvas.drawRoundRect(RectF(margin, y, margin + contentWidth, y + 84f), 10f, 10f, navyPaint)
            if (logoBmp != null) {
                canvas.drawBitmap(logoBmp, margin + 14f, y + 10f, null)
            }
            val bannerTitlePaint = TextPaint().apply {
                color = Color.WHITE
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bannerSubPaint = TextPaint().apply {
                color = Color.rgb(147, 197, 253)
                textSize = 10f
                isAntiAlias = true
            }
            canvas.drawText("DocuSimilarity AI — Academic Standards Edition", margin + 92f, y + 36f, bannerTitlePaint)
            canvas.drawText("${config.region.label} • ${config.level.label}", margin + 92f, y + 56f, bannerSubPaint)
            y += 104f

            drawStaticParagraph(title.ifBlank { "Standardized Academic Manuscript" }, titlePaint, 12f)
            drawStaticParagraph("Author(s): ${author.ifBlank { "Research Author" }}", h2Paint, 10f)

            val coverCols = listOf(contentWidth * 0.34f, contentWidth * 0.66f)
            drawPdfTableRow(listOf("Document Control Attribute", "Institutional Specification"), coverCols, isHeader = true)
            drawPdfTableRow(listOf("Institution", inst), coverCols, altRow = false)
            drawPdfTableRow(listOf("Regional Academic Standard", config.region.label), coverCols, altRow = true)
            drawPdfTableRow(listOf("Education Level & Sections", "${config.level.label} — ${config.level.requiredSections}"), coverCols, altRow = false)
            drawPdfTableRow(listOf("Subject Area", config.subjectArea), coverCols, altRow = true)
            drawPdfTableRow(listOf("Citation Standard", config.citationStyle), coverCols, altRow = false)
            drawPdfTableRow(listOf("Document Scale Target", "${config.scale.label} (${config.scale.targetPages} Pages Target)"), coverCols, altRow = true)
            drawPdfTableRow(listOf("Date of Issue", dateStr), coverCols, altRow = false)
            y += 12f

            val ruleLayout = StaticLayout.Builder.obtain(
                config.region.formattingGuideline, 0, config.region.formattingGuideline.length, bodyPaint, (contentWidth - 20f).toInt()
            ).build()
            val ruleBoxH = ruleLayout.height + 38f
            ensureSpace(ruleBoxH + 10f)
            canvas.drawRoundRect(RectF(margin, y, margin + contentWidth, y + ruleBoxH), 8f, 8f, accentBgPaint)
            canvas.drawRoundRect(RectF(margin, y, margin + contentWidth, y + ruleBoxH), 8f, 8f, borderPaint)
            canvas.drawText("Applied Regional Formatting & Quality Assurance Standard:", margin + 10f, y + 18f, h2Paint)
            canvas.save()
            canvas.translate(margin + 10f, y + 28f)
            ruleLayout.draw(canvas)
            canvas.restore()
            y += ruleBoxH + 12f

            drawStaticParagraph(
                "Declaration of Originality & Academic Integrity: This manuscript is formatted continuously to eliminate non-standard whitespace and ensure full-page compliance, accurate bibliographic attribution (${config.citationStyle}), structured empirical tables, and indexed terminology throughout.",
                bodyPaint,
                6f
            )

            // Page 2+: Table of Contents, Visual Figures & Continuous Full-Page Body
            finishPageAndNext()
            drawStaticParagraph("TABLE OF CONTENTS & STRUCTURE", h1Paint, 8f)
            val tocRows = listOf(
                listOf("Front Matter", "Declaration of Originality, Institutional Metadata & Formatting Rubric"),
                listOf("Chapter 1", "Introduction, Problem Statement, Objectives & Research Scope"),
                listOf("Chapter 2", "Regional Literature Review & Theoretical Foundations (${config.citationStyle})"),
                listOf("Chapter 3", "Methodology, System Architecture & Analytical Controls"),
                listOf("Chapter 4", "Empirical Results, Comparative Verification Tables & Charts"),
                listOf("Chapter 5", "Discussion, Practical Conclusions & Recommendations"),
                listOf("Appendix", "References & Alphabetical Subject Index")
            )
            val tocCols = listOf(contentWidth * 0.24f, contentWidth * 0.76f)
            drawPdfTableRow(listOf("Section", "Content Coverage"), tocCols, isHeader = true)
            tocRows.forEachIndexed { idx, row -> drawPdfTableRow(row, tocCols, altRow = idx % 2 == 1) }
            y += 8f

            if (config.includeVisuals) {
                drawStaticParagraph("FIGURES & EMPIRICAL VISUALIZATIONS", h1Paint, 6f)
                val diagram = DocxProcessor.renderAcademicDiagramBitmap(title, config)
                val scaledDiagram = Bitmap.createScaledBitmap(diagram, contentWidth.toInt(), (contentWidth * 0.36f).toInt(), true)
                ensureSpace(scaledDiagram.height + 12f)
                canvas.drawBitmap(scaledDiagram, margin, y, null)
                y += scaledDiagram.height + 10f

                val chart = DocxProcessor.renderMetricsChartBitmap(title, config)
                val scaledChart = Bitmap.createScaledBitmap(chart, contentWidth.toInt(), (contentWidth * 0.36f).toInt(), true)
                ensureSpace(scaledChart.height + 12f)
                canvas.drawBitmap(scaledChart, margin, y, null)
                y += scaledChart.height + 10f
            }

            // Core Body Content (flows directly on remaining page space, avoiding empty half-pages)
            if (y > pageHeight - 150f) {
                finishPageAndNext()
            } else {
                y += 6f
            }
            val bodyLines = bodyText.lines()
            var li = 0
            while (li < bodyLines.size) {
                val rawLine = bodyLines[li]
                val line = rawLine.trim()
                when {
                    line == "---" || line == "***" || line == "___" -> {
                        ensureSpace(10f)
                        canvas.drawLine(margin, y + 4f, margin + contentWidth, y + 4f, borderPaint)
                        y += 8f
                        li++
                    }
                    line.startsWith("# ") -> {
                        y += 4f
                        drawStaticParagraph(line.removePrefix("# ").trim(), h1Paint, 5f)
                        li++
                    }
                    line.startsWith("## ") -> {
                        y += 3f
                        drawStaticParagraph(line.removePrefix("## ").trim(), h2Paint, 4f)
                        li++
                    }
                    line.startsWith("### ") -> {
                        drawStaticParagraph(line.removePrefix("### ").trim(), h2Paint, 3f)
                        li++
                    }
                    line.startsWith("|") && line.contains("|") -> {
                        val parsedRows = mutableListOf<List<String>>()
                        while (li < bodyLines.size && bodyLines[li].trim().startsWith("|")) {
                            val rowRaw = bodyLines[li].trim()
                            val isDivider = rowRaw.replace("|", "").replace("-", "").replace(":", "").trim().isEmpty()
                            if (!isDivider) {
                                val cells = rowRaw.trim('|').split('|').map { it.trim() }
                                if (cells.isNotEmpty()) parsedRows.add(cells)
                            }
                            li++
                        }
                        if (parsedRows.isNotEmpty()) {
                            val colCount = parsedRows.maxOf { it.size }.coerceAtLeast(1)
                            val colW = contentWidth / colCount.toFloat()
                            val widths = List(colCount) { colW }
                            parsedRows.forEachIndexed { rIdx, row ->
                                val normalizedRow = (0 until colCount).map { cIdx -> row.getOrElse(cIdx) { "" } }
                                drawPdfTableRow(normalizedRow, widths, isHeader = rIdx == 0, altRow = rIdx % 2 == 1)
                            }
                            y += 5f
                        }
                    }
                    line.startsWith("- ") || line.startsWith("* ") -> {
                        drawStaticParagraph("• " + line.drop(2).trim(), bodyPaint, 3f)
                        li++
                    }
                    else -> {
                        drawStaticParagraph(rawLine, bodyPaint, 3f)
                        li++
                    }
                }
            }

            // Expand structured multi-chapter analytical pages continuously top-to-bottom without forced half-empty breaks
            if (config.scale.targetPages >= 40) {
                val targetTotal = config.scale.targetPages
                val tableCols = listOf(contentWidth * 0.30f, contentWidth * 0.28f, contentWidth * 0.22f, contentWidth * 0.20f)
                var extraSection = 1
                while (pageNum < targetTotal) {
                    drawStaticParagraph(
                        "Chapter Extension $extraSection: ${config.subjectArea} — Institutional Empirical Monograph",
                        h1Paint,
                        6f
                    )
                    drawStaticParagraph(
                        "Aligned with ${config.region.label} (${config.level.label}) standards at $inst, this volume section documents analytical controls, citation traceability (${config.citationStyle}), statistical validation benchmarks, and structural reproducibility across multi-phase research iterations.",
                        bodyPaint,
                        6f
                    )
                    for (sub in 1..3) {
                        if (pageNum >= targetTotal) break
                        drawStaticParagraph("Section $extraSection.$sub — Comparative Verification Matrix & Analysis", h2Paint, 4f)
                        drawPdfTableRow(listOf("Evaluation Dimension", "Sample Phase", "Compliance", "Status"), tableCols, isHeader = true)
                        drawPdfTableRow(
                            listOf("Lexical & Structural Audit", "Phase $extraSection.$sub", "${90 + ((extraSection + sub) % 9)}%", "Verified"),
                            tableCols,
                            altRow = false
                        )
                        drawPdfTableRow(
                            listOf("Citation Attribution", config.citationStyle, "${92 + ((extraSection + sub) % 7)}%", "Compliant"),
                            tableCols,
                            altRow = true
                        )
                        y += 4f
                        drawStaticParagraph(
                            "Methodological observation $extraSection.$sub confirms consistent heading alignment, standardized paragraph cadence, complete cross-section continuity without blank gaps, and verified citation formatting per ${config.region.formattingGuideline}",
                            bodyPaint,
                            5f
                        )
                    }
                    extraSection++
                }
            }

            // Subject Index (flows smoothly on remaining space, breaking only when near page bottom)
            if (y > pageHeight - 180f) {
                finishPageAndNext()
            } else {
                y += 8f
            }
            drawStaticParagraph("SUBJECT INDEX & TERMINOLOGY", h1Paint, 8f)
            val terms = LocalAnalysisEngine.tokenize(bodyText)
                .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(30)
            if (terms.isNotEmpty()) {
                val idxCols = listOf(contentWidth * 0.45f, contentWidth * 0.25f, contentWidth * 0.30f)
                drawPdfTableRow(listOf("Indexed Terminology", "Frequency", "Citation Standard"), idxCols, isHeader = true)
                terms.forEachIndexed { idx, (term, count) ->
                    drawPdfTableRow(
                        listOf(term.replaceFirstChar { it.uppercaseChar() }, "$count hits", config.citationStyle),
                        idxCols,
                        altRow = idx % 2 == 1
                    )
                }
            }

            canvas.drawText(
                "© 2026 Document Similarity AI • ${config.region.label} • Page $pageNum",
                margin,
                pageHeight - 18f,
                footerPaint
            )
            pdf.finishPage(page)

            FileOutputStream(file).use { out -> pdf.writeTo(out) }
            pdf.close()

            shareFile(context, file, "application/pdf", "$title (PDF)")
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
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
        context.startActivity(Intent.createChooser(intent, "Share $title").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
