package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.WorkspaceFile
import com.example.domain.AnalysisModule
import com.example.domain.AnalysisModuleRegistry
import com.example.domain.ModuleCategory
import com.example.domain.SimilarityAnalysisResult
import com.example.ui.AnalysisUiState
import com.example.ui.UiState
import com.example.ui.components.SimilarityResultCard

import com.example.util.DocxProcessor

fun readUriTextContent(context: Context, uri: Uri): Pair<String, String> =
    DocxProcessor.readDocumentText(context, uri)

@Composable
fun WorkspaceHomeScreen(
    masterFilesState: UiState<List<WorkspaceFile>>,
    candidateFilesState: UiState<List<WorkspaceFile>>,
    activeMaster: WorkspaceFile?,
    activeCandidate: WorkspaceFile?,
    analysisState: AnalysisUiState,
    searchQuery: String,
    selectedCategory: ModuleCategory,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (ModuleCategory) -> Unit,
    onAddFile: (role: String, fileName: String, source: String, content: String) -> Unit,
    onSelectFile: (WorkspaceFile) -> Unit,
    onDeleteFile: (WorkspaceFile) -> Unit,
    onLoadHomeSamples: () -> Unit,
    onFetchWebDav: (role: String, url: String, user: String, pass: String) -> Unit,
    onRunSimilarity: () -> Unit,
    onOpenModule: (Int) -> Unit,
    onOpenAllModules: () -> Unit,
    onSaveReport: (SimilarityAnalysisResult) -> Unit,
    onExportPdf: (SimilarityAnalysisResult) -> Unit,
    onExportHtml: (SimilarityAnalysisResult) -> Unit,
    onExportDocx: (SimilarityAnalysisResult) -> Unit = {},
    nativeAdContent: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    var pasteTargetRole by remember { mutableStateOf<String?>(null) }
    var webDavTargetRole by remember { mutableStateOf<String?>(null) }

    val masterPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val (name, text) = readUriTextContent(context, uri)
            onAddFile("MASTER", name, "Device", text)
        }
    }
    val candidatePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val (name, text) = readUriTextContent(context, uri)
            onAddFile("CANDIDATE", name, "Device", text)
        }
    }

    val filteredModules = remember(searchQuery, selectedCategory) {
        AnalysisModuleRegistry.modules.filter { module ->
            val catMatch = selectedCategory == ModuleCategory.ALL || module.category == selectedCategory
            val qMatch = searchQuery.isBlank() ||
                module.name.contains(searchQuery, ignoreCase = true) ||
                module.shortDesc.contains(searchQuery, ignoreCase = true)
            catMatch && qMatch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Analysis Workspace Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Document Similarity Workspace", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Compare Master & Candidate documents or pick any of 51 active modules.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onLoadHomeSamples,
                            modifier = Modifier.testTag("load_home_samples_button")
                        ) {
                            Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sample", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    FileSlotCard(
                        title = "Master Document",
                        filesState = masterFilesState,
                        activeFile = activeMaster,
                        testTagPrefix = "master",
                        onPickDevice = { masterPicker.launch(arrayOf("text/*", "application/*")) },
                        onPasteText = { pasteTargetRole = "MASTER" },
                        onFetchServer = { webDavTargetRole = "MASTER" },
                        onSelectFile = onSelectFile,
                        onDeleteFile = onDeleteFile
                    )

                    FileSlotCard(
                        title = "Candidate Document",
                        filesState = candidateFilesState,
                        activeFile = activeCandidate,
                        testTagPrefix = "candidate",
                        onPickDevice = { candidatePicker.launch(arrayOf("text/*", "application/*")) },
                        onPasteText = { pasteTargetRole = "CANDIDATE" },
                        onFetchServer = { webDavTargetRole = "CANDIDATE" },
                        onSelectFile = onSelectFile,
                        onDeleteFile = onDeleteFile
                    )

                    Button(
                        onClick = onRunSimilarity,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("run_home_analysis_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Run Similarity Analysis", style = MaterialTheme.typography.labelLarge)
                    }

                    when (analysisState) {
                        is AnalysisUiState.Loading -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(10.dp))
                                Text("Analyzing documents...")
                            }
                        }
                        is AnalysisUiState.Error -> {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = analysisState.message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        is AnalysisUiState.Success -> {
                            SimilarityResultCard(
                                result = analysisState.result,
                                onSaveReport = { onSaveReport(analysisState.result) },
                                onExportPdf = { onExportPdf(analysisState.result) },
                                onExportHtml = { onExportHtml(analysisState.result) },
                                onExportDocx = { onExportDocx(analysisState.result) }
                            )
                        }
                        AnalysisUiState.Idle -> Unit
                    }
                }
            }
        }

        if (nativeAdContent != null) {
            item(key = "dashboard_native_ad") {
                nativeAdContent()
            }
        }

        // 51 Active Modules Header + Filter
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("51 Active AI Modules", style = MaterialTheme.typography.titleLarge)
                }
                TextButton(onClick = onOpenAllModules, modifier = Modifier.testTag("view_all_modules_button")) {
                    Text("Catalog (${filteredModules.size})")
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search 51 modules (e.g. Plagiarism, Code Clone, GDPR)...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_module_search")
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModuleCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { onCategoryChange(cat) },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        items(filteredModules, key = { it.id }) { module ->
            ModuleCardRow(module = module, onClick = { onOpenModule(module.id) })
        }
    }

    if (pasteTargetRole != null) {
        PasteDocumentDialog(
            role = pasteTargetRole!!,
            onDismiss = { pasteTargetRole = null },
            onConfirm = { name, content ->
                onAddFile(pasteTargetRole!!, name, "Paste", content)
                pasteTargetRole = null
            }
        )
    }

    if (webDavTargetRole != null) {
        WebDavFetchDialog(
            onDismiss = { webDavTargetRole = null },
            onFetch = { url, user, pass ->
                onFetchWebDav(webDavTargetRole!!, url, user, pass)
                webDavTargetRole = null
            }
        )
    }
}

