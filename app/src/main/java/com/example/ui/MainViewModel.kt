package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BillingEntitlement
import com.example.data.model.ChatMessage
import com.example.data.model.CommunityPost
import com.example.data.model.PurchaseRecord
import com.example.data.model.SavedReport
import com.example.data.model.UserProfile
import com.example.data.model.WorkspaceFile
import com.example.data.repository.AiRepository
import com.example.data.repository.AiTextUiState
import com.example.data.repository.AppRepository
import com.example.data.repository.DocumentType
import com.example.data.repository.FirebaseAiRepository
import com.example.domain.AcademicTemplateConfig
import com.example.domain.AnalysisModule
import com.example.domain.AnalysisModuleRegistry
import com.example.domain.LocalAnalysisEngine
import com.example.domain.ModuleCategory
import com.example.domain.SimilarityAnalysisResult
import com.example.monetization.RewardedAdClaimPayload
import com.example.ui.screens.LegalTab
import com.example.util.ReportExporter
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"
private const val STOP_TIMEOUT_MS = 5000L

data class SupportChatBubble(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val contextSection: String = ""
)

sealed interface AppDestination {
    data object Home : AppDestination
    data object ModulesCatalog : AppDestination
    data class ModuleWorkspace(val moduleId: Int) : AppDestination
    data object SavedReports : AppDestination
    data object StudentToolkit : AppDestination
    data object DocumentGenerator : AppDestination
    data object CommunityHub : AppDestination
    data object LiveChat : AppDestination
    data object ProPlans : AppDestination
    data object Faq : AppDestination
    data object SupportAssistant : AppDestination
    data class LegalAndAbout(val initialTab: LegalTab = LegalTab.PrivacyPolicy) : AppDestination
    data object MyAccount : AppDestination
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data object Loading : AnalysisUiState
    data class Success(val result: SimilarityAnalysisResult) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: AppRepository,
    private val currentUserId: String,
    private val defaultUserName: String = "Researcher",
    private val defaultUserEmail: String = "",
    private val aiRepository: AiRepository = FirebaseAiRepository()
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(initial: UiState<T> = UiState.Loading): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Stream error in MainViewModel", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync data from Firestore."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = initial
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow()

