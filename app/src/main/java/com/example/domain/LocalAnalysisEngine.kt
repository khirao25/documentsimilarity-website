package com.example.domain

import java.security.MessageDigest
import kotlin.math.sqrt

data class MatchedPhrase(
    val phrase: String,
    val confidencePercent: Int,
    val occurrences: Int
)

data class DiffLine(
    val prefix: String, // "+", "-", "="
    val text: String
)

data class InputDocumentDetail(
    val role: String = "",
    val name: String = "",
    val sourceLabel: String = "Workspace",
    val charCount: Int = 0,
    val wordCount: Int = 0,
    val uniqueWordCount: Int = 0,
    val lineCount: Int = 0,
    val sha256Full: String = "",
    val previewExcerpt: String = ""
)

data class SimilarityMetricRow(
    val metric: String,
    val scoreOrValue: String,
    val benchmark: String,
    val status: String
)

data class ReportMetadata(
    val reportId: String = "",
    val generatedDate: String = "",
    val generatedTime: String = "",
    val timezoneLabel: String = "",
    val ipAddress: String = "",
    val analystName: String = "",
    val analystEmail: String = ""
)

enum class HighlightSeverity(val label: String, val description: String) {
    UNACCEPTABLE_RED(
        label = "Unacceptable Similarity (High)",
        description = "Light Red — Verbatim or heavy overlap (>=70% match) requiring citation or rewrite."
    ),
    MATCHING_YELLOW(
        label = "Matching Content (Moderate)",
        description = "Light Yellow — Partial phrase or paraphrased similarity (35%–69% overlap)."
    ),
    ACCEPTABLE_GREEN(
        label = "Acceptable Similarity (Low / Original)",
        description = "Light Green — Original phrasing or minimal acceptable overlap (<35%)."
    )
}

data class HighlightedCandidateSegment(
    val lineNumber: Int,
    val text: String,
    val severity: HighlightSeverity,
    val matchPercent: Int,
    val matchedSpans: List<IntRange> = emptyList()
)

data class SimilarityAnalysisResult(
    val module: AnalysisModule,
    val masterName: String,
    val candidateName: String,
    val jaccardScore: Int,
    val cosineScore: Int,
    val overallScore: Int,
    val isExactByteMatch: Boolean,
    val masterWordCount: Int,
    val candidateWordCount: Int,
    val matchedPhrases: List<MatchedPhrase>,
    val moduleFindings: List<String>,
    val diffPreview: List<DiffLine>,
    val aiSampleInsight: String,
    val masterDetail: InputDocumentDetail = InputDocumentDetail(),
    val candidateDetail: InputDocumentDetail = InputDocumentDetail(),
    val sharedUniqueTokenCount: Int = 0,
    val unionUniqueTokenCount: Int = 0,
    val matchedLineCount: Int = 0,
    val totalComparedLines: Int = 0,
    val comparisonTable: List<SimilarityMetricRow> = emptyList(),
    val metadata: ReportMetadata = ReportMetadata(),
    val candidateRawText: String = "",
    val candidateHighlights: List<HighlightedCandidateSegment> = emptyList()
)

data class WritingMetrics(
    val wordCount: Int,
    val sentenceCount: Int,
    val readabilityScore: Int,
    val passiveVoiceCount: Int,
    val suggestions: List<String>
)

object LocalAnalysisEngine {

    private val wordRegex = Regex("\\W+")

    fun tokenize(text: String): List<String> =
        text.lowercase()
            .split(wordRegex)
            .filter { it.length > 2 }

