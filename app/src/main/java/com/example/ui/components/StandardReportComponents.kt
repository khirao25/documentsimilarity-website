package com.example.ui.components

import android.webkit.WebView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.SavedReport
import com.example.domain.HighlightSeverity
import com.example.domain.HighlightedCandidateSegment
import com.example.domain.LocalAnalysisEngine
import com.example.domain.SimilarityAnalysisResult
import com.example.ui.theme.AmberHighlight
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.SidebarNavyDeep

@Composable
fun StandardSimilarityReportCard(
    result: SimilarityAnalysisResult,
    onSaveReport: () -> Unit,
    onExportPdf: () -> Unit,
    onExportHtml: () -> Unit,
    onExportDocx: () -> Unit = {}
) {
    var showFullDialog by remember { mutableStateOf(false) }
    var showInputExcerpts by remember { mutableStateOf(false) }
    val resolvedSegments = remember(result) { LocalAnalysisEngine.buildCandidateHighlightSegmentsForResult(result) }
    var expandFullCandidateInline by remember(result.metadata.reportId) {
        mutableStateOf(resolvedSegments.size <= 80)
    }

    val meta = result.metadata
    val riskLabel = LocalAnalysisEngine.classifyRiskLabel(result.overallScore, result.isExactByteMatch)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Standard Report Header Banner
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SidebarNavyDeep)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Image(
                            painter = painterResource(id = R.drawable.ds_logo_mark),
                            contentDescription = "DocuSimilarity AI official logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "DocuSimilarity AI",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "STANDARDIZED AUDIT REPORT",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF93C5FD),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = meta.reportId.ifBlank { "DSR-REPORT" },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = result.module.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${result.overallScore}% Similarity • $riskLabel",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(0xFF38BDF8)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${result.matchedPhrases.size}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = if (result.isExactByteMatch) EmeraldTertiary else Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Matches",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { result.overallScore / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = if (result.overallScore >= 75) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            // 1. Report Telemetry & Session Metadata Grid (Date, Time, IP Address, Analyst)
            ReportSectionHeader(
                icon = Icons.Filled.Schedule,
                title = "1. Report Telemetry & Session Details"
            )
            AuditMetadataTable(result = result)

            // 2. Input Data Detail Table (Master vs Candidate)
            ReportSectionHeader(
                icon = Icons.Filled.VerifiedUser,
                title = "2. Input Data Details (Master vs Candidate)"
            )
            InputDataDetailTable(
                result = result,
                showExcerpts = showInputExcerpts,
                onToggleExcerpts = { showInputExcerpts = !showInputExcerpts }
            )

            // 3. Comparison Similarity Table
            ReportSectionHeader(
                icon = Icons.Filled.TableChart,
                title = "3. Comparison Similarity Table"
            )
            ComparisonSimilarityTable(result = result)

            // 4. Live Gemini AI Executive Insight & Module Findings
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "4. Executive AI Insight & Module Findings",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = result.aiSampleInsight,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (result.moduleFindings.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        result.moduleFindings.forEach { finding ->
                            Row(verticalAlignment = Alignment.Top) {
                                Text("• ", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(finding, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // 5. Highlighted Matching Passages Table
            if (result.matchedPhrases.isNotEmpty()) {
                Text("5. Matched Passages Similarity Table (${result.matchedPhrases.size})", style = MaterialTheme.typography.titleSmall)
                MatchedPassagesTable(result = result, limit = 6)
            }

            // 6. Full Original Candidate File — Light Yellow Similarity Highlighting
            if (resolvedSegments.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "6. Full Original Candidate File — Similarity Highlighting (${resolvedSegments.size} lines)",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    if (resolvedSegments.size > 25) {
                        OutlinedButton(
                            onClick = { expandFullCandidateInline = !expandFullCandidateInline },
                            modifier = Modifier.testTag("toggle_full_candidate_inline_button")
                        ) {
                            Text(
                                text = if (expandFullCandidateInline) "Collapse" else "Show All ${resolvedSegments.size} Lines",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
                SimilarityHighlightLegend()
                CandidateHighlightPreviewBox(
                    segments = resolvedSegments,
                    maxLines = if (expandFullCandidateInline) resolvedSegments.size else 25,
                    onExpandAll = { expandFullCandidateInline = true }
                )
            }

            // Action Buttons (Full Report, Save, PDF, DOCX, HTML)
            OutlinedButton(
                onClick = { showFullDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("view_full_standard_report_button")
            ) {
                Icon(Icons.Filled.OpenInFull, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open Full Highlighted Report")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSaveReport,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_report_button")
                ) {
                    Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save")
                }
                OutlinedButton(
                    onClick = onExportPdf,
                    colors = ButtonDefaults.outlinedButtonColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_pdf_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onExportDocx,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_docx_button")
                ) {
                    Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export DOCX")
                }
                OutlinedButton(
                    onClick = onExportHtml,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_html_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share HTML")
                }
            }
        }
    }

    if (showFullDialog) {
        FullStandardReportDialog(
            result = result,
            onDismiss = { showFullDialog = false },
            onSaveReport = onSaveReport,
            onExportPdf = onExportPdf,
            onExportHtml = onExportHtml,
            onExportDocx = onExportDocx
        )
    }
}

@Composable
private fun ReportSectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun AuditMetadataTable(result: SimilarityAnalysisResult) {
    val meta = result.metadata
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
    ) {
        TableKeyValueRow("Report ID", meta.reportId.ifBlank { "DSR-LOCAL" }, highlight = true)
        HorizontalDivider(color = borderColor)
        TableKeyValueRow("Generated Date", meta.generatedDate.ifBlank { "-" }, highlight = false)
        HorizontalDivider(color = borderColor)
        TableKeyValueRow("Generated Time", "${meta.generatedTime} ${meta.timezoneLabel}".trim(), highlight = true)
        HorizontalDivider(color = borderColor)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(0.38f), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(4.dp))
                Text("IP Address", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            }
            Text(
                text = meta.ipAddress.ifBlank { "127.0.0.1" },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(0.62f)
            )
        }
        HorizontalDivider(color = borderColor)
        TableKeyValueRow(
            "Analyst / Account",
            buildString {
                append(meta.analystName.ifBlank { "Researcher" })
                if (meta.analystEmail.isNotBlank()) append(" (${meta.analystEmail})")
            },
            highlight = true
        )
    }
}

@Composable
private fun TableKeyValueRow(label: String, value: String, highlight: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (highlight) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.surface
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(0.62f)
        )
    }
}

@Composable
private fun InputDataDetailTable(
    result: SimilarityAnalysisResult,
    showExcerpts: Boolean,
    onToggleExcerpts: () -> Unit
) {
    val m = result.masterDetail
    val c = result.candidateDetail
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text("Attribute", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.28f))
            Text("Master", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.36f))
            Text("Candidate", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.36f))
        }
        HorizontalDivider(color = borderColor)
        ThreeColTableRow("Name", m.name.ifBlank { result.masterName }, c.name.ifBlank { result.candidateName }, alt = false)
        HorizontalDivider(color = borderColor)
        ThreeColTableRow("Source", m.sourceLabel, c.sourceLabel, alt = true)
        HorizontalDivider(color = borderColor)
        ThreeColTableRow("Tokens", "${m.wordCount} (${m.uniqueWordCount} uniq)", "${c.wordCount} (${c.uniqueWordCount} uniq)", alt = false)
        HorizontalDivider(color = borderColor)
        ThreeColTableRow("Lines / Chars", "${m.lineCount}L / ${m.charCount}C", "${c.lineCount}L / ${c.charCount}C", alt = true)
        HorizontalDivider(color = borderColor)
        ThreeColTableRow("SHA-256", m.sha256Full.take(12).ifBlank { "-" } + "…", c.sha256Full.take(12).ifBlank { "-" } + "…", alt = false)
        HorizontalDivider(color = borderColor)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExcerpts)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (showExcerpts) "Hide Input Data Excerpts" else "Inspect Input Data Excerpts",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Icon(
                imageVector = if (showExcerpts) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        AnimatedVisibility(visible = showExcerpts) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Master Excerpt:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = m.previewExcerpt.ifBlank { "No text excerpt captured." },
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(8.dp)
                )
                Text("Candidate Excerpt:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = c.previewExcerpt.ifBlank { "No text excerpt captured." },
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(8.dp)
                )
            }
        }
    }
}

