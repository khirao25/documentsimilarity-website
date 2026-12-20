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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Copyright
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.R
import com.example.ui.theme.SidebarAccentCyan
import com.example.ui.theme.SidebarNavyDeep
import com.example.ui.theme.SidebarNavyMid
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class LegalTab(val title: String) {
    PrivacyPolicy("Privacy Policy"),
    TermsOfService("Terms of Service"),
    DataAndAds("Data & Ads Policy"),
    ContactAndCopyright("Contact & Copyright")
}

const val SUPPORT_EMAIL = "documentsimilarityai@gmail.com"
const val COPYRIGHT_TEXT = "© 2026 Document Similarity AI. All rights reserved."
const val OFFICIAL_DOMAIN_URL = "https://documentsimilarity.com"
const val PRIVACY_POLICY_URL = "https://documentsimilarity.com/privacy-policy"
const val ACCOUNT_DELETION_URL = "https://documentsimilarity.com/delete-account"
const val ASSETLINKS_URL = "https://documentsimilarity.com/.well-known/assetlinks.json"
const val DEEP_LINK_PRIVACY = "docusimilarity://privacy-policy"
const val DEEP_LINK_DELETE_ACCOUNT = "docusimilarity://delete-account"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalAndAboutScreen(
    initialTab: LegalTab = LegalTab.PrivacyPolicy,
    privacyOptionsRequired: Boolean = false,
    onOpenPrivacyOptions: (() -> Unit)? = null,
    onOpenAccountDeletion: (() -> Unit)? = null,
    onStatusMessage: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    val tabs = LegalTab.entries

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand & Legal Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(SidebarNavyDeep, SidebarNavyMid)))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = SidebarAccentCyan,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Document Similarity AI — Legal & Privacy",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Domain: $OFFICIAL_DOMAIN_URL • Package: ${context.packageName}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFCBD5E1)
            )
            Text(
                text = "Support & Privacy Inquiries: $SUPPORT_EMAIL",
                style = MaterialTheme.typography.labelMedium,
                color = SidebarAccentCyan,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Page Switcher Tabs
        PrimaryScrollableTabRow(
            selectedTabIndex = tabs.indexOf(selectedTab),
            edgePadding = 0.dp
        ) {
            tabs.forEach { tab ->
                Tab(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    text = { Text(tab.title) },
                    modifier = Modifier.testTag("legal_tab_${tab.name.lowercase()}")
                )
            }
        }

        when (selectedTab) {
            LegalTab.PrivacyPolicy -> {
                OfficialPrivacyAndDeletionLinksCard(
                    context = context,
                    onOpenAccountDeletion = onOpenAccountDeletion,
                    onStatusMessage = onStatusMessage
                )
                LegalSectionCard(
                    icon = Icons.Filled.PrivacyTip,
                    title = "1. Information We Collect",
                    body = "Document Similarity AI collects only the information necessary to provide secure cloud document comparison and reporting:\n" +
                        "• Account Information: Name, email address, and unique user ID obtained via Google Sign-In (Firebase Authentication).\n" +
                        "• User Content: Master and candidate documents you upload or enter, saved standardized audit reports, and optional community posts or chat messages stored in Cloud Firestore.\n" +
                        "• Audit Report Telemetry: Public and local network IP metadata resolved when you run an analysis so standardized compliance reports include date, time, timezone, and IP audit context.\n" +
                        "• Advertising & Consent Signals: Google AdMob and Google User Messaging Platform (UMP) process device advertising identifiers (AD_ID) and consent preferences on ad-supported tiers."
                )
                LegalSectionCard(
                    icon = Icons.Filled.Security,
                    title = "2. How We Use & Protect Data",
                    body = "• Similarity & AI Analysis: Submitted text is processed through Firebase AI Logic (Gemini models) and local structural engines solely to generate similarity tables, risk classifications, and academic/document insights.\n" +
                        "• Cloud Security: All user workspace files and reports are protected by Firebase App Check and strict zero-trust Firestore Security Rules scoped to your authenticated account.\n" +
                        "• No Sale of Personal Data: Document Similarity AI does not sell, rent, or trade your uploaded documents or personal contact details to third parties."
                )
                LegalSectionCard(
                    icon = Icons.Filled.Description,
                    title = "3. Your Rights, Retention & Account Deletion",
                    body = "• Access & Export: You can view, edit, or export your saved reports as PDF, DOCX, or HTML files at any time.\n" +
                        "• Instant Self-Service Account Deletion: You can permanently delete your own account, user profile, uploaded Master/Candidate files, saved similarity reports, billing logs, and Firebase Auth record anytime in My Account -> Delete My Account Permanently (or via our Account Deletion Link above).\n" +
                        "• Email Request Option: You can also request deletion at any time by emailing $SUPPORT_EMAIL from your registered Google account email."
                )
                if (privacyOptionsRequired && onOpenPrivacyOptions != null) {
                    OutlinedButton(
                        onClick = onOpenPrivacyOptions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("legal_manage_ad_consent_button")
                    ) {
                        Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Manage Ad Privacy & GDPR Consent")
                    }
                }
            }

            LegalTab.TermsOfService -> {
                LegalSectionCard(
                    icon = Icons.Filled.Gavel,
                    title = "1. Acceptance & Permitted Use",
                    body = "By accessing or using Document Similarity AI, you agree to these Terms of Service. You are responsible for ensuring you have the right to upload and analyze any documents submitted to the workspace."
                )
                LegalSectionCard(
                    icon = Icons.Filled.Description,
                    title = "2. AI Output & Academic / Legal Disclaimer",
                    body = "Similarity scores, forensic NLP metrics, and generated documents are provided for informational, educational, and editorial review purposes. They do not constitute legal advice or an official academic determination. Users should independently verify critical findings."
                )
                LegalSectionCard(
                    icon = Icons.Filled.VerifiedUser,
                    title = "3. Subscriptions, Credits & Billing",
                    body = "• Pro Subscriptions: DocuSimilarity Pro (Monthly and Annual) removes banner and interstitial ads and unlocks priority AI features. Subscriptions auto-renew via Google Play unless canceled at least 24 hours before the renewal date.\n" +
                        "• Managing Subscriptions: You can manage or cancel active subscriptions anytime in Google Play Store → Subscriptions.\n" +
                        "• Consumable Credits: One-time 25-Credit Packs and rewarded ad credits apply exclusively within your account."
                )
            }

            LegalTab.DataAndAds -> {
                LegalSectionCard(
                    icon = Icons.Filled.Security,
                    title = "Google Play Data Safety & Third-Party SDKs",
                    body = "This application integrates the following official Google SDKs:\n" +
                        "• Firebase Authentication & Google Credential Manager (Account login)\n" +
                        "• Cloud Firestore & Firebase App Check (Encrypted user storage & abuse prevention)\n" +
                        "• Firebase AI Logic / Gemini API (On-demand document analysis)\n" +
                        "• Google Play Billing Library (In-app subscriptions and credit packs)\n" +
                        "• Google Mobile Ads Next-Gen SDK & UMP SDK (Adaptive banner, native, interstitial, and server-verified rewarded ads with GDPR/CCPA consent management)"
                )
                LegalSectionCard(
                    icon = Icons.Filled.PrivacyTip,
                    title = "Advertising & Publisher Transparency",
                    body = "Free-tier users see anchored banner ads, timed interstitial ads between natural report actions, and optional rewarded video ads for bonus Pro credits. Upgrading to DocuSimilarity Pro disables all ads. Ads are served via Google AdMob (linked with Google AdSense publisher verification and app-ads.txt)."
                )
            }

            LegalTab.ContactAndCopyright -> {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Official Support & Inquiries", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "For customer support, billing questions, privacy/data deletion requests, or copyright inquiries, contact our team directly:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = SUPPORT_EMAIL,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(12.dp)
                                    .testTag("contact_email_text")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { launchSupportEmail(context, onStatusMessage) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("email_support_button")
                            ) {
                                Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Send Email")
                            }
                            OutlinedButton(
                                onClick = { copySupportEmail(context, onStatusMessage) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("copy_support_email_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Email")
                            }
                        }
                    }
                }

                OfficialPrivacyAndDeletionLinksCard(
                    context = context,
                    onOpenAccountDeletion = onOpenAccountDeletion,
                    onStatusMessage = onStatusMessage
                )

                LegalSectionCard(
                    icon = Icons.Filled.Copyright,
                    title = "Copyright & Intellectual Property",
                    body = "$COPYRIGHT_TEXT\n\nDocument Similarity AI, the DocuSimilarity AI emblem, report templates, and 51-module analysis workflows are proprietary works of Document Similarity AI. Unauthorized reproduction or redistribution of the application binaries, branding, or interface assets is prohibited."
                )
            }
        }

        HorizontalDivider()

        // Persistent Footer with Contact & Copyright
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Contact: $SUPPORT_EMAIL",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.copyright_notice),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("legal_copyright_footer")
            )
        }
    }
}

