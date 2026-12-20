package com.example.monetization

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.RequestConfiguration
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import com.google.android.libraries.ads.mobile.sdk.rewarded.OnUserEarnedRewardListener
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewarded.ServerSideVerificationOptions
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "AdMobManager"

object AdMobPolicyConfig {
    const val GMA_SDK_ARTIFACT = "com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk:1.7.0"
    const val UMP_SDK_ARTIFACT = "com.google.android.ump:user-messaging-platform:4.0.0"

    // Official Google Mobile Ads Test IDs — NEVER hardcode live IDs in development builds
    const val GOOGLE_TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
    const val GOOGLE_TEST_BANNER_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"
    const val GOOGLE_TEST_INTERSTITIAL_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    const val GOOGLE_TEST_REWARDED_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
    const val GOOGLE_TEST_NATIVE_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"

    const val STARTUP_INTERSTITIAL_GRACE_MS = 20_000L
    const val INTERSTITIAL_COOLDOWN_MS = 120_000L
    const val MAX_INTERSTITIALS_PER_SESSION = 4
    const val REWARDED_CREDITS_PER_AD = 3
    const val EMULATOR_TEST_DEVICE_ID = "B3EEABB8EE11C2BE770B684D95219ECB"

    fun isInterstitialEligible(
        isProSubscriber: Boolean,
        canRequestAds: Boolean,
        isSdkInitialized: Boolean,
        isUserBusyProcessingOrEditing: Boolean,
        isAdReady: Boolean,
        nowMs: Long,
        appStartMs: Long,
        lastShownMs: Long,
        shownCountThisSession: Int
    ): Boolean {
        if (isProSubscriber || !canRequestAds || !isSdkInitialized) return false
        if (isUserBusyProcessingOrEditing || !isAdReady) return false
        if (shownCountThisSession >= MAX_INTERSTITIALS_PER_SESSION) return false
        if (nowMs - appStartMs < STARTUP_INTERSTITIAL_GRACE_MS) return false
        if (lastShownMs > 0L && (nowMs - lastShownMs) < INTERSTITIAL_COOLDOWN_MS) return false
        return true
    }

    fun generateRewardSessionNonce(): String {
        return "rw_${UUID.randomUUID().toString().replace("-", "").take(24)}"
    }
}

data class AdMobConfigSnapshot(
    val appId: String,
    val bannerUnitId: String,
    val interstitialUnitId: String,
    val rewardedUnitId: String,
    val nativeUnitId: String,
    val sdkVersionLabel: String,
    val isUsingTestIds: Boolean
)

data class RewardedAdClaimPayload(
    val rewardNonce: String,
    val rewardAmount: Int,
    val rewardType: String,
    val adUnitId: String
)

sealed interface AdSlotUiState {
    data object Idle : AdSlotUiState
    data object Loading : AdSlotUiState
    data object Ready : AdSlotUiState
    data class Error(val message: String) : AdSlotUiState
}

class AdMobManager(private val appContext: Context) {

    private val isMobileAdsInitializeCalled = AtomicBoolean(false)
    private val sdkScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val appStartedAtMs = System.currentTimeMillis()

    private val _isSdkInitialized = MutableStateFlow(false)
    val isSdkInitialized: StateFlow<Boolean> = _isSdkInitialized.asStateFlow()

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    private val _consentStatusLabel = MutableStateFlow("Checking privacy consent...")
    val consentStatusLabel: StateFlow<String> = _consentStatusLabel.asStateFlow()

    private val _isInterstitialReady = MutableStateFlow(false)
    val isInterstitialReady: StateFlow<Boolean> = _isInterstitialReady.asStateFlow()

    private val _rewardedState = MutableStateFlow<AdSlotUiState>(AdSlotUiState.Idle)
    val rewardedState: StateFlow<AdSlotUiState> = _rewardedState.asStateFlow()

    private val _isRewardedReady = MutableStateFlow(false)
    val isRewardedReady: StateFlow<Boolean> = _isRewardedReady.asStateFlow()

    @Volatile
    private var interstitialAd: InterstitialAd? = null
    @Volatile
    private var isInterstitialLoading = false
    @Volatile
    private var lastInterstitialShownMs: Long = 0L
    @Volatile
    private var interstitialShownCount: Int = 0

    @Volatile
    private var rewardedAd: RewardedAd? = null
    @Volatile
    private var isRewardedLoading = false
    @Volatile
    private var activeRewardUserId: String? = null
    @Volatile
    private var activeRewardNonce: String? = null

    private val debugTestDeviceIds: List<String> =
        if (BuildConfig.DEBUG) listOf(AdMobPolicyConfig.EMULATOR_TEST_DEVICE_ID) else emptyList()

