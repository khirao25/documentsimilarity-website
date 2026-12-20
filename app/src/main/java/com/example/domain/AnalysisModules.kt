package com.example.domain

enum class ModuleCategory(val label: String) {
    ALL("All 51"),
    DOCUMENT_ACADEMIC("Document & Academic"),
    CODE_ENGINEERING("Code & Engineering"),
    LEGAL_COMPLIANCE("Legal & Compliance"),
    SECURITY_FORENSICS("Security & Media")
}

data class AnalysisModule(
    val id: Int,
    val name: String,
    val category: ModuleCategory,
    val shortDesc: String,
    val detailedDesc: String,
    val fileTypes: String,
    val sampleMasterName: String,
    val sampleMasterText: String,
    val sampleCandidateName: String,
    val sampleCandidateText: String
)

object AnalysisModuleRegistry {
    private val docSampleMaster = """
        Artificial intelligence and neural semantic embeddings enable rapid comparison across large university research repositories.
        According to recent natural language processing studies, transformer encoders capture contextual similarity beyond exact keyword overlap.
        Academic integrity frameworks require transparent citation tracking, paraphrase verification, and reproducible methodology documentation.
        In Section 3, we evaluate cosine similarity thresholds using normalized term-frequency vectors across 1,200 peer-reviewed abstracts.
    """.trimIndent()

    private val docSampleCandidate = """
        Neural semantic embeddings and artificial intelligence enable rapid comparison across academic research repositories.
        Recent natural language processing studies demonstrate that transformer encoders capture contextual similarity beyond exact keyword overlap.
        Transparent citation tracking and reproducible methodology documentation are essential parts of university integrity frameworks.
        In Section 3, cosine similarity thresholds are evaluated using normalized term-frequency vectors across 1,200 peer-reviewed abstracts.
    """.trimIndent()

    private val codeSampleMaster = """
        fun computeJaccardSimilarity(source: String, target: String): Double {
            val tokensA = source.lowercase().split(Regex("\\W+")).filter { it.length > 2 }.toSet()
            val tokensB = target.lowercase().split(Regex("\\W+")).filter { it.length > 2 }.toSet()
            if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0
            val intersection = tokensA.intersect(tokensB).size
            val union = tokensA.union(tokensB).size
            return (intersection.toDouble() / union.toDouble()) * 100.0
        }
    """.trimIndent()

    private val codeSampleCandidate = """
        fun calculateTokenOverlap(docOne: String, docTwo: String): Double {
            val wordsA = docOne.lowercase().split(Regex("\\W+")).filter { it.length > 2 }.toSet()
            val wordsB = docTwo.lowercase().split(Regex("\\W+")).filter { it.length > 2 }.toSet()
            if (wordsA.isEmpty() || wordsB.isEmpty()) return 0.0
            val common = wordsA.intersect(wordsB).size
            val total = wordsA.union(wordsB).size
            return (common.toDouble() / total.toDouble()) * 100.0
        }
    """.trimIndent()

    private val legalSampleMaster = """
        MASTER SERVICES AGREEMENT - CLAUSE 8.2 LIMITATION OF LIABILITY.
        Neither party shall be liable for indirect, incidental, or consequential damages arising out of this Agreement.
        Contractor agrees to indemnify Client against third-party intellectual property infringement claims.
        All personal data processed under this Agreement must comply with GDPR Article 28 data protection safeguards.
        Termination requires 30 days written notice. Governing law shall be the State of Delaware.
    """.trimIndent()

    private val legalSampleCandidate = """
        VENDOR SERVICES CONTRACT - SECTION 8.2 LIABILITY & INDEMNITY.
        Vendor shall assume unlimited liability for indirect, incidental, or consequential damages arising out of this Agreement.
        Contractor agrees to indemnify Client against third-party intellectual property infringement claims.
        Contact admin@vendor-example.com or +1-555-019-2834 for account records. Missing GDPR Article 28 privacy notice.
        Immediate termination without notice is permitted at sole discretion.
    """.trimIndent()

    private val configSampleMaster = """
        service: docu-similarity-api
        version: "4.0.0"
        auth_mode: oauth2_strict
        max_upload_mb: 25
        rate_limit_rpm: 120
        encryption: aes-256-gcm
        backup_enabled: true
        audit_logging: true
    """.trimIndent()

