package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class FaqCategory(val label: String) {
    ALL("All Topics"),
    AUTH("Registration & Login"),
    TOOLKIT("Student AI Toolkit"),
    DOCGEN("Document Generator"),
    SIMILARITY("Similarity & Plagiarism"),
    FILES("PDF & DOCX Files"),
    BILLING("Credits & Subscriptions"),
    PAYMENTS("Payment & Billing Issues"),
    PRIVACY("Privacy & Data Security"),
    SUPPORT("Technical Support")
}

data class FaqItem(
    val id: String,
    val category: FaqCategory,
    val question: String,
    val answer: String
)

private val FAQ_ITEMS = listOf(
    FaqItem(
        id = "auth_1",
        category = FaqCategory.AUTH,
        question = "How do I register or sign in to DocuSimilarity AI?",
        answer = "Tap 'Continue with Google' on the sign-in screen to authenticate securely via Google Credential Manager. Your profile, saved cloud reports, workspace files, and billing history are linked automatically to your verified Google account."
    ),
    FaqItem(
        id = "auth_2",
        category = FaqCategory.AUTH,
        question = "Can I permanently delete my own account and cloud data?",
        answer = "Yes. Go to Sidebar -> Account -> Delete My Account Permanently. Confirm deletion to permanently erase your Cloud Firestore profile, uploaded workspace documents, saved similarity reports, purchase logs, and Firebase Authentication identity."
    ),
    FaqItem(
        id = "toolkit_1",
        category = FaqCategory.TOOLKIT,
        question = "How do Student AI Toolkits format documents for my country or university?",
        answer = "Expand 'Standardized Formatting & Region Standards' in the Student AI Toolkit to select your Country/Region (USA, UK, India UGC/AICTE, EU Bologna, Canada, Australia), Education Level, Institution Name, Citation Style, and Target Scale (from 10 pages up to 200–300 pages)."
    ),
    FaqItem(
        id = "toolkit_2",
        category = FaqCategory.TOOLKIT,
        question = "What does the Academic Document Proofreader tab do?",
        answer = "Upload an existing PDF, DOCX, or TXT manuscript (or paste text) into the Proofreader tab. Gemini AI repairs grammar, spelling, punctuation, sentence clarity, headings, spacing, and alignment while preserving your original research meaning, ready to export as PDF or editable DOCX."
    ),
    FaqItem(
        id = "docgen_1",
        category = FaqCategory.DOCGEN,
        question = "Does the Document Generator support 200–300 page monographs with diagrams?",
        answer = "Yes. Choose the 'Comprehensive (200–300 Pages)' scale and toggle 'Include Diagrams, Charts, TOC & Index' ON. Both PDF and DOCX exports automatically generate a regional institutional cover page, Table of Contents, system diagrams, quantitative benchmark charts, chapter extensions, page numbering, and a Subject Index."
    ),
    FaqItem(
        id = "docgen_2",
        category = FaqCategory.DOCGEN,
        question = "How is Document Correction & Formatting different from creating a new document?",
        answer = "In the Document Generator screen, switch the mode chip to 'Correction & Formatting' to upload an existing draft. Instead of inventing new topics, it preserves 100% of your source ideas while fixing grammar, structure, formatting, and layout for PDF and DOCX download."
    ),
    FaqItem(
        id = "sim_1",
        category = FaqCategory.SIMILARITY,
        question = "What do the Red, Yellow, and Green highlights mean in Similarity Reports?",
        answer = "Every candidate document is audited line-by-line with a color legend: Light Red marks unacceptable similarity (>=70% or verbatim match), Light Yellow marks moderate matching phrases (35%–69% overlap), and Light Green marks acceptable original writing (<35% overlap)."
    ),
    FaqItem(
        id = "sim_2",
        category = FaqCategory.SIMILARITY,
        question = "Are IP address, date, time, and comparison tables included in reports?",
        answer = "Yes. All reports carry the DocuSimilarity AI logo header, Report ID, UTC/local date & time, client IP telemetry, Master vs Candidate SHA-256 & token specs, Comparison Similarity Table, AI synthesis, and full highlighted pages."
    ),
    FaqItem(
        id = "files_1",
        category = FaqCategory.FILES,
        question = "Which document file formats can I upload and download?",
        answer = "You can upload editable Microsoft Word (.docx), text-embedded .pdf, .txt, .md, .csv, .json, and source code files. Reports and generated/corrected manuscripts export directly to PDF, editable DOCX, and HTML."
    ),
    FaqItem(
        id = "files_2",
        category = FaqCategory.FILES,
        question = "Why does a scanned image PDF show fewer words when uploaded?",
        answer = "Scanned image-only PDFs contain bitmap images rather than embedded Unicode text streams. For best accuracy, upload a text-selectable PDF or .docx file, or paste the manuscript text directly."
    ),
    FaqItem(
        id = "billing_1",
        category = FaqCategory.BILLING,
        question = "What is included in Monthly Pro, Annual Pro, and Credit Packages?",
        answer = "Monthly and Annual Pro subscriptions remove all ads, grant priority Gemini AI speed, unlock 200–300 page thesis exports, and include monthly/annual bonus credits plus free-trial eligibility where configured. One-time 25-Credit and 100-Credit packs never expire and can be bought anytime."
    ),
    FaqItem(
        id = "billing_2",
        category = FaqCategory.BILLING,
        question = "How can I earn free credits without a subscription?",
        answer = "Open Pro & Credits and watch a short AdMob rewarded video to earn +3 Bonus Pro AI Credits immediately."
    ),
    FaqItem(
        id = "pay_1",
        category = FaqCategory.PAYMENTS,
        question = "How do I upgrade, cancel, or restore my Google Play subscription?",
        answer = "All payments are processed securely by Google Play Billing. Tap 'Refresh' in Pro & Credits to restore entitlements, or tap 'Manage, Upgrade or Cancel in Google Play' to modify or cancel your renewal anytime in Google Play Subscriptions."
    ),
    FaqItem(
        id = "privacy_1",
        category = FaqCategory.PRIVACY,
        question = "How are my uploaded documents and personal data protected?",
        answer = "Your documents, similarity reports, and billing history are isolated per authenticated user ID in Google Cloud Firestore using zero-trust security rules and Firebase App Check. Other users cannot view your private workspace documents."
    ),
    FaqItem(
        id = "support_1",
        category = FaqCategory.SUPPORT,
        question = "How do I reach 24/7 AI support or human customer service?",
        answer = "Tap 'Ask 24/7 AI Support Assistant' below for instant step-by-step guidance tailored to your active screen, or email human support anytime at documentsimilarityai@gmail.com."
    )
)