    fun isUsingOfficialTestIds(): Boolean {
        val appId = appContext.getString(R.string.admob_app_id)
        val bannerId = appContext.getString(R.string.admob_banner_unit_id)
        val interstitialId = appContext.getString(R.string.admob_interstitial_unit_id)
        val rewardedId = appContext.getString(R.string.admob_rewarded_unit_id)
        val nativeId = appContext.getString(R.string.admob_native_unit_id)
        return appId == AdMobPolicyConfig.GOOGLE_TEST_APP_ID ||
            bannerId == AdMobPolicyConfig.GOOGLE_TEST_BANNER_UNIT_ID ||
            interstitialId == AdMobPolicyConfig.GOOGLE_TEST_INTERSTITIAL_UNIT_ID ||
            rewardedId == AdMobPolicyConfig.GOOGLE_TEST_REWARDED_UNIT_ID ||
            nativeId == AdMobPolicyConfig.GOOGLE_TEST_NATIVE_UNIT_ID
    }

    fun getConfigSnapshot(): AdMobConfigSnapshot {
        val appId = appContext.getString(R.string.admob_app_id)
        val bannerId = appContext.getString(R.string.admob_banner_unit_id)
        val interstitialId = appContext.getString(R.string.admob_interstitial_unit_id)
        val rewardedId = appContext.getString(R.string.admob_rewarded_unit_id)
        val nativeId = appContext.getString(R.string.admob_native_unit_id)
        val sdkVer = runCatching {
            val v = MobileAds.getVersion()
            "${v.majorVersion}.${v.minorVersion}.${v.microVersion} (Next-Gen 1.7.0)"
        }.getOrElse { "GMA Next-Gen 1.7.0" }

        return AdMobConfigSnapshot(
            appId = appId,
            bannerUnitId = bannerId,
            interstitialUnitId = interstitialId,
            rewardedUnitId = rewardedId,
            nativeUnitId = nativeId,
            sdkVersionLabel = sdkVer,
            isUsingTestIds = isUsingOfficialTestIds()
        )
    }

    fun updateRewardedUser(uid: String?) {
        activeRewardUserId = uid?.trim()?.takeIf { it.isNotEmpty() }
        val ad = rewardedAd
        val currentUid = activeRewardUserId
        if (ad != null && !currentUid.isNullOrBlank()) {
            val nonce = activeRewardNonce ?: AdMobPolicyConfig.generateRewardSessionNonce().also {
                activeRewardNonce = it
            }
            ad.setServerSideVerificationOptions(ServerSideVerificationOptions(currentUid, nonce))
        }
    }