    private val configSampleCandidate = """
        service: docu-similarity-api
        version: "4.0.1-hotfix"
        auth_mode: legacy_token
        max_upload_mb: 100
        rate_limit_rpm: 120
        encryption: aes-256-gcm
        backup_enabled: false
        audit_logging: true
        debug_port_exposed: true
    """.trimIndent()

    private val financeSampleMaster = """
        Q1 Ledger Audit: Revenue 14200, Hosting 1250, Research Grant 8500, Payroll 6400, Licenses 980.
        Q2 Ledger Audit: Revenue 15100, Hosting 1310, Research Grant 8600, Payroll 6450, Licenses 1020.
    """.trimIndent()

    private val financeSampleCandidate = """
        Q1 Ledger Audit: Revenue 14200, Hosting 1250, Research Grant 8500, Payroll 6400, Licenses 980.
        Q2 Ledger Audit: Revenue 15100, Hosting 94800, Research Grant 8600, Payroll 6450, Licenses 1020.
    """.trimIndent()

    private val securitySampleMaster = """
        [INFO] 2026-12-14 04:00:01 AuthService: User login verified ip=10.0.14.22 status=200
        [INFO] 2026-12-14 04:00:15 SimilarityEngine: Indexed 42 documents latency_ms=118
        [INFO] 2026-12-14 04:01:02 ExportService: Generated PDF report size_kb=312
    """.trimIndent()

    private val securitySampleCandidate = """
        [INFO] 2026-12-14 04:00:01 AuthService: User login verified ip=10.0.14.22 status=200
        [ERROR] 2026-12-14 04:00:18 AuthService: Repeated token replay attempt ip=192.168.99.41 status=403
        [WARN] 2026-12-14 04:01:02 ExportService: Unauthorized payload signature mismatch
    """.trimIndent()

