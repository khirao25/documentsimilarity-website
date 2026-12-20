package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessage
import com.example.data.model.CommunityPost
import com.example.data.model.SavedReport
import com.example.data.model.UserProfile
import com.example.notifications.DailyNotificationManager
import com.example.ui.UiState
import com.example.ui.components.SavedReportViewerDialog
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

private fun formatTimestamp(ts: Timestamp?): String {
    val date = (ts ?: Timestamp.now()).toDate()
    return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(date)
}

@Composable
fun SavedReportsScreen(
    reportsState: UiState<List<SavedReport>>,
    onSharePdf: (SavedReport) -> Unit,
    onShareHtml: (SavedReport) -> Unit,
    onDeleteReport: (String) -> Unit,
    onBack: () -> Unit,
    nativeAdContent: (@Composable () -> Unit)? = null
) {
    BackHandler(onBack = onBack)
    var viewingReport by remember { mutableStateOf<SavedReport?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Saved Similarity Reports", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Synced with Cloud Firestore. View full standard audit tables or export as PDF/HTML.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (nativeAdContent != null) {
            item(key = "history_native_ad") {
                nativeAdContent()
            }
        }
        when (reportsState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(reportsState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(14.dp))
                    }
                }
            }
            is UiState.Success -> {
                val reports = reportsState.data
                if (reports.isEmpty()) {
                    item {
                        Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Filled.BookmarkBorder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text("No Saved Reports Yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Run any similarity module and tap Save to store standardized audit reports in your cloud workspace.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(reports, key = { it.id }) { report ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(report.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { onDeleteReport(report.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete report", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Text(
                                    "${report.masterName} vs ${report.candidateName} • ${report.matchCount} matched phrases • ${formatTimestamp(report.createdAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(report.summaryText, style = MaterialTheme.typography.bodySmall)
                                Button(
                                    onClick = { viewingReport = report },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("View Standard Report")
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { onSharePdf(report) }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Share PDF")
                                    }
                                    OutlinedButton(onClick = { onShareHtml(report) }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Share HTML")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (viewingReport != null) {
        val currentReport = viewingReport!!
        SavedReportViewerDialog(
            report = currentReport,
            onDismiss = { viewingReport = null },
            onSharePdf = { onSharePdf(currentReport) },
            onShareHtml = { onShareHtml(currentReport) }
        )
    }
}

@Composable
fun CommunityHubScreen(
    postsState: UiState<List<CommunityPost>>,
    isAdmin: Boolean,
    onPostComment: (String) -> Unit,
    onPostAnnouncement: (String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var commentText by remember { mutableStateOf("") }
    var showAnnouncementDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Community Hub", style = MaterialTheme.typography.headlineSmall)
                    Text("Announcements & peer academic tips", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (isAdmin) {
                    OutlinedButton(onClick = { showAnnouncementDialog = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Announce")
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        label = { Text("Share a tip or question with the community...") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("community_comment_input")
                    )
                    Button(
                        onClick = {
                            if (commentText.isNotBlank()) {
                                onPostComment(commentText)
                                commentText = ""
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("community_post_button")
                    ) {
                        Text("Post Comment")
                    }
                }
            }
        }

        when (postsState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(postsState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(14.dp))
                    }
                }
            }
            is UiState.Success -> {
                val announcements = postsState.data.filter { it.announcement }
                val discussions = postsState.data.filter { !it.announcement }

                if (announcements.isNotEmpty()) {
                    item {
                        Text("Announcements", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    items(announcements, key = { "ann_${it.id}" }) { ann ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(ann.title.ifBlank { "Announcement" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Text(ann.message, style = MaterialTheme.typography.bodySmall)
                                Text("${ann.authorName} • ${formatTimestamp(ann.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                item {
                    Text("Community Discussions", style = MaterialTheme.typography.titleSmall)
                }
                if (discussions.isEmpty()) {
                    item {
                        Text(
                            "No discussions yet. Start a conversation above!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(discussions, key = { "post_${it.id}" }) { post ->
                        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(post.authorName, style = MaterialTheme.typography.titleSmall)
                                    Text(formatTimestamp(post.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(post.message, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAnnouncementDialog) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAnnouncementDialog = false },
            title = { Text("Publish Announcement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Message") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && body.isNotBlank()) {
                        onPostAnnouncement(title, body)
                        showAnnouncementDialog = false
                    }
                }) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { showAnnouncementDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun LiveChatScreen(
    messagesState: UiState<List<ChatMessage>>,
    currentUserId: String,
    onSendMessage: (String, String?, String?) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val (name, text) = readUriTextContent(context, uri)
            onSendMessage(input, name, text.take(400))
            input = ""
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Community Live Chat", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Discuss findings and share text snippets in real time via Cloud Firestore.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                .padding(12.dp)
        ) {
            when (messagesState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is UiState.Error -> {
                    Text(
                        text = messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                is UiState.Success -> {
                    val messages = messagesState.data
                    if (messages.isEmpty()) {
                        Text(
                            text = "No messages yet. Say hello to start collaborating!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                val isMine = msg.authorId == currentUserId
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                                ) {
                                    Surface(
                                        color = if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(msg.authorName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                                Text(formatTimestamp(msg.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Text(msg.message, style = MaterialTheme.typography.bodyMedium)
                                            if (!msg.attachmentName.isNullOrBlank()) {
                                                Column(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(14.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(msg.attachmentName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                                    }
                                                    if (!msg.attachmentPreview.isNullOrBlank()) {
                                                        Text(msg.attachmentPreview, style = MaterialTheme.typography.bodySmall)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
                onClick = { filePicker.launch(arrayOf("text/*", "application/*")) },
                modifier = Modifier.testTag("chat_attach_button")
            ) {
                Icon(Icons.Filled.AttachFile, contentDescription = "Attach file")
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Type message...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_message_input")
            )
            IconButton(
                onClick = {
                    if (input.isNotBlank()) {
                        onSendMessage(input, null, null)
                        input = ""
                    }
                },
                modifier = Modifier.testTag("chat_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun MyAccountScreen(
    userProfileState: UiState<UserProfile?>,
    fallbackEmail: String,
    fallbackName: String,
    isProSubscriber: Boolean = false,
    bonusCredits: Int = 0,
    isDeletingAccount: Boolean = false,
    requiresReauthForDeletion: Boolean = false,
    openDeletionImmediately: Boolean = false,
    onConsumedOpenDeletion: () -> Unit = {},
    onSaveProfile: (
        firstName: String,
        lastName: String,
        address: String,
        city: String,
        state: String,
        country: String,
        phone: String
    ) -> Unit,
    onSignOut: () -> Unit,
    onDismissReauthPrompt: () -> Unit = {},
    onReauthenticateAndDelete: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    onOpenLegal: (LegalTab) -> Unit = {},
    onStatusMessage: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val user = (userProfileState as? UiState.Success)?.data
    val seedKey = user?.userId ?: fallbackEmail
    var firstName by remember(seedKey, user?.firstName) {
        mutableStateOf(user?.firstName?.ifBlank { fallbackName } ?: fallbackName)
    }
    var lastName by remember(seedKey, user?.lastName) { mutableStateOf(user?.lastName ?: "") }
    var address by remember(seedKey, user?.address) { mutableStateOf(user?.address ?: "") }
    var city by remember(seedKey, user?.city) { mutableStateOf(user?.city ?: "") }
    var state by remember(seedKey, user?.state) { mutableStateOf(user?.state ?: "") }
    var country by remember(seedKey, user?.country) { mutableStateOf(user?.country ?: "") }
    var phone by remember(seedKey, user?.phone) { mutableStateOf(user?.phone ?: "") }

    var notifPrefs by remember { mutableStateOf(DailyNotificationManager.getPreferences(context)) }
    var pendingPreviewAfterPermission by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    LaunchedEffect(openDeletionImmediately) {
        if (openDeletionImmediately) {
            showDeleteConfirmDialog = true
            onConsumedOpenDeletion()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val updated = notifPrefs.copy(dailyEnabled = true)
            notifPrefs = updated
            DailyNotificationManager.savePreferences(context, updated)
            DailyNotificationManager.updateAccountSummaryCache(context, bonusCredits, isProSubscriber)
            if (pendingPreviewAfterPermission) {
                pendingPreviewAfterPermission = false
                DailyNotificationManager.dispatchDailyNotificationIfDue(context, forcePreview = true)
                onStatusMessage("Daily notification sent! Scheduled daily at ${updated.preferredHour}:00.")
            } else {
                onStatusMessage("Daily AI notifications enabled.")
            }
        } else {
            pendingPreviewAfterPermission = false
            val updated = notifPrefs.copy(dailyEnabled = false)
            notifPrefs = updated
            DailyNotificationManager.savePreferences(context, updated)
            onStatusMessage("Notification permission denied. You can enable it anytime in Android Settings.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("My Account", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "${user?.email?.ifBlank { fallbackEmail } ?: fallbackEmail} • ${if (isProSubscriber) "DocuSimilarity Pro" else "Free Tier ($bonusCredits Credits)"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )

        if (userProfileState is UiState.Error) {
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(userProfileState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp))
            }
        }

        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = firstName, onValueChange = { firstName = it }, label = { Text("First Name *") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = lastName, onValueChange = { lastName = it }, label = { Text("Last Name") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = state, onValueChange = { state = it }, label = { Text("State") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.weight(1f))
                }

                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onSaveProfile(firstName, lastName, address, city, state, country, phone)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_account_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Profile")
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("account_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        // Daily Notifications & Reminders Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Daily Notifications & Reminders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Sent at most once per day to share AI tool tips, credit & subscription alerts, and academic writing reminders without duplicates.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                NotificationToggleRow(
                    label = "Daily Notifications Enabled",
                    subtitle = "Master switch (once-per-day anti-spam guard active)",
                    checked = notifPrefs.dailyEnabled,
                    testTag = "notif_master_switch",
                    onCheckedChange = { enable ->
                        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !DailyNotificationManager.hasNotificationPermission(context)
                        ) {
                            pendingPreviewAfterPermission = false
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val updated = notifPrefs.copy(dailyEnabled = enable)
                            notifPrefs = updated
                            DailyNotificationManager.savePreferences(context, updated)
                            DailyNotificationManager.updateAccountSummaryCache(context, bonusCredits, isProSubscriber)
                            onStatusMessage(if (enable) "Daily notifications enabled." else "Daily notifications paused.")
                        }
                    }
                )
                HorizontalDivider()
                NotificationToggleRow(
                    label = "AI Tools & New Features",
                    subtitle = "Reminders for Proofreader, Formatter & 51 Modules",
                    checked = notifPrefs.includeToolUpdates,
                    enabled = notifPrefs.dailyEnabled,
                    testTag = "notif_tools_switch",
                    onCheckedChange = { v ->
                        val updated = notifPrefs.copy(includeToolUpdates = v)
                        notifPrefs = updated
                        DailyNotificationManager.savePreferences(context, updated)
                    }
                )
                NotificationToggleRow(
                    label = "Credits & Subscription Status",
                    subtitle = "Remaining balance & Pro renewal updates",
                    checked = notifPrefs.includeCreditStatus,
                    enabled = notifPrefs.dailyEnabled,
                    testTag = "notif_credits_switch",
                    onCheckedChange = { v ->
                        val updated = notifPrefs.copy(includeCreditStatus = v)
                        notifPrefs = updated
                        DailyNotificationManager.savePreferences(context, updated)
                    }
                )
                NotificationToggleRow(
                    label = "Academic & Citation Tips",
                    subtitle = "Regional formatting & similarity threshold tips",
                    checked = notifPrefs.includeAcademicTips,
                    enabled = notifPrefs.dailyEnabled,
                    testTag = "notif_tips_switch",
                    onCheckedChange = { v ->
                        val updated = notifPrefs.copy(includeAcademicTips = v)
                        notifPrefs = updated
                        DailyNotificationManager.savePreferences(context, updated)
                    }
                )
                NotificationToggleRow(
                    label = "Promotional Offers (Optional)",
                    subtitle = "Disable anytime to opt out of Pro upgrade promos",
                    checked = notifPrefs.includePromotions,
                    enabled = notifPrefs.dailyEnabled,
                    testTag = "notif_promo_switch",
                    onCheckedChange = { v ->
                        val updated = notifPrefs.copy(includePromotions = v)
                        notifPrefs = updated
                        DailyNotificationManager.savePreferences(context, updated)
                    }
                )

                OutlinedButton(
                    onClick = {
                        DailyNotificationManager.updateAccountSummaryCache(context, bonusCredits, isProSubscriber)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !DailyNotificationManager.hasNotificationPermission(context)
                        ) {
                            pendingPreviewAfterPermission = true
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val sent = DailyNotificationManager.dispatchDailyNotificationIfDue(context, forcePreview = true)
                            onStatusMessage(
                                if (sent) "Preview notification delivered to your status bar."
                                else "Enable at least one notification category above to preview."
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preview_daily_notification_button")
                ) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Send Test Notification Now")
                }
            }
        }

        // Self-Service Account Deletion & Data Control
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Account Deletion & Data Control",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    "Permanently erase your user profile, uploaded Master/Candidate files, saved similarity reports, purchase logs, and Firebase Auth account from our servers. This cannot be undone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { showDeleteConfirmDialog = true },
                    enabled = !isDeletingAccount,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delete_account_button")
                ) {
                    if (isDeletingAccount) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onError,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Deleting Account...")
                    } else {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete My Account Permanently")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            copyTextToClipboard(context, "Privacy Policy Link", PRIVACY_POLICY_URL, onStatusMessage)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("account_copy_privacy_link_button")
                    ) {
                        Text("Copy Privacy Link", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            copyTextToClipboard(context, "Account Deletion Link", ACCOUNT_DELETION_URL, onStatusMessage)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("account_copy_deletion_link_button")
                    ) {
                        Text("Copy Deletion Link", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Support, Privacy & Legal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "Questions or billing support? Contact $SUPPORT_EMAIL",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onOpenLegal(LegalTab.PrivacyPolicy) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("account_privacy_button")
                    ) {
                        Icon(Icons.Filled.Policy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Privacy & Terms")
                    }
                    OutlinedButton(
                        onClick = { launchSupportEmail(context, onStatusMessage) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("account_support_email_button")
                    ) {
                        Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Email Support")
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

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Delete Account Permanently?") },
            text = {
                Text(
                    "All cloud records for this account—including profile details, saved reports, uploaded workspace files, and billing history—will be permanently deleted. Active Google Play subscriptions must also be canceled in Play Store Subscriptions.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Yes, Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (requiresReauthForDeletion) {
        AlertDialog(
            onDismissRequest = onDismissReauthPrompt,
            title = { Text("Verify Identity to Delete Account") },
            text = {
                Text(
                    "For your security, deleting your account requires a recent Google sign-in. Tap 'Verify with Google & Delete' to confirm.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = onReauthenticateAndDelete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("reauth_delete_account_button")
                ) {
                    Text("Verify with Google & Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissReauthPrompt) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun NotificationToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