@Composable
fun OfficialPrivacyAndDeletionLinksCard(
    context: Context,
    onOpenAccountDeletion: (() -> Unit)? = null,
    onStatusMessage: (String) -> Unit = {}
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Official Privacy Policy & Account Deletion Links",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "1. Privacy Policy URL (Google Play / App Deep Link):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = PRIVACY_POLICY_URL,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(10.dp)
                        .testTag("privacy_policy_url_text")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { openExternalLegalUrl(context, PRIVACY_POLICY_URL, onStatusMessage) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_privacy_policy_url_button")
                ) {
                    Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Open URL")
                }
                OutlinedButton(
                    onClick = { copyTextToClipboard(context, "Privacy Policy URL", PRIVACY_POLICY_URL, onStatusMessage) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_privacy_policy_link_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy Link")
                }
            }
            OutlinedButton(
                onClick = {
                    shareStandaloneHtmlPage(
                        context = context,
                        fileName = "privacy-policy.html",
                        title = "DocuSimilarity AI Privacy Policy",
                        htmlContent = buildStandalonePrivacyPolicyHtml()
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("share_privacy_html_button")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share Privacy Policy HTML Page")
            }

            HorizontalDivider()

            Text(
                text = "2. Delete User Account URL (Play Console Data Safety / App Deep Link):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error
            )
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = ACCOUNT_DELETION_URL,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .padding(10.dp)
                        .testTag("account_deletion_url_text")
                )
            }
            if (onOpenAccountDeletion != null) {
                Button(
                    onClick = onOpenAccountDeletion,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("legal_go_to_delete_account_button")
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete My Account Now (In-App)")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { openExternalLegalUrl(context, ACCOUNT_DELETION_URL, onStatusMessage) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_account_deletion_url_button")
                ) {
                    Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Open URL")
                }
                OutlinedButton(
                    onClick = { copyTextToClipboard(context, "Account Deletion URL", ACCOUNT_DELETION_URL, onStatusMessage) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_account_deletion_link_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy Link")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { launchAccountDeletionEmail(context, onStatusMessage) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("email_account_deletion_button")
                ) {
                    Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Email Deletion")
                }
                OutlinedButton(
                    onClick = {
                        shareStandaloneHtmlPage(
                            context = context,
                            fileName = "delete-account.html",
                            title = "DocuSimilarity AI Account Deletion Page",
                            htmlContent = buildStandaloneAccountDeletionHtml()
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_deletion_html_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share HTML")
                }
            }

            HorizontalDivider()

            Text(
                text = "Domain Connection & Hosting Package ($OFFICIAL_DOMAIN_URL):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Android App Links are verified against $ASSETLINKS_URL for package ${context.packageName}. Export the complete website ZIP below to deploy /privacy-policy, /delete-account, .well-known/assetlinks.json, and app-ads.txt to your documentsimilarity.com web host.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = {
                    exportDomainWebsiteZip(context)
                        .onSuccess { onStatusMessage("Website ZIP ready to upload to documentsimilarity.com") }
                        .onFailure { onStatusMessage("Website export failed: ${it.message}") }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_domain_website_zip_button")
            ) {
                Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export documentsimilarity.com Website Bundle (.zip)")
            }
        }
    }
}

