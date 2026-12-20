package com.example.data.repository

import android.util.Log
import com.example.domain.AcademicTemplateConfig
import com.example.domain.AnalysisModule
import com.example.domain.LocalAnalysisEngine
import com.example.domain.SimilarityAnalysisResult
import com.example.util.NetworkTelemetry
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "FirebaseAiRepository"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class DocumentType(val label: String) {
    PROJECT_REPORT("Project Report"),
    PRESENTATION("Presentation Deck"),
    RESEARCH_PAPER("Research Paper")
}

sealed interface AiTextUiState {
    data object Idle : AiTextUiState
    data object Loading : AiTextUiState
    data class Streaming(val title: String, val content: String) : AiTextUiState
    data class Success(val title: String, val content: String) : AiTextUiState
    data class Error(val message: String) : AiTextUiState
}

interface AiRepository {
    suspend fun analyzeModuleSimilarity(
        module: AnalysisModule,
        masterName: String,
        masterText: String,
        candidateName: String,
        candidateText: String,
        masterSourceLabel: String = "Workspace",
        candidateSourceLabel: String = "Workspace",
        analystName: String = "Researcher",
        analystEmail: String = ""
    ): SimilarityAnalysisResult

    suspend fun streamPlagiarismWithInsights(
        text: String,
        onPartial: (String) -> Unit
    ): String

    suspend fun streamAcademicWritingAnalysis(
        text: String,
        onPartial: (String) -> Unit
    ): String

    suspend fun streamThesisOutline(
        topic: String,
        onPartial: (String) -> Unit
    ): String

    suspend fun streamImproveAbstract(
        abstractText: String,
        onPartial: (String) -> Unit
    ): String

    suspend fun streamResearchSimilarity(
        text: String,
        onPartial: (String) -> Unit
    ): String

    suspend fun streamDocumentGeneration(
        type: DocumentType,
        title: String,
        authors: String,
        content: String,
        onPartial: (String) -> Unit
    ): String

    suspend fun streamDocumentGenerationWithTemplate(
        type: DocumentType,
        config: AcademicTemplateConfig,
        title: String,
        authors: String,
        content: String,
        onPartial: (String) -> Unit
    ): String

    suspend fun streamProofreadAcademicDocument(
        config: AcademicTemplateConfig,
        documentText: String,
        onPartial: (String) -> Unit
    ): String

    suspend fun streamDocumentCorrectionAndFormatting(
        config: AcademicTemplateConfig,
        documentText: String,
        onPartial: (String) -> Unit
    ): String

    suspend fun streamSupportChatReply(
        history: List<Pair<String, String>>,
        userMessage: String,
        appContextSummary: String,
        onPartial: (String) -> Unit
    ): String
}

