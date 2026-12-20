package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.AiTextUiState
import com.example.data.repository.DocumentType
import com.example.domain.AcademicRegion
import com.example.domain.AcademicTemplateConfig
import com.example.domain.DocumentScale
import com.example.domain.EducationLevel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AcademicTemplateSelectorCard(
    config: AcademicTemplateConfig,
    onConfigChange: (AcademicTemplateConfig) -> Unit,
    testTagPrefix: String
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .testTag("${testTagPrefix}_template_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            "Standardized Formatting & Region Standards",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${config.region.label} • ${config.level.label.substringBefore(' ')} • ${config.scale.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse formatting options" else "Expand formatting options"
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider()
                    Text("Country / Region Standard", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AcademicRegion.entries.forEach { reg ->
                            FilterChip(
                                selected = config.region == reg,
                                onClick = {
                                    onConfigChange(
                                        config.copy(
                                            region = reg,
                                            citationStyle = reg.defaultCitationStyle
                                        )
                                    )
                                },
                                label = { Text(reg.label) }
                            )
                        }
                    }

                    Text("Education / Institution Level", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EducationLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = config.level == lvl,
                                onClick = { onConfigChange(config.copy(level = lvl)) },
                                label = { Text(lvl.label) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = config.institutionName,
                            onValueChange = { onConfigChange(config.copy(institutionName = it)) },
                            label = { Text("University / School") },
                            placeholder = { Text("e.g. Oxford, IIT, MIT") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = config.subjectArea,
                            onValueChange = { onConfigChange(config.copy(subjectArea = it)) },
                            label = { Text("Subject") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Document Page Volume (Supports up to 200–300 Pages)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DocumentScale.entries.forEach { sc ->
                            FilterChip(
                                selected = config.scale == sc,
                                onClick = { onConfigChange(config.copy(scale = sc)) },
                                label = { Text(sc.label) },
                                modifier = Modifier.testTag("${testTagPrefix}_scale_${sc.targetPages}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Include Diagrams, Charts, TOC & Index", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Embeds vector diagrams, quantitative charts, references, page numbers & subject index in PDF & DOCX.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = config.includeVisuals,
                            onCheckedChange = { onConfigChange(config.copy(includeVisuals = it)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StudentToolkitScreen(
    toolkitState: AiTextUiState,
    templateConfig: AcademicTemplateConfig,
    onConfigChange: (AcademicTemplateConfig) -> Unit,
    onCheckPlagiarism: (String) -> Unit,
    onAnalyzeWriting: (String) -> Unit,
    onRunResearchSimilarity: (String) -> Unit,
    onGenerateCitation: (String, String, String, String) -> Unit,
    onValidateCitation: (String) -> Unit,
    onGenerateOutline: (String, AcademicTemplateConfig) -> Unit,
    onImproveAbstract: (String) -> Unit,
    onProofreadDocument: (AcademicTemplateConfig, String, String) -> Unit,
    onExportToolkitPdf: (String, AcademicTemplateConfig, String) -> Unit,
    onExportToolkitDocx: (String, AcademicTemplateConfig, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "Plagiarism Guide",
        "Writing Toolkit",
        "Research Check",
        "Citations",
        "Thesis AI",
        "Proofreader"
    )

    var plagiarismInput by remember { mutableStateOf("") }
    var writingInput by remember { mutableStateOf("") }
    var researchInput by remember { mutableStateOf("") }
    var citeAuthor by remember { mutableStateOf("") }
    var citeYear by remember { mutableStateOf("2026") }
    var citeTitle by remember { mutableStateOf("") }
    var citeStyle by remember { mutableStateOf("APA") }
    var rawCitation by remember { mutableStateOf("") }
    var thesisTopic by remember { mutableStateOf("") }
    var abstractText by remember { mutableStateOf("") }
    var proofreadTitle by remember { mutableStateOf("Academic Manuscript") }
    var proofreadInput by remember { mutableStateOf("") }

    val proofreadPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val (name, text) = readUriTextContent(context, uri)
            proofreadTitle = name.substringBeforeLast('.').ifBlank { "Academic Manuscript" }
            proofreadInput = text
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Student AI Toolkit & Proofreader", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Institution & region-standardized academic formatting (up to 200–300 pages in PDF/DOCX), diagrams, citations, and Academic Document Proofreader.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        AcademicTemplateSelectorCard(
            config = templateConfig,
            onConfigChange = onConfigChange,
            testTagPrefix = "toolkit"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(label) },
                    modifier = Modifier.testTag("toolkit_tab_$idx")
                )
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (selectedTab) {
                    0 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Plagiarism Prevention Guide & Scan", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Paste a paragraph to receive Gemini AI attribution checks, paraphrasing risks, and citation guidance.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = plagiarismInput,
                            onValueChange = { plagiarismInput = it },
                            label = { Text("Paragraph to inspect") },
                            minLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("toolkit_plagiarism_input")
                        )
                        Button(
                            onClick = { onCheckPlagiarism(plagiarismInput) },
                            enabled = toolkitState !is AiTextUiState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("toolkit_plagiarism_button")
                        ) {
                            Text("Analyze with Gemini AI")
                        }
                    }

                    1 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.RateReview, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Academic Writing Toolkit", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedTextField(
                            value = writingInput,
                            onValueChange = { writingInput = it },
                            label = { Text("Paste academic text") },
                            minLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("toolkit_writing_input")
                        )
                        Button(
                            onClick = { onAnalyzeWriting(writingInput) },
                            enabled = toolkitState !is AiTextUiState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("toolkit_writing_button")
                        ) {
                            Text("Analyze Readability & Tone")
                        }
                    }

                    2 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Research Originality Checker", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedTextField(
                            value = researchInput,
                            onValueChange = { researchInput = it },
                            label = { Text("Enter research abstract or text") },
                            minLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("toolkit_research_input")
                        )
                        Button(
                            onClick = { onRunResearchSimilarity(researchInput) },
                            enabled = toolkitState !is AiTextUiState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("toolkit_research_button")
                        ) {
                            Text("Evaluate Originality & Citations")
                        }
                    }

                    3 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.FormatQuote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Citation Generator & Validator", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = citeAuthor,
                                onValueChange = { citeAuthor = it },
                                label = { Text("Author") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = citeYear,
                                onValueChange = { citeYear = it },
                                label = { Text("Year") },
                                singleLine = true,
                                modifier = Modifier.width(100.dp)
                            )
                        }
                        OutlinedTextField(
                            value = citeTitle,
                            onValueChange = { citeTitle = it },
                            label = { Text("Paper / Book Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = citeStyle == "APA", onClick = { citeStyle = "APA" }, label = { Text("APA 7th") })
                            FilterChip(selected = citeStyle == "MLA", onClick = { citeStyle = "MLA" }, label = { Text("MLA 9th") })
                        }
                        Button(
                            onClick = { onGenerateCitation(citeAuthor, citeYear, citeTitle, citeStyle) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("toolkit_generate_citation_button")
                        ) {
                            Text("Generate Citation")
                        }
                        OutlinedTextField(
                            value = rawCitation,
                            onValueChange = { rawCitation = it },
                            label = { Text("Or paste citation to validate") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { onValidateCitation(rawCitation) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Validate Existing Citation")
                        }
                    }

                    4 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Thesis & Academic Manuscript AI", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Generates standardized academic chapters following ${templateConfig.region.label} (${templateConfig.level.label}) rules with diagrams, TOC, index, and PDF/DOCX export up to 200–300 pages.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = thesisTopic,
                            onValueChange = { thesisTopic = it },
                            label = { Text("Thesis / Assignment Topic") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onGenerateOutline(thesisTopic, templateConfig) },
                            enabled = toolkitState !is AiTextUiState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("toolkit_outline_button")
                        ) {
                            Text("Generate Formatted Manuscript (${templateConfig.scale.targetPages}p Scale)")
                        }
                        OutlinedTextField(
                            value = abstractText,
                            onValueChange = { abstractText = it },
                            label = { Text("Abstract to refine") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { onImproveAbstract(abstractText) },
                            enabled = toolkitState !is AiTextUiState.Loading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Analyze & Refine Abstract")
                        }
                    }

                    5 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Spellcheck, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("Academic Document Proofreader", style = MaterialTheme.typography.titleMedium)
                            }
                            TextButton(
                                onClick = { proofreadPicker.launch(arrayOf("text/*", "application/*")) },
                                modifier = Modifier.testTag("toolkit_proofread_upload_button")
                            ) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Upload PDF/DOCX")
                            }
                        }
                        Text(
                            "Upload or paste existing academic documents to fix grammar, spelling, punctuation, sentence clarity, headings, spacing, and alignment while preserving original meaning — exportable as PDF and DOCX.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = proofreadTitle,
                            onValueChange = { proofreadTitle = it },
                            label = { Text("Document Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = proofreadInput,
                            onValueChange = { proofreadInput = it },
                            label = { Text("Paste or upload academic manuscript text") },
                            minLines = 5,
                            maxLines = 10,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("toolkit_proofread_input")
                        )
                        Button(
                            onClick = { onProofreadDocument(templateConfig, proofreadTitle, proofreadInput) },
                            enabled = toolkitState !is AiTextUiState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("toolkit_proofread_run_button")
                        ) {
                            Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Proofread & Format Academic Document")
                        }
                    }
                }
            }
        }

        AiTextStateCard(
            state = toolkitState,
            onExportPdf = { title, content -> onExportToolkitPdf(title, templateConfig, content) },
            onExportDocx = { title, content -> onExportToolkitDocx(title, templateConfig, content) }
        )
    }
}