@Composable
fun LegalAndAboutScreenWithDialogWrapper(
    initialTab: LegalTab = LegalTab.PrivacyPolicy,
    onOpenAccountDeletion: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    LegalAndAboutDialog(
        initialTab = initialTab,
        onOpenAccountDeletion = onOpenAccountDeletion,
        onDismiss = onDismiss
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalAndAboutDialog(
    initialTab: LegalTab = LegalTab.PrivacyPolicy,
    onOpenAccountDeletion: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Privacy, Terms & Account Deletion") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_legal_dialog_button")) {
                            Icon(Icons.Filled.Close, contentDescription = "Close legal page")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                LegalAndAboutScreen(
                    initialTab = initialTab,
                    onOpenAccountDeletion = onOpenAccountDeletion,
                    onBack = onDismiss
                )
            }
        }
    }
}

@Composable
private fun LegalSectionCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

fun launchSupportEmail(context: Context, onStatus: (String) -> Unit = {}) {
    runCatching {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$SUPPORT_EMAIL")
            putExtra(Intent.EXTRA_SUBJECT, "Document Similarity AI Support Inquiry")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        copySupportEmail(context, onStatus)
    }
}

fun launchAccountDeletionEmail(context: Context, onStatus: (String) -> Unit = {}) {
    runCatching {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$SUPPORT_EMAIL?subject=${Uri.encode("Account Deletion Request — Document Similarity AI")}")
            putExtra(
                Intent.EXTRA_TEXT,
                "Please permanently delete my DocuSimilarity AI (Document Similarity AI) account and all associated Firestore workspace files, reports, and billing logs."
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        copySupportEmail(context, onStatus)
    }
}

fun copySupportEmail(context: Context, onStatus: (String) -> Unit = {}) {
    copyTextToClipboard(context, "Support Email", SUPPORT_EMAIL, onStatus)
}

fun copyTextToClipboard(context: Context, label: String, text: String, onStatus: (String) -> Unit = {}) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    onStatus("Copied $label: $text")
}

