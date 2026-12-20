package com.example.monetization

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "PlayBillingManager"

data class BillingPlanUi(
    val productId: String,
    val title: String,
    val description: String,
    val validityPeriod: String,
    val featuresSummary: String,
    val formattedPrice: String?,
    val isSubscription: Boolean,
    val creditsIncluded: Int = 0,
    val isAvailableInPlayStore: Boolean = false,
    val offerNote: String? = null
)

data class VerifiedPurchaseEvent(
    val productId: String,
    val title: String,
    val purchaseType: String,
    val formattedPrice: String,
    val creditsGranted: Int,
    val purchaseTokenHash: String,
    val purchaseToken: String = ""
)

class PlayBillingManager(
    context: Context,
    private val onCreditsGranted: (Int) -> Unit,
    private val onStatusMessage: (String) -> Unit,
    private val onPurchaseVerified: (VerifiedPurchaseEvent) -> Unit = {}
) {

    companion object {
        const val SUB_PRO_MONTHLY = "docusimilarity_pro_monthly"
        const val SUB_PRO_ANNUAL = "docusimilarity_pro_annual"
        const val INAPP_CREDITS_PACK = "docusimilarity_credits_pack"
        const val INAPP_CREDITS_100 = "docusimilarity_credits_100"
        const val CREDITS_PACK_AMOUNT = 25
        const val CREDITS_100_AMOUNT = 100

        fun buildManageSubscriptionUrl(packageName: String, activeSku: String?): String {
            return if (!activeSku.isNullOrBlank()) {
                "https://play.google.com/store/account/subscriptions?sku=$activeSku&package=$packageName"
            } else {
                "https://play.google.com/store/account/subscriptions?package=$packageName"
            }
        }
    }

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _isProSubscriber = MutableStateFlow(false)
    val isProSubscriber: StateFlow<Boolean> = _isProSubscriber.asStateFlow()

    private val _activeSubscriptionProductId = MutableStateFlow<String?>(null)
    val activeSubscriptionProductId: StateFlow<String?> = _activeSubscriptionProductId.asStateFlow()

    private val _billingStatusText = MutableStateFlow("Connecting to Google Play Billing...")
    val billingStatusText: StateFlow<String> = _billingStatusText.asStateFlow()

    private val _plans = MutableStateFlow(defaultCatalog())
    val plans: StateFlow<List<BillingPlanUi>> = _plans.asStateFlow()

    private val productDetailsMap = mutableMapOf<String, ProductDetails>()
    private var activeSubPurchaseToken: String? = null

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { handlePurchase(it) }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                onStatusMessage("Purchase canceled.")
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                refreshAll()
                onStatusMessage("You already own this Pro plan. Entitlement restored.")
            }
            else -> {
                onStatusMessage("Play Billing: ${billingResult.debugMessage.ifBlank { "Error ${billingResult.responseCode}" }}")
            }
        }
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    private fun defaultCatalog(): List<BillingPlanUi> = listOf(
        BillingPlanUi(
            productId = SUB_PRO_MONTHLY,
            title = "DocuSimilarity Pro (Monthly)",
            description = "Ad-free access, priority Gemini AI similarity, 200–300p PDF/DOCX templates, Proofreader & Formatter.",
            validityPeriod = "30 Days • Auto-renews monthly",
            featuresSummary = "Unlimited 51-Module Scans • Highlighted PDF/DOCX • Proofreader • No Ads • +50 Monthly Credits",
            formattedPrice = null,
            isSubscription = true,
            creditsIncluded = 50,
            isAvailableInPlayStore = false,
            offerNote = "7-Day Free Trial (when configured in Play Console) • Cancel anytime"
        ),
        BillingPlanUi(
            productId = SUB_PRO_ANNUAL,
            title = "DocuSimilarity Pro (Annual)",
            description = "Full Pro power all year at 40% savings with 200–300 page dissertation exports & priority support.",
            validityPeriod = "365 Days • Auto-renews annually",
            featuresSummary = "All Monthly Pro benefits • 40% annual savings • Priority 24/7 Support • +200 Annual Credits",
            formattedPrice = null,
            isSubscription = true,
            creditsIncluded = 200,
            isAvailableInPlayStore = false,
            offerNote = "Includes Free Trial (if enabled in Play Console) • Best Value"
        ),
        BillingPlanUi(
            productId = INAPP_CREDITS_PACK,
            title = "25 Deep AI Credits Pack",
            description = "One-time pay-as-you-go pack of 25 Pro AI credits for Proofreader, Document Generator & Deep Scans.",
            validityPeriod = "Non-expiring balance",
            featuresSummary = "+25 Pro AI Credits • Valid across all 51 modules & 200–300p PDF/DOCX exports",
            formattedPrice = null,
            isSubscription = false,
            creditsIncluded = CREDITS_PACK_AMOUNT,
            isAvailableInPlayStore = false,
            offerNote = "One-time consumable pack • +25 Credits"
        ),
        BillingPlanUi(
            productId = INAPP_CREDITS_100,
            title = "100 Scholar Research Credits Pack",
            description = "High-volume credit bundle for thesis batches, institution proofreading, and multi-chapter exports.",
            validityPeriod = "Non-expiring balance",
            featuresSummary = "+100 Pro AI Credits • Ideal for dissertations, bulk similarity audits & institutional checks",
            formattedPrice = null,
            isSubscription = false,
            creditsIncluded = CREDITS_100_AMOUNT,
            isAvailableInPlayStore = false,
            offerNote = "One-time consumable pack • +100 Credits"
        )
    )

    fun startConnection() {
        if (billingClient.isReady) {
            queryCatalogAndPurchases()
            return
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    _isConnected.value = true
                    _billingStatusText.value = "Google Play Billing connected"
                    queryCatalogAndPurchases()
                } else {
                    _isConnected.value = false
                    _billingStatusText.value =
                        "Play Store unavailable (${billingResult.debugMessage.ifBlank { "Code ${billingResult.responseCode}" }})"
                }
            }

            override fun onBillingServiceDisconnected() {
                _isConnected.value = false
                _billingStatusText.value = "Play Billing disconnected (auto-reconnecting)"
            }
        })
    }

    fun endConnection() {
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }

    fun refreshAll() {
        if (!billingClient.isReady) {
            startConnection()
            return
        }
        queryCatalogAndPurchases()
    }

    private fun queryCatalogAndPurchases() {
        querySubscriptionProducts()
        queryInAppProducts()
        refreshPurchases()
    }

    private fun querySubscriptionProducts() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(SUB_PRO_MONTHLY)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build(),
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(SUB_PRO_ANNUAL)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                )
            )
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, result ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                result.productDetailsList.forEach { details ->
                    productDetailsMap[details.productId] = details
                }
                rebuildPlanCatalog()
            } else {
                Log.w(TAG, "SUBS query failed: ${billingResult.debugMessage}")
            }
        }
    }

    private fun queryInAppProducts() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(INAPP_CREDITS_PACK)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(INAPP_CREDITS_100)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )
            )
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, result ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                result.productDetailsList.forEach { details ->
                    productDetailsMap[details.productId] = details
                }
                rebuildPlanCatalog()
            } else {
                Log.w(TAG, "INAPP query failed: ${billingResult.debugMessage}")
            }
        }
    }

    private fun rebuildPlanCatalog() {
        _plans.value = defaultCatalog().map { base ->
            val details = productDetailsMap[base.productId] ?: return@map base
            val firstSubOffer = details.subscriptionOfferDetails?.firstOrNull()
            val pricePhases = firstSubOffer?.pricingPhases?.pricingPhaseList.orEmpty()
            val price = if (base.isSubscription) {
                pricePhases.lastOrNull()?.formattedPrice ?: pricePhases.firstOrNull()?.formattedPrice
            } else {
                details.oneTimePurchaseOfferDetailsList
                    ?.firstOrNull()
                    ?.formattedPrice
                    ?: details.oneTimePurchaseOfferDetails?.formattedPrice
            }
            val offerNote = if (base.isSubscription && pricePhases.size > 1) {
                val intro = pricePhases.first()
                if (intro.priceAmountMicros == 0L) {
                    "Includes Free Trial • Then ${price ?: "standard rate"}"
                } else {
                    "Intro ${intro.formattedPrice} • Then ${price ?: "standard rate"}"
                }
            } else {
                base.offerNote
            }
            base.copy(
                title = details.title.ifBlank { base.title },
                description = details.description.ifBlank { base.description },
                formattedPrice = price,
                isAvailableInPlayStore = true,
                offerNote = offerNote
            )
        }
        val activeSkuCount = _plans.value.count { it.isAvailableInPlayStore }
        if (_isConnected.value) {
            _billingStatusText.value = if (activeSkuCount == 0) {
                "Play Billing connected • Publish SKUs in Play Console to activate live pricing"
            } else {
                "Play Billing active • $activeSkuCount of ${_plans.value.size} SKUs live in Play Store"
            }
        }
    }

    fun refreshPurchases() {
        if (!billingClient.isReady) return

        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        ) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val activePurchase = purchases.firstOrNull {
                    it.purchaseState == Purchase.PurchaseState.PURCHASED &&
                        (it.products.contains(SUB_PRO_MONTHLY) || it.products.contains(SUB_PRO_ANNUAL))
                }
                _isProSubscriber.value = activePurchase != null
                _activeSubscriptionProductId.value = activePurchase?.products?.firstOrNull {
                    it == SUB_PRO_MONTHLY || it == SUB_PRO_ANNUAL
                }
                activeSubPurchaseToken = activePurchase?.purchaseToken
                purchases.forEach { handlePurchase(it) }
            }
        }

        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        ) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                purchases.forEach { handlePurchase(it) }
            }
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) {
            if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
                onStatusMessage("Payment is pending confirmation from Google Play.")
            }
            return
        }

        val creditSku = purchase.products.firstOrNull {
            it == INAPP_CREDITS_PACK || it == INAPP_CREDITS_100
        }
        if (creditSku != null) {
            val consumeParams = ConsumeParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.consumeAsync(consumeParams) { result, _ ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    val qty = purchase.quantity.coerceAtLeast(1)
                    val perUnit = if (creditSku == INAPP_CREDITS_100) CREDITS_100_AMOUNT else CREDITS_PACK_AMOUNT
                    val totalCredits = perUnit * qty
                    val planMeta = _plans.value.firstOrNull { it.productId == creditSku }
                    onCreditsGranted(totalCredits)
                    onPurchaseVerified(
                        VerifiedPurchaseEvent(
                            productId = creditSku,
                            title = planMeta?.title ?: creditSku,
                            purchaseType = "INAPP",
                            formattedPrice = planMeta?.formattedPrice ?: "Google Play",
                            creditsGranted = totalCredits,
                            purchaseTokenHash = purchase.orderId ?: purchase.purchaseToken.take(24),
                            purchaseToken = purchase.purchaseToken
                        )
                    )
                    onStatusMessage("Added +$totalCredits Pro AI Credits to your account!")
                }
            }
            return
        }

        val subSku = purchase.products.firstOrNull { it == SUB_PRO_MONTHLY || it == SUB_PRO_ANNUAL }
        if (subSku != null) {
            _isProSubscriber.value = true
            _activeSubscriptionProductId.value = subSku
            activeSubPurchaseToken = purchase.purchaseToken
            val planMeta = _plans.value.firstOrNull { it.productId == subSku }
            if (!purchase.isAcknowledged) {
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                billingClient.acknowledgePurchase(ackParams) { ackResult ->
                    if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        val bonus = planMeta?.creditsIncluded ?: 50
                        onCreditsGranted(bonus)
                        onPurchaseVerified(
                            VerifiedPurchaseEvent(
                                productId = subSku,
                                title = planMeta?.title ?: subSku,
                                purchaseType = "SUBS",
                                formattedPrice = planMeta?.formattedPrice ?: "Play Subscription",
                                creditsGranted = bonus,
                                purchaseTokenHash = purchase.orderId ?: purchase.purchaseToken.take(24),
                                purchaseToken = purchase.purchaseToken
                            )
                        )
                        onStatusMessage("DocuSimilarity Pro activated (+$bonus bonus credits)!")
                    }
                }
            } else {
                onPurchaseVerified(
                    VerifiedPurchaseEvent(
                        productId = subSku,
                        title = planMeta?.title ?: subSku,
                        purchaseType = "SUBS",
                        formattedPrice = planMeta?.formattedPrice ?: "Play Subscription",
                        creditsGranted = 0,
                        purchaseTokenHash = purchase.orderId ?: purchase.purchaseToken.take(24),
                        purchaseToken = purchase.purchaseToken
                    )
                )
            }
        }
    }

    fun launchPurchase(
        activity: Activity,
        productId: String,
        obfuscatedAccountId: String? = null
    ) {
        if (!billingClient.isReady) {
            startConnection()
            onStatusMessage("Connecting to Google Play Billing... please try again in a moment.")
            return
        }
        val details = productDetailsMap[productId]
        if (details == null) {
            queryCatalogAndPurchases()
            onStatusMessage(
                "SKU '$productId' not found on this Play Store track yet. Upload your signed build and activate '$productId' in Google Play Console."
            )
            return
        }

        val builder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)

        if (details.productType == BillingClient.ProductType.SUBS) {
            val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
            if (offerToken.isNullOrBlank()) {
                onStatusMessage("No active base plan or offer found in Play Console for $productId.")
                return
            }
            builder.setOfferToken(offerToken)
        }

        val flowParamsBuilder = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(builder.build()))

        val oldToken = activeSubPurchaseToken
        if (details.productType == BillingClient.ProductType.SUBS &&
            !oldToken.isNullOrBlank() &&
            _activeSubscriptionProductId.value != null &&
            _activeSubscriptionProductId.value != productId
        ) {
            flowParamsBuilder.setSubscriptionUpdateParams(
                BillingFlowParams.SubscriptionUpdateParams.newBuilder()
                    .setOldPurchaseToken(oldToken)
                    .setSubscriptionReplacementMode(
                        BillingFlowParams.SubscriptionUpdateParams.ReplacementMode.WITH_TIME_PRORATION
                    )
                    .build()
            )
        }

        if (!obfuscatedAccountId.isNullOrBlank()) {
            flowParamsBuilder.setObfuscatedAccountId(obfuscatedAccountId.take(64))
        }

        val result = billingClient.launchBillingFlow(activity, flowParamsBuilder.build())
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            onStatusMessage("Unable to launch checkout: ${result.debugMessage}")
        }
    }
}

class CreditsStore(context: Context, private val uid: String) {
    private val prefs = context.getSharedPreferences("docusim_monetization_prefs", Context.MODE_PRIVATE)
    private val key = "bonus_credits_$uid"

    fun getCredits(): Int = prefs.getInt(key, 5).coerceAtLeast(0)

    fun setCredits(value: Int): Int {
        val clean = value.coerceAtLeast(0)
        prefs.edit().putInt(key, clean).apply()
        return clean
    }

    fun addCredits(amount: Int): Int {
        val updated = (getCredits() + amount).coerceAtLeast(0)
        prefs.edit().putInt(key, updated).apply()
        return updated
    }

    fun clearForUser() {
        prefs.edit().remove(key).apply()
    }
}