@Composable
fun DocumentGeneratorScreen(
    defaultAuthor: String,
    generatedState: AiTextUiState,
    templateConfig: AcademicTemplateConfig,
    onConfigChange: (AcademicTemplateConfig) -> Unit,
    onGenerate: (DocumentType, AcademicTemplateConfig, String, String, String) -> Unit,
    onCorrectAndFormat: (AcademicTemplateConfig, String, String) -> Unit,
    onExportPdf: (title: String, author: String, config: AcademicTemplateConfig, content: String) -> Unit,
    onExportDocx: (title: String, author: String, config: AcademicTemplateConfig, content: String) -> Unit,
    onExportHtml: (title: String, author: String, content: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var modeIndex by remember { mutableIntStateOf(0) } // 0 = Generator, 1 = Correction & Formatting
    var docType by remember { mutableStateOf(DocumentType.PROJECT_REPORT) }
    var title by remember { mutableStateOf("") }
    var authors by remember(defaultAuthor) { mutableStateOf(defaultAuthor) }
    var content by remember { mutableStateOf("") }

    var correctionTitle by remember { mutableStateOf("Standardized Document") }
    var correctionContent by remember { mutableStateOf("") }

    val refPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val (name, text) = readUriTextContent(context, uri)
            if (modeIndex == 0) {
                if (title.isBlank()) title = name.substringBeforeLast('.')
                content = text
            } else {
                correctionTitle = name.substringBeforeLast('.').ifBlank { "Corrected Document" }
                correctionContent = text
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Document Generator & Formatter", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Regional & institutional templates (up to 200–300 pages), embedded diagrams & charts, TOC/index, plus Document Correction & Formatting — exportable as PDF and editable DOCX.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = modeIndex == 0,
                onClick = { modeIndex = 0 },
                label = { Text("Create Formatted Doc") },
                modifier = Modifier.testTag("docgen_mode_create")
            )
            FilterChip(
                selected = modeIndex == 1,
                onClick = { modeIndex = 1 },
                label = { Text("Correction & Formatting") },
                modifier = Modifier.testTag("docgen_mode_correct")
            )
        }

        AcademicTemplateSelectorCard(
            config = templateConfig,
            onConfigChange = onConfigChange,
            testTagPrefix = "docgen"
        )

        if (modeIndex == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DocumentType.entries.forEach { type ->
                    FilterChip(
                        selected = docType == type,
                        onClick = { docType = type },
                        label = { Text(type.label) }
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title / Topic") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("docgen_title_input")
                    )
                    OutlinedTextField(
                        value = authors,
                        onValueChange = { authors = it },
                        label = { Text("Author(s)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Source Abstract / Notes", style = MaterialTheme.typography.labelLarge)
                        TextButton(onClick = { refPicker.launch(arrayOf("text/*", "application/*")) }) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Upload PDF/DOCX")
                        }
                    }
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Research notes, chapters, or abstract") },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("docgen_content_input")
                    )
                    Button(
                        onClick = { onGenerate(docType, templateConfig, title, authors, content) },
                        enabled = generatedState !is AiTextUiState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("docgen_generate_button")
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Generate ${docType.label} (${templateConfig.scale.targetPages}p Target)")
                    }
                }
            }
        } else {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Spellcheck, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Document Correction & Formatting", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(
                            onClick = { refPicker.launch(arrayOf("text/*", "application/*")) },
                            modifier = Modifier.testTag("docgen_correction_upload_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Upload File")
                        }
                    }
                    Text(
                        "Automatically fixes sentence structure, grammar, spelling, punctuation, heading hierarchy, paragraph spacing, and alignment while preserving your original meaning.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = correctionTitle,
                        onValueChange = { correctionTitle = it },
                        label = { Text("Document Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = correctionContent,
                        onValueChange = { correctionContent = it },
                        label = { Text("Paste or upload existing document (.docx, .pdf, .txt)") },
                        minLines = 6,
                        maxLines = 12,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("docgen_correction_input")
                    )
                    Button(
                        onClick = { onCorrectAndFormat(templateConfig, correctionTitle, correctionContent) },
                        enabled = generatedState !is AiTextUiState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("docgen_correction_run_button")
                    ) {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Correct & Standardize Document")
                    }
                }
            }
        }

        when (generatedState) {
            is AiTextUiState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Processing ${templateConfig.region.label} formatted output with Gemini...")
                }
            }
            is AiTextUiState.Error -> {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = generatedState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            is AiTextUiState.Streaming -> {
                DocumentOutputCard(
                    title = generatedState.title,
                    content = generatedState.content,
                    isStreaming = true,
                    onExportPdf = { onExportPdf(generatedState.title, authors, templateConfig, generatedState.content) },
                    onExportDocx = { onExportDocx(generatedState.title, authors, templateConfig, generatedState.content) },
                    onExportHtml = { onExportHtml(generatedState.title, authors, generatedState.content) }
                )
            }
            is AiTextUiState.Success -> {
                DocumentOutputCard(
                    title = generatedState.title,
                    content = generatedState.content,
                    isStreaming = false,
                    onExportPdf = { onExportPdf(generatedState.title, authors, templateConfig, generatedState.content) },
                    onExportDocx = { onExportDocx(generatedState.title, authors, templateConfig, generatedState.content) },
                    onExportHtml = { onExportHtml(generatedState.title, authors, generatedState.content) }
                )
            }
            AiTextUiState.Idle -> Unit
        }
    }
}