@Composable
fun FaqScreen(
    onOpenSupportChat: () -> Unit,
    onStatusMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(FaqCategory.ALL) }
    var expandedId by remember { mutableStateOf<String?>(FAQ_ITEMS.first().id) }

    val filteredItems = remember(query, selectedCategory) {
        FAQ_ITEMS.filter { item ->
            val catOk = selectedCategory == FaqCategory.ALL || item.category == selectedCategory
            val qOk = query.isBlank() ||
                item.question.contains(query, ignoreCase = true) ||
                item.answer.contains(query, ignoreCase = true)
            catOk && qOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.HelpOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Frequently Asked Questions", style = MaterialTheme.typography.headlineSmall)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Search guides on registration, Student AI Toolkits, Document Generator, PDF/DOCX exports, similarity highlights, billing, and security.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search FAQ (e.g. DOCX, refund, 200 pages, Red highlight)...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("faq_search_input")
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FaqCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        if (filteredItems.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No matching FAQ entries found", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Ask our 24/7 AI Customer Support Assistant for an immediate tailored answer.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(onClick = onOpenSupportChat) {
                            Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open 24/7 AI Support Chat")
                        }
                    }
                }
            }
        } else {
            items(filteredItems, key = { it.id }) { item ->
                val isExpanded = expandedId == item.id
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                        .clickable { expandedId = if (isExpanded) null else item.id }
                        .testTag("faq_item_${item.id}")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.category.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(item.question, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            Icon(
                                imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (isExpanded) "Collapse answer" else "Expand answer"
                            )
                        }
                        AnimatedVisibility(visible = isExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                HorizontalDivider()
                                Text(item.answer, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Still need help?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Chat 24/7 with DocuSimilarity AI Support or contact human engineering support directly.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onOpenSupportChat,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("faq_open_support_chat_button")
                        ) {
                            Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("24/7 AI Chat")
                        }
                        OutlinedButton(
                            onClick = { launchSupportEmail(context, onStatusMessage) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Human Support")
                        }
                    }
                }
            }
        }
    }
}
