package com.example.domain

enum class AcademicRegion(
    val label: String,
    val defaultCitationStyle: String,
    val formattingGuideline: String
) {
    USA(
        label = "United States",
        defaultCitationStyle = "APA 7th / MLA 9th / IEEE",
        formattingGuideline = "12pt Times New Roman, double-spaced, 1-inch margins, running head or page numbers top-right, structured Abstract, Methodology, Results, and References."
    ),
    UK(
        label = "United Kingdom",
        defaultCitationStyle = "Harvard / Oxford / MHRA",
        formattingGuideline = "British spelling, formal Chapter numbering (1.0, 1.1), Harvard author-date or Oxford footnotes, Declaration of Originality, and institutional Bibliography."
    ),
    INDIA(
        label = "India (UGC / AICTE / IIT)",
        defaultCitationStyle = "IEEE / APA / UGC Thesis",
        formattingGuideline = "Cover Page, Certificate of Approval, Bonafide Declaration, Acknowledgement, Abstract, Table of Contents, List of Figures/Tables, 1.5 line spacing, Chapter-wise Bibliography."
    ),
    EU(
        label = "European Union (Bologna)",
        defaultCitationStyle = "ISO 690 / Springer LNCS",
        formattingGuideline = "ECTS-aligned thesis hierarchy, multilingual/English Abstract, numbered sections, standardized metric tables, and ISO 690 / Springer bibliographic styling."
    ),
    CANADA(
        label = "Canada",
        defaultCitationStyle = "APA 7th / Chicago / CSE",
        formattingGuideline = "1-inch margins, formal Title Page, Executive Abstract, Ethics Compliance note, analytical tables, and alphabetical References."
    ),
    AUSTRALIA(
        label = "Australia",
        defaultCitationStyle = "Harvard UTS / AGLC / APA",
        formattingGuideline = "Australian academic conventions, clear Research Aims, Literature Synthesis, Empirical Charts, and Reference List."
    )
}

enum class EducationLevel(val label: String, val requiredSections: String) {
    SCHOOL("School / High School", "Title Page, Introduction, Core Topic Analysis, Visual Chart, Summary, References"),
    UNDERGRADUATE("Undergraduate (B.Tech / B.Sc / B.A)", "Title Page, Certificate, Abstract, TOC, Chapters 1-5, Diagrams & Tables, Conclusion, References"),
    POSTGRADUATE("Postgraduate / Master's Thesis", "Title Page, Declaration, Abstract, TOC, List of Figures/Tables, Literature Review, Methodology, Results, Discussion, Index, References"),
    DOCTORAL("Doctoral / Ph.D. Dissertation", "Monograph Cover, Approval Certificate, Extended Abstract, Comprehensive TOC, Multi-Chapter Empirical Analysis, Statistical Charts, Appendices, Index, Exhaustive Bibliography"),
    CORPORATE("Corporate / Research Institute", "Executive Cover, Management Summary, Market/Technical Architecture, Data Tables & Charts, Risk Matrix, Recommendations, Index")
}

enum class DocumentScale(val label: String, val targetPages: Int, val summary: String) {
    COMPACT("Compact (5–15 Pages)", 10, "Concise structured brief with executive charts & references"),
    STANDARD("Standard (25–60 Pages)", 40, "Full academic report with chapters, tables & visual figures"),
    EXTENDED("Extended (100–150 Pages)", 120, "Deep thesis volume with expanded subsections, figures & index"),
    COMPREHENSIVE("Comprehensive (200–300 Pages)", 240, "Publication-grade 200–300 page dissertation/monograph with complete TOC, diagrams, data tables & subject index")
}

data class AcademicTemplateConfig(
    val region: AcademicRegion = AcademicRegion.USA,
    val level: EducationLevel = EducationLevel.UNDERGRADUATE,
    val scale: DocumentScale = DocumentScale.STANDARD,
    val institutionName: String = "",
    val subjectArea: String = "Computer Science & AI",
    val citationStyle: String = region.defaultCitationStyle,
    val includeVisuals: Boolean = true
)