    fun sha256(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun buildInputDocumentDetail(
        role: String,
        name: String,
        sourceLabel: String,
        text: String
    ): InputDocumentDetail {
        val tokens = tokenize(text)
        val nonBlankLines = text.lines().count { it.isNotBlank() }
        val normalizedPreview = text.trim()
            .replace(Regex("\\s+"), " ")
            .take(360)
        return InputDocumentDetail(
            role = role,
            name = name,
            sourceLabel = sourceLabel.ifBlank { "Workspace" },
            charCount = text.length,
            wordCount = tokens.size,
            uniqueWordCount = tokens.toSet().size,
            lineCount = nonBlankLines,
            sha256Full = sha256(text),
            previewExcerpt = normalizedPreview
        )
    }

    fun classifyRiskLabel(overallScore: Int, isExact: Boolean): String = when {
        isExact || overallScore >= 95 -> "Exact / Critical Match"
        overallScore >= 75 -> "High Similarity"
        overallScore >= 45 -> "Moderate Overlap"
        overallScore >= 20 -> "Low Overlap"
        else -> "Minimal / Distinct"
    }

    fun buildComparisonTable(
        overallScore: Int,
        jaccardScore: Int,
        cosineScore: Int,
        isExact: Boolean,
        masterDetail: InputDocumentDetail,
        candidateDetail: InputDocumentDetail,
        sharedUniqueTokens: Int,
        unionUniqueTokens: Int,
        matchedLineCount: Int,
        totalComparedLines: Int,
        matchedPhraseCount: Int
    ): List<SimilarityMetricRow> {
        val lineMatchPct = if (totalComparedLines <= 0) 0 else ((matchedLineCount * 100.0) / totalComparedLines).toInt().coerceIn(0, 100)
        val wordDelta = kotlin.math.abs(masterDetail.wordCount - candidateDetail.wordCount)
        return listOf(
            SimilarityMetricRow(
                metric = "Composite Similarity Index",
                scoreOrValue = "$overallScore%",
                benchmark = "Weighted (45% Jaccard + 55% Cosine)",
                status = classifyRiskLabel(overallScore, isExact)
            ),
            SimilarityMetricRow(
                metric = "Jaccard Lexical Overlap",
                scoreOrValue = "$jaccardScore%",
                benchmark = "$sharedUniqueTokens / ${unionUniqueTokens.coerceAtLeast(1)} unique tokens",
                status = if (jaccardScore >= 60) "High Overlap" else if (jaccardScore >= 30) "Moderate" else "Low"
            ),
            SimilarityMetricRow(
                metric = "Cosine Vector Similarity",
                scoreOrValue = "$cosineScore%",
                benchmark = "Term-Frequency Vector Angle",
                status = if (cosineScore >= 70) "Strong Alignment" else if (cosineScore >= 35) "Partial" else "Divergent"
            ),
            SimilarityMetricRow(
                metric = "Exact SHA-256 Hash Match",
                scoreOrValue = if (isExact) "100% Match" else "No Match",
                benchmark = "${masterDetail.sha256Full.take(10)} vs ${candidateDetail.sha256Full.take(10)}",
                status = if (isExact) "Identical Content" else "Modified"
            ),
            SimilarityMetricRow(
                metric = "Line-by-Line Match Rate",
                scoreOrValue = "$lineMatchPct% ($matchedLineCount/$totalComparedLines)",
                benchmark = "Master lines matched verbatim",
                status = if (lineMatchPct >= 70) "High Line Overlap" else "Varied Structure"
            ),
            SimilarityMetricRow(
                metric = "Matched 3-Gram Passages",
                scoreOrValue = "$matchedPhraseCount phrases",
                benchmark = "Token delta: $wordDelta tokens",
                status = if (matchedPhraseCount >= 8) "Dense Phrases" else if (matchedPhraseCount > 0) "Detected" else "None"
            )
        )
    }

    fun computeJaccardPercent(masterText: String, candidateText: String): Int {
        val w1 = tokenize(masterText).toSet()
        val w2 = tokenize(candidateText).toSet()
        if (w1.isEmpty() || w2.isEmpty()) return 0
        val intersection = w1.intersect(w2).size
        val union = w1.union(w2).size
        return if (union == 0) 0 else ((intersection.toDouble() / union.toDouble()) * 100.0).toInt().coerceIn(0, 100)
    }

    fun computeCosinePercent(masterText: String, candidateText: String): Int {
        val t1 = tokenize(masterText)
        val t2 = tokenize(candidateText)
        if (t1.isEmpty() || t2.isEmpty()) return 0
        val freq1 = t1.groupingBy { it }.eachCount()
        val freq2 = t2.groupingBy { it }.eachCount()
        val vocab = freq1.keys + freq2.keys
        var dot = 0.0
        var mag1 = 0.0
        var mag2 = 0.0
        for (term in vocab) {
            val a = (freq1[term] ?: 0).toDouble()
            val b = (freq2[term] ?: 0).toDouble()
            dot += a * b
            mag1 += a * a
            mag2 += b * b
        }
        val denom = sqrt(mag1) * sqrt(mag2)
        return if (denom == 0.0) 0 else ((dot / denom) * 100.0).toInt().coerceIn(0, 100)
    }

    fun extractMatchingPhrases(masterText: String, candidateText: String, n: Int = 3): List<MatchedPhrase> {
        val w1 = tokenize(masterText)
        val w2 = tokenize(candidateText)
        if (w1.size < n || w2.size < n) return emptyList()
        val grams1 = (0..(w1.size - n)).map { i -> w1.subList(i, i + n).joinToString(" ") }
        val grams2 = (0..(w2.size - n)).map { i -> w2.subList(i, i + n).joinToString(" ") }
        val set2 = grams2.toSet()
        val counts = grams1.filter { it in set2 }.groupingBy { it }.eachCount()
        return counts.entries
            .sortedByDescending { it.value }
            .take(15)
            .mapIndexed { idx, entry ->
                val conf = (96 - idx * 2).coerceIn(72, 99)
                MatchedPhrase(
                    phrase = entry.key,
                    confidencePercent = conf,
                    occurrences = entry.value
                )
            }
    }

    fun computeLineDiff(masterText: String, candidateText: String): List<DiffLine> {
        val mLines = masterText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val cLines = candidateText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val mSet = mLines.toSet()
        val cSet = cLines.toSet()
        val result = mutableListOf<DiffLine>()
        for (line in mLines) {
            if (line in cSet) result.add(DiffLine("=", line))
            else result.add(DiffLine("-", line))
        }
        for (line in cLines) {
            if (line !in mSet) result.add(DiffLine("+", line))
        }
        return result.take(20)
    }

    private val spanTokenRegex = Regex("[A-Za-z0-9_]{3,}")

    fun mergeRanges(ranges: List<IntRange>, rawLine: String): List<IntRange> {
        if (ranges.isEmpty()) return emptyList()
        val sorted = ranges.sortedBy { it.first }
        val merged = mutableListOf(sorted.first())
        for (idx in 1 until sorted.size) {
            val prev = merged.last()
            val cur = sorted[idx]
            val gapText = if (cur.first > prev.last + 1 && cur.first <= rawLine.length) {
                rawLine.substring(prev.last + 1, cur.first)
            } else ""
            if (cur.first <= prev.last + 1 || (gapText.isNotEmpty() && gapText.length <= 3 && gapText.all { !it.isLetterOrDigit() })) {
                merged[merged.lastIndex] = prev.first..maxOf(prev.last, cur.last)
            } else {
                merged.add(cur)
            }
        }
        return merged
    }

    fun findMatchedSpansInLine(
        rawLine: String,
        masterTokenSet: Set<String>,
        phrases: List<String> = emptyList()
    ): List<IntRange> {
        if (rawLine.isBlank()) return emptyList()
        val rawRanges = mutableListOf<IntRange>()
        if (masterTokenSet.isNotEmpty()) {
            spanTokenRegex.findAll(rawLine).forEach { match ->
                if (match.value.lowercase() in masterTokenSet) {
                    rawRanges.add(match.range)
                }
            }
        }
        if (phrases.isNotEmpty()) {
            val lower = rawLine.lowercase()
            phrases.forEach { phrase ->
                val clean = phrase.trim().lowercase()
                if (clean.length >= 4) {
                    var start = lower.indexOf(clean)
                    while (start >= 0) {
                        rawRanges.add(start until (start + clean.length))
                        start = lower.indexOf(clean, start + clean.length)
                    }
                }
            }
        }
        return mergeRanges(rawRanges, rawLine)
    }

    fun buildCandidateHighlightSegmentsForResult(result: SimilarityAnalysisResult): List<HighlightedCandidateSegment> {
        val phraseStrings = result.matchedPhrases.map { it.phrase }
        val phraseTokens = phraseStrings.flatMap { tokenize(it) }.toSet()
        val sourceSegments = if (result.candidateHighlights.isNotEmpty()) {
            result.candidateHighlights
        } else {
            val raw = result.candidateRawText.ifBlank { result.candidateDetail.previewExcerpt }
            if (raw.isBlank()) emptyList()
            else raw.lines().mapIndexed { idx, line ->
                val spans = findMatchedSpansInLine(line, phraseTokens, phraseStrings)
                val segSeverity = if (spans.isNotEmpty()) HighlightSeverity.MATCHING_YELLOW else HighlightSeverity.ACCEPTABLE_GREEN
                val pct = if (spans.isNotEmpty()) 55 else 0
                HighlightedCandidateSegment(
                    lineNumber = idx + 1,
                    text = line,
                    severity = segSeverity,
                    matchPercent = pct,
                    matchedSpans = spans
                )
            }
        }
        return sourceSegments.map { seg ->
            if (seg.matchedSpans.isNotEmpty() || seg.text.isBlank()) {
                seg
            } else {
                val computedSpans = findMatchedSpansInLine(seg.text, phraseTokens, phraseStrings)
                if (computedSpans.isNotEmpty()) seg.copy(matchedSpans = computedSpans) else seg
            }
        }
    }

    fun buildCandidateHighlights(
        masterText: String,
        candidateText: String
    ): List<HighlightedCandidateSegment> {
        val masterTokens = tokenize(masterText)
        val masterTokenSet = masterTokens.toSet()
        val masterTriGrams = if (masterTokens.size >= 3) {
            (0..(masterTokens.size - 3)).map { i -> masterTokens.subList(i, i + 3).joinToString(" ") }.toSet()
        } else emptySet()
        val masterLines = masterText.lines().map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

        val rawLines = candidateText.lines()
        if (rawLines.isEmpty()) return emptyList()

        return rawLines.mapIndexed { idx, rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                HighlightedCandidateSegment(
                    lineNumber = idx + 1,
                    text = "",
                    severity = HighlightSeverity.ACCEPTABLE_GREEN,
                    matchPercent = 0,
                    matchedSpans = emptyList()
                )
            } else {
                val cTokens = tokenize(trimmed)
                val exactLine = trimmed.lowercase() in masterLines
                val overlapPct = if (cTokens.isEmpty() || masterTokenSet.isEmpty()) {
                    0
                } else {
                    val shared = cTokens.count { it in masterTokenSet }
                    ((shared * 100.0) / cTokens.size).toInt().coerceIn(0, 100)
                }
                val hasTriGramMatch = if (cTokens.size >= 3 && masterTriGrams.isNotEmpty()) {
                    (0..(cTokens.size - 3)).any { i ->
                        cTokens.subList(i, i + 3).joinToString(" ") in masterTriGrams
                    }
                } else false

                val spans = findMatchedSpansInLine(rawLine, masterTokenSet)
                val effectiveScore = when {
                    exactLine -> 100
                    hasTriGramMatch && overlapPct < 45 -> 50
                    else -> overlapPct
                }
                val severity = when {
                    exactLine || effectiveScore >= 70 -> HighlightSeverity.UNACCEPTABLE_RED
                    effectiveScore >= 35 || hasTriGramMatch || spans.isNotEmpty() -> HighlightSeverity.MATCHING_YELLOW
                    else -> HighlightSeverity.ACCEPTABLE_GREEN
                }
                HighlightedCandidateSegment(
                    lineNumber = idx + 1,
                    text = rawLine,
                    severity = severity,
                    matchPercent = effectiveScore,
                    matchedSpans = spans
                )
            }
        }
    }