    val modules: List<AnalysisModule> = listOf(
        AnalysisModule(
            0, "Document Similarity (100% Duplicate Finder)", ModuleCategory.DOCUMENT_ACADEMIC,
            "Find exact duplicate files across folders, drives, and workspaces.",
            "Compares SHA-256 content hashes and full token sequences to detect 100% identical or near-duplicate files.",
            "All file types",
            "master_report_v1.txt", docSampleMaster,
            "candidate_report_copy.txt", docSampleMaster
        ),
        AnalysisModule(
            1, "Code Clone Detection", ModuleCategory.CODE_ENGINEERING,
            "Detect duplicate or similar code blocks across repositories.",
            "Identifies identical or renamed-variable code fragments across source files for refactoring and license review.",
            ".kt, .py, .js, .java, .cpp",
            "SimilarityCalculator.kt", codeSampleMaster,
            "TokenMatcher.kt", codeSampleCandidate
        ),
        AnalysisModule(
            2, "Plagiarism Checker", ModuleCategory.DOCUMENT_ACADEMIC,
            "Compare documents for potential plagiarism and paraphrased passages.",
            "Analyzes text documents to locate overlapping n-grams, matching citations, and paraphrased sentences.",
            ".txt, .docx, .pdf, .md",
            "thesis_chapter_1.txt", docSampleMaster,
            "student_submission.txt", docSampleCandidate
        ),
        AnalysisModule(
            3, "Audio Fingerprint Sync", ModuleCategory.SECURITY_FORENSICS,
            "Match audio metadata & acoustic fingerprint descriptors.",
            "Compares audio fingerprint signatures, spectral hashes, and cue-sheet descriptors to identify matching segments.",
            ".mp3, .wav, .m4a, .json",
            "master_lecture_fp.txt", "fp_hash=8a92c1f0 sample_rate=44100 duration=184s peaks=[120,440,880,1760,3200]",
            "clip_segment_fp.txt", "fp_hash=8a92c1f0 sample_rate=44100 duration=42s peaks=[440,880,1760,3200]"
        ),
        AnalysisModule(
            4, "Video Keyframe Overlap", ModuleCategory.SECURITY_FORENSICS,
            "Compare video keyframe hashes and scene descriptors for overlap.",
            "Evaluates perceptual keyframe signatures and timestamped scene manifests to detect duplicate video cuts.",
            ".mp4, .mov, .json, .txt",
            "lecture_keyframes_a.txt", "kf_001=a91f kf_002=c30b kf_003=991e scene=intro_slide_deck duration=600s",
            "lecture_keyframes_b.txt", "kf_001=a91f kf_002=c30b kf_003=442d scene=intro_slide_deck duration=480s"
        ),
        AnalysisModule(
            5, "Contract Clause Risk", ModuleCategory.LEGAL_COMPLIANCE,
            "Highlight risky clauses and deviations in legal contracts.",
            "Compares agreement text against standard templates to flag unlimited liability, indemnity shifts, and missing notices.",
            ".pdf, .docx, .txt",
            "standard_msa_template.txt", legalSampleMaster,
            "vendor_redline_draft.txt", legalSampleCandidate
        ),
        AnalysisModule(
            6, "Version Diff Analyzer", ModuleCategory.CODE_ENGINEERING,
            "Compare document versions and track line-by-line changes.",
            "Computes line additions, deletions, and modified sections between two revisions of a technical specification.",
            ".txt, .md, .kt, .json",
            "spec_v1.yaml", configSampleMaster,
            "spec_v2.yaml", configSampleCandidate
        ),
        AnalysisModule(
            7, "Patent Infringement", ModuleCategory.LEGAL_COMPLIANCE,
            "Check technical claims for potential patent overlap.",
            "Scans invention disclosures and claim sets against prior-art patent claims to flag overlapping mechanisms.",
            ".pdf, .txt",
            "patent_claim_prior_art.txt", "Claim 1: A system for computing document vector embeddings using sliding window n-gram hashing and cosine scoring.",
            "disclosure_claim_draft.txt", "Claim 1: A method for computing document vector embeddings via sliding window n-gram hashing and cosine similarity."
        ),
        AnalysisModule(
            8, "License Compliance", ModuleCategory.LEGAL_COMPLIANCE,
            "Verify open-source license header compatibility.",
            "Analyzes LICENSE files and source headers to detect GPL/MIT/Apache compatibility conflicts.",
            ".txt, .md, LICENSE",
            "approved_apache2_notice.txt", "Licensed under the Apache License, Version 2.0. Redistributions must retain copyright and NOTICE attributions.",
            "dependency_license_scan.txt", "Licensed under the Apache License, Version 2.0 with secondary GPL-3.0 copyleft module linkage warning."
        ),
        AnalysisModule(
            9, "Multilingual Semantic Align", ModuleCategory.DOCUMENT_ACADEMIC,
            "Align parallel passages and terminology across documents.",
            "Compares bilingual abstracts and glossary terminology alignments across translated academic documents.",
            ".txt, .docx, .csv",
            "abstract_en.txt", "Document similarity models measure semantic equivalence across multilingual corpora and university archives.",
            "abstract_aligned.txt", "Document similarity models evaluate semantic equivalence across bilingual corpora and academic archives."
        ),
        AnalysisModule(
            10, "Deepfake Audio Detection", ModuleCategory.SECURITY_FORENSICS,
            "Inspect spectral telemetry & voice metadata for synthetic anomalies.",
            "Checks harmonic-to-noise ratios, pitch variance logs, and codec markers for synthetic speech artifacts.",
            ".wav, .mp3, .json",
            "authentic_voice_profile.txt", "pitch_jitter=0.42% breath_pauses=natural spectral_rolloff=6800Hz codec=pcm_16",
            "suspect_audio_profile.txt", "pitch_jitter=0.03% breath_pauses=none spectral_rolloff=3900Hz artifact=vocoder_phase_lock"
        ),
        AnalysisModule(
            11, "Speech-to-Text Correlation", ModuleCategory.SECURITY_FORENSICS,
            "Compare automated transcripts against reference speaker scripts.",
            "Aligns spoken transcript output with ground-truth lecture notes to score word-error-rate and omissions.",
            ".txt, .srt, .vtt",
            "lecture_script_ref.txt", "Welcome to Lecture 4 on transformer attention mechanisms and document similarity vectors.",
            "asr_transcript_out.txt", "Welcome to Lecture 4 on transformer retention mechanisms and document similarity vectors."
        ),
        AnalysisModule(
            12, "Binary Diff Engine", ModuleCategory.CODE_ENGINEERING,
            "Compare hex dumps and binary section manifests for byte differences.",
            "Detects byte-offset shifts, checksum mismatches, and header differences in compiled artifact manifests.",
            ".bin, .hex, .txt",
            "firmware_v1_manifest.hex", "0x0000: 7F 45 4C 46 02 01 01 00 CRC32=9F12A4B0",
            "firmware_v2_manifest.hex", "0x0000: 7F 45 4C 46 02 01 01 01 CRC32=3C88D112"
        ),
        AnalysisModule(
            13, "Semantic Search Relevance", ModuleCategory.DOCUMENT_ACADEMIC,
            "Measure how closely candidate passages match a search query.",
            "Ranks query-to-passage relevance using term weighting and overlapping key concepts.",
            ".txt, .html, .pdf",
            "query_intent.txt", "transformer cosine similarity academic citation verification",
            "search_candidate.txt", docSampleCandidate
        ),
        AnalysisModule(
            14, "Cross-Format Integrity", ModuleCategory.DOCUMENT_ACADEMIC,
            "Verify content consistency across PDF, DOCX, and HTML exports.",
            "Strips markup differences and verifies that core text remains identical across multiple output formats.",
            ".pdf, .docx, .html, .txt",
            "whitepaper_markdown.md", docSampleMaster,
            "whitepaper_export.txt", docSampleCandidate
        ),
        AnalysisModule(
            15, "GDPR Compliance Scan", ModuleCategory.LEGAL_COMPLIANCE,
            "Flag exposed PII (emails, phone numbers) and missing privacy terms.",
            "Scans documents for personally identifiable data patterns and verifies GDPR compliance clauses.",
            ".txt, .pdf, .docx",
            "gdpr_compliant_policy.txt", legalSampleMaster,
            "exported_dataset_sample.txt", legalSampleCandidate
        ),
        AnalysisModule(
            16, "Financial Anomaly", ModuleCategory.LEGAL_COMPLIANCE,
            "Detect statistical outliers and irregular figures in ledgers.",
            "Compares numeric line items between baseline and candidate reports to flag spikes and variances.",
            ".csv, .txt, .xlsx",
            "q1_q2_baseline_ledger.csv", financeSampleMaster,
            "q1_q2_submitted_ledger.csv", financeSampleCandidate
        ),
        AnalysisModule(
            17, "Medical Record Duplication", ModuleCategory.LEGAL_COMPLIANCE,
            "Identify duplicate clinical notes and overlapping patient records.",
            "Matches clinical summaries and demographic tokens to catch redundant patient chart entries.",
            ".txt, .csv",
            "clinical_note_104.txt", "Patient ID: ANON-4092. Diagnosis: Seasonal allergic rhinitis. Prescribed antihistamine daily.",
            "clinical_note_109.txt", "Patient ID: ANON-4092. Diagnosis: Seasonal allergic rhinitis. Prescribed daily antihistamine."
        ),
        AnalysisModule(
            18, "Assignment Collusion", ModuleCategory.DOCUMENT_ACADEMIC,
            "Detect shared passages and collusion across student submissions.",
            "Cross-checks student essays for high structural similarity and identical non-cited phrasing.",
            ".txt, .docx, .pdf",
            "student_a_essay.txt", docSampleMaster,
            "student_b_essay.txt", docSampleCandidate
        ),
        AnalysisModule(
            19, "Citation Overlap", ModuleCategory.DOCUMENT_ACADEMIC,
            "Compare bibliography and reference lists for shared citations.",
            "Extracts author-year references and DOI patterns to measure bibliographic overlap between papers.",
            ".bib, .txt, .pdf",
            "paper_a_refs.bib", "Vaswani et al. (2017). Attention Is All You Need.\nDevlin et al. (2019). BERT Pre-training.\nReimers (2019). Sentence-BERT.",
            "paper_b_refs.bib", "Vaswani et al. (2017). Attention Is All You Need.\nReimers (2019). Sentence-BERT.\nBrown et al. (2020). Language Models."
        ),
        AnalysisModule(
            20, "Requirements Traceability", ModuleCategory.CODE_ENGINEERING,
            "Link product requirements to engineering design specs.",
            "Verifies that every functional requirement statement is covered in the architecture specification.",
            ".txt, .md, .csv",
            "prd_requirements.txt", "REQ-01: User sign-in and sign-up.\nREQ-02: Export PDF similarity reports.\nREQ-03: 51 AI modules sidebar.",
            "arch_spec.txt", "Design covers REQ-01 user sign-in/sign-up flow, REQ-02 PdfDocument export, and REQ-03 responsive sidebar."
        ),
        AnalysisModule(
            21, "Diagram Similarity", ModuleCategory.SECURITY_FORENSICS,
            "Compare UML / Mermaid / flow diagram node structures.",
            "Analyzes node names, edge transitions, and structural topology across exported diagram definitions.",
            ".mmd, .svg, .txt",
            "flow_v1.mmd", "AuthScreen -> Dashboard -> ModuleSelector -> SimilarityEngine -> PdfExporter",
            "flow_v2.mmd", "AuthScreen -> SidebarDrawer -> ModuleSelector -> SimilarityEngine -> ReportSaver"
        ),
        AnalysisModule(
            22, "Legal Precedent Match", ModuleCategory.LEGAL_COMPLIANCE,
            "Match case briefs against precedent summaries.",
            "Identifies shared legal doctrines, statutory references, and factual similarities across briefs.",
            ".pdf, .txt",
            "precedent_case_2021.txt", "Fair use factor four evaluates market harm alongside transformative academic commentary.",
            "current_brief_draft.txt", "Market harm and transformative academic commentary remain central under fair use factor four."
        ),
        AnalysisModule(
            23, "Audio Watermark", ModuleCategory.SECURITY_FORENSICS,
            "Detect embedded digital watermark tags in audio metadata.",
            "Inspects audio container metadata and spread-spectrum tag logs for ownership watermarks.",
            ".mp3, .wav, .txt",
            "watermarked_master.txt", "watermark_id=UNI-2026-9941 spread_band=14kHz_16kHz verified=true",
            "distributed_copy.txt", "watermark_id=UNI-2026-9941 spread_band=14kHz_16kHz verified=true"
        ),
        AnalysisModule(
            24, "Video OCR Text Match", ModuleCategory.SECURITY_FORENSICS,
            "Compare on-screen OCR captions and slide text from videos.",
            "Matches extracted frame text against slide decks or reference transcripts.",
            ".txt, .srt",
            "slide_deck_text.txt", "Slide 1: Document Vectorization\nSlide 2: Jaccard vs Cosine Similarity\nSlide 3: PDF Reporting",
            "video_ocr_frames.txt", "Frame 00:12: Document Vectorization\nFrame 02:40: Jaccard vs Cosine Similarity"
        ),
        AnalysisModule(
            25, "AST Similarity", ModuleCategory.CODE_ENGINEERING,
            "Compare structural syntax patterns of source code.",
            "Strips identifiers and literals to compare control-flow and structural symmetry across source files.",
            ".kt, .py, .js, .java",
            "algo_reference.kt", codeSampleMaster,
            "algo_submission.kt", codeSampleCandidate
        ),
        AnalysisModule(
            26, "Config Drift", ModuleCategory.CODE_ENGINEERING,
            "Detect configuration changes across YAML, JSON, and ENV files.",
            "Highlights altered keys, weakened security settings, and missing flags between baseline and deployed configs.",
            ".yaml, .json, .env",
            "prod_config_baseline.yaml", configSampleMaster,
            "staging_config_current.yaml", configSampleCandidate
        ),
        AnalysisModule(
            27, "Log Pattern Anomaly", ModuleCategory.SECURITY_FORENSICS,
            "Find anomalous error spikes and security events in system logs.",
            "Compares runtime logs against healthy baselines to surface ERROR/WARN bursts and unexpected IP entries.",
            ".log, .txt",
            "baseline_server.log", securitySampleMaster,
            "incident_server.log", securitySampleCandidate
        ),
        AnalysisModule(
            28, "API Consistency", ModuleCategory.CODE_ENGINEERING,
            "Verify API specification consistency across versions.",
            "Compares endpoint routes, HTTP verbs, and payload fields between OpenAPI specs.",
            ".yaml, .json, .md",
            "api_v1_spec.txt", "GET /reports/{id}\nPOST /analyze\nDELETE /reports/{id}",
            "api_v2_spec.txt", "GET /reports/{id}\nPOST /analyze\nPATCH /reports/{id}"
        ),
        AnalysisModule(
            29, "Schema Diff", ModuleCategory.CODE_ENGINEERING,
            "Compare SQL table definitions and column constraints.",
            "Detects added, dropped, or altered columns and indexes between two database schemas.",
            ".sql, .txt",
            "schema_v1.sql", "CREATE TABLE reports (id INT PRIMARY KEY, user_email TEXT, score INT, created_at BIGINT);",
            "schema_v2.sql", "CREATE TABLE reports (id INT PRIMARY KEY, user_email TEXT, score INT, summary TEXT, created_at BIGINT);"
        ),
        AnalysisModule(
            30, "Cloud Drift Detection", ModuleCategory.CODE_ENGINEERING,
            "Detect infrastructure-as-code configuration drift.",
            "Compares Terraform/YAML resource declarations against live state snapshots.",
            ".tf, .yaml, .json",
            "iac_desired.tf", "resource storage_bucket { encryption = true; public_access = false; versioning = true; }",
            "iac_live_state.tf", "resource storage_bucket { encryption = true; public_access = true; versioning = false; }"
        ),
        AnalysisModule(
            31, "Translation Accuracy", ModuleCategory.DOCUMENT_ACADEMIC,
            "Evaluate terminology consistency across translated documents.",
            "Checks glossary alignment, numeric preservation, and sentence parity between source and edited translations.",
            ".txt, .docx",
            "source_glossary_en.txt", "Model accuracy reached 94.5% across 1200 documents using normalized cosine similarity.",
            "reviewed_copy_en.txt", "Model accuracy reached 94.5% across 1200 documents using normalized cosine similarity."
        ),
        AnalysisModule(
            32, "Lecture Transcript Match", ModuleCategory.DOCUMENT_ACADEMIC,
            "Match lecture transcripts with professor study notes.",
            "Identifies covered topics, missed definitions, and exact phrasing overlap.",
            ".txt, .md",
            "prof_notes.txt", docSampleMaster,
            "student_transcript.txt", docSampleCandidate
        ),
        AnalysisModule(
            33, "Resume Duplication", ModuleCategory.DOCUMENT_ACADEMIC,
            "Detect duplicate or near-identical candidate resumes.",
            "Flags reused project bullets, identical summaries, and shared template text across applicant CVs.",
            ".pdf, .docx, .txt",
            "candidate_cv_1.txt", "Senior Software Engineer with 6 years experience in Kotlin, Jetpack Compose, Room, and NLP pipelines.",
            "candidate_cv_2.txt", "Senior Software Engineer with 6 years experience in Kotlin, Jetpack Compose, Room, and NLP pipelines."
        ),
        AnalysisModule(
            34, "Forensic Audio", ModuleCategory.SECURITY_FORENSICS,
            "Analyze audio telemetry logs for splicing or tampering.",
            "Inspects noise-floor stability, splice timestamps, and codec frame metadata.",
            ".txt, .json, .wav",
            "recording_meta_orig.txt", "noise_floor=-62dB continuity=ok frames=18400 bitrate=320kbps",
            "recording_meta_edit.txt", "noise_floor=-48dB continuity=splice_at_44s frames=18120 bitrate=128kbps"
        ),
        AnalysisModule(
            35, "E-Discovery", ModuleCategory.LEGAL_COMPLIANCE,
            "Search and rank relevant legal discovery documents.",
            "Evaluates email threads and memos for privilege keywords, entity overlap, and responsiveness.",
            ".txt, .eml, .pdf",
            "discovery_query_terms.txt", "indemnity liability Delaware breach intellectual property",
            "memo_exhibit_b.txt", legalSampleCandidate
        ),
        AnalysisModule(
            36, "M&A Synergy", ModuleCategory.LEGAL_COMPLIANCE,
            "Identify IP and contract overlap during M&A due diligence.",
            "Compares patent portfolios, licensing obligations, and product specs across merging entities.",
            ".pdf, .docx, .txt",
            "company_a_ip.txt", "Core assets: semantic document indexing, enterprise PDF report generator, OAuth2 workspace.",
            "company_b_ip.txt", "Core assets: document indexing pipeline, enterprise PDF generator, WebDAV connector."
        ),
        AnalysisModule(
            37, "Tender Plagiarism", ModuleCategory.LEGAL_COMPLIANCE,
            "Check vendor tender bids for copied proposal text.",
            "Compares competing RFP responses to flag boilerplate copying or vendor collusion.",
            ".pdf, .docx, .txt",
            "vendor_alpha_bid.txt", "Our delivery methodology uses agile two-week sprints with automated QA gates and ISO-27001 controls.",
            "vendor_beta_bid.txt", "Our delivery methodology uses agile two-week sprints with automated QA gates and ISO-27001 controls."
        ),
        AnalysisModule(
            38, "ISO Compliance", ModuleCategory.LEGAL_COMPLIANCE,
            "Verify adherence to required ISO-27001 / ISO-9001 clauses.",
            "Checks policy documents against mandatory audit controls and records coverage gaps.",
            ".pdf, .txt",
            "iso27001_checklist.txt", "Access Control Policy, Encryption at Rest, Incident Response Plan, Annual Audit Review.",
            "company_sec_policy.txt", "Access Control Policy, Encryption at Rest, Annual Audit Review."
        ),
        AnalysisModule(
            39, "Network Signature", ModuleCategory.SECURITY_FORENSICS,
            "Compare packet capture summaries for anomalous signatures.",
            "Matches flow logs and protocol signatures against known threat indicators.",
            ".txt, .log",
            "normal_traffic_summary.txt", "TCP:443 TLSv1.3 DNS:53 avg_pkt=512B syn_rate=normal",
            "alert_traffic_summary.txt", "TCP:4444 unencrypted DNS:53 high_entropy_payload syn_flood_burst"
        ),
        AnalysisModule(
            40, "Malware Variant", ModuleCategory.SECURITY_FORENSICS,
            "Compare opcode/string signatures for malware variant overlap.",
            "Matches suspicious API call sequences and binary string tables against reference signatures.",
            ".txt, .asm, .bin",
            "known_family_strings.txt", "VirtualAllocEx CreateRemoteThread WriteProcessMemory RegSetValueEx",
            "sample_strings_dump.txt", "VirtualAllocEx WriteProcessMemory CreateRemoteThread InternetOpenUrl"
        ),
        AnalysisModule(
            41, "UI Perceptual Diff", ModuleCategory.SECURITY_FORENSICS,
            "Compare layout tree and visual token snapshots for UI regressions.",
            "Detects spacing, typography, and color token drift between UI layout snapshots.",
            ".json, .xml, .txt",
            "ui_snapshot_v1.json", "screen=Dashboard primary=#4F46E5 drawer=permanent card_radius=16dp",
            "ui_snapshot_v2.json", "screen=Dashboard primary=#4F46E5 drawer=modal card_radius=16dp"
        ),
        AnalysisModule(
            42, "3D Mesh Overlap", ModuleCategory.SECURITY_FORENSICS,
            "Compare OBJ/STL mesh vertex headers and geometry descriptors.",
            "Evaluates vertex count, bounding box, and face topology overlap across 3D model files.",
            ".obj, .stl, .txt",
            "door_handle_v1.obj", "v 1.0 2.0 0.5\nv 1.2 2.1 0.5\nf 1 2 3\nmaterial=ABS_Moldflow",
            "door_handle_v2.obj", "v 1.0 2.0 0.5\nv 1.2 2.1 0.6\nf 1 2 3\nmaterial=ABS_Moldflow"
        ),
        AnalysisModule(
            43, "Scientific Reproducibility", ModuleCategory.DOCUMENT_ACADEMIC,
            "Verify consistency across experimental methods and datasets.",
            "Compares stated parameters, sample sizes, and statistical results between paper sections.",
            ".pdf, .csv, .txt",
            "methods_protocol.txt", "n=1200 abstracts, learning_rate=0.001, seed=42, metric=cosine_similarity",
            "appendix_logs.txt", "n=1200 abstracts, learning_rate=0.001, seed=42, metric=cosine_similarity"
        ),
        AnalysisModule(
            44, "Code Review Duplicate", ModuleCategory.CODE_ENGINEERING,
            "Identify repeated code review comments across pull requests.",
            "Groups recurring feedback patterns so teams can automate lint rules.",
            ".txt, .md",
            "pr_101_comments.txt", "Extract ViewModel state into StateFlow and avoid blocking main thread with IO calls.",
            "pr_104_comments.txt", "Avoid blocking main thread with IO calls; expose ViewModel state via StateFlow."
        ),
        AnalysisModule(
            45, "Test Coverage Overlap", ModuleCategory.CODE_ENGINEERING,
            "Find redundant test cases covering identical assertions.",
            "Compares unit test descriptions and assertions to streamline test suites.",
            ".kt, .java, .py, .txt",
            "auth_tests_a.kt", "testSignInWithValidEmailReturnsSuccess\ntestEmptyPasswordShowsValidationError",
            "auth_tests_b.kt", "testSignInWithValidEmailReturnsSuccess\ntestBlankEmailShowsError"
        ),
        AnalysisModule(
            46, "User Story Duplicate", ModuleCategory.CODE_ENGINEERING,
            "Detect duplicate agile user stories across sprint backlogs.",
            "Identifies overlapping acceptance criteria and user personas in Jira/backlog exports.",
            ".txt, .csv",
            "sprint_12_stories.txt", "As a student, I want to export similarity reports as PDF so I can submit them to my advisor.",
            "sprint_14_stories.txt", "As a researcher, I want to download similarity analysis reports in PDF format for my advisor."
        ),
        AnalysisModule(
            47, "Meeting Action Items", ModuleCategory.SECURITY_FORENSICS,
            "Match assigned action items against full meeting transcripts.",
            "Verifies that every follow-up task captured in notes aligns with spoken commitments.",
            ".txt, .docx",
            "meeting_transcript.txt", "Alex will finalize the 51 module grid by Friday. Priya will test PDF export on tablet.",
            "action_items.txt", "1. Alex: finalize 51 module grid by Friday.\n2. Priya: test PDF export on tablet."
        ),
        AnalysisModule(
            48, "Podcast Duplicate", ModuleCategory.SECURITY_FORENSICS,
            "Compare podcast show notes and episode transcripts for duplicates.",
            "Detects re-uploaded episodes or syndicated segments across feeds.",
            ".txt, .rss",
            "ep_42_notes.txt", "Episode 42: Exploring AI Plagiarism Detection and Academic Ethics in 2026.",
            "ep_42_mirror.txt", "Episode 42: Exploring AI Plagiarism Detection and Academic Ethics in 2026."
        ),
        AnalysisModule(
            49, "Vulnerability Pattern", ModuleCategory.SECURITY_FORENSICS,
            "Match code snippets against known vulnerability patterns.",
            "Flags hardcoded secrets, raw SQL concatenation, and insecure HTTP endpoints.",
            ".kt, .py, .js, .txt",
            "secure_pattern.kt", "val stmt = db.query(\"SELECT * FROM users WHERE email = ?\", arrayOf(email))",
            "suspect_pattern.kt", "val query = \"SELECT * FROM users WHERE email = '\" + email + \"'\" // raw SQLi risk"
        ),
        AnalysisModule(
            50, "Zero-Day Exploit", ModuleCategory.SECURITY_FORENSICS,
            "Compare anomalous exploit telemetry against baseline signatures.",
            "Detects unusual shellcode markers, buffer overflow strings, and privilege escalation indicators.",
            ".log, .txt, .bin",
            "clean_telemetry.log", "process=worker_pool cpu=18% syscalls=normal stack_canary=ok",
            "anomaly_telemetry.log", "process=worker_pool cpu=99% syscalls=ptrace_execve stack_canary=corrupted"
        )
    )
}
