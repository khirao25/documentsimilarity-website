package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.repository.AiTextUiState
import com.example.data.repository.AppRepository
import com.example.domain.AnalysisModuleRegistry
import com.example.domain.SimilarityAnalysisResult
import com.example.firebase.configureAppCheck
import com.example.monetization.AdMobBannerBar
import com.example.monetization.AdMobManager
import com.example.monetization.AdMobNativeAdCard
import com.example.monetization.CreditsStore
import com.example.monetization.PlayBillingManager
import com.example.monetization.VerifiedPurchaseEvent
import com.example.notifications.DailyNotificationManager
import com.example.notifications.NotificationPreferences
import com.example.ui.AnalysisUiState
import com.example.ui.AppDestination
import com.example.ui.MainViewModel
import com.example.ui.UiState
import com.example.ui.components.SidebarDrawerContent
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommunityHubScreen
import com.example.ui.screens.DocumentGeneratorScreen
import com.example.ui.screens.FaqScreen
import com.example.ui.screens.LegalAndAboutScreen
import com.example.ui.screens.LiveChatScreen
import com.example.ui.screens.ModuleWorkspaceScreen
import com.example.ui.screens.ModulesCatalogScreen
import com.example.ui.screens.MonetizationScreen
import com.example.ui.screens.MyAccountScreen
import com.example.ui.screens.SavedReportsScreen
import com.example.ui.screens.StudentToolkitScreen
import com.example.ui.screens.SupportChatScreen
import com.example.ui.screens.WorkspaceHomeScreen
import com.example.ui.screens.attemptAutoSignIn
import com.example.ui.screens.findActivity
import com.example.ui.screens.onGoogleSignInClicked
import com.example.ui.theme.DocuSimilarityTheme
import com.example.ui.theme.SidebarNavyDeep
import com.example.util.DocxProcessor
import com.example.util.ReportExporter
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private lateinit var adMobManager: AdMobManager
    private lateinit var playBillingManager: PlayBillingManager
    private val monetizationMessageFlow = MutableStateFlow<String?>(null)
    private val pendingCreditsGrantFlow = MutableStateFlow(0)
    private val verifiedPurchaseEventsFlow = MutableStateFlow<VerifiedPurchaseEvent?>(null)
    private val pendingDeepLinkFlow = MutableStateFlow<String?>(null)

    private fun parseDeepLinkAction(intent: Intent?): String? {
        val data = intent?.data ?: return null
        val host = data.host.orEmpty().lowercase()
        val page = data.getQueryParameter("page").orEmpty().lowercase()
        val path = data.path.orEmpty().lowercase()
        return when {
            host == "delete-account" || page == "delete-account" || path.contains("delete-account") -> "delete-account"
            host == "privacy-policy" || page == "privacy-policy" || path.contains("privacy-policy") -> "privacy-policy"
            else -> null
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseDeepLinkAction(intent)?.let { pendingDeepLinkFlow.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure App Check with launch intent before any UI, ViewModel, or Firebase operations.
        configureAppCheck(this, intent)
        pendingDeepLinkFlow.value = parseDeepLinkAction(intent)
        enableEdgeToEdge()
        DailyNotificationManager.syncSchedule(applicationContext)

        adMobManager = AdMobManager(applicationContext)
        adMobManager.gatherConsentAndInitialize(this)

        playBillingManager = PlayBillingManager(
            context = applicationContext,
            onCreditsGranted = { amount -> pendingCreditsGrantFlow.value += amount },
            onStatusMessage = { msg -> monetizationMessageFlow.value = msg },
            onPurchaseVerified = { ev -> verifiedPurchaseEventsFlow.value = ev }
        )
        playBillingManager.startConnection()

        setContent {
            DocuSimilarityTheme {
                AppNavigation(
                    adMobManager = adMobManager,
                    playBillingManager = playBillingManager,
                    monetizationMessageFlow = monetizationMessageFlow,
                    pendingCreditsGrantFlow = pendingCreditsGrantFlow,
                    verifiedPurchaseEventsFlow = verifiedPurchaseEventsFlow,
                    pendingDeepLinkFlow = pendingDeepLinkFlow,
                    onConsumeMonetizationMessage = { monetizationMessageFlow.value = null },
                    onConsumePendingCredits = { consumed ->
                        pendingCreditsGrantFlow.value = (pendingCreditsGrantFlow.value - consumed).coerceAtLeast(0)
                    },
                    onConsumeVerifiedPurchase = { verifiedPurchaseEventsFlow.value = null },
                    onConsumeDeepLink = { pendingDeepLinkFlow.value = null }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::playBillingManager.isInitialized) {
            playBillingManager.refreshPurchases()
        }
    }

    override fun onDestroy() {
        if (::playBillingManager.isInitialized) {
            playBillingManager.endConnection()
        }
        if (::adMobManager.isInitialized) {
            adMobManager.destroyCachedAds()
        }
        super.onDestroy()
    }
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun AppNavigation(
    adMobManager: AdMobManager,
    playBillingManager: PlayBillingManager,
    monetizationMessageFlow: MutableStateFlow<String?>,
    pendingCreditsGrantFlow: MutableStateFlow<Int>,
    verifiedPurchaseEventsFlow: MutableStateFlow<VerifiedPurchaseEvent?>,
    pendingDeepLinkFlow: MutableStateFlow<String?> = MutableStateFlow(null),
    onConsumeMonetizationMessage: () -> Unit,
    onConsumePendingCredits: (Int) -> Unit,
    onConsumeVerifiedPurchase: () -> Unit,
    onConsumeDeepLink: () -> Unit = {},
    auth: FirebaseAuth = Firebase.auth
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var isAutoSigningIn by remember { mutableStateOf(auth.currentUser == null) }
    val pendingDeepLink by pendingDeepLinkFlow.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { isAutoSigningIn = false },
                onUnauthenticated = { isAutoSigningIn = false },
                scope = scope
            )
        } else {
            isAutoSigningIn = false
        }
    }

    val user = currentUser
    if (user == null) {
        val initialTab = when (pendingDeepLink) {
            "privacy-policy" -> com.example.ui.screens.LegalTab.PrivacyPolicy
            "delete-account" -> com.example.ui.screens.LegalTab.ContactAndCopyright
            else -> null
        }
        AuthScreen(
            isAutoSigningIn = isAutoSigningIn,
            initialLegalTab = initialTab,
            onConsumeInitialLegalTab = onConsumeDeepLink,
            onAuthSuccess = { isAutoSigningIn = false }
        )
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: MainViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val db = FirebaseFirestore.getInstance(
                            app.getString(R.string.firestore_database_id)
                        )
                        MainViewModel(
                            repository = AppRepository(db),
                            currentUserId = uid,
                            defaultUserName = user.displayName?.ifBlank { null }
                                ?: user.email?.substringBefore('@')
                                ?: "Researcher",
                            defaultUserEmail = user.email ?: ""
                        )
                    }
                }
            )

            LaunchedEffect(uid) {
                val db = FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
                AppRepository(db).ensureUserProfile(user)
            }

            AuthenticatedWorkspace(
                firebaseUser = user,
                viewModel = viewModel,
                adMobManager = adMobManager,
                playBillingManager = playBillingManager,
                monetizationMessageFlow = monetizationMessageFlow,
                pendingCreditsGrantFlow = pendingCreditsGrantFlow,
                verifiedPurchaseEventsFlow = verifiedPurchaseEventsFlow,
                pendingDeepLinkFlow = pendingDeepLinkFlow,
                onConsumeMonetizationMessage = onConsumeMonetizationMessage,
                onConsumePendingCredits = onConsumePendingCredits,
                onConsumeVerifiedPurchase = onConsumeVerifiedPurchase,
                onConsumeDeepLink = onConsumeDeepLink,
                onSignOut = {
                    scope.launch {
                        withContext(NonCancellable) {
                            try {
                                credentialManager.clearCredentialState(ClearCredentialStateRequest())
                            } catch (e: Exception) {
                                Log.w("Auth", "Failed to clear credential state: ${e.message}")
                            } finally {
                                auth.signOut()
                            }
                        }
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedWorkspace(
    firebaseUser: FirebaseUser,
    viewModel: MainViewModel,
    adMobManager: AdMobManager,
    playBillingManager: PlayBillingManager,
    monetizationMessageFlow: MutableStateFlow<String?>,
    pendingCreditsGrantFlow: MutableStateFlow<Int>,
    verifiedPurchaseEventsFlow: MutableStateFlow<VerifiedPurchaseEvent?>,
    pendingDeepLinkFlow: MutableStateFlow<String?>,
    onConsumeMonetizationMessage: () -> Unit,
    onConsumePendingCredits: (Int) -> Unit,
    onConsumeVerifiedPurchase: () -> Unit,
    onConsumeDeepLink: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var openDeletionDialogOnAccount by remember { mutableStateOf(false) }
    val pendingDeepLink by pendingDeepLinkFlow.collectAsStateWithLifecycle()

    LaunchedEffect(pendingDeepLink) {
        when (pendingDeepLink) {
            "privacy-policy" -> {
                viewModel.navigateTo(AppDestination.LegalAndAbout(com.example.ui.screens.LegalTab.PrivacyPolicy))
                onConsumeDeepLink()
            }
            "delete-account" -> {
                openDeletionDialogOnAccount = true
                viewModel.navigateTo(AppDestination.MyAccount)
                onConsumeDeepLink()
            }
        }
    }

    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val savedReportsState by viewModel.savedReportsState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val homeAnalysisState by viewModel.homeAnalysisState.collectAsStateWithLifecycle()
    val moduleAnalysisState by viewModel.moduleAnalysisState.collectAsStateWithLifecycle()
    val toolkitState by viewModel.toolkitState.collectAsStateWithLifecycle()
    val generatedDocState by viewModel.generatedDocState.collectAsStateWithLifecycle()
    val isSupportReplying by viewModel.isSupportReplying.collectAsStateWithLifecycle()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsStateWithLifecycle()
    val isVerifyingReward by viewModel.isVerifyingReward.collectAsStateWithLifecycle()
    val billingEntitlement by viewModel.billingEntitlementState.collectAsStateWithLifecycle()

    val isProSubscriber by playBillingManager.isProSubscriber.collectAsStateWithLifecycle()
    val activeSubId by playBillingManager.activeSubscriptionProductId.collectAsStateWithLifecycle()
    val canRequestAds by adMobManager.canRequestAds.collectAsStateWithLifecycle()
    val isAdSdkInitialized by adMobManager.isSdkInitialized.collectAsStateWithLifecycle()
    val monetizationMsg by monetizationMessageFlow.collectAsStateWithLifecycle()
    val pendingCredits by pendingCreditsGrantFlow.collectAsStateWithLifecycle()
    val verifiedPurchase by verifiedPurchaseEventsFlow.collectAsStateWithLifecycle()

    LaunchedEffect(firebaseUser.uid) {
        adMobManager.updateRewardedUser(firebaseUser.uid)
    }

    LaunchedEffect(firebaseUser.uid, isAdSdkInitialized, canRequestAds, isProSubscriber) {
        if (!isProSubscriber && isAdSdkInitialized && canRequestAds) {
            adMobManager.preloadInterstitial()
        }
    }

    val isBusyProcessingOrEditing =
        homeAnalysisState is AnalysisUiState.Loading ||
            moduleAnalysisState is AnalysisUiState.Loading ||
            toolkitState is AiTextUiState.Loading ||
            toolkitState is AiTextUiState.Streaming ||
            generatedDocState is AiTextUiState.Loading ||
            generatedDocState is AiTextUiState.Streaming ||
            isSupportReplying ||
            isDeletingAccount ||
            isVerifyingReward

    val creditsStore = remember(firebaseUser.uid) { CreditsStore(context.applicationContext, firebaseUser.uid) }
    var bonusCredits by remember(firebaseUser.uid) { mutableIntStateOf(creditsStore.getCredits()) }

    LaunchedEffect(pendingCredits) {
        if (pendingCredits > 0) {
            bonusCredits = creditsStore.addCredits(pendingCredits)
            onConsumePendingCredits(pendingCredits)
        }
    }

    LaunchedEffect(verifiedPurchase) {
        val ev = verifiedPurchase ?: return@LaunchedEffect
        val latestBalance = bonusCredits + pendingCredits
        viewModel.recordBillingPurchase(
            productId = ev.productId,
            title = ev.title,
            purchaseType = ev.purchaseType,
            formattedPrice = ev.formattedPrice,
            creditsGranted = ev.creditsGranted.toLong(),
            purchaseTokenHash = ev.purchaseTokenHash,
            purchaseToken = ev.purchaseToken
        )
        viewModel.syncBillingState(
            remainingCredits = latestBalance,
            activePlanId = activeSubId ?: "FREE",
            proActive = isProSubscriber
        )
        onConsumeVerifiedPurchase()
    }

    LaunchedEffect(billingEntitlement?.remainingCredits) {
        val cloudCredits = billingEntitlement?.remainingCredits?.toInt() ?: return@LaunchedEffect
        if (cloudCredits != bonusCredits) {
            bonusCredits = creditsStore.setCredits(cloudCredits)
        }
    }

    LaunchedEffect(bonusCredits, isProSubscriber) {
        DailyNotificationManager.updateAccountSummaryCache(
            context = context.applicationContext,
            credits = bonusCredits,
            isPro = isProSubscriber
        )
    }

    LaunchedEffect(monetizationMsg) {
        val msg = monetizationMsg ?: return@LaunchedEffect
        viewModel.showMessage(msg)
        onConsumeMonetizationMessage()
    }

    val userProfile = (userProfileState as? UiState.Success)?.data
    val displayName = userProfile?.fullName?.ifBlank { null }
        ?: firebaseUser.displayName?.ifBlank { null }
        ?: firebaseUser.email?.substringBefore('@')
        ?: "Researcher"
    val displayEmail = userProfile?.email?.ifBlank { null }
        ?: firebaseUser.email
        ?: ""
    val savedReportsCount = (savedReportsState as? UiState.Success)?.data?.size ?: 0

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeSnackbar()
    }

    val topBarTitle = when (val d = destination) {
        AppDestination.Home -> "DocuSimilarity AI"
        AppDestination.ModulesCatalog -> "51 AI Modules"
        is AppDestination.ModuleWorkspace ->
            AnalysisModuleRegistry.modules.firstOrNull { it.id == d.moduleId }?.name ?: "Module"
        AppDestination.SavedReports -> "Saved Reports"
        AppDestination.StudentToolkit -> "Student AI Toolkit"
        AppDestination.DocumentGenerator -> "Document Generator"
        AppDestination.CommunityHub -> "Community Hub"
        AppDestination.LiveChat -> "Live Chat"
        AppDestination.ProPlans -> "Pro & Credits"
        AppDestination.Faq -> "FAQ & Help Center"
        AppDestination.SupportAssistant -> "24/7 Support Chat"
        is AppDestination.LegalAndAbout -> "Privacy & Legal"
        AppDestination.MyAccount -> "My Account"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val usePermanentSidebar = maxWidth >= 840.dp
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

        val sidebarContent: @Composable (onClose: (() -> Unit)?) -> Unit = { onClose ->
            SidebarDrawerContent(
                user = userProfile,
                fallbackDisplayName = displayName,
                currentDestination = destination,
                savedReportsCount = savedReportsCount,
                onNavigate = { target ->
                    viewModel.navigateTo(target)
                    onClose?.invoke()
                },
                onSignOut = {
                    onClose?.invoke()
                    onSignOut()
                },
                onCloseDrawer = onClose
            )
        }

        val mainScaffold: @Composable (showMenuButton: Boolean) -> Unit = { showMenuButton ->
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!isProSubscriber && canRequestAds) {
                        AdMobBannerBar(
                            isSdkInitialized = isAdSdkInitialized,
                            canRequestAds = canRequestAds
                        )
                    }
                },
                topBar = {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(9.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ds_logo_mark),
                                        contentDescription = "DocuSimilarity AI logo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = topBarTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                        },
                        navigationIcon = {
                            if (showMenuButton) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_sidebar_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Menu,
                                        contentDescription = "Open navigation sidebar"
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { viewModel.navigateTo(AppDestination.SupportAssistant) },
                                modifier = Modifier.testTag("topbar_support_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SupportAgent,
                                    contentDescription = "Open 24/7 Support Chat",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            TextButton(
                                onClick = { viewModel.navigateTo(AppDestination.ProPlans) },
                                modifier = Modifier.testTag("topbar_pro_button")
                            ) {
                                Surface(
                                    color = if (isProSubscriber) MaterialTheme.colorScheme.tertiaryContainer
                                    else MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.WorkspacePremium,
                                            contentDescription = "Pro & Credits",
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (isProSubscriber) "PRO" else "${bonusCredits} CR",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 960.dp)
                            .fillMaxSize()
                    ) {
                        DestinationRouter(
                            currentUserId = firebaseUser.uid,
                            displayName = displayName,
                            displayEmail = displayEmail,
                            destination = destination,
                            viewModel = viewModel,
                            adMobManager = adMobManager,
                            playBillingManager = playBillingManager,
                            creditsStore = creditsStore,
                            bonusCredits = bonusCredits,
                            openDeletionDialogOnAccount = openDeletionDialogOnAccount,
                            onConsumedOpenDeletion = { openDeletionDialogOnAccount = false },
                            onRequestOpenDeletion = {
                                openDeletionDialogOnAccount = true
                                viewModel.navigateTo(AppDestination.MyAccount)
                            },
                            onSyncVerifiedCredits = { serverCredits ->
                                bonusCredits = creditsStore.setCredits(serverCredits)
                            },
                            isBusyProcessingOrEditing = isBusyProcessingOrEditing,
                            onSignOut = onSignOut,
                            onExportResultPdf = { result ->
                                exportSimilarityPdf(context, displayName, displayEmail, result, viewModel::showMessage)
                                context.findActivity()?.let { act ->
                                    adMobManager.showInterstitialAtTransition(
                                        activity = act,
                                        isProSubscriber = isProSubscriber,
                                        isUserBusyProcessingOrEditing = isBusyProcessingOrEditing
                                    )
                                }
                            },
                            onExportResultHtml = { result ->
                                exportSimilarityHtml(context, displayName, displayEmail, result, viewModel::showMessage)
                                context.findActivity()?.let { act ->
                                    adMobManager.showInterstitialAtTransition(
                                        activity = act,
                                        isProSubscriber = isProSubscriber,
                                        isUserBusyProcessingOrEditing = isBusyProcessingOrEditing
                                    )
                                }
                            },
                            onExportResultDocx = { result ->
                                DocxProcessor.exportSimilarityReportDocxAndShare(
                                    context = context,
                                    result = result,
                                    userName = displayName,
                                    userEmail = displayEmail
                                ).onFailure {
                                    viewModel.showMessage("DOCX export failed: ${it.message}")
                                }
                                context.findActivity()?.let { act ->
                                    adMobManager.showInterstitialAtTransition(
                                        activity = act,
                                        isProSubscriber = isProSubscriber,
                                        isUserBusyProcessingOrEditing = isBusyProcessingOrEditing
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        if (usePermanentSidebar) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(
                        drawerContainerColor = SidebarNavyDeep,
                        drawerContentColor = Color.White
                    ) {
                        sidebarContent(null)
                    }
                }
            ) {
                mainScaffold(false)
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = SidebarNavyDeep,
                        drawerContentColor = Color.White
                    ) {
                        sidebarContent { scope.launch { drawerState.close() } }
                    }
                }
            ) {
                mainScaffold(true)
            }
        }
    }
}

@Composable
private fun DestinationRouter(
    currentUserId: String,
    displayName: String,
    displayEmail: String,
    destination: AppDestination,
    viewModel: MainViewModel,
    adMobManager: AdMobManager,
    playBillingManager: PlayBillingManager,
    creditsStore: CreditsStore,
    bonusCredits: Int,
    openDeletionDialogOnAccount: Boolean,
    onConsumedOpenDeletion: () -> Unit,
    onRequestOpenDeletion: () -> Unit,
    onSyncVerifiedCredits: (Int) -> Unit,
    isBusyProcessingOrEditing: Boolean,
    onSignOut: () -> Unit,
    onExportResultPdf: (SimilarityAnalysisResult) -> Unit,
    onExportResultHtml: (SimilarityAnalysisResult) -> Unit,
    onExportResultDocx: (SimilarityAnalysisResult) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val masterFilesState by viewModel.masterFilesState.collectAsStateWithLifecycle()
    val candidateFilesState by viewModel.candidateFilesState.collectAsStateWithLifecycle()
    val activeMaster by viewModel.activeMaster.collectAsStateWithLifecycle()
    val activeCandidate by viewModel.activeCandidate.collectAsStateWithLifecycle()
    val homeState by viewModel.homeAnalysisState.collectAsStateWithLifecycle()
    val moduleState by viewModel.moduleAnalysisState.collectAsStateWithLifecycle()
    val moduleMasterName by viewModel.moduleMasterName.collectAsStateWithLifecycle()
    val moduleMasterText by viewModel.moduleMasterText.collectAsStateWithLifecycle()
    val moduleCandidateName by viewModel.moduleCandidateName.collectAsStateWithLifecycle()
    val moduleCandidateText by viewModel.moduleCandidateText.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val savedReportsState by viewModel.savedReportsState.collectAsStateWithLifecycle()
    val communityPostsState by viewModel.communityPostsState.collectAsStateWithLifecycle()
    val chatMessagesState by viewModel.chatMessagesState.collectAsStateWithLifecycle()
    val toolkitState by viewModel.toolkitState.collectAsStateWithLifecycle()
    val generatedDocState by viewModel.generatedDocState.collectAsStateWithLifecycle()
    val toolkitConfig by viewModel.toolkitConfig.collectAsStateWithLifecycle()
    val docGenConfig by viewModel.docGenConfig.collectAsStateWithLifecycle()
    val purchaseHistoryState by viewModel.purchaseHistoryState.collectAsStateWithLifecycle()
    val supportMessages by viewModel.supportMessages.collectAsStateWithLifecycle()
    val isSupportReplying by viewModel.isSupportReplying.collectAsStateWithLifecycle()
    val lastFeatureContext by viewModel.lastFeatureContext.collectAsStateWithLifecycle()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsStateWithLifecycle()
    val requiresReauthForDeletion by viewModel.requiresReauthForDeletion.collectAsStateWithLifecycle()

    val isProSubscriber by playBillingManager.isProSubscriber.collectAsStateWithLifecycle()
    val activeSubscriptionProductId by playBillingManager.activeSubscriptionProductId.collectAsStateWithLifecycle()

    val isAdSdkInitialized by adMobManager.isSdkInitialized.collectAsStateWithLifecycle()
    val canRequestAds by adMobManager.canRequestAds.collectAsStateWithLifecycle()
    val isVerifyingReward by viewModel.isVerifyingReward.collectAsStateWithLifecycle()

    val returnHomeWithTransitionAd: () -> Unit = {
        viewModel.navigateTo(AppDestination.Home)
        context.findActivity()?.let { act ->
            adMobManager.showInterstitialAtTransition(
                activity = act,
                isProSubscriber = isProSubscriber,
                isUserBusyProcessingOrEditing = isBusyProcessingOrEditing
            )
        }
    }

    val performAccountDeletion = {
        viewModel.deleteOwnAccount {
            DailyNotificationManager.savePreferences(
                context.applicationContext,
                NotificationPreferences(dailyEnabled = false)
            )
            creditsStore.clearForUser()
            withContext(NonCancellable) {
                runCatching {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
                Firebase.auth.signOut()
            }
        }
    }

    when (destination) {
        AppDestination.Home -> WorkspaceHomeScreen(
            masterFilesState = masterFilesState,
            candidateFilesState = candidateFilesState,
            activeMaster = activeMaster,
            activeCandidate = activeCandidate,
            analysisState = homeState,
            searchQuery = searchQuery,
            selectedCategory = selectedCategory,
            onSearchChange = viewModel::updateSearchQuery,
            onCategoryChange = viewModel::updateCategory,
            onAddFile = viewModel::addWorkspaceFile,
            onSelectFile = viewModel::selectActiveWorkspaceFile,
            onDeleteFile = viewModel::deleteWorkspaceFile,
            onLoadHomeSamples = viewModel::loadHomeSamples,
            onFetchWebDav = viewModel::fetchWebDavFile,
            onRunSimilarity = viewModel::runHomeSimilarity,
            onOpenModule = { id -> viewModel.navigateTo(AppDestination.ModuleWorkspace(id)) },
            onOpenAllModules = { viewModel.navigateTo(AppDestination.ModulesCatalog) },
            onSaveReport = { result ->
                viewModel.saveAnalysisReport(result, displayName)
                context.findActivity()?.let { act ->
                    adMobManager.showInterstitialAtTransition(
                        activity = act,
                        isProSubscriber = isProSubscriber,
                        isUserBusyProcessingOrEditing = isBusyProcessingOrEditing
                    )
                }
            },
            onExportPdf = onExportResultPdf,
            onExportHtml = onExportResultHtml,
            onExportDocx = onExportResultDocx,
            nativeAdContent = {
                AdMobNativeAdCard(
                    adMobManager = adMobManager,
                    isProSubscriber = isProSubscriber,
                    isSdkInitialized = isAdSdkInitialized,
                    canRequestAds = canRequestAds,
                    placementKey = "dashboard_home"
                )
            }
        )

        AppDestination.ModulesCatalog -> ModulesCatalogScreen(
            searchQuery = searchQuery,
            selectedCategory = selectedCategory,
            onSearchChange = viewModel::updateSearchQuery,
            onCategoryChange = viewModel::updateCategory,
            onOpenModule = { id -> viewModel.navigateTo(AppDestination.ModuleWorkspace(id)) },
            onBack = { viewModel.navigateTo(AppDestination.Home) }
        )

        is AppDestination.ModuleWorkspace -> {
            val module = AnalysisModuleRegistry.modules.firstOrNull { it.id == destination.moduleId }
                ?: AnalysisModuleRegistry.modules.first()
            ModuleWorkspaceScreen(
                module = module,
                masterName = moduleMasterName,
                masterText = moduleMasterText,
                candidateName = moduleCandidateName,
                candidateText = moduleCandidateText,
                analysisState = moduleState,
                onUpdateInputs = viewModel::updateModuleInputs,
                onLoadSample = { viewModel.loadSampleForModule(module) },
                onRunAnalysis = { viewModel.runModuleAnalysis(module) },
                onSaveReport = { result ->
                    viewModel.saveAnalysisReport(result, displayName)
                    context.findActivity()?.let { act ->
                        adMobManager.showInterstitialAtTransition(
                            activity = act,
                            isProSubscriber = isProSubscriber,
                            isUserBusyProcessingOrEditing = isBusyProcessingOrEditing
                        )
                    }
                },
                onExportPdf = onExportResultPdf,
                onExportHtml = onExportResultHtml,
                onExportDocx = onExportResultDocx,
                onBack = returnHomeWithTransitionAd
            )
        }

        AppDestination.SavedReports -> SavedReportsScreen(
            reportsState = savedReportsState,
            onSharePdf = { report ->
                ReportExporter.exportSavedReportPdfAndShare(
                    context = context,
                    report = report,
                    userName = displayName,
                    userEmail = displayEmail
                ).onFailure { viewModel.showMessage("PDF export failed: ${it.message}") }
            },
            onShareHtml = { report ->
                ReportExporter.exportHtmlAndShare(context, report.title, report.reportHtml)
                    .onFailure { viewModel.showMessage("HTML export failed: ${it.message}") }
            },
            onDeleteReport = viewModel::deleteReport,
            onBack = returnHomeWithTransitionAd,
            nativeAdContent = {
                AdMobNativeAdCard(
                    adMobManager = adMobManager,
                    isProSubscriber = isProSubscriber,
                    isSdkInitialized = isAdSdkInitialized,
                    canRequestAds = canRequestAds,
                    placementKey = "saved_reports_history"
                )
            }
        )

        AppDestination.StudentToolkit -> StudentToolkitScreen(
            toolkitState = toolkitState,
            templateConfig = toolkitConfig,
            onConfigChange = viewModel::updateToolkitConfig,
            onCheckPlagiarism = viewModel::runPlagiarismGuideCheck,
            onAnalyzeWriting = viewModel::runWritingAnalysis,
            onRunResearchSimilarity = viewModel::runResearchSimilarity,
            onGenerateCitation = viewModel::generateAndValidateCitation,
            onValidateCitation = viewModel::validateExistingCitation,
            onGenerateOutline = viewModel::generateThesisOutline,
            onImproveAbstract = viewModel::improveAbstract,
            onProofreadDocument = viewModel::proofreadAcademicDocument,
            onExportToolkitPdf = { docTitle, config, body ->
                ReportExporter.exportFormattedAcademicPdfAndShare(
                    context = context,
                    title = docTitle,
                    author = displayName,
                    config = config,
                    bodyText = body
                ).onFailure { viewModel.showMessage("PDF export failed: ${it.message}") }
            },
            onExportToolkitDocx = { docTitle, config, body ->
                DocxProcessor.exportFormattedDocumentDocxAndShare(
                    context = context,
                    title = docTitle,
                    author = displayName,
                    config = config,
                    bodyText = body
                ).onFailure { viewModel.showMessage("DOCX export failed: ${it.message}") }
            },
            onBack = { viewModel.navigateTo(AppDestination.Home) }
        )

        AppDestination.DocumentGenerator -> DocumentGeneratorScreen(
            defaultAuthor = displayName,
            generatedState = generatedDocState,
            templateConfig = docGenConfig,
            onConfigChange = viewModel::updateDocGenConfig,
            onGenerate = viewModel::generateSmartDocument,
            onCorrectAndFormat = viewModel::correctAndFormatDocument,
            onExportPdf = { docTitle, author, config, body ->
                ReportExporter.exportFormattedAcademicPdfAndShare(
                    context = context,
                    title = docTitle,
                    author = author,
                    config = config,
                    bodyText = body
                ).onFailure { viewModel.showMessage("PDF export failed: ${it.message}") }
            },
            onExportDocx = { docTitle, author, config, body ->
                DocxProcessor.exportFormattedDocumentDocxAndShare(
                    context = context,
                    title = docTitle,
                    author = author,
                    config = config,
                    bodyText = body
                ).onFailure { viewModel.showMessage("DOCX export failed: ${it.message}") }
            },
            onExportHtml = { docTitle, author, body ->
                val html = ReportExporter.buildPlainTextHtml(docTitle, author, body)
                ReportExporter.exportHtmlAndShare(context, docTitle, html)
                    .onFailure { viewModel.showMessage("HTML export failed: ${it.message}") }
            },
            onBack = { viewModel.navigateTo(AppDestination.Home) }
        )

        AppDestination.CommunityHub -> CommunityHubScreen(
            postsState = communityPostsState,
            isAdmin = isAdmin,
            onPostComment = { msg -> viewModel.postCommunityComment(displayName, msg) },
            onPostAnnouncement = { title, body ->
                viewModel.postCommunityComment(displayName, body, title, announcement = true)
            },
            onBack = { viewModel.navigateTo(AppDestination.Home) }
        )

        AppDestination.LiveChat -> LiveChatScreen(
            messagesState = chatMessagesState,
            currentUserId = currentUserId,
            onSendMessage = { msg, attName, attPreview ->
                viewModel.sendChat(displayName, msg, attName, attPreview)
            },
            onBack = { viewModel.navigateTo(AppDestination.Home) }
        )

        AppDestination.ProPlans -> {
            val isBillingConnected by playBillingManager.isConnected.collectAsStateWithLifecycle()
            val plans by playBillingManager.plans.collectAsStateWithLifecycle()
            val billingStatus by playBillingManager.billingStatusText.collectAsStateWithLifecycle()
            val isRewardedReady by adMobManager.isRewardedReady.collectAsStateWithLifecycle()
            val rewardedState by adMobManager.rewardedState.collectAsStateWithLifecycle()
            val privacyOptionsRequired by adMobManager.privacyOptionsRequired.collectAsStateWithLifecycle()
            val consentStatusLabel by adMobManager.consentStatusLabel.collectAsStateWithLifecycle()
            val adMobConfig = remember(context) { adMobManager.getConfigSnapshot() }
            val isOwnerAdmin = isAdmin || displayEmail.equals("gajanankhirao@gmail.com", ignoreCase = true)

            LaunchedEffect(isAdSdkInitialized, canRequestAds) {
                if (isAdSdkInitialized && canRequestAds) {
                    adMobManager.preloadRewardedAd()
                }
            }

            MonetizationScreen(
                isProSubscriber = isProSubscriber,
                activeSubscriptionProductId = activeSubscriptionProductId,
                isBillingConnected = isBillingConnected,
                bonusCredits = bonusCredits,
                plans = plans,
                billingStatusText = billingStatus,
                purchaseHistoryState = purchaseHistoryState,
                isRewardedReady = isRewardedReady,
                rewardedState = rewardedState,
                isVerifyingReward = isVerifyingReward,
                isAdSdkInitialized = isAdSdkInitialized,
                canRequestAds = canRequestAds,
                adMobConfig = adMobConfig,
                privacyOptionsRequired = privacyOptionsRequired,
                consentStatusLabel = consentStatusLabel,
                isOwnerAdmin = isOwnerAdmin,
                onWatchRewardedAd = {
                    val activity = context.findActivity()
                    if (activity == null) {
                        viewModel.showMessage("Unable to open video ad without an active screen.")
                    } else {
                        adMobManager.showRewardedAd(
                            activity = activity,
                            currentUserId = currentUserId,
                            onRewardEarned = { claim ->
                                viewModel.verifyAndClaimRewardedCredits(claim) { verifiedBalance ->
                                    onSyncVerifiedCredits(verifiedBalance)
                                }
                            },
                            onStatusMessage = viewModel::showMessage
                        )
                    }
                },
                onPurchasePlan = { productId ->
                    val activity = context.findActivity()
                    if (activity == null) {
                        viewModel.showMessage("Unable to launch Play Store checkout.")
                    } else {
                        playBillingManager.launchPurchase(
                            activity = activity,
                            productId = productId,
                            obfuscatedAccountId = currentUserId
                        )
                    }
                },
                onRestorePurchases = {
                    playBillingManager.refreshAll()
                    viewModel.showMessage("Refreshing Google Play SKUs and purchase entitlements...")
                },
                onOpenPrivacyOptions = {
                    context.findActivity()?.let { activity ->
                        adMobManager.showPrivacyOptionsForm(activity) { err ->
                            if (!err.isNullOrBlank()) viewModel.showMessage(err)
                        }
                    }
                },
                onRefreshConsent = {
                    context.findActivity()?.let { activity ->
                        adMobManager.refreshConsentStatus(activity) { status ->
                            viewModel.showMessage(status)
                        }
                    }
                },
                onOpenLegal = { tab -> viewModel.navigateTo(AppDestination.LegalAndAbout(tab)) },
                onStatusMessage = viewModel::showMessage,
                onBack = { viewModel.navigateTo(AppDestination.Home) }
            )
        }

        AppDestination.Faq -> FaqScreen(
            onOpenSupportChat = { viewModel.navigateTo(AppDestination.SupportAssistant) },
            onStatusMessage = viewModel::showMessage,
            onBack = { viewModel.navigateTo(AppDestination.Home) }
        )

        AppDestination.SupportAssistant -> SupportChatScreen(
            messages = supportMessages,
            isReplying = isSupportReplying,
            activeContextSection = lastFeatureContext,
            isProSubscriber = isProSubscriber,
            bonusCredits = bonusCredits,
            onSendMessage = { msg -> viewModel.sendSupportMessage(msg, isProSubscriber, bonusCredits) },
            onClearChat = viewModel::clearSupportChat,
            onStatusMessage = viewModel::showMessage,
            onBack = { viewModel.navigateTo(AppDestination.Home) }
        )

        is AppDestination.LegalAndAbout -> {
            val privacyOptionsRequired by adMobManager.privacyOptionsRequired.collectAsStateWithLifecycle()
            LegalAndAboutScreen(
                initialTab = destination.initialTab,
                privacyOptionsRequired = privacyOptionsRequired,
                onOpenPrivacyOptions = {
                    context.findActivity()?.let { activity ->
                        adMobManager.showPrivacyOptionsForm(activity) { err ->
                            if (!err.isNullOrBlank()) viewModel.showMessage(err)
                        }
                    }
                },
                onOpenAccountDeletion = onRequestOpenDeletion,
                onStatusMessage = viewModel::showMessage,
                onBack = { viewModel.navigateTo(AppDestination.Home) }
            )
        }

        AppDestination.MyAccount -> MyAccountScreen(
            userProfileState = userProfileState,
            fallbackEmail = displayEmail,
            fallbackName = displayName,
            isProSubscriber = isProSubscriber,
            bonusCredits = bonusCredits,
            isDeletingAccount = isDeletingAccount,
            requiresReauthForDeletion = requiresReauthForDeletion,
            openDeletionImmediately = openDeletionDialogOnAccount,
            onConsumedOpenDeletion = onConsumedOpenDeletion,
            onSaveProfile = viewModel::updateProfile,
            onSignOut = onSignOut,
            onDismissReauthPrompt = viewModel::consumeReauthForDeletion,
            onReauthenticateAndDelete = {
                viewModel.consumeReauthForDeletion()
                onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = { performAccountDeletion() },
                    onAuthError = { err -> viewModel.showMessage("Re-authentication failed: $err") },
                    scope = scope,
                    onAuthCancelled = { viewModel.showMessage("Verification canceled.") }
                )
            },
            onDeleteAccount = { performAccountDeletion() },
            onOpenLegal = { tab -> viewModel.navigateTo(AppDestination.LegalAndAbout(tab)) },
            onStatusMessage = viewModel::showMessage,
            onBack = { viewModel.navigateTo(AppDestination.Home) }
        )
    }
}

private fun exportSimilarityPdf(
    context: Context,
    userName: String,
    userEmail: String,
    result: SimilarityAnalysisResult,
    onMessage: (String) -> Unit
) {
    ReportExporter.exportStandardReportPdfAndShare(
        context = context,
        result = result,
        userName = userName,
        userEmail = userEmail
    ).onFailure { onMessage("PDF export failed: ${it.message}") }
}

private fun exportSimilarityHtml(
    context: Context,
    userName: String,
    userEmail: String,
    result: SimilarityAnalysisResult,
    onMessage: (String) -> Unit
) {
    val html = ReportExporter.buildHtmlReport(
        title = "${result.module.name} (${result.overallScore}%)",
        userName = userName,
        result = result,
        userEmail = userEmail
    )
    ReportExporter.exportHtmlAndShare(context, "${result.module.name}_standard_report", html)
        .onFailure { onMessage("HTML export failed: ${it.message}") }
}