    val isAdmin: StateFlow<Boolean> =
        repository.observeIsAdmin(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(false)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val savedReportsState: StateFlow<UiState<List<SavedReport>>> =
        repository.observeReports(currentUserId).toUiStateFlow()

    val masterFilesState: StateFlow<UiState<List<WorkspaceFile>>> =
        repository.observeWorkspaceFiles(currentUserId, "MASTER").toUiStateFlow()

    val candidateFilesState: StateFlow<UiState<List<WorkspaceFile>>> =
        repository.observeWorkspaceFiles(currentUserId, "CANDIDATE").toUiStateFlow()

    val communityPostsState: StateFlow<UiState<List<CommunityPost>>> =
        repository.observeCommunityPosts(currentUserId).toUiStateFlow()

    val chatMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeChatMessages(currentUserId).toUiStateFlow()

    val purchaseHistoryState: StateFlow<UiState<List<PurchaseRecord>>> =
        repository.observePurchaseHistory(currentUserId).toUiStateFlow(UiState.Success(emptyList()))

    val billingEntitlementState: StateFlow<BillingEntitlement?> =
        repository.observeBillingEntitlement(currentUserId)
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _destination = MutableStateFlow<AppDestination>(AppDestination.Home)
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()

    private val _lastFeatureContext = MutableStateFlow("Home Similarity Workspace")
    val lastFeatureContext: StateFlow<String> = _lastFeatureContext.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _activeMaster = MutableStateFlow<WorkspaceFile?>(null)
    val activeMaster: StateFlow<WorkspaceFile?> = _activeMaster.asStateFlow()

    private val _activeCandidate = MutableStateFlow<WorkspaceFile?>(null)
    val activeCandidate: StateFlow<WorkspaceFile?> = _activeCandidate.asStateFlow()

    private val _homeAnalysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val homeAnalysisState: StateFlow<AnalysisUiState> = _homeAnalysisState.asStateFlow()

    private val _moduleAnalysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val moduleAnalysisState: StateFlow<AnalysisUiState> = _moduleAnalysisState.asStateFlow()

    private val _moduleMasterName = MutableStateFlow("")
    val moduleMasterName: StateFlow<String> = _moduleMasterName.asStateFlow()

    private val _moduleMasterText = MutableStateFlow("")
    val moduleMasterText: StateFlow<String> = _moduleMasterText.asStateFlow()

    private val _moduleMasterSource = MutableStateFlow("Sample")
    private val _moduleCandidateName = MutableStateFlow("")
    val moduleCandidateName: StateFlow<String> = _moduleCandidateName.asStateFlow()

    private val _moduleCandidateText = MutableStateFlow("")
    val moduleCandidateText: StateFlow<String> = _moduleCandidateText.asStateFlow()

    private val _moduleCandidateSource = MutableStateFlow("Sample")
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow(ModuleCategory.ALL)
    val selectedCategory: StateFlow<ModuleCategory> = _selectedCategory.asStateFlow()

    private val _toolkitState = MutableStateFlow<AiTextUiState>(AiTextUiState.Idle)
    val toolkitState: StateFlow<AiTextUiState> = _toolkitState.asStateFlow()

    private val _generatedDocState = MutableStateFlow<AiTextUiState>(AiTextUiState.Idle)
    val generatedDocState: StateFlow<AiTextUiState> = _generatedDocState.asStateFlow()

    private val _toolkitConfig = MutableStateFlow(AcademicTemplateConfig())
    val toolkitConfig: StateFlow<AcademicTemplateConfig> = _toolkitConfig.asStateFlow()

    private val _docGenConfig = MutableStateFlow(AcademicTemplateConfig())
    val docGenConfig: StateFlow<AcademicTemplateConfig> = _docGenConfig.asStateFlow()

    private val _supportMessages = MutableStateFlow(
        listOf(
            SupportChatBubble(
                id = "welcome",
                isUser = false,
                text = "Hello! I am the DocuSimilarity AI 24/7 Support Assistant. Ask me anything about document uploads (PDF/DOCX), similarity highlights, Student Toolkit proofreading, 200–300 page exports, subscriptions, credits, or troubleshooting."
            )
        )
    )
    val supportMessages: StateFlow<List<SupportChatBubble>> = _supportMessages.asStateFlow()

    private val _isSupportReplying = MutableStateFlow(false)
    val isSupportReplying: StateFlow<Boolean> = _isSupportReplying.asStateFlow()

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    private val _requiresReauthForDeletion = MutableStateFlow(false)
    val requiresReauthForDeletion: StateFlow<Boolean> = _requiresReauthForDeletion.asStateFlow()

    private val _isVerifyingReward = MutableStateFlow(false)
    val isVerifyingReward: StateFlow<Boolean> = _isVerifyingReward.asStateFlow()

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun consumeReauthForDeletion() {
        _requiresReauthForDeletion.value = false
    }

    fun navigateTo(dest: AppDestination) {
        if (dest != AppDestination.SupportAssistant && dest != AppDestination.Faq) {
            _lastFeatureContext.value = when (dest) {
                AppDestination.Home -> "Home Similarity Workspace"
                AppDestination.ModulesCatalog -> "51 Active Modules Catalog"
                is AppDestination.ModuleWorkspace -> "Module #${dest.moduleId + 1}"
                AppDestination.SavedReports -> "Saved Cloud Reports"
                AppDestination.StudentToolkit -> "Student AI Toolkit & Proofreader"
                AppDestination.DocumentGenerator -> "Document Generator & Formatter"
                AppDestination.CommunityHub -> "Community Hub"
                AppDestination.LiveChat -> "Live Chat"
                AppDestination.ProPlans -> "Pricing Plans, Subscriptions & Credits"
                is AppDestination.LegalAndAbout -> "Privacy Policy & Legal"
                AppDestination.MyAccount -> "My Account & Notification Preferences"
                AppDestination.Faq, AppDestination.SupportAssistant -> _lastFeatureContext.value
            }
        }
        if (dest is AppDestination.ModuleWorkspace) {
            val module = AnalysisModuleRegistry.modules.firstOrNull { it.id == dest.moduleId }
            if (module != null) {
                _moduleMasterName.value = module.sampleMasterName
                _moduleMasterText.value = module.sampleMasterText
                _moduleMasterSource.value = "Module Sample"
                _moduleCandidateName.value = module.sampleCandidateName
                _moduleCandidateText.value = module.sampleCandidateText
                _moduleCandidateSource.value = "Module Sample"
                _moduleAnalysisState.value = AnalysisUiState.Idle
            }
        }
        _destination.value = dest
    }

    fun updateProfile(
        firstName: String,
        lastName: String,
        address: String,
        city: String,
        state: String,
        country: String,
        phone: String
    ) {
        viewModelScope.launch {
            repository.updateProfile(
                uid = currentUserId,
                firstName = firstName,
                lastName = lastName,
                address = address,
                city = city,
                state = state,
                country = country,
                phone = phone
            ).onSuccess {
                _snackbarMessage.value = "Account profile saved to cloud."
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not update profile."
            }
        }
    }

    fun deleteOwnAccount(onDeletedCleanup: suspend () -> Unit) {
        if (_isDeletingAccount.value) return
        viewModelScope.launch {
            _isDeletingAccount.value = true
            val result = repository.deleteOwnAccount(currentUserId)
            _isDeletingAccount.value = false
            result.onSuccess {
                onDeletedCleanup()
            }.onFailure { err ->
                if (err is FirebaseAuthRecentLoginRequiredException) {
                    _requiresReauthForDeletion.value = true
                    _snackbarMessage.value = "Security check: please re-verify with Google Sign-In to complete permanent account deletion."
                } else {
                    _snackbarMessage.value = err.localizedMessage ?: "Could not delete account."
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateCategory(category: ModuleCategory) {
        _selectedCategory.value = category
    }

    fun addWorkspaceFile(role: String, fileName: String, sourceLabel: String, content: String) {
        if (content.isBlank()) {
            _snackbarMessage.value = "Selected file is empty."
            return
        }
        viewModelScope.launch {
            repository.addWorkspaceFile(
                uid = currentUserId,
                role = role,
                fileName = fileName,
                sourceLabel = sourceLabel,
                content = content
            ).onSuccess { created ->
                if (role == "MASTER") _activeMaster.value = created else _activeCandidate.value = created
                _snackbarMessage.value = "Loaded ${created.fileName} (${created.sourceLabel})"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not save file."
            }
        }
    }

    fun selectActiveWorkspaceFile(file: WorkspaceFile) {
        if (file.role == "MASTER") _activeMaster.value = file else _activeCandidate.value = file
    }

    fun deleteWorkspaceFile(file: WorkspaceFile) {
        viewModelScope.launch {
            repository.deleteWorkspaceFile(currentUserId, file.id)
                .onSuccess {
                    if (_activeMaster.value?.id == file.id) _activeMaster.value = null
                    if (_activeCandidate.value?.id == file.id) _activeCandidate.value = null
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not delete file."
                }
        }
    }

    fun loadHomeSamples() {
        val m = AnalysisModuleRegistry.modules.first()
        addWorkspaceFile("MASTER", m.sampleMasterName, "Sample", m.sampleMasterText)
        addWorkspaceFile("CANDIDATE", "student_draft.txt", "Sample", AnalysisModuleRegistry.modules[2].sampleCandidateText)
    }

    fun fetchWebDavFile(role: String, url: String, user: String, pass: String) {
        viewModelScope.launch {
            repository.fetchRemoteTextFile(url, user, pass)
                .onSuccess { (name, body) ->
                    addWorkspaceFile(role, name, "WebDAV", body)
                }
                .onFailure {
                    _snackbarMessage.value = "Server fetch failed: ${it.message}"
                }
        }
    }

    private fun currentAnalystIdentity(): Pair<String, String> {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val name = profile?.fullName?.ifBlank { null } ?: defaultUserName
        val email = profile?.email?.ifBlank { null } ?: defaultUserEmail
        return name to email
    }

    fun runHomeSimilarity() {
        val master = _activeMaster.value
        val candidate = _activeCandidate.value
        if (master == null || candidate == null) {
            _homeAnalysisState.value = AnalysisUiState.Error("Select or load both a Master file and a Candidate file.")
            return
        }
        viewModelScope.launch {
            _homeAnalysisState.value = AnalysisUiState.Loading
            try {
                val (analystName, analystEmail) = currentAnalystIdentity()
                val res = aiRepository.analyzeModuleSimilarity(
                    module = AnalysisModuleRegistry.modules.first(),
                    masterName = master.fileName,
                    masterText = master.content,
                    candidateName = candidate.fileName,
                    candidateText = candidate.content,
                    masterSourceLabel = master.sourceLabel,
                    candidateSourceLabel = candidate.sourceLabel,
                    analystName = analystName,
                    analystEmail = analystEmail
                )
                _homeAnalysisState.value = AnalysisUiState.Success(res)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Home analysis timed out", e)
                _homeAnalysisState.value = AnalysisUiState.Error("Gemini analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Home analysis failed", e)
                _homeAnalysisState.value = AnalysisUiState.Error(e.localizedMessage ?: "Analysis failed.")
            }
        }
    }

    fun updateModuleInputs(
        masterName: String? = null,
        masterText: String? = null,
        candidateName: String? = null,
        candidateText: String? = null
    ) {
        masterName?.let {
            _moduleMasterName.value = it
            _moduleMasterSource.value = "Device File"
        }
        masterText?.let {
            _moduleMasterText.value = it
            if (masterName == null) _moduleMasterSource.value = "Manual Editor"
        }
        candidateName?.let {
            _moduleCandidateName.value = it
            _moduleCandidateSource.value = "Device File"
        }
        candidateText?.let {
            _moduleCandidateText.value = it
            if (candidateName == null) _moduleCandidateSource.value = "Manual Editor"
        }
    }

    fun loadSampleForModule(module: AnalysisModule) {
        _moduleMasterName.value = module.sampleMasterName
        _moduleMasterText.value = module.sampleMasterText
        _moduleMasterSource.value = "Module Sample"
        _moduleCandidateName.value = module.sampleCandidateName
        _moduleCandidateText.value = module.sampleCandidateText
        _moduleCandidateSource.value = "Module Sample"
        _snackbarMessage.value = "Loaded sample dataset for ${module.name}"
    }

    fun runModuleAnalysis(module: AnalysisModule) {
        val mText = _moduleMasterText.value
        val cText = _moduleCandidateText.value
        if (mText.isBlank() || cText.isBlank()) {
            _moduleAnalysisState.value = AnalysisUiState.Error("Provide both Master and Candidate content before running ${module.name}.")
            return
        }
        viewModelScope.launch {
            _moduleAnalysisState.value = AnalysisUiState.Loading
            try {
                val (analystName, analystEmail) = currentAnalystIdentity()
                val res = aiRepository.analyzeModuleSimilarity(
                    module = module,
                    masterName = _moduleMasterName.value.ifBlank { "master_input.txt" },
                    masterText = mText,
                    candidateName = _moduleCandidateName.value.ifBlank { "candidate_input.txt" },
                    candidateText = cText,
                    masterSourceLabel = _moduleMasterSource.value,
                    candidateSourceLabel = _moduleCandidateSource.value,
                    analystName = analystName,
                    analystEmail = analystEmail
                )
                _moduleAnalysisState.value = AnalysisUiState.Success(res)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Module analysis timed out", e)
                _moduleAnalysisState.value = AnalysisUiState.Error("Gemini analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Module analysis failed", e)
                _moduleAnalysisState.value = AnalysisUiState.Error(e.localizedMessage ?: "Module analysis failed.")
            }
        }
    }

    fun saveAnalysisReport(result: SimilarityAnalysisResult, userDisplayName: String) {
        viewModelScope.launch {
            val (analystName, analystEmail) = currentAnalystIdentity()
            val resolvedName = userDisplayName.ifBlank { analystName }
            val html = ReportExporter.buildHtmlReport(
                title = "${result.module.name} (${result.overallScore}%)",
                userName = resolvedName,
                result = result,
                userEmail = analystEmail
            )
            repository.saveReport(
                uid = currentUserId,
                report = SavedReport(
                    userId = currentUserId,
                    title = "${result.module.name} • ${result.overallScore}%",
                    moduleName = result.module.name,
                    masterName = result.masterName,
                    candidateName = result.candidateName,
                    similarityPercent = result.overallScore.toLong(),
                    matchCount = result.matchedPhrases.size.toLong(),
                    summaryText = ReportExporter.buildStandardSummaryText(result),
                    reportHtml = html
                )
            ).onSuccess {
                _snackbarMessage.value = "Standard Report saved to Cloud Reports."
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to save report."
            }
        }
    }

    fun deleteReport(reportId: String) {
        viewModelScope.launch {
            repository.deleteReport(currentUserId, reportId)
                .onSuccess { _snackbarMessage.value = "Report deleted." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to delete report." }
        }
    }

    fun postCommunityComment(
        authorName: String,
        message: String,
        title: String = "",
        announcement: Boolean = false
    ) {
        if (message.isBlank()) return
        viewModelScope.launch {
            repository.addCommunityPost(
                authorName = authorName,
                message = message.trim(),
                title = title.trim(),
                announcement = announcement
            ).onSuccess {
                _snackbarMessage.value = if (announcement) "Announcement published." else "Comment posted."
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not publish post."
            }
        }
    }

    fun sendChat(
        authorName: String,
        message: String,
        attachmentName: String? = null,
        attachmentPreview: String? = null
    ) {
        if (message.isBlank() && attachmentName == null) return
        viewModelScope.launch {
            repository.sendChatMessage(
                authorName = authorName,
                message = message.trim().ifBlank { "Shared file: $attachmentName" },
                attachmentName = attachmentName,
                attachmentPreview = attachmentPreview
            ).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not send message."
            }
        }
    }

    private fun runToolkitStream(
        title: String,
        block: suspend (onPartial: (String) -> Unit) -> String
    ) {
        viewModelScope.launch {
            _toolkitState.value = AiTextUiState.Loading
            try {
                val final = block { partial ->
                    _toolkitState.value = AiTextUiState.Streaming(title, partial)
                }
                _toolkitState.value = AiTextUiState.Success(title, final)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Toolkit AI request timed out", e)
                _toolkitState.value = AiTextUiState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Toolkit AI request failed", e)
                _toolkitState.value = AiTextUiState.Error(e.localizedMessage ?: "AI request failed.")
            }
        }
    }

    fun updateToolkitConfig(config: AcademicTemplateConfig) {
        _toolkitConfig.value = config
    }

    fun updateDocGenConfig(config: AcademicTemplateConfig) {
        _docGenConfig.value = config
    }

    fun runPlagiarismGuideCheck(text: String) {
        if (text.isBlank()) {
            _snackbarMessage.value = "Paste text to check."
            return
        }
        runToolkitStream("Gemini Plagiarism & Attribution Insights") { onPartial ->
            aiRepository.streamPlagiarismWithInsights(text, onPartial)
        }
    }

    fun runWritingAnalysis(text: String) {
        if (text.isBlank()) {
            _snackbarMessage.value = "Paste academic text to analyze."
            return
        }
        runToolkitStream("Gemini Academic Writing Critique") { onPartial ->
            aiRepository.streamAcademicWritingAnalysis(text, onPartial)
        }
    }

    fun runResearchSimilarity(text: String) {
        if (text.isBlank()) {
            _snackbarMessage.value = "Enter research text to compare."
            return
        }
        runToolkitStream("Gemini Research Originality Check") { onPartial ->
            aiRepository.streamResearchSimilarity(text, onPartial)
        }
    }

    fun generateAndValidateCitation(author: String, year: String, title: String, style: String) {
        val citation = LocalAnalysisEngine.generateCitation(author, year, title, style)
        val (valid, note) = LocalAnalysisEngine.validateCitation(citation)
        _toolkitState.value = AiTextUiState.Success(
            title = "$style Citation Generated",
            content = "$citation\n\nValidation: ${if (valid) "Valid" else "Check formatting"} — $note"
        )
    }

    fun validateExistingCitation(rawCitation: String) {
        if (rawCitation.isBlank()) {
            _snackbarMessage.value = "Paste a citation first."
            return
        }
        val (valid, note) = LocalAnalysisEngine.validateCitation(rawCitation)
        _toolkitState.value = AiTextUiState.Success(
            title = "Citation Check Result",
            content = "${if (valid) "PASS" else "NEEDS REVIEW"}: $note"
        )
    }

    fun generateThesisOutline(topic: String, config: AcademicTemplateConfig = _toolkitConfig.value) {
        _toolkitConfig.value = config
        val label = topic.trim().ifEmpty { "Document Similarity Systems" }
        runToolkitStream("Thesis Outline (${config.region.label}): $label") { onPartial ->
            aiRepository.streamDocumentGenerationWithTemplate(
                type = DocumentType.RESEARCH_PAPER,
                config = config,
                title = label,
                authors = defaultUserName,
                content = "Generate a structured academic manuscript outline and chapters for: $label"
            ) { partial -> onPartial(partial) }
        }
    }

    fun improveAbstract(abstractText: String) {
        if (abstractText.isBlank()) {
            _snackbarMessage.value = "Paste an abstract first."
            return
        }
        runToolkitStream("Gemini Abstract Refinement") { onPartial ->
            aiRepository.streamImproveAbstract(abstractText, onPartial)
        }
    }

    fun proofreadAcademicDocument(config: AcademicTemplateConfig, docTitle: String, documentText: String) {
        if (documentText.isBlank()) {
            _snackbarMessage.value = "Upload or paste an academic document to proofread."
            return
        }
        _toolkitConfig.value = config
        val safeTitle = docTitle.trim().ifBlank { "Proofread Academic Document" }
        runToolkitStream("$safeTitle (${config.region.label})") { onPartial ->
            aiRepository.streamProofreadAcademicDocument(config, documentText, onPartial)
        }
    }

    fun generateSmartDocument(
        type: DocumentType,
        config: AcademicTemplateConfig,
        title: String,
        authors: String,
        content: String
    ) {
        _docGenConfig.value = config
        val docTitle = title.trim().ifEmpty { "Untitled ${type.label}" }
        viewModelScope.launch {
            _generatedDocState.value = AiTextUiState.Loading
            try {
                val final = aiRepository.streamDocumentGenerationWithTemplate(
                    type = type,
                    config = config,
                    title = title,
                    authors = authors,
                    content = content
                ) { partial ->
                    _generatedDocState.value = AiTextUiState.Streaming(docTitle, partial)
                }
                _generatedDocState.value = AiTextUiState.Success(docTitle, final)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Document generation timed out", e)
                _generatedDocState.value = AiTextUiState.Error("Document generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Document generation failed", e)
                _generatedDocState.value = AiTextUiState.Error(e.localizedMessage ?: "Document generation failed.")
            }
        }
    }

    fun correctAndFormatDocument(
        config: AcademicTemplateConfig,
        title: String,
        documentText: String
    ) {
        if (documentText.isBlank()) {
            _snackbarMessage.value = "Upload or paste an existing document to correct and format."
            return
        }
        _docGenConfig.value = config
        val docTitle = title.trim().ifEmpty { "Corrected & Standardized Document" }
        viewModelScope.launch {
            _generatedDocState.value = AiTextUiState.Loading
            try {
                val final = aiRepository.streamDocumentCorrectionAndFormatting(
                    config = config,
                    documentText = documentText
                ) { partial ->
                    _generatedDocState.value = AiTextUiState.Streaming(docTitle, partial)
                }
                _generatedDocState.value = AiTextUiState.Success(docTitle, final)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Document correction timed out", e)
                _generatedDocState.value = AiTextUiState.Error("Correction timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Document correction failed", e)
                _generatedDocState.value = AiTextUiState.Error(e.localizedMessage ?: "Correction failed.")
            }
        }
    }

    fun recordBillingPurchase(
        productId: String,
        title: String,
        purchaseType: String,
        formattedPrice: String,
        creditsGranted: Long,
        purchaseTokenHash: String,
        purchaseToken: String = ""
    ) {
        viewModelScope.launch {
            repository.recordPurchase(
                uid = currentUserId,
                productId = productId,
                title = title,
                purchaseType = purchaseType,
                formattedPrice = formattedPrice,
                creditsGranted = creditsGranted,
                purchaseTokenHash = purchaseTokenHash,
                purchaseToken = purchaseToken
            )
        }
    }

    fun syncBillingState(remainingCredits: Int, activePlanId: String, proActive: Boolean) {
        viewModelScope.launch {
            repository.syncBillingEntitlement(
                uid = currentUserId,
                remainingCredits = remainingCredits.toLong(),
                activePlanId = activePlanId,
                proActive = proActive
            )
        }
    }

    fun verifyAndClaimRewardedCredits(
        claim: RewardedAdClaimPayload,
        onVerifiedBalance: (remainingCredits: Int) -> Unit
    ) {
        if (_isVerifyingReward.value) return
        viewModelScope.launch {
            _isVerifyingReward.value = true
            _snackbarMessage.value = "Verifying rewarded ad completion with server..."
            val result = repository.verifyRewardedAdCredit(
                uid = currentUserId,
                rewardNonce = claim.rewardNonce,
                rewardAmount = claim.rewardAmount,
                rewardType = claim.rewardType,
                adUnitId = claim.adUnitId
            )
            _isVerifyingReward.value = false
            result.onSuccess { verified ->
                onVerifiedBalance(verified.remainingCredits)
                _snackbarMessage.value =
                    "Server verified (+${verified.creditsGranted} credits • ${verified.verificationMode}). Balance: ${verified.remainingCredits} CR."
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Server-side reward verification pending."
            }
        }
    }

    fun sendSupportMessage(
        message: String,
        isProSubscriber: Boolean,
        bonusCredits: Int
    ) {
        val clean = message.trim()
        if (clean.isBlank() || _isSupportReplying.value) return
        val userBubble = SupportChatBubble(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = clean,
            contextSection = _lastFeatureContext.value
        )
        val replyId = "m_${System.currentTimeMillis() + 1}"
        val priorHistory = _supportMessages.value.map { bubble ->
            (if (bubble.isUser) "user" else "model") to bubble.text
        }
        _supportMessages.value = _supportMessages.value + userBubble + SupportChatBubble(
            id = replyId,
            isUser = false,
            text = "Thinking..."
        )
        _isSupportReplying.value = true

        viewModelScope.launch {
            val contextSummary = "Section=${_lastFeatureContext.value}, Plan=${if (isProSubscriber) "DocuSimilarity Pro" else "Free Ad-Supported"}, Credits=$bonusCredits"
            try {
                val final = aiRepository.streamSupportChatReply(
                    history = priorHistory,
                    userMessage = clean,
                    appContextSummary = contextSummary
                ) { partial ->
                    _supportMessages.value = _supportMessages.value.map { b ->
                        if (b.id == replyId) b.copy(text = partial) else b
                    }
                }
                _supportMessages.value = _supportMessages.value.map { b ->
                    if (b.id == replyId) b.copy(text = final) else b
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = "I ran into a temporary connection issue (${e.localizedMessage ?: "network error"}). Please try again or email human support at documentsimilarityai@gmail.com."
                _supportMessages.value = _supportMessages.value.map { b ->
                    if (b.id == replyId) b.copy(text = errMsg) else b
                }
            } finally {
                _isSupportReplying.value = false
            }
        }
    }

    fun clearSupportChat() {
        _supportMessages.value = listOf(
            SupportChatBubble(
                id = "welcome_${System.currentTimeMillis()}",
                isUser = false,
                text = "Started a fresh support session. How can I assist you in ${_lastFeatureContext.value} today?"
            )
        )
    }
}