    fun gatherConsentAndInitialize(activity: Activity) {
        val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
        val paramsBuilder = ConsentRequestParameters.Builder()
            // DocuSimilarity AI is an adult/academic tool; not directed at children under 13/16
            .setTagForUnderAgeOfConsent(false)

        if (BuildConfig.DEBUG && debugTestDeviceIds.isNotEmpty()) {
            val debugSettingsBuilder = ConsentDebugSettings.Builder(activity)
            debugTestDeviceIds.forEach { debugSettingsBuilder.addTestDeviceHashedId(it) }
            paramsBuilder.setConsentDebugSettings(debugSettingsBuilder.build())
        }

        val params = paramsBuilder.build()
        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { loadError ->
                    if (loadError != null) {
                        Log.w(TAG, "UMP consent form warning ${loadError.errorCode}: ${loadError.message}")
                    }
                    updateConsentStates(consentInfo)
                    if (consentInfo.canRequestAds()) {
                        initializeMobileAds()
                    }
                }
            },
            { requestError ->
                Log.w(TAG, "UMP consent update failed ${requestError.errorCode}: ${requestError.message}")
                updateConsentStates(consentInfo)
                if (consentInfo.canRequestAds()) {
                    initializeMobileAds()
                }
            }
        )

        updateConsentStates(consentInfo)
        if (consentInfo.canRequestAds()) {
            initializeMobileAds()
        }
    }

    fun refreshConsentStatus(activity: Activity, onComplete: (String) -> Unit) {
        val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)
            .build()
        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                updateConsentStates(consentInfo)
                if (consentInfo.canRequestAds()) {
                    initializeMobileAds()
                }
                if (consentInfo.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) {
                    showPrivacyOptionsForm(activity) { err ->
                        onComplete(err ?: "Ad privacy preferences updated.")
                    }
                } else {
                    onComplete("Consent status verified: ${_consentStatusLabel.value}")
                }
            },
            { err ->
                updateConsentStates(consentInfo)
                onComplete("Could not refresh consent form: ${err.message}")
            }
        )
    }

    private fun updateConsentStates(consentInfo: ConsentInformation) {
        val canRequest = consentInfo.canRequestAds()
        val privacyRequired =
            consentInfo.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        _canRequestAds.value = canRequest
        _privacyOptionsRequired.value = privacyRequired
        _consentStatusLabel.value = when {
            !canRequest -> "Waiting for user consent"
            privacyRequired -> "Consent granted (Privacy options available)"
            else -> "Verified (Non-EEA / consent not required)"
        }
    }

    fun showPrivacyOptionsForm(activity: Activity, onDone: (String?) -> Unit) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
            updateConsentStates(consentInfo)
            if (consentInfo.canRequestAds()) {
                initializeMobileAds()
            }
            onDone(formError?.message)
        }
    }

    private fun buildRequestConfiguration(): RequestConfiguration {
        val builder = RequestConfiguration.Builder()
            .setTagForChildDirectedTreatment(
                RequestConfiguration.TagForChildDirectedTreatment.TAG_FOR_CHILD_DIRECTED_TREATMENT_FALSE
            )
            .setTagForUnderAgeOfConsent(
                RequestConfiguration.TagForUnderAgeOfConsent.TAG_FOR_UNDER_AGE_OF_CONSENT_FALSE
            )
            .setMaxAdContentRating(RequestConfiguration.MaxAdContentRating.MAX_AD_CONTENT_RATING_PG)

        // Official Google test ad units already serve test creatives without enabling Ad Inspector's
        // test-device WebView console logger; attach hashed test device IDs only for live ad units in debug.
        if (BuildConfig.DEBUG && debugTestDeviceIds.isNotEmpty() && !isUsingOfficialTestIds()) {
            builder.setTestDeviceIds(debugTestDeviceIds)
        }
        return builder.build()
    }

    private fun initializeMobileAds() {
        if (isMobileAdsInitializeCalled.getAndSet(true)) return
        sdkScope.launch(Dispatchers.IO) {
            clearCorruptWebViewSeeds()
            val appId = appContext.getString(R.string.admob_app_id)
            val requestConfig = buildRequestConfiguration()
            val initConfig = InitializationConfig.Builder(appId)
                .setRequestConfiguration(requestConfig)
                .build()

            MobileAds.initialize(appContext, initConfig) { _ ->
                MobileAds.setRequestConfiguration(requestConfig)
                Log.i(TAG, "GMA Next-Gen SDK initialized on background thread")
                _isSdkInitialized.value = true
            }
        }
    }

    private fun clearCorruptWebViewSeeds() {
        runCatching {
            val webViewDir = File(appContext.dataDir, "app_webview")
            if (webViewDir.isDirectory) {
                webViewDir.listFiles { _, name -> name.startsWith("variations_seed") }
                    ?.filter { it.isFile && it.length() == 0L }
                    ?.forEach { it.delete() }
            }
        }
    }

    fun preloadInterstitial() {
        if (!_canRequestAds.value || !_isSdkInitialized.value) return
        if (interstitialAd != null || isInterstitialLoading) return
        isInterstitialLoading = true
        val unitId = appContext.getString(R.string.admob_interstitial_unit_id)
        val request = AdRequest.Builder(unitId).build()
        InterstitialAd.load(
            request,
            object : AdLoadCallback<InterstitialAd> {
                override fun onAdLoaded(ad: InterstitialAd) {
                    isInterstitialLoading = false
                    interstitialAd = ad
                    _isInterstitialReady.value = true
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    isInterstitialLoading = false
                    Log.w(TAG, "Interstitial failed to load: ${adError.message}")
                    interstitialAd = null
                    _isInterstitialReady.value = false
                }
            }
        )
    }

    fun showInterstitialAtTransition(
        activity: Activity,
        isProSubscriber: Boolean,
        isUserBusyProcessingOrEditing: Boolean
    ) {
        val eligible = AdMobPolicyConfig.isInterstitialEligible(
            isProSubscriber = isProSubscriber,
            canRequestAds = _canRequestAds.value,
            isSdkInitialized = _isSdkInitialized.value,
            isUserBusyProcessingOrEditing = isUserBusyProcessingOrEditing,
            isAdReady = interstitialAd != null,
            nowMs = System.currentTimeMillis(),
            appStartMs = appStartedAtMs,
            lastShownMs = lastInterstitialShownMs,
            shownCountThisSession = interstitialShownCount
        )
        if (!eligible) {
            if (!isProSubscriber && _canRequestAds.value && _isSdkInitialized.value && interstitialAd == null) {
                preloadInterstitial()
            }
            return
        }

        val ad = interstitialAd ?: return
        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdShowedFullScreenContent() {
                lastInterstitialShownMs = System.currentTimeMillis()
                interstitialShownCount += 1
            }

            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                _isInterstitialReady.value = false
                preloadInterstitial()
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                Log.w(TAG, "Interstitial failed to show: ${fullScreenContentError.message}")
                interstitialAd = null
                _isInterstitialReady.value = false
                preloadInterstitial()
            }
        }
        sdkScope.launch(Dispatchers.Main) {
            if (!activity.isFinishing && !activity.isDestroyed) {
                ad.show(activity)
            }
        }
    }

    fun preloadRewardedAd() {
        if (!_canRequestAds.value || !_isSdkInitialized.value) return
        if (rewardedAd != null || isRewardedLoading) return
        isRewardedLoading = true
        _rewardedState.value = AdSlotUiState.Loading
        val unitId = appContext.getString(R.string.admob_rewarded_unit_id)
        val request = AdRequest.Builder(unitId).build()
        RewardedAd.load(
            request,
            object : AdLoadCallback<RewardedAd> {
                override fun onAdLoaded(ad: RewardedAd) {
                    isRewardedLoading = false
                    val nonce = AdMobPolicyConfig.generateRewardSessionNonce()
                    activeRewardNonce = nonce
                    val uid = activeRewardUserId
                    if (!uid.isNullOrBlank()) {
                        ad.setServerSideVerificationOptions(ServerSideVerificationOptions(uid, nonce))
                    }
                    rewardedAd = ad
                    _isRewardedReady.value = true
                    _rewardedState.value = AdSlotUiState.Ready
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    isRewardedLoading = false
                    Log.w(TAG, "Rewarded ad failed to load: ${adError.message}")
                    rewardedAd = null
                    _isRewardedReady.value = false
                    _rewardedState.value = AdSlotUiState.Error(adError.message)
                }
            }
        )
    }

    fun showRewardedAd(
        activity: Activity,
        currentUserId: String,
        onRewardEarned: (RewardedAdClaimPayload) -> Unit,
        onStatusMessage: (String) -> Unit
    ) {
        if (!_canRequestAds.value || !_isSdkInitialized.value) {
            onStatusMessage("Ad service is awaiting consent or initialization. Please retry in a moment.")
            return
        }
        val ad = rewardedAd
        if (ad == null) {
            preloadRewardedAd()
            onStatusMessage("Loading rewarded video ad... please tap again in a moment.")
            return
        }

        val unitId = appContext.getString(R.string.admob_rewarded_unit_id)
        val sessionNonce = AdMobPolicyConfig.generateRewardSessionNonce()
        activeRewardUserId = currentUserId
        activeRewardNonce = sessionNonce
        ad.setServerSideVerificationOptions(ServerSideVerificationOptions(currentUserId, sessionNonce))

        ad.adEventCallback = object : RewardedAdEventCallback {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                _isRewardedReady.value = false
                preloadRewardedAd()
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                rewardedAd = null
                _isRewardedReady.value = false
                _rewardedState.value = AdSlotUiState.Error(fullScreenContentError.message)
                preloadRewardedAd()
                onStatusMessage("Video ad unavailable right now: ${fullScreenContentError.message}")
            }
        }

        sdkScope.launch(Dispatchers.Main) {
            if (activity.isFinishing || activity.isDestroyed) return@launch
            ad.show(
                activity,
                OnUserEarnedRewardListener { rewardItem ->
                    val amount = rewardItem.amount.coerceAtLeast(AdMobPolicyConfig.REWARDED_CREDITS_PER_AD)
                    onRewardEarned(
                        RewardedAdClaimPayload(
                            rewardNonce = sessionNonce,
                            rewardAmount = amount,
                            rewardType = rewardItem.type.ifBlank { "credits" },
                            adUnitId = unitId
                        )
                    )
                }
            )
        }
    }

    fun loadNativeAd(
        onLoaded: (NativeAd) -> Unit,
        onFailed: (String) -> Unit
    ) {
        if (!_canRequestAds.value || !_isSdkInitialized.value) {
            onFailed("Awaiting consent")
            return
        }
        val unitId = appContext.getString(R.string.admob_native_unit_id)
        val request = NativeAdRequest.Builder(unitId, listOf(NativeAd.NativeAdType.NATIVE))
            .build()

        NativeAdLoader.load(
            request,
            object : NativeAdLoaderCallback {
                override fun onNativeAdLoaded(nativeAd: NativeAd) {
                    sdkScope.launch(Dispatchers.Main) {
                        onLoaded(nativeAd)
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.w(TAG, "Native ad failed to load: ${adError.message}")
                    sdkScope.launch(Dispatchers.Main) {
                        onFailed(adError.message)
                    }
                }
            }
        )
    }

    fun destroyCachedAds() {
        interstitialAd?.destroy()
        interstitialAd = null
        _isInterstitialReady.value = false

        rewardedAd?.destroy()
        rewardedAd = null
        _isRewardedReady.value = false
    }
}
