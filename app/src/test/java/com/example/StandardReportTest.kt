package com.example

import com.example.domain.AnalysisModuleRegistry
import com.example.domain.LocalAnalysisEngine
import com.example.domain.MatchedPhrase
import com.example.domain.SimilarityAnalysisResult
import com.example.ui.screens.ACCOUNT_DELETION_URL
import com.example.ui.screens.ASSETLINKS_URL
import com.example.ui.screens.OFFICIAL_DOMAIN_URL
import com.example.ui.screens.PRIVACY_POLICY_URL
import com.example.ui.screens.buildAssetLinksJson
import com.example.ui.screens.buildStandaloneAccountDeletionHtml
import com.example.ui.screens.buildStandaloneLandingHtml
import com.example.ui.screens.buildStandalonePrivacyPolicyHtml
import com.example.util.NetworkTelemetry
import com.example.util.ReportExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StandardReportTest {

    @Test
    fun `standard html report contains telemetry input details and comparison similarity table`() {
        val module = AnalysisModuleRegistry.modules.first()
        val masterText = module.sampleMasterText
        val candidateText = module.sampleCandidateText
        val masterDetail = LocalAnalysisEngine.buildInputDocumentDetail(
            role = "Master",
            name = module.sampleMasterName,
            sourceLabel = "Device File",
            text = masterText
        )
        val candidateDetail = LocalAnalysisEngine.buildInputDocumentDetail(
            role = "Candidate",
            name = module.sampleCandidateName,
            sourceLabel = "Paste",
            text = candidateText
        )
        val jaccard = LocalAnalysisEngine.computeJaccardPercent(masterText, candidateText)
        val cosine = LocalAnalysisEngine.computeCosinePercent(masterText, candidateText)
        val overall = ((jaccard * 0.45) + (cosine * 0.55)).toInt()
        val table = LocalAnalysisEngine.buildComparisonTable(
            overallScore = overall,
            jaccardScore = jaccard,
            cosineScore = cosine,
            isExact = false,
            masterDetail = masterDetail,
            candidateDetail = candidateDetail,
            sharedUniqueTokens = 18,
            unionUniqueTokens = 28,
            matchedLineCount = 2,
            totalComparedLines = 4,
            matchedPhraseCount = 3
        )
        val metadata = NetworkTelemetry.buildReportMetadata(
            analystName = "Gajanan",
            analystEmail = "gajanankhirao@gmail.com",
            ipAddress = "203.0.113.45 (Local: 10.0.2.15)"
        )
        val result = SimilarityAnalysisResult(
            module = module,
            masterName = module.sampleMasterName,
            candidateName = module.sampleCandidateName,
            jaccardScore = jaccard,
            cosineScore = cosine,
            overallScore = overall,
            isExactByteMatch = false,
            masterWordCount = masterDetail.wordCount,
            candidateWordCount = candidateDetail.wordCount,
            matchedPhrases = listOf(MatchedPhrase("neural semantic embeddings", 96, 1)),
            moduleFindings = listOf("High contextual alignment across methodology section."),
            diffPreview = LocalAnalysisEngine.computeLineDiff(masterText, candidateText),
            aiSampleInsight = "Strong semantic overlap with minor phrasing variations.",
            masterDetail = masterDetail,
            candidateDetail = candidateDetail,
            sharedUniqueTokenCount = 18,
            unionUniqueTokenCount = 28,
            matchedLineCount = 2,
            totalComparedLines = 4,
            comparisonTable = table,
            metadata = metadata
        )

        val highlights = LocalAnalysisEngine.buildCandidateHighlights(masterText, candidateText)
        val resultWithHighlights = result.copy(
            candidateRawText = candidateText,
            candidateHighlights = highlights
        )
        val html = ReportExporter.buildHtmlReport("Audit Test", "Gajanan", resultWithHighlights, "gajanankhirao@gmail.com")
        assertEquals(6, table.size)
        assertTrue(metadata.reportId.startsWith("DSR-"))
        assertTrue(html.contains(metadata.reportId))
        assertTrue(html.contains(metadata.generatedDate))
        assertTrue(html.contains(metadata.generatedTime))
        assertTrue(html.contains("203.0.113.45 (Local: 10.0.2.15)"))
        assertTrue(html.contains("Input Data Detail Specification"))
        assertTrue(html.contains("Comparison Similarity Table"))
        assertTrue(html.contains(masterDetail.sha256Full))
        assertTrue(html.contains("neural semantic embeddings"))
        assertTrue(highlights.size == candidateText.lines().size)
        assertTrue(html.contains("""<mark class="sim-yellow">"""))
        assertTrue(html.contains("https://documentsimilarity.com"))
        candidateText.lines().filter { it.isNotBlank() }.forEach { line ->
            val words = LocalAnalysisEngine.tokenize(line)
            if (words.isNotEmpty()) {
                assertTrue(html.contains(words.first(), ignoreCase = true))
            }
        }
    }

    @Test
    fun `custom domain urls html pages and assetlinks match documentsimilarity com`() {
        assertEquals("https://documentsimilarity.com", OFFICIAL_DOMAIN_URL)
        assertEquals("https://documentsimilarity.com/privacy-policy", PRIVACY_POLICY_URL)
        assertEquals("https://documentsimilarity.com/delete-account", ACCOUNT_DELETION_URL)
        assertEquals("https://documentsimilarity.com/.well-known/assetlinks.json", ASSETLINKS_URL)

        val landingHtml = buildStandaloneLandingHtml()
        assertTrue(landingHtml.contains(PRIVACY_POLICY_URL))
        assertTrue(landingHtml.contains(ACCOUNT_DELETION_URL))
        assertTrue(landingHtml.contains("documentsimilarityai@gmail.com"))

        val privacyHtml = buildStandalonePrivacyPolicyHtml()
        assertTrue(privacyHtml.contains("""<link rel="canonical" href="https://documentsimilarity.com/privacy-policy" />"""))
        assertTrue(privacyHtml.contains(ACCOUNT_DELETION_URL))
        assertTrue(privacyHtml.contains("Document Similarity AI"))

        val deleteHtml = buildStandaloneAccountDeletionHtml()
        assertTrue(deleteHtml.contains("""<link rel="canonical" href="https://documentsimilarity.com/delete-account" />"""))
        assertTrue(deleteHtml.contains("docusimilarity://delete-account"))
        assertTrue(deleteHtml.contains(PRIVACY_POLICY_URL))

        val assetLinks = buildAssetLinksJson()
        assertTrue(assetLinks.contains("com.aistudio.docusimilarity.kxmrqt"))
        assertTrue(assetLinks.contains("delegate_permission/common.handle_all_urls"))
        assertTrue(assetLinks.contains("E2:37:82:DA:54:CC:68:3E:44:E6:CB:8D:AF:16:7F:2A:9D:AF:2E:F5:8B:01:B1:61:AF:8E:B0:17:DE:8C:86:5E"))
    }
}