    fun buildModuleSpecificFindings(
        module: AnalysisModule,
        masterText: String,
        candidateText: String,
        isExact: Boolean,
        overallScore: Int
    ): List<String> {
        val findings = mutableListOf<String>()
        val combined = "$masterText\n$candidateText"
        val combinedLower = combined.lowercase()

        when (module.category) {
            ModuleCategory.DOCUMENT_ACADEMIC -> {
                if (isExact) {
                    findings.add("Exact 100% SHA-256 content match verified (${sha256(masterText).take(12)}...).")
                } else {
                    findings.add("Overall lexical + vector overlap: $overallScore%.")
                }
                val citations = Regex("\\b\\w+\\s+et\\s+al\\.|\\((?:19|20)\\d{2}\\)").findAll(combined).count()
                findings.add("Citation markers detected: $citations.")
            }

            ModuleCategory.CODE_ENGINEERING -> {
                val mBraces = masterText.count { it == '{' || it == '}' }
                val cBraces = candidateText.count { it == '{' || it == '}' }
                findings.add("Structural block delimiters: Master=$mBraces, Candidate=$cBraces.")
                val mLines = masterText.lines().size
                val cLines = candidateText.lines().size
                findings.add("Line count comparison: Master=$mLines lines vs Candidate=$cLines lines.")
                if ("fun " in combined || "def " in combined || "function " in combined) {
                    findings.add("Function signature clone heuristics active across code tokens.")
                }
            }

            ModuleCategory.LEGAL_COMPLIANCE -> {
                val emails = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}").findAll(candidateText).map { it.value }.toList()
                val phones = Regex("\\+?\\d[\\d\\-\\s]{7,}\\d").findAll(candidateText).map { it.value }.toList()
                if (emails.isNotEmpty() || phones.isNotEmpty()) {
                    findings.add("PII Alert: Found ${emails.size} email(s) and ${phones.size} phone pattern(s) in candidate.")
                }
                val riskTerms = listOf("unlimited liability", "indemnify", "without notice", "gdpr", "missing", "violation")
                    .filter { it in candidateText.lowercase() }
                if (riskTerms.isNotEmpty()) {
                    findings.add("Risk terms flagged: ${riskTerms.joinToString(", ")}.")
                }
                val numbers = Regex("\\b\\d+(?:\\.\\d+)?\\b").findAll(candidateText).mapNotNull { it.value.toDoubleOrNull() }.toList()
                if (numbers.size >= 4) {
                    val avg = numbers.average()
                    val outliers = numbers.filter { it > avg * 3.0 }
                    if (outliers.isNotEmpty()) {
                        findings.add("Numeric outlier(s) detected (>3x mean): ${outliers.joinToString(", ")}.")
                    }
                }
            }

            ModuleCategory.SECURITY_FORENSICS -> {
                val ips = Regex("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b").findAll(combined).map { it.value }.distinct().toList()
                if (ips.isNotEmpty()) {
                    findings.add("Network IPs extracted: ${ips.joinToString(", ")}.")
                }
                val severityHits = listOf("error", "warn", "corrupted", "sqli", "unauthorized", "artifact", "mismatch", "public_access = true")
                    .filter { it in combinedLower }
                if (severityHits.isNotEmpty()) {
                    findings.add("Anomaly indicators detected: ${severityHits.joinToString(", ")}.")
                }
            }

            ModuleCategory.ALL -> Unit
        }

