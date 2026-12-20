package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PurchaseRecord
import com.example.monetization.AdMobConfigSnapshot
import com.example.monetization.AdSlotUiState
import com.example.monetization.BillingPlanUi
import com.example.monetization.PlayBillingManager
import com.example.ui.UiState
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.SidebarAccentCyan
import com.example.ui.theme.SidebarNavyDeep
import com.example.ui.theme.SidebarNavyMid
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonetizationScreen(
    isProSubscriber: Boolean,
    activeSubscriptionProductId: String?,
    isBillingConnected: Boolean,
    bonusCredits: Int,
    plans: List<BillingPlanUi>,
    billingStatusText: String,
    purchaseHistoryState: UiState<List<PurchaseRecord>>,
    isRewardedReady: Boolean,
    rewardedState: AdSlotUiState = AdSlotUiState.Idle,
    isVerifyingReward: Boolean = false,
    isAdSdkInitialized: Boolean,
    canRequestAds: Boolean,
    adMobConfig: AdMobConfigSnapshot,
    privacyOptionsRequired: Boolean,
    consentStatusLabel: String = "",
    isOwnerAdmin: Boolean,
    onWatchRewardedAd: () -> Unit,
    onPurchasePlan: (String) -> Unit,
    onRestorePurchases: () -> Unit,
    onOpenPrivacyOptions: () -> Unit,
    onRefreshConsent: () -> Unit = {},
    onOpenLegal: (LegalTab) -> Unit = {},
    onStatusMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Tier Summary
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(SidebarNavyDeep, SidebarNavyMid)))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.WorkspacePremium,
                        contentDescription = null,
                        tint = SidebarAccentCyan,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isProSubscriber) "DocuSimilarity Pro Active" else "Free Ad-Supported Tier",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    color = if (isProSubscriber) EmeraldTertiary else SidebarAccentCyan.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (isProSubscriber) "AD-FREE" else "STANDARD",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = if (isProSubscriber) {
                    "Ads disabled. Priority Gemini AI, 200–300 page DOCX/PDF templates, Academic Proofreader, and highlighted audit reports unlocked."
                } else {
                    "Start with 5 free starter credits, earn +3 credits via rewarded videos, or upgrade via Google Play Billing to remove ads and unlock Pro limits."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFCBD5E1)
            )

            Surface(
                color = Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Remaining AI Credit Balance", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                    Text(
                        text = "$bonusCredits Credits",
                        style = MaterialTheme.typography.titleMedium,
                        color = SidebarAccentCyan,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("bonus_credits_text")
                    )
                }
            }

            if (isProSubscriber) {
                OutlinedButton(
                    onClick = {
                        val url = PlayBillingManager.buildManageSubscriptionUrl(
                            packageName = context.packageName,
                            activeSku = activeSubscriptionProductId
                        )
                        openExternalUrl(context, url, onStatusMessage)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manage_play_subscription_button")
                ) {
                    Icon(Icons.Filled.ManageAccounts, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Manage, Upgrade or Cancel in Google Play", color = Color.White)
                }
            }
        }

        // Plan Feature & Usage Limits Matrix
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("AI Tools & Usage Limits by Plan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                LimitRow("51 Similarity Modules + Color Highlight", "Credit-based (5 Starter)", "Unlimited Priority")
                HorizontalDivider()
                LimitRow("PDF, DOCX & HTML Branded Reports", "Up to 40 pages / scan", "Unlimited (200–300p)")
                HorizontalDivider()
                LimitRow("Student Proofreader & Formatter", "1 Credit per document", "Unlimited + Batch")
                HorizontalDivider()
                LimitRow("Visual Diagrams, Charts & Subject Index", "Standard templates", "Full Regional Suites")
                HorizontalDivider()
                LimitRow("Ad Experience", "Ad-Supported (+3/video)", "100% Ad-Free")
            }
        }

        // Rewarded Video Ad Card (AdMob)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Earn Free Pro Credits (AdMob Rewarded)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Watch a short sponsored video to earn +3 Bonus Pro AI Credits after server-side verification (credits sync securely to your account).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (rewardedState is AdSlotUiState.Error) {
                    Text(
                        text = "Ad loader notice: ${rewardedState.message}. Tap below to retry loading.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Button(
                    onClick = onWatchRewardedAd,
                    enabled = !isVerifyingReward,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("watch_rewarded_ad_button")
                ) {
                    Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            isVerifyingReward -> "Verifying Reward on Server..."
                            rewardedState is AdSlotUiState.Loading -> "Loading Video Ad..."
                            isRewardedReady -> "Watch Video Ad (+3 Credits)"
                            else -> "Load & Watch Video Ad (+3 Credits)"
                        }
                    )
                }
            }
        }

        // Google Play Billing Subscriptions & Credit Packs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Subscriptions & Credit Packages", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(billingStatusText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = onRestorePurchases, modifier = Modifier.testTag("restore_purchases_button")) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Refresh")
            }
        }

        plans.forEach { plan ->
            val owned = isProSubscriber && activeSubscriptionProductId == plan.productId
            val canUpgradeSub = isProSubscriber && plan.isSubscription && activeSubscriptionProductId != plan.productId
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (owned) EmeraldTertiary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        RoundedCornerShape(18.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (owned) Icons.Filled.CheckCircle else Icons.Filled.Star,
                                contentDescription = null,
                                tint = if (owned) EmeraldTertiary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(plan.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(plan.validityPeriod, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Surface(
                            color = if (plan.isAvailableInPlayStore) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = plan.formattedPrice ?: if (plan.isAvailableInPlayStore) "Play SKU" else "Console Pending",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (plan.isAvailableInPlayStore) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (!plan.offerNote.isNullOrBlank()) {
                        Text(
                            text = plan.offerNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(plan.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = plan.featuresSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Button(
                        onClick = { onPurchasePlan(plan.productId) },
                        enabled = !owned,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("purchase_${plan.productId}")
                    ) {
                        Text(
                            text = when {
                                owned -> "Active Subscription"
                                canUpgradeSub -> "Switch / Upgrade Plan"
                                plan.formattedPrice != null -> "Continue (${plan.formattedPrice})"
                                plan.isSubscription -> "Subscribe via Google Play"
                                else -> "Buy +${plan.creditsIncluded} Credits"
                            }
                        )
                    }
                }
            }
        }

        // Purchase History Section (Synced with Firestore)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Purchase & Credit History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                val records = (purchaseHistoryState as? UiState.Success)?.data.orEmpty()
                if (records.isEmpty()) {
                    Text(
                        text = "No verified Google Play purchases or credit redemptions recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    records.take(15).forEach { rec ->
                        val dateText = rec.createdAt?.toDate()?.let {
                            SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US).format(it)
                        } ?: "Verified"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title.ifBlank { rec.productId }, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Text("$dateText • ${rec.purchaseType} • ${rec.status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = if (rec.creditsGranted > 0) "+${rec.creditsGranted} CR" else rec.formattedPrice,
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldTertiary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Ad Privacy & UMP Consent", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = if (consentStatusLabel.isNotBlank()) "Status: $consentStatusLabel" else "UMP Consent active",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { if (privacyOptionsRequired) onOpenPrivacyOptions() else onRefreshConsent() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ad_privacy_options_button")
                ) {
                    Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (privacyOptionsRequired) "Manage Ad Privacy & Consent Choices"
                        else "Verify & Refresh Ad Privacy Status"
                    )
                }
            }
        }

        // Publisher / Owner Readiness Console (visible only to app owner/admin)
        if (isOwnerAdmin) {
            val activeSkuCount = plans.count { it.isAvailableInPlayStore }
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .testTag("owner_submission_readiness_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Publisher Console: Play, AdMob & AdSense Setup",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    ReadinessStatusRow("Google Play Billing Service", if (isBillingConnected) "Connected" else "Unavailable", isBillingConnected)
                    ReadinessStatusRow("Play Console SKUs Live", "$activeSkuCount / ${plans.size} activated", activeSkuCount == plans.size)
                    ReadinessStatusRow("AdMob SDK & UMP Consent", if (isAdSdkInitialized && canRequestAds) adMobConfig.sdkVersionLabel else "Waiting for Consent/SDK", isAdSdkInitialized && canRequestAds)
                    ReadinessStatusRow(
                        "AdMob Ad Unit Mode",
                        if (adMobConfig.isUsingTestIds) "Test Ads (Debug) • Live IDs (Release)" else "Live Production IDs",
                        !adMobConfig.isUsingTestIds
                    )

                    HorizontalDivider()

                    Text(
                        text = "Copy IDs for Play Console, AdMob & app-ads.txt:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CopyIdChip("Package ID", context.packageName) { copied ->
                            copyText(context, "Package ID", copied, onStatusMessage)
                        }
                        CopyIdChip("AdMob App ID", "ca-app-pub-6559715478019608~2628150725") { copied ->
                            copyText(context, "AdMob App ID", copied, onStatusMessage)
                        }
                        CopyIdChip("Publisher ID", "pub-6559715478019608") { copied ->
                            copyText(context, "Publisher ID", copied, onStatusMessage)
                        }
                        CopyIdChip("Monthly SKU", PlayBillingManager.SUB_PRO_MONTHLY) { copied ->
                            copyText(context, "Monthly SKU", copied, onStatusMessage)
                        }
                        CopyIdChip("Annual SKU", PlayBillingManager.SUB_PRO_ANNUAL) { copied ->
                            copyText(context, "Annual SKU", copied, onStatusMessage)
                        }
                        CopyIdChip("25 Credits SKU", PlayBillingManager.INAPP_CREDITS_PACK) { copied ->
                            copyText(context, "25 Credits SKU", copied, onStatusMessage)
                        }
                        CopyIdChip("100 Credits SKU", PlayBillingManager.INAPP_CREDITS_100) { copied ->
                            copyText(context, "100 Credits SKU", copied, onStatusMessage)
                        }
                        CopyIdChip("Domain", "https://documentsimilarity.com") { copied ->
                            copyText(context, "Official Domain", copied, onStatusMessage)
                        }
                        CopyIdChip("Privacy URL", PRIVACY_POLICY_URL) { copied ->
                            copyText(context, "Privacy Policy URL", copied, onStatusMessage)
                        }
                        CopyIdChip("Delete Account URL", ACCOUNT_DELETION_URL) { copied ->
                            copyText(context, "Account Deletion URL", copied, onStatusMessage)
                        }
                        CopyIdChip(
                            "app-ads.txt",
                            "google.com, pub-6559715478019608, DIRECT, f08c47fec0942fa0"
                        ) { copied ->
                            copyText(context, "app-ads.txt", copied, onStatusMessage)
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "Submit & activate directly in your Google Consoles (Play Console for subscriptions/AAB, AdMob for mobile ads, AdSense for publisher payouts):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { openExternalUrl(context, "https://play.google.com/console", onStatusMessage) },
                            modifier = Modifier.testTag("open_play_console_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play Console")
                        }
                        OutlinedButton(
                            onClick = { openExternalUrl(context, "https://admob.google.com/", onStatusMessage) },
                            modifier = Modifier.testTag("open_admob_console_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("AdMob Console")
                        }
                        OutlinedButton(
                            onClick = { openExternalUrl(context, "https://www.google.com/adsense/", onStatusMessage) },
                            modifier = Modifier.testTag("open_adsense_console_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("AdSense")
                        }
                    }
                }
            }
        }

        // Legal & Support Footer
        HorizontalDivider()
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FlowRow(horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = { onOpenLegal(LegalTab.PrivacyPolicy) }) {
                    Text("Privacy Policy", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = { onOpenLegal(LegalTab.TermsOfService) }) {
                    Text("Terms of Service", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = { launchSupportEmail(context, onStatusMessage) }) {
                    Text(SUPPORT_EMAIL, style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(
                text = COPYRIGHT_TEXT,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LimitRow(feature: String, freeLimit: String, proLimit: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(feature, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1.2f))
        Text(freeLimit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.9f))
        Text(proLimit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f))
    }
}

@Composable
private fun ReadinessStatusRow(label: String, value: String, isReady: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (isReady) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = if (isReady) EmeraldTertiary else Color(0xFFD97706),
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = if (isReady) EmeraldTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun CopyIdChip(label: String, value: String, onCopy: (String) -> Unit) {
    AssistChip(
        onClick = { onCopy(value) },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        leadingIcon = {
            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $label", modifier = Modifier.size(14.dp))
        }
    )
}

private fun copyText(context: Context, label: String, text: String, onStatus: (String) -> Unit) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    onStatus("Copied $label: $text")
}

private fun openExternalUrl(context: Context, url: String, onStatus: (String) -> Unit) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        onStatus("Could not open browser for $url")
    }
}