@Composable
private fun ThreeColTableRow(col1: String, col2: String, col3: String, alt: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (alt) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surface)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = col1,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.28f)
        )
        Text(
            text = col2,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.36f).padding(end = 4.dp)
        )
        Text(
            text = col3,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.36f)
        )
    }
}

@Composable
private fun ComparisonSimilarityTable(result: SimilarityAnalysisResult) {
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val rows = result.comparisonTable
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text("Metric", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.42f))
            Text("Value", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.26f))
            Text("Status", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.32f))
        }
        rows.forEachIndexed { idx, row ->
            HorizontalDivider(color = borderColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        else MaterialTheme.colorScheme.surface
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(0.42f).padding(end = 4.dp)) {
                    Text(row.metric, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text(row.benchmark, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = row.scoreOrValue,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(0.26f).padding(end = 4.dp)
                )
                Text(
                    text = row.status,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(0.32f)
                )
            }
        }
    }
}

@Composable
private fun MatchedPassagesTable(result: SimilarityAnalysisResult, limit: Int) {
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val itemsToShow = result.matchedPhrases.take(limit)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Text("#", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(24.dp))
            Text("Matched Phrase", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("Score / Hits", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        itemsToShow.forEachIndexed { idx, phrase ->
            HorizontalDivider(color = borderColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        else MaterialTheme.colorScheme.surface
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${idx + 1}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(24.dp))
                Box(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = phrase.phrase,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF0F172A),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(AmberHighlight.copy(alpha = 0.8f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = "${phrase.confidencePercent}% (x${phrase.occurrences})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SimilarityHighlightLegend() {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LegendChip(color = Color(0xFFFEE2E2), label = "Light Red: Unacceptable (>=70%)")
        LegendChip(color = Color(0xFFFEF9C3), label = "Light Yellow: Matching (35–69%)")
        LegendChip(color = Color(0xFFDCFCE7), label = "Light Green: Acceptable (<35%)")
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Surface(
        color = color,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(8.dp))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF0F172A),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun buildHighlightedAnnotatedLine(
    rawText: String,
    matchedSpans: List<IntRange>,
    rowSeverity: HighlightSeverity
): AnnotatedString {
    if (rawText.isEmpty()) return AnnotatedString(" ")
    if (matchedSpans.isEmpty()) return AnnotatedString(rawText)
    // Always highlight matching tokens/phrases clearly in Light Yellow
    val lightYellowHighlight = if (rowSeverity == HighlightSeverity.MATCHING_YELLOW) {
        Color(0xFFFEF08A)
    } else {
        Color(0xFFFEF9C3)
    }
    return buildAnnotatedString {
        append(rawText)
        matchedSpans.forEach { range ->
            val start = range.first.coerceIn(0, rawText.length)
            val end = (range.last + 1).coerceIn(start, rawText.length)
            if (end > start) {
                addStyle(
                    style = SpanStyle(
                        background = lightYellowHighlight,
                        color = Color(0xFF0F172A),
                        fontWeight = FontWeight.SemiBold
                    ),
                    start = start,
                    end = end
                )
            }
        }
    }
}

@Composable
private fun CandidateHighlightPreviewBox(
    segments: List<HighlightedCandidateSegment>,
    maxLines: Int,
    onExpandAll: (() -> Unit)? = null
) {
    val visible = segments.take(maxLines)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
    ) {
        visible.forEach { seg ->
            val bg = when (seg.severity) {
                HighlightSeverity.UNACCEPTABLE_RED -> Color(0xFFFEE2E2)
                HighlightSeverity.MATCHING_YELLOW -> Color(0xFFFEF9C3)
                HighlightSeverity.ACCEPTABLE_GREEN -> Color(0xFFDCFCE7)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bg)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "L${seg.lineNumber} (${seg.matchPercent}%)",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF475569),
                    modifier = Modifier.width(68.dp)
                )
                Text(
                    text = buildHighlightedAnnotatedLine(seg.text, seg.matchedSpans, seg.severity),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF0F172A),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (segments.size > maxLines) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .let { base ->
                        if (onExpandAll != null) base.clickable(onClick = onExpandAll) else base
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "+ ${segments.size - maxLines} more lines — Tap to show full original Candidate file (also included in PDF / DOCX)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullStandardReportDialog(
    result: SimilarityAnalysisResult,
    onDismiss: () -> Unit,
    onSaveReport: () -> Unit,
    onExportPdf: () -> Unit,
    onExportHtml: () -> Unit,
    onExportDocx: () -> Unit = {}
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.ds_logo_mark),
                                contentDescription = "DocuSimilarity AI logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(7.dp))
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "DocuSimilarity AI Audit Report",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Close report")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = SidebarNavyDeep,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White
                    )
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ReportSectionHeader(Icons.Filled.Schedule, "1. Report Control & Network Telemetry")
                AuditMetadataTable(result = result)

                ReportSectionHeader(Icons.Filled.VerifiedUser, "2. Complete Input Data Specification")
                InputDataDetailTable(
                    result = result,
                    showExcerpts = true,
                    onToggleExcerpts = {}
                )

                ReportSectionHeader(Icons.Filled.TableChart, "3. Comparison Similarity Table")
                ComparisonSimilarityTable(result = result)

                ReportSectionHeader(Icons.Filled.AutoAwesome, "4. Executive AI Insight & Module Findings")
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(result.aiSampleInsight, style = MaterialTheme.typography.bodyMedium)
                        result.moduleFindings.forEach { f ->
                            Text("• $f", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                if (result.matchedPhrases.isNotEmpty()) {
                    ReportSectionHeader(Icons.Filled.TableChart, "5. Full Matched Passages Table (${result.matchedPhrases.size})")
                    MatchedPassagesTable(result = result, limit = result.matchedPhrases.size)
                }

                val fullSegments = LocalAnalysisEngine.buildCandidateHighlightSegmentsForResult(result)
                if (fullSegments.isNotEmpty()) {
                    ReportSectionHeader(
                        Icons.Filled.TableChart,
                        "6. Full Original Candidate File — Light Yellow Highlighting (${fullSegments.size} lines)"
                    )
                    SimilarityHighlightLegend()
                    CandidateHighlightPreviewBox(
                        segments = fullSegments,
                        maxLines = fullSegments.size
                    )
                }

                if (result.diffPreview.isNotEmpty()) {
                    ReportSectionHeader(Icons.Filled.TableChart, "7. Line-by-Line Comparison Diff (${result.diffPreview.size})")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        result.diffPreview.forEach { diff ->
                            val bg = when (diff.prefix) {
                                "+" -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                                "-" -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            }
                            Text(
                                text = "${diff.prefix} ${diff.text}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(bg)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = onSaveReport, modifier = Modifier.weight(1f)) {
                        Text("Save Cloud")
                    }
                    OutlinedButton(onClick = onExportPdf, modifier = Modifier.weight(1f)) {
                        Text("PDF")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onExportDocx, modifier = Modifier.weight(1f)) {
                        Text("Export DOCX")
                    }
                    OutlinedButton(onClick = onExportHtml, modifier = Modifier.weight(1f)) {
                        Text("Export HTML")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedReportViewerDialog(
    report: SavedReport,
    onDismiss: () -> Unit,
    onSharePdf: () -> Unit,
    onShareHtml: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = report.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Close report viewer")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = SidebarNavyDeep,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White
                    )
                )
            },
            bottomBar = {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(onClick = onSharePdf, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share PDF")
                        }
                        Button(onClick = onShareHtml, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share HTML")
                        }
                    }
                }
            }
        ) { padding ->
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        tag = report.reportHtml
                        loadDataWithBaseURL(null, report.reportHtml, "text/html", "utf-8", null)
                    }
                },
                update = { webView ->
                    if (webView.tag != report.reportHtml) {
                        webView.tag = report.reportHtml
                        webView.loadDataWithBaseURL(null, report.reportHtml, "text/html", "utf-8", null)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            )
        }
    }
}