@Composable
fun ModulesCatalogScreen(
    searchQuery: String,
    selectedCategory: ModuleCategory,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (ModuleCategory) -> Unit,
    onOpenModule: (Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val filtered = remember(searchQuery, selectedCategory) {
        AnalysisModuleRegistry.modules.filter { module ->
            (selectedCategory == ModuleCategory.ALL || module.category == selectedCategory) &&
                (searchQuery.isBlank() ||
                    module.name.contains(searchQuery, ignoreCase = true) ||
                    module.shortDesc.contains(searchQuery, ignoreCase = true))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("All 51 Active Analysis Modules", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Tap any module below to launch its dedicated analyzer with sample data or custom files.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search modules...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("catalog_module_search")
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModuleCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { onCategoryChange(cat) },
                        label = { Text(cat.label) }
                    )
                }
            }
        }
        items(filtered, key = { it.id }) { module ->
            ModuleCardRow(module = module, onClick = { onOpenModule(module.id) })
        }
    }
}

@Composable
fun ModuleWorkspaceScreen(
    module: AnalysisModule,
    masterName: String,
    masterText: String,
    candidateName: String,
    candidateText: String,
    analysisState: AnalysisUiState,
    onUpdateInputs: (String?, String?, String?, String?) -> Unit,
    onLoadSample: () -> Unit,
    onRunAnalysis: () -> Unit,
    onSaveReport: (SimilarityAnalysisResult) -> Unit,
    onExportPdf: (SimilarityAnalysisResult) -> Unit,
    onExportHtml: (SimilarityAnalysisResult) -> Unit,
    onExportDocx: (SimilarityAnalysisResult) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val mPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val (name, text) = readUriTextContent(context, uri)
            onUpdateInputs(name, text, null, null)
        }
    }
    val cPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val (name, text) = readUriTextContent(context, uri)
            onUpdateInputs(null, null, name, text)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("module_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Back")
            }
            OutlinedButton(onClick = onLoadSample, modifier = Modifier.testTag("module_load_sample_button")) {
                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset Sample")
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Module #${module.id + 1} • ${module.category.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(module.name, style = MaterialTheme.typography.headlineSmall)
                Text(module.detailedDesc, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Supported Formats: ${module.fileTypes}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Master Input
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Master: $masterName", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    TextButton(onClick = { mPicker.launch(arrayOf("text/*", "application/*")) }) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Load File")
                    }
                }
                OutlinedTextField(
                    value = masterText,
                    onValueChange = { onUpdateInputs(null, it, null, null) },
                    label = { Text("Master Content") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("module_master_input")
                )
            }
        }

        // Candidate Input
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Candidate: $candidateName", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    TextButton(onClick = { cPicker.launch(arrayOf("text/*", "application/*")) }) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Load File")
                    }
                }
                OutlinedTextField(
                    value = candidateText,
                    onValueChange = { onUpdateInputs(null, null, null, it) },
                    label = { Text("Candidate Content") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("module_candidate_input")
                )
            }
        }

        Button(
            onClick = onRunAnalysis,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("run_module_analysis_button")
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Run ${module.name}")
        }

        when (analysisState) {
            is AnalysisUiState.Loading -> {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is AnalysisUiState.Error -> {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp)) {
                    Text(analysisState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp))
                }
            }
            is AnalysisUiState.Success -> {
                SimilarityResultCard(
                    result = analysisState.result,
                    onSaveReport = { onSaveReport(analysisState.result) },
                    onExportPdf = { onExportPdf(analysisState.result) },
                    onExportHtml = { onExportHtml(analysisState.result) },
                    onExportDocx = { onExportDocx(analysisState.result) }
                )

                if (analysisState.result.diffPreview.isNotEmpty()) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Line-by-Line Diff Preview", style = MaterialTheme.typography.titleSmall)
                            analysisState.result.diffPreview.forEach { diff ->
                                val bg = when (diff.prefix) {
                                    "+" -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                                    "-" -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                }
                                Text(
                                    text = "${diff.prefix} ${diff.text}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(bg)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
            AnalysisUiState.Idle -> Unit
        }
    }
}

@Composable
private fun ModuleCardRow(module: AnalysisModule, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("module_card_${module.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Memory,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${module.id + 1}. ${module.name}",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Text(
                    text = module.shortDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${module.category.label} • ${module.fileTypes}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun FileSlotCard(
    title: String,
    filesState: UiState<List<WorkspaceFile>>,
    activeFile: WorkspaceFile?,
    testTagPrefix: String,
    onPickDevice: () -> Unit,
    onPasteText: () -> Unit,
    onFetchServer: () -> Unit,
    onSelectFile: (WorkspaceFile) -> Unit,
    onDeleteFile: (WorkspaceFile) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onPickDevice,
                modifier = Modifier.testTag("${testTagPrefix}_pick_file_button")
            ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Device File")
            }
            OutlinedButton(
                onClick = onPasteText,
                modifier = Modifier.testTag("${testTagPrefix}_paste_button")
            ) {
                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Paste Text")
            }
            OutlinedButton(
                onClick = onFetchServer,
                modifier = Modifier.testTag("${testTagPrefix}_server_button")
            ) {
                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Server URL")
            }
        }

        when (filesState) {
            is UiState.Loading -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text("Syncing files...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            is UiState.Error -> {
                Text(filesState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val files = filesState.data
                if (files.isEmpty()) {
                    Text(
                        text = "No file selected. Pick a file, paste text, or tap Sample above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    files.forEach { file ->
                        val isSelected = activeFile?.id == file.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface
                                )
                                .clickable { onSelectFile(file) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${file.fileName} (${file.sourceLabel})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onDeleteFile(file) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove file", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PasteDocumentDialog(
    role: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(if (role == "MASTER") "master_paste.txt" else "candidate_paste.txt") }
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste $role Text") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Document Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Document Content") },
                    minLines = 5,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onConfirm(name.ifBlank { "pasted.txt" }, text) },
                enabled = text.isNotBlank()
            ) {
                Text("Add Document")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun WebDavFetchDialog(
    onDismiss: () -> Unit,
    onFetch: (String, String, String) -> Unit
) {
    var url by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fetch from Remote Server (WebDAV/HTTP)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("File URL (https://...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onFetch(url, username, password) }, enabled = url.isNotBlank()) {
                Text("Fetch File")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