private fun shareStandaloneHtmlPage(context: Context, fileName: String, title: String, htmlContent: String) {
    runCatching {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(htmlContent, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/html"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Share $title").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}

fun openExternalLegalUrl(context: Context, url: String, onStatus: (String) -> Unit = {}) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        copyTextToClipboard(context, "URL", url, onStatus)
    }
}

fun buildAssetLinksJson(packageName: String = "com.aistudio.docusimilarity.kxmrqt"): String = """
    [
      {
        "relation": ["delegate_permission/common.handle_all_urls"],
        "target": {
          "namespace": "android_app",
          "package_name": "$packageName",
          "sha256_cert_fingerprints": [
            "E2:37:82:DA:54:CC:68:3E:44:E6:CB:8D:AF:16:7F:2A:9D:AF:2E:F5:8B:01:B1:61:AF:8E:B0:17:DE:8C:86:5E"
          ]
        }
      }
    ]
""".trimIndent()

fun exportDomainWebsiteZip(context: Context): Result<File> {
    return try {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "DocuSimilarity_Domain_Website.zip")
        val entries = mapOf(
            "index.html" to buildStandaloneLandingHtml(),
            "privacy-policy/index.html" to buildStandalonePrivacyPolicyHtml(),
            "delete-account/index.html" to buildStandaloneAccountDeletionHtml(),
            ".well-known/assetlinks.json" to buildAssetLinksJson(context.packageName),
            "app-ads.txt" to "google.com, pub-6559715478019608, DIRECT, f08c47fec0942fa0\n"
        )
        ZipOutputStream(BufferedOutputStream(FileOutputStream(file))).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "documentsimilarity.com Website Bundle")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Share documentsimilarity.com Website ZIP").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        Result.success(file)
    } catch (e: Exception) {
        Result.failure(e)
    }
}

fun buildStandaloneLandingHtml(): String = """
    <!DOCTYPE html>
    <html lang="en">
    <head>
      <meta charset="UTF-8" />
      <meta name="viewport" content="width=device-width, initial-scale=1.0" />
      <title>DocuSimilarity AI — Official Platform</title>
      <link rel="canonical" href="$OFFICIAL_DOMAIN_URL/" />
      <style>
        body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; max-width: 860px; margin: auto; padding: 28px; color: #0f172a; line-height: 1.65; background: #f8fafc; }
        .card { background: #fff; border: 1px solid #cbd5e1; border-radius: 14px; padding: 28px; }
        h1 { color: #071a3b; }
        a.btn { display: inline-block; background: #1e3a8a; color: #fff; text-decoration: none; padding: 10px 16px; border-radius: 8px; font-weight: 600; margin-right: 10px; margin-top: 8px; }
        a.btn-red { background: #dc2626; }
      </style>
    </head>
    <body>
      <div class="card">
        <h1>DocuSimilarity AI (Document Similarity AI)</h1>
        <p>51 AI Document &amp; Plagiarism Similarity Modules, Student AI Toolkits, Standardized Academic Document Generator, and Verified Similarity Audit Reports.</p>
        <a class="btn" href="$PRIVACY_POLICY_URL">Privacy Policy</a>
        <a class="btn btn-red" href="$ACCOUNT_DELETION_URL">Delete User Account</a>
        <p style="margin-top:24px;color:#475569;">$COPYRIGHT_TEXT &bull; <a href="mailto:$SUPPORT_EMAIL">$SUPPORT_EMAIL</a></p>
      </div>
    </body>
    </html>
""".trimIndent()