private fun normalizeDisplayBody(raw: String): String =
    raw.replace(Regex("\\n{3,}"), "\n\n").trim()

@Composable
private fun AiTextStateCard(
    state: AiTextUiState,
    onExportPdf: (title: String, content: String) -> Unit,
    onExportDocx: (title: String, content: String) -> Unit
) {
    when (state) {
        AiTextUiState.Idle -> Unit
        AiTextUiState.Loading -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Analyzing with Gemini AI...")
            }
        }
        is AiTextUiState.Error -> {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = state.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
        is AiTextUiState.Streaming -> {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(state.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = normalizeDisplayBody(state.content),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        is AiTextUiState.Success -> {
            val cleanBody = normalizeDisplayBody(state.content)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(state.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = cleanBody,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onExportPdf(state.title, cleanBody) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toolkit_export_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export PDF")
                        }
                        OutlinedButton(
                            onClick = { onExportDocx(state.title, cleanBody) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toolkit_export_docx_button")
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export DOCX")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentOutputCard(
    title: String,
    content: String,
    isStreaming: Boolean,
    onExportPdf: () -> Unit,
    onExportDocx: () -> Unit,
    onExportHtml: () -> Unit
) {
    val cleanBody = normalizeDisplayBody(content)
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isStreaming) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = cleanBody,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                )
            }
            if (!isStreaming) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onExportPdf,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("docgen_pdf_button")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share PDF")
                    }
                    OutlinedButton(
                        onClick = onExportDocx,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("docgen_docx_button")
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export DOCX")
                    }
                }
                OutlinedButton(
                    onClick = onExportHtml,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("docgen_html_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share HTML")
                }
            }
        }
    }
}
