package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.ui.SupportChatBubble

@Composable
fun SupportChatScreen(
    messages: List<SupportChatBubble>,
    isReplying: Boolean,
    activeContextSection: String,
    isProSubscriber: Boolean,
    bonusCredits: Int,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    onStatusMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var showHumanEscalationDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, messages.lastOrNull()?.text) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val starterPrompts = listOf(
        "How do Red/Yellow/Green similarity highlights work?",
        "How do I export a 200-300 page DOCX & PDF?",
        "Explain subscriptions & credit packs",
        "Troubleshoot PDF/DOCX upload",
        "How do I request human support?"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("24/7 AI Customer Support", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Context: $activeContextSection • ${if (isProSubscriber) "Pro" else "$bonusCredits Credits"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(
                onClick = onClearChat,
                modifier = Modifier.testTag("support_clear_button")
            ) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = "Reset support chat")
            }
        }

        // Starter quick-question chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            starterPrompts.forEach { q ->
                AssistChip(
                    onClick = { onSendMessage(q) },
                    label = { Text(q, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f))
                .padding(12.dp)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { bubble ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (bubble.isUser) Alignment.End else Alignment.Start
                    ) {
                        Surface(
                            color = if (bubble.isUser) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            tonalElevation = 1.dp
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (bubble.isUser) "You" else "DocuSimilarity AI Support",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(bubble.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = { showHumanEscalationDialog = true },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("support_human_escalation_button")
        ) {
            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Need Human Support? Escalate Ticket ($SUPPORT_EMAIL)")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask any question about DocuSimilarity AI...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("support_chat_input")
            )
            if (isReplying) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
            } else {
                IconButton(
                    onClick = {
                        if (input.isNotBlank()) {
                            onSendMessage(input)
                            input = ""
                        }
                    },
                    modifier = Modifier.testTag("support_chat_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send support message",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }

    if (showHumanEscalationDialog) {
        var issueSummary by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showHumanEscalationDialog = false },
            title = { Text("Escalate to Human Support") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Send your current context ($activeContextSection) and issue directly to our human support team at $SUPPORT_EMAIL.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = issueSummary,
                        onValueChange = { issueSummary = it },
                        label = { Text("Describe your issue (optional)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    sendEscalationEmail(
                        context = context,
                        section = activeContextSection,
                        summary = issueSummary,
                        recentTranscript = messages.takeLast(4).joinToString("\n") {
                            "${if (it.isUser) "User" else "Bot"}: ${it.text}"
                        },
                        onStatusMessage = onStatusMessage
                    )
                    showHumanEscalationDialog = false
                }) {
                    Text("Send Ticket")
                }
            },
            dismissButton = {
                TextButton(onClick = { showHumanEscalationDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun sendEscalationEmail(
    context: Context,
    section: String,
    summary: String,
    recentTranscript: String,
    onStatusMessage: (String) -> Unit
) {
    val body = buildString {
        appendLine("Active Section: $section")
        if (summary.isNotBlank()) {
            appendLine("Issue Description: $summary")
        }
        appendLine()
        appendLine("Recent Support Chat Transcript:")
        appendLine(recentTranscript)
    }
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:$SUPPORT_EMAIL")
        putExtra(Intent.EXTRA_SUBJECT, "DocuSimilarity AI Human Support Escalation ($section)")
        putExtra(Intent.EXTRA_TEXT, body)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Contact Human Support"))
    }.onFailure {
        onStatusMessage("No email app available. Write to $SUPPORT_EMAIL")
    }
}