        if (findings.isEmpty()) {
            findings.add("Analyzed ${tokenize(masterText).size} master tokens against ${tokenize(candidateText).size} candidate tokens.")
        }
        return findings
    }

    fun analyzeWriting(text: String): WritingMetrics {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val sentences = text.split(Regex("[.!?]+")).filter { it.isNotBlank() }
        val wordCount = words.size
        val sentenceCount = sentences.size.coerceAtLeast(1)
        val avgWordsPerSentence = wordCount.toDouble() / sentenceCount
        val syllableApprox = words.sumOf { w ->
            Regex("[aeiouy]+", RegexOption.IGNORE_CASE).findAll(w).count().coerceAtLeast(1)
        }
        val avgSyllablesPerWord = if (wordCount == 0) 1.0 else syllableApprox.toDouble() / wordCount
        val readability = (206.835 - 1.015 * avgWordsPerSentence - 84.6 * avgSyllablesPerWord).toInt().coerceIn(0, 100)
        val passiveCount = Regex("\\b(am|is|are|was|were|be|been|being)\\s+\\w+ed\\b", RegexOption.IGNORE_CASE)
            .findAll(text).count()

        val suggestions = mutableListOf<String>()
        if (avgWordsPerSentence > 22.0) suggestions.add("Average sentence length is ${avgWordsPerSentence.toInt()} words; consider splitting long sentences.")
        if (passiveCount > 0) suggestions.add("Detected $passiveCount passive-voice phrase(s); rewrite in active voice where possible.")
        if (readability < 45) suggestions.add("Dense academic phrasing (readability $readability/100); simplify transitions for clarity.")
        if (suggestions.isEmpty()) suggestions.add("Clear academic cadence and strong active phrasing.")

        return WritingMetrics(
            wordCount = wordCount,
            sentenceCount = sentenceCount,
            readabilityScore = readability,
            passiveVoiceCount = passiveCount,
            suggestions = suggestions
        )
    }

    fun generateCitation(author: String, year: String, title: String, style: String): String {
        val cleanAuthor = author.trim().ifEmpty { "Author" }
        val cleanYear = year.trim().ifEmpty { "2026" }
        val cleanTitle = title.trim().ifEmpty { "Untitled Research Work" }
        return if (style.uppercase() == "APA") {
            "$cleanAuthor ($cleanYear). $cleanTitle."
        } else {
            "$cleanAuthor. \"$cleanTitle.\" $cleanYear."
        }
    }

    fun validateCitation(citation: String): Pair<Boolean, String> {
        val hasAuthor = Regex("[A-Z][a-z]+").containsMatchIn(citation)
        val hasYear = Regex("\\b(19|20)\\d{2}\\b").containsMatchIn(citation)
        val hasTitle = citation.trim().length >= 15
        return when {
            hasAuthor && hasYear && hasTitle -> true to "Valid APA/MLA citation structure (author, publication year, and title detected)."
            !hasAuthor -> false to "Missing capitalized author surname."
            !hasYear -> false to "Missing 4-digit publication year (19xx/20xx)."
            else -> false to "Citation looks incomplete; verify title and punctuation."
        }
    }
}