class FirebaseAiRepository : AiRepository {

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "insight" to Schema.string(
                description = "Concise 2-3 sentence executive synthesis of the similarity and differences for this specific module."
            ),
            "findings" to Schema.array(
                items = Schema.string(),
                description = "3 concrete, module-specific findings referencing passages, symbols, clauses, or anomalies from the provided inputs."
            )
        )
    )

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = analysisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemPrompt = content {
        text(
            "You are DocuSimilarity AI, an expert academic, legal, code, and forensic document comparison engine. " +
                "Be precise, concise, and grounded strictly in the provided user documents."
        )
    }

    private val primaryStructuredModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = structuredConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackStructuredModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val primaryTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = textConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = textConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamPrompt(
        prompt: String,
        onPartial: (String) -> Unit
    ): String {
        val result = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (result.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }
        return result
    }

    override suspend fun analyzeModuleSimilarity(
        module: AnalysisModule,
        masterName: String,
        masterText: String,
        candidateName: String,
        candidateText: String,
        masterSourceLabel: String,
        candidateSourceLabel: String,
        analystName: String,
        analystEmail: String
    ): SimilarityAnalysisResult = coroutineScope {
        val ipDeferred = async(Dispatchers.IO) { NetworkTelemetry.resolveIpAddressInfo() }

        val computed = withContext(Dispatchers.Default) {
            val isExact = masterText.trim() == candidateText.trim() && masterText.isNotBlank()
            val jaccard = LocalAnalysisEngine.computeJaccardPercent(masterText, candidateText)
            val cosine = LocalAnalysisEngine.computeCosinePercent(masterText, candidateText)
            val overall = if (isExact) 100 else ((jaccard * 0.45) + (cosine * 0.55)).toInt().coerceIn(0, 100)
            val phrases = LocalAnalysisEngine.extractMatchingPhrases(masterText, candidateText)
            val diff = LocalAnalysisEngine.computeLineDiff(masterText, candidateText)
            val deterministicFindings = LocalAnalysisEngine.buildModuleSpecificFindings(
                module = module,
                masterText = masterText,
                candidateText = candidateText,
                isExact = isExact,
                overallScore = overall
            )
            val masterDetail = LocalAnalysisEngine.buildInputDocumentDetail(
                role = "Master",
                name = masterName,
                sourceLabel = masterSourceLabel,
                text = masterText
            )
            val candidateDetail = LocalAnalysisEngine.buildInputDocumentDetail(
                role = "Candidate",
                name = candidateName,
                sourceLabel = candidateSourceLabel,
                text = candidateText
            )
            val mTokens = LocalAnalysisEngine.tokenize(masterText).toSet()
            val cTokens = LocalAnalysisEngine.tokenize(candidateText).toSet()
            val sharedUnique = mTokens.intersect(cTokens).size
            val unionUnique = mTokens.union(cTokens).size
            val masterLines = masterText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val candidateLineSet = candidateText.lines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            val matchedLines = masterLines.count { it in candidateLineSet }
            val totalLines = masterLines.size
            val comparisonTable = LocalAnalysisEngine.buildComparisonTable(
                overallScore = overall,
                jaccardScore = jaccard,
                cosineScore = cosine,
                isExact = isExact,
                masterDetail = masterDetail,
                candidateDetail = candidateDetail,
                sharedUniqueTokens = sharedUnique,
                unionUniqueTokens = unionUnique,
                matchedLineCount = matchedLines,
                totalComparedLines = totalLines,
                matchedPhraseCount = phrases.size
            )
            val candidateHighlights = LocalAnalysisEngine.buildCandidateHighlights(
                masterText = masterText,
                candidateText = candidateText
            )
            mapOf(
                "isExact" to isExact,
                "jaccard" to jaccard,
                "cosine" to cosine,
                "overall" to overall,
                "phrases" to phrases,
                "diff" to diff,
                "findings" to deterministicFindings,
                "masterDetail" to masterDetail,
                "candidateDetail" to candidateDetail,
                "sharedUnique" to sharedUnique,
                "unionUnique" to unionUnique,
                "matchedLines" to matchedLines,
                "totalLines" to totalLines,
                "table" to comparisonTable,
                "highlights" to candidateHighlights
            )
        }

        val isExact = computed["isExact"] as Boolean
        val jaccard = computed["jaccard"] as Int
        val cosine = computed["cosine"] as Int
        val overall = computed["overall"] as Int
        @Suppress("UNCHECKED_CAST")
        val phrases = computed["phrases"] as List<com.example.domain.MatchedPhrase>
        @Suppress("UNCHECKED_CAST")
        val diff = computed["diff"] as List<com.example.domain.DiffLine>
        @Suppress("UNCHECKED_CAST")
        val deterministicFindings = computed["findings"] as List<String>
        val masterDetail = computed["masterDetail"] as com.example.domain.InputDocumentDetail
        val candidateDetail = computed["candidateDetail"] as com.example.domain.InputDocumentDetail
        val sharedUnique = computed["sharedUnique"] as Int
        val unionUnique = computed["unionUnique"] as Int
        val matchedLines = computed["matchedLines"] as Int
        val totalLines = computed["totalLines"] as Int
        @Suppress("UNCHECKED_CAST")
        val comparisonTable = computed["table"] as List<com.example.domain.SimilarityMetricRow>
        @Suppress("UNCHECKED_CAST")
        val candidateHighlights = computed["highlights"] as List<com.example.domain.HighlightedCandidateSegment>

        val prompt = buildString {
            appendLine("Module: ${module.name} (${module.category.label})")
            appendLine("Module Goal: ${module.detailedDesc}")
            appendLine("Measured NLP Metrics: Overall=$overall%, Jaccard=$jaccard%, Cosine=$cosine%, ExactMatch=$isExact")
            appendLine("Deterministic Diagnostics: ${deterministicFindings.joinToString(" | ")}")
            appendLine()
            appendLine("=== MASTER ($masterName) ===")
            appendLine(masterText.take(6000))
            appendLine()
            appendLine("=== CANDIDATE ($candidateName) ===")
            appendLine(candidateText.take(6000))
        }

        val jsonString = runWithFallback(primaryStructuredModel, fallbackStructuredModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty analysis response.")
        }

        val parsed = JSONObject(jsonString)
        val aiInsight = parsed.optString("insight").ifBlank {
            throw IllegalStateException("Gemini analysis response omitted insight summary.")
        }
        val findingsArray = parsed.optJSONArray("findings")
        val aiFindings = buildList {
            if (findingsArray != null) {
                for (i in 0 until findingsArray.length()) {
                    val item = findingsArray.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }

        val resolvedIp = ipDeferred.await()
        val metadata = NetworkTelemetry.buildReportMetadata(
            analystName = analystName,
            analystEmail = analystEmail,
            ipAddress = resolvedIp
        )

        SimilarityAnalysisResult(
            module = module,
            masterName = masterName,
            candidateName = candidateName,
            jaccardScore = jaccard,
            cosineScore = cosine,
            overallScore = overall,
            isExactByteMatch = isExact,
            masterWordCount = masterDetail.wordCount,
            candidateWordCount = candidateDetail.wordCount,
            matchedPhrases = phrases,
            moduleFindings = (aiFindings + deterministicFindings).distinct().take(6),
            diffPreview = diff,
            aiSampleInsight = aiInsight,
            masterDetail = masterDetail,
            candidateDetail = candidateDetail,
            sharedUniqueTokenCount = sharedUnique,
            unionUniqueTokenCount = unionUnique,
            matchedLineCount = matchedLines,
            totalComparedLines = totalLines,
            comparisonTable = comparisonTable,
            metadata = metadata,
            candidateRawText = candidateText,
            candidateHighlights = candidateHighlights
        )
    }

    override suspend fun streamPlagiarismWithInsights(
        text: String,
        onPartial: (String) -> Unit
    ): String = streamPrompt(
        prompt = """
            Analyze the following student text for academic integrity, unattributed phrasing risks, paraphrasing quality, and citation recommendations. Provide:
            1) Originality & citation risk assessment
            2) Specific sentences that need citation or stronger paraphrasing
            3) Concrete improved rewrite suggestions
            
            Text:
            ${text.take(8000)}
        """.trimIndent(),
        onPartial = onPartial
    )

    override suspend fun streamAcademicWritingAnalysis(
        text: String,
        onPartial: (String) -> Unit
    ): String {
        val metrics = LocalAnalysisEngine.analyzeWriting(text)
        return streamPrompt(
            prompt = """
                Evaluate this academic writing excerpt. Local metrics: Words=${metrics.wordCount}, Sentences=${metrics.sentenceCount}, Readability=${metrics.readabilityScore}/100, PassiveVoiceHits=${metrics.passiveVoiceCount}.
                Provide actionable feedback on clarity, tone, passive voice reduction, and coherence, followed by a polished example paragraph.
                
                Text:
                ${text.take(8000)}
            """.trimIndent(),
            onPartial = onPartial
        )
    }

    override suspend fun streamResearchSimilarity(
        text: String,
        onPartial: (String) -> Unit
    ): String = streamPrompt(
        prompt = """
            Review this research abstract/passage for originality, conceptual novelty, common academic boilerplate, and suggestions to strengthen research positioning and citation attribution:
            
            ${text.take(8000)}
        """.trimIndent(),
        onPartial = onPartial
    )

    override suspend fun streamThesisOutline(
        topic: String,
        onPartial: (String) -> Unit
    ): String {
        val cleanTopic = topic.trim().ifEmpty { "Document Similarity & Integrity Systems" }
        return streamPrompt(
            prompt = """
                Generate a comprehensive, university-grade thesis/dissertation outline for the topic: "$cleanTopic".
                Include numbered chapters, key subsections, suggested research questions, evaluation metrics, and methodological checkpoints.
            """.trimIndent(),
            onPartial = onPartial
        )
    }

    override suspend fun streamImproveAbstract(
        abstractText: String,
        onPartial: (String) -> Unit
    ): String = streamPrompt(
        prompt = """
            Critique and refine this research abstract for clarity, conciseness, problem statement, methodology, and measurable impact. Return brief bulleted critique points followed by a publication-ready revised abstract:
            
            ${abstractText.take(6000)}
        """.trimIndent(),
        onPartial = onPartial
    )

    override suspend fun streamDocumentGeneration(
        type: DocumentType,
        title: String,
        authors: String,
        content: String,
        onPartial: (String) -> Unit
    ): String {
        val safeTitle = title.trim().ifEmpty { "Untitled ${type.label}" }
        val safeAuthors = authors.trim().ifEmpty { "Research Author" }
        val safeContent = content.trim().ifEmpty { "Research notes and document similarity findings." }

        val formatInstructions = when (type) {
            DocumentType.PROJECT_REPORT ->
                "Format as a structured Academic Project Report with Title, Authors, Abstract, Introduction & Objectives, System Methodology, Results & Evaluation, and Conclusion."
            DocumentType.PRESENTATION ->
                "Format as a crisp 6-slide Presentation Deck ([SLIDE 1] through [SLIDE 6]) with slide titles, concise bullet points, and speaker takeaways."
            DocumentType.RESEARCH_PAPER ->
                "Format as an IEEE/ACM-style Research Paper draft with Title, Authors, Abstract, Keywords, 1. Introduction, 2. Related Work, 3. Methodology, 4. Evaluation, and 5. Conclusion."
        }

        return streamPrompt(
            prompt = """
                $formatInstructions
                
                Title: $safeTitle
                Author(s): $safeAuthors
                Source Notes / Abstract:
                ${safeContent.take(10000)}
            """.trimIndent(),
            onPartial = onPartial
        )
    }

    override suspend fun streamDocumentGenerationWithTemplate(
        type: DocumentType,
        config: AcademicTemplateConfig,
        title: String,
        authors: String,
        content: String,
        onPartial: (String) -> Unit
    ): String {
        val safeTitle = title.trim().ifEmpty { "Untitled ${type.label}" }
        val safeAuthors = authors.trim().ifEmpty { "Research Author" }
        val safeContent = content.trim().ifEmpty { "Comprehensive academic research study and empirical evaluation." }
        val inst = config.institutionName.trim().ifBlank { "${config.region.label} Academic Institution" }

        return streamPrompt(
            prompt = """
                You are generating a formal ${type.label} conforming strictly to ${config.region.label} (${config.level.label}) standards.
                Institution: $inst
                Subject Area: ${config.subjectArea}
                Citation Style: ${config.citationStyle}
                Target Volume Scale: ${config.scale.label} (~${config.scale.targetPages} formatted pages when exported to PDF/DOCX)
                Formatting Rules: ${config.region.formattingGuideline}
                Required Structure: ${config.level.requiredSections}
                
                Title: $safeTitle
                Author(s): $safeAuthors
                Source Notes / Abstract:
                ${safeContent.take(10000)}
                
                Write well-organized numbered Chapters (# Chapter 1: Introduction, ## 1.1 Background, # Chapter 2: Literature Review, # Chapter 3: Methodology & Architecture, # Chapter 4: Empirical Results & Comparative Tables, # Chapter 5: Discussion & Conclusion), include markdown tables with | columns | where helpful, numbered citations, and a References list. Keep prose dense, continuous, and complete across every section—avoid extra blank lines, stub headings, or spacer dividers—so our PDF/DOCX engine fills full pages cleanly with an automated Table of Contents, diagrams, charts, and subject index.
            """.trimIndent(),
            onPartial = onPartial
        )
    }

    override suspend fun streamProofreadAcademicDocument(
        config: AcademicTemplateConfig,
        documentText: String,
        onPartial: (String) -> Unit
    ): String {
        val inst = config.institutionName.trim().ifBlank { "${config.region.label} Standard" }
        return streamPrompt(
            prompt = """
                Act as an expert Academic Document Proofreader & Copy-Editor following ${config.region.label} (${config.level.label}, ${config.citationStyle}, $inst) guidelines.
                
                Task:
                1. Preserve the author's original meaning, claims, and technical context completely.
                2. Correct all grammatical errors, sentence-structure issues, spelling mistakes, punctuation, passive-voice awkwardness, and academic tone.
                3. Standardize section headings (# Heading 1, ## Heading 2), paragraph spacing, and citation consistency.
                
                Output strictly in two clearly marked sections:
                [CORRECTION AUDIT SUMMARY]
                - Bullet list of the key grammar, spelling, punctuation, clarity, and formatting fixes applied.
                
                [CORRECTED DOCUMENT]
                The complete, dense, publication-ready corrected academic manuscript with single blank lines only between paragraphs (no empty gaps or stub sections).
                
                Original Academic Document:
                ${documentText.take(14000)}
            """.trimIndent(),
            onPartial = onPartial
        )
    }

    override suspend fun streamDocumentCorrectionAndFormatting(
        config: AcademicTemplateConfig,
        documentText: String,
        onPartial: (String) -> Unit
    ): String {
        val inst = config.institutionName.trim().ifBlank { "${config.region.label} Academic/Professional Standard" }
        return streamPrompt(
            prompt = """
                Act as a Professional Document Correction & Layout Standardization Engine following ${config.region.label} (${config.level.label}, $inst, ${config.citationStyle}).
                
                Task:
                - Fix all sentence structure, grammar, spelling, and punctuation errors.
                - Improve readability, academic/professional flow, heading hierarchy (#, ##), paragraph spacing, and alignment.
                - Preserve 100% of the user's original meaning and core content.
                
                Output strictly in two sections:
                [FORMATTING & CORRECTION LOG]
                - Concise summary of structural, grammatical, and layout corrections made.
                
                [STANDARDIZED DOCUMENT]
                The fully corrected, compact, and standardized document ready for full-page PDF and DOCX export without unnecessary blank gaps.
                
                Uploaded Document Content:
                ${documentText.take(14000)}
            """.trimIndent(),
            onPartial = onPartial
        )
    }

    override suspend fun streamSupportChatReply(
        history: List<Pair<String, String>>,
        userMessage: String,
        appContextSummary: String,
        onPartial: (String) -> Unit
    ): String {
        val supportSystemContext = """
            You are the official 24/7 AI Customer Support Assistant for DocuSimilarity AI (Document Similarity AI).
            App capabilities you support:
            - Registration & Google Sign-In + Self-service Account Deletion in My Account.
            - 51 AI Similarity Modules + Standardized Reports with DocuSimilarity AI logo, IP/Date/Time audit telemetry, Light Red (>=70% unacceptable), Light Yellow (35-69% matching), and Light Green (<35% acceptable) highlighting + PDF & DOCX downloads.
            - Student AI Toolkit: Region/Institution formatting, 200-300 page PDF/DOCX academic reports with diagrams/charts/tables/TOC/index, plus the Academic Document Proofreader.
            - Document Generator: Country/Education-level templates, 200-300 page PDF/DOCX export, plus Document Correction & Formatting tool.
            - Pricing & Billing: Free Ad-Supported tier (Rewarded Video Ads = +3 credits), Monthly Pro & Annual Pro Google Play Subscriptions (ad-free + priority AI + free trials), and 25-Credit / 100-Credit Packs.
            - Daily Notifications: Customizable reminders in Notification Preferences.
            - Human Support Contact: documentsimilarityai@gmail.com (always offer this email if the user requests human help or has billing/account disputes).
            Current User App Context: $appContextSummary
            Be concise, helpful, accurate, and step-by-step. Never expose internal code or secrets.
        """.trimIndent()

        val formattedHistory = history.takeLast(8).map { (role, text) ->
            val cleanRole = if (role == "model") "model" else "user"
            content(cleanRole) { text(text) }
        }
        val contextualUserTurn = "$supportSystemContext\n\nUser question: $userMessage"

        val reply = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val chat = model.startChat(history = formattedHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(contextualUserTurn).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (reply.isBlank()) {
            throw IllegalStateException("Support assistant returned an empty response.")
        }
        return reply
    }
}