fun buildStandalonePrivacyPolicyHtml(): String = """
    <!DOCTYPE html>
    <html lang="en">
    <head>
      <meta charset="UTF-8" />
      <meta name="viewport" content="width=device-width, initial-scale=1.0" />
      <title>Privacy Policy — Document Similarity AI (DocuSimilarity AI)</title>
      <link rel="canonical" href="$PRIVACY_POLICY_URL" />
      <style>
        body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; max-width: 820px; margin: auto; padding: 28px; color: #0f172a; line-height: 1.65; background: #f8fafc; }
        .card { background: #fff; border: 1px solid #cbd5e1; border-radius: 14px; padding: 28px; }
        h1, h2 { color: #071a3b; }
        .meta { color: #475569; font-size: 14px; margin-bottom: 18px; }
      </style>
    </head>
    <body>
      <div class="card">
        <h1>Privacy Policy — Document Similarity AI (DocuSimilarity AI)</h1>
        <p class="meta">Effective Date: December 2026 &bull; Domain: <a href="$OFFICIAL_DOMAIN_URL">$OFFICIAL_DOMAIN_URL</a> &bull; Contact Email: <a href="mailto:$SUPPORT_EMAIL">$SUPPORT_EMAIL</a></p>
        <h2>1. Information We Collect</h2>
        <p>We collect Google Sign-In profile identifiers (name, email, UID), user-uploaded documents and reports stored in Cloud Firestore, audit report session telemetry (date, time, timezone, IP address), Google Play Billing purchase verification tokens, and Google AdMob/UMP advertising consent signals.</p>
        <h2>2. How We Use &amp; Protect Information</h2>
        <p>Submitted text is processed via Firebase AI Logic (Gemini) and local structural engines strictly to generate similarity reports, academic documents, and proofread outputs. Data is protected by Firebase App Check and zero-trust per-user Firestore Security Rules. We never sell personal data.</p>
        <h2>3. Account Deletion &amp; Data Rights</h2>
        <p>Users can permanently delete their account and all associated Firestore files, saved reports, and purchase records directly inside the app via <strong>My Account &rarr; Delete My Account Permanently</strong>, at <a href="$ACCOUNT_DELETION_URL">$ACCOUNT_DELETION_URL</a>, or by emailing <a href="mailto:$SUPPORT_EMAIL">$SUPPORT_EMAIL</a>.</p>
        <p style="margin-top:24px;color:#475569;">$COPYRIGHT_TEXT</p>
      </div>
    </body>
    </html>
""".trimIndent()

fun buildStandaloneAccountDeletionHtml(): String = """
    <!DOCTYPE html>
    <html lang="en">
    <head>
      <meta charset="UTF-8" />
      <meta name="viewport" content="width=device-width, initial-scale=1.0" />
      <title>Account Deletion — Document Similarity AI (DocuSimilarity AI)</title>
      <link rel="canonical" href="$ACCOUNT_DELETION_URL" />
      <style>
        body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; max-width: 780px; margin: auto; padding: 28px; color: #0f172a; line-height: 1.65; background: #f8fafc; }
        .card { background: #fff; border: 1px solid #fecaca; border-radius: 14px; padding: 28px; }
        h1, h2 { color: #991b1b; }
        .btn { display: inline-block; background: #dc2626; color: #fff; text-decoration: none; padding: 10px 18px; border-radius: 8px; font-weight: 600; margin-top: 8px; }
      </style>
    </head>
    <body>
      <div class="card">
        <h1>Delete User Account — Document Similarity AI (DocuSimilarity AI)</h1>
        <p>Users can permanently delete their DocuSimilarity AI account and all associated cloud data using either method below:</p>
        <h2>Method 1: Instant In-App Self-Service Deletion</h2>
        <ol>
          <li>Open the <strong>DocuSimilarity AI</strong> Android app (or tap <a href="$DEEP_LINK_DELETE_ACCOUNT">Open Delete Account Screen</a>).</li>
          <li>Navigate to <strong>Sidebar &rarr; My Account</strong>.</li>
          <li>Tap <strong>Delete My Account Permanently</strong> and confirm with Google Identity verification.</li>
        </ol>
        <h2>Method 2: Email Deletion Request</h2>
        <p>Send a deletion request from your registered Google email address to <a href="mailto:$SUPPORT_EMAIL">$SUPPORT_EMAIL</a>.</p>
        <a class="btn" href="mailto:$SUPPORT_EMAIL?subject=Account%20Deletion%20Request">Request Account Deletion via Email</a>
        <p style="margin-top:20px;"><strong>Data Deleted Immediately:</strong> User profile, uploaded Master/Candidate documents, saved reports, billing logs, notification preferences, and Firebase Auth credentials.</p>
        <p style="color:#475569;">$COPYRIGHT_TEXT &bull; <a href="$PRIVACY_POLICY_URL">Privacy Policy</a></p>
      </div>
    </body>
    </html>
""".trimIndent()
