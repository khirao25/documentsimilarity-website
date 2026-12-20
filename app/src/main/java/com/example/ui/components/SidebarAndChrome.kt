package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UserProfile
import com.example.domain.AnalysisModuleRegistry
import com.example.domain.SimilarityAnalysisResult
import com.example.ui.AppDestination
import com.example.ui.theme.SidebarAccentCyan
import com.example.ui.theme.SidebarActiveBg
import com.example.ui.theme.SidebarMuted
import com.example.ui.theme.SidebarNavyDeep
import com.example.ui.theme.SidebarNavyMid
import com.example.ui.theme.SidebarText

@Composable
fun SidebarDrawerContent(
    user: UserProfile?,
    fallbackDisplayName: String,
    currentDestination: AppDestination,
    savedReportsCount: Int,
    onNavigate: (AppDestination) -> Unit,
    onSignOut: () -> Unit,
    onCloseDrawer: (() -> Unit)? = null
) {
    var moduleQuery by remember { mutableStateOf("") }
    val filteredModules = remember(moduleQuery) {
        if (moduleQuery.isBlank()) AnalysisModuleRegistry.modules
        else AnalysisModuleRegistry.modules.filter {
            it.name.contains(moduleQuery, ignoreCase = true) ||
                it.category.label.contains(moduleQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .width(310.dp)
            .fillMaxHeight()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SidebarNavyDeep, SidebarNavyMid, Color(0xFF061630))
                )
            )
            .padding(top = 40.dp, bottom = 16.dp)
    ) {
        // Brand Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, SidebarAccentCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ds_logo_mark),
                        contentDescription = "DocuSimilarity AI logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "DocuSimilarity AI",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Gemini AI • 51 Active Modules",
                        style = MaterialTheme.typography.labelSmall,
                        color = SidebarAccentCyan
                    )
                }
            }
            if (onCloseDrawer != null) {
                IconButton(
                    onClick = onCloseDrawer,
                    modifier = Modifier.testTag("sidebar_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close sidebar",
                        tint = SidebarText
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // User Profile Strip
        Surface(
            color = SidebarActiveBg.copy(alpha = 0.55f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigate(AppDestination.MyAccount) }
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountCircle,
                        contentDescription = "User account",
                        tint = SidebarAccentCyan,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = user?.fullName?.ifBlank { user.email } ?: fallbackDisplayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Account",
                            style = MaterialTheme.typography.bodySmall,
                            color = SidebarMuted
                        )
                    }
                }
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sidebar_logout_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Sign out",
                        tint = SidebarText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Main Workspace Navigation
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item {
                SidebarNavItem(
                    label = "AI Similarity Home",
                    icon = Icons.Filled.Home,
                    selected = currentDestination == AppDestination.Home,
                    testTag = "nav_home",
                    onClick = { onNavigate(AppDestination.Home) }
                )
            }
            item {
                SidebarNavItem(
                    label = "All 51 AI Modules",
                    icon = Icons.Filled.Apps,
                    selected = currentDestination == AppDestination.ModulesCatalog,
                    badge = "51",
                    testTag = "nav_modules",
                    onClick = { onNavigate(AppDestination.ModulesCatalog) }
                )
            }
            item {
                SidebarNavItem(
                    label = "Saved Reports",
                    icon = Icons.Filled.Bookmark,
                    selected = currentDestination == AppDestination.SavedReports,
                    badge = if (savedReportsCount > 0) savedReportsCount.toString() else null,
                    testTag = "nav_reports",
                    onClick = { onNavigate(AppDestination.SavedReports) }
                )
            }
            item {
                SidebarNavItem(
                    label = "Student AI Toolkit",
                    icon = Icons.Filled.School,
                    selected = currentDestination == AppDestination.StudentToolkit,
                    testTag = "nav_toolkit",
                    onClick = { onNavigate(AppDestination.StudentToolkit) }
                )
            }
            item {
                SidebarNavItem(
                    label = "Document Generator",
                    icon = Icons.Filled.Description,
                    selected = currentDestination == AppDestination.DocumentGenerator,
                    testTag = "nav_docgen",
                    onClick = { onNavigate(AppDestination.DocumentGenerator) }
                )
            }
            item {
                SidebarNavItem(
                    label = "Community Hub",
                    icon = Icons.Filled.Forum,
                    selected = currentDestination == AppDestination.CommunityHub,
                    testTag = "nav_community",
                    onClick = { onNavigate(AppDestination.CommunityHub) }
                )
            }
            item {
                SidebarNavItem(
                    label = "Live Chat",
                    icon = Icons.AutoMirrored.Filled.Chat,
                    selected = currentDestination == AppDestination.LiveChat,
                    testTag = "nav_chat",
                    onClick = { onNavigate(AppDestination.LiveChat) }
                )
            }
            item {
                SidebarNavItem(
                    label = "Pro & Credits",
                    icon = Icons.Filled.WorkspacePremium,
                    selected = currentDestination == AppDestination.ProPlans,
                    badge = "PRO",
                    testTag = "nav_pro_plans",
                    onClick = { onNavigate(AppDestination.ProPlans) }
                )
            }
            item {
                SidebarNavItem(
                    label = "FAQ & Help Center",
                    icon = Icons.Filled.HelpOutline,
                    selected = currentDestination == AppDestination.Faq,
                    testTag = "nav_faq",
                    onClick = { onNavigate(AppDestination.Faq) }
                )
            }
            item {
                SidebarNavItem(
                    label = "24/7 AI Support Chat",
                    icon = Icons.Filled.SupportAgent,
                    selected = currentDestination == AppDestination.SupportAssistant,
                    badge = "24/7",
                    testTag = "nav_support_chat",
                    onClick = { onNavigate(AppDestination.SupportAssistant) }
                )
            }
            item {
                SidebarNavItem(
                    label = "Privacy & Legal",
                    icon = Icons.Filled.Policy,
                    selected = currentDestination is AppDestination.LegalAndAbout,
                    testTag = "nav_legal",
                    onClick = { onNavigate(AppDestination.LegalAndAbout()) }
                )
            }

            item {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "QUICK-JUMP 51 MODULES",
                    style = MaterialTheme.typography.labelSmall,
                    color = SidebarMuted,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = moduleQuery,
                    onValueChange = { moduleQuery = it },
                    placeholder = {
                        Text("Filter 51 modules...", style = MaterialTheme.typography.bodySmall, color = SidebarMuted)
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = SidebarMuted, modifier = Modifier.size(18.dp))
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = SidebarText,
                        focusedBorderColor = SidebarAccentCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        cursorColor = SidebarAccentCyan
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .testTag("sidebar_module_search")
                )
                Spacer(Modifier.height(6.dp))
            }

            items(filteredModules, key = { it.id }) { module ->
                val isSelected = currentDestination is AppDestination.ModuleWorkspace &&
                    currentDestination.moduleId == module.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) SidebarActiveBg else Color.Transparent)
                        .clickable { onNavigate(AppDestination.ModuleWorkspace(module.id)) }
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                        .testTag("sidebar_module_${module.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Memory,
                        contentDescription = null,
                        tint = if (isSelected) SidebarAccentCyan else SidebarMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${module.id + 1}. ${module.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSelected) Color.White else SidebarText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onNavigate(AppDestination.LegalAndAbout()) }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "documentsimilarityai@gmail.com",
                style = MaterialTheme.typography.labelSmall,
                color = SidebarAccentCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "© 2026 Document Similarity AI",
                style = MaterialTheme.typography.labelSmall,
                color = SidebarMuted
            )
        }
    }
}

@Composable
private fun SidebarNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    badge: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) SidebarActiveBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) SidebarAccentCyan else SidebarMuted,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else SidebarText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (badge != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(SidebarAccentCyan.copy(alpha = 0.2f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = SidebarAccentCyan
                )
            }
        }
    }
}

@Composable
fun SimilarityResultCard(
    result: SimilarityAnalysisResult,
    onSaveReport: () -> Unit,
    onExportPdf: () -> Unit,
    onExportHtml: () -> Unit,
    onExportDocx: () -> Unit = {}
) {
    StandardSimilarityReportCard(
        result = result,
        onSaveReport = onSaveReport,
        onExportPdf = onExportPdf,
        onExportHtml = onExportHtml,
        onExportDocx = onExportDocx
    )
}
