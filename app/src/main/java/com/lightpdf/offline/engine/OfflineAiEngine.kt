package com.lightpdf.offline.engine

import com.lightpdf.offline.model.MindMapNode
import java.io.File
import java.util.Locale
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

object OfflineAiEngine {

    private val stopWords = setOf(
        "the", "and", "for", "that", "this", "with", "from", "are", "was", "were", "have", "has",
        "had", "not", "but", "you", "your", "can", "will", "into", "about", "more", "also", "been",
        "their", "they", "them", "these", "those", "which", "when", "where", "what", "who", "how",
        "its", "our", "out", "all", "any", "may", "one", "two", "use", "used", "using", "such",
        "than", "then", "there", "here", "over", "under", "between", "after", "before", "into",
        "في", "من", "على", "إلى", "الى", "عن", "مع", "هذا", "هذه", "التي", "الذي", "كان", "كانت",
        "أن", "إن", "ان", "ما", "لا", "أو", "او", "ثم", "كما", "بين", "عند", "كل", "قد", "لم", "لن",
        "هو", "هي", "هم", "نحن", "أنت", "انت", "ذلك", "تلك", "حيث", "بعد", "قبل", "خلال", "ضد"
    )

    private fun tokenize(text: String): List<String> =
        Regex("[\\p{L}\\p{N}]{2,}")
            .findAll(text.lowercase(Locale.US))
            .map { it.value }
            .filter { it !in stopWords }
            .toList()

    private fun splitSentences(text: String): List<String> {
        return text
            .replace(Regex("\\s+"), " ")
            .split(Regex("(?<=[.!?؟])\\s+"))
            .map { it.trim() }
            .filter { it.length >= 20 }
    }

    /**
     * On-device extractive summarizer using TF-IDF + position weighting.
     */
    fun summarizeText(text: String, maxSentences: Int = 5): String {
        val sentences = splitSentences(text)
        if (sentences.isEmpty()) {
            return text.trim().take(600).ifBlank { "No text available to summarize." }
        }
        if (sentences.size <= maxSentences) {
            return buildString {
                appendLine("Summary (${sentences.size} key sentences):")
                sentences.forEach { appendLine("• $it") }
            }.trim()
        }

        val freq = mutableMapOf<String, Int>()
        val sentenceTokens = sentences.map { s ->
            val toks = tokenize(s)
            toks.forEach { freq[it] = (freq[it] ?: 0) + 1 }
            toks
        }
        val maxFreq = max(1, freq.values.maxOrNull() ?: 1)

        val scored = sentences.indices.map { i ->
            val toks = sentenceTokens[i]
            val tfScore = if (toks.isEmpty()) 0.0 else toks.sumOf { (freq[it] ?: 0).toDouble() / maxFreq } / toks.size
            val posBoost = if (i < 2) 1.25 else if (i == sentences.lastIndex) 1.1 else 1.0
            val lenFactor = if (toks.size in 8..32) 1.15 else 0.9
            i to (tfScore * posBoost * lenFactor)
        }

        val topIndices = scored
            .sortedByDescending { it.second }
            .take(maxSentences.coerceIn(2, 15))
            .map { it.first }
            .sorted()

        val topKeywords = freq.entries
            .sortedByDescending { it.value }
            .take(8)
            .map { it.key }

        return buildString {
            appendLine("Offline Summary")
            appendLine("=".repeat(32))
            topIndices.forEach { idx ->
                appendLine("• ${sentences[idx]}")
                appendLine()
            }
            if (topKeywords.isNotEmpty()) {
                appendLine("Key Topics: ${topKeywords.joinToString(", ")}")
            }
        }.trim()
    }

    /**
     * Offline BM25/TF-IDF question-answering over document pages or transcripts (ChatPDF / ChatYouTube).
     */
    fun answerQuestion(pages: List<String>, question: String): String {
        val qLower = question.trim().lowercase(Locale.US)
        val combined = pages.joinToString("\n\n")
        if (combined.isBlank()) {
            return "The loaded document has no extractable text. Try running OCR first."
        }
        if (qLower.contains("summar") || qLower.contains("overview") || qLower.contains("تلخيص") || qLower.contains("ملخص")) {
            return summarizeText(combined, maxSentences = 6)
        }
        if (qLower.contains("keyword") || qLower.contains("topic") || qLower.contains("stats") || qLower.contains("analy")) {
            return analyzeDocument(pages)
        }

        val qTokens = tokenize(question).toSet()
        if (qTokens.isEmpty()) {
            return "Please ask a more specific question about the document content."
        }

        data class Passage(val pageNum: Int, val text: String, val score: Double)
        val passages = mutableListOf<Passage>()

        // Document frequency across chunks
        val chunks = mutableListOf<Pair<Int, String>>()
        pages.forEachIndexed { pIdx, pageText ->
            val paras = pageText.split(Regex("\n\\s*\n")).flatMap { para ->
                if (para.length > 420) splitSentences(para) else listOf(para.trim())
            }.filter { it.length >= 15 }
            paras.forEach { chunks.add((pIdx + 1) to it) }
        }
        val nDocs = max(1, chunks.size)
        val df = mutableMapOf<String, Int>()
        for ((_, chunk) in chunks) {
            tokenize(chunk).toSet().forEach { df[it] = (df[it] ?: 0) + 1 }
        }

        for ((pageNum, chunk) in chunks) {
            val toks = tokenize(chunk)
            if (toks.isEmpty()) continue
            val tfMap = toks.groupingBy { it }.eachCount()
            var score = 0.0
            for (qt in qTokens) {
                val tf = tfMap[qt] ?: 0
                if (tf > 0) {
                    val idf = ln((nDocs + 1.0) / ((df[qt] ?: 0) + 1.0)) + 1.0
                    score += (tf.toDouble() / (tf + 1.2)) * idf
                }
            }
            // Exact phrase boost
            if (chunk.lowercase(Locale.US).contains(qLower)) score += 4.0
            if (score > 0.0) passages.add(Passage(pageNum, chunk, score))
        }

        val best = passages.sortedByDescending { it.score }.take(3)
        if (best.isEmpty()) {
            return "I couldn't find an exact match for \"$question\" in this document.\n\nTop document topics: " +
                extractTopKeywords(combined, 8).joinToString(", ")
        }
        return buildString {
            appendLine("Answer based on document:")
            best.forEach { p ->
                val pageTag = if (pages.size > 1) "[Page ${p.pageNum}] " else ""
                appendLine("• $pageTag${p.text.trim()}")
                appendLine()
            }
        }.trim()
    }

    /**
     * Comprehensive offline document intelligence & readability analysis.
     */
    fun analyzeDocument(pages: List<String>): String {
        val full = pages.joinToString("\n\n")
        val words = Regex("[\\p{L}\\p{N}']+").findAll(full).toList()
        val sentences = splitSentences(full)
        val wordCount = words.size
        val sentenceCount = max(1, sentences.size)
        val avgWordsPerSentence = wordCount.toDouble() / sentenceCount
        val readMinutes = max(1, (wordCount / 200.0).toInt())

        val keywords = extractTopKeywords(full, 12)
        val emails = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}").findAll(full).map { it.value }.distinct().toList()
        val urls = Regex("https?://\\S+").findAll(full).map { it.value }.distinct().toList()
        val dates = Regex("\\b\\d{1,4}[-/]\\d{1,2}[-/]\\d{1,4}\\b").findAll(full).map { it.value }.distinct().take(10).toList()
        val amounts = Regex("[$€£¥]\\s?\\d[\\d,]*(?:\\.\\d{2})?").findAll(full).map { it.value }.distinct().take(10).toList()

        return buildString {
            appendLine("Offline Document Intelligence Report")
            appendLine("=".repeat(38))
            appendLine("Pages: ${pages.size}")
            appendLine("Words: $wordCount  |  Sentences: ${sentences.size}")
            appendLine("Characters: ${full.length}")
            appendLine("Estimated Reading Time: ~$readMinutes min")
            appendLine("Avg Sentence Length: ${String.format(Locale.US, "%.1f", avgWordsPerSentence)} words")
            appendLine()
            appendLine("Top Keywords:")
            appendLine(keywords.joinToString(", ").ifBlank { "None" })
            if (dates.isNotEmpty()) {
                appendLine("\nDetected Dates: ${dates.joinToString(", ")}")
            }
            if (amounts.isNotEmpty()) {
                appendLine("Detected Amounts: ${amounts.joinToString(", ")}")
            }
            if (emails.isNotEmpty()) {
                appendLine("Detected Emails: ${emails.joinToString(", ")}")
            }
            if (urls.isNotEmpty()) {
                appendLine("Detected Links: ${urls.joinToString(", ")}")
            }
            appendLine()
            appendLine(summarizeText(full, maxSentences = 4))
        }.trim()
    }

    fun extractTopKeywords(text: String, limit: Int = 10): List<String> {
        return tokenize(text)
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key }
    }

    /**
     * Generates a structured Mind Map hierarchy offline from PDF/text headings and keyword clusters.
     */
    fun generateMindMap(title: String, text: String): MindMapNode {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val branches = mutableListOf<MindMapNode>()

        var currentHeading: String? = null
        val currentChildren = mutableListOf<MindMapNode>()

        fun flush() {
            val h = currentHeading ?: return
            branches.add(MindMapNode(h.take(42), currentChildren.take(5).toList()))
            currentChildren.clear()
        }

        for (line in lines) {
            val isHeading = line.startsWith("#") ||
                (line.length in 4..55 && !line.endsWith(".") && (line == line.uppercase() || line.endsWith(":") || line.matches(Regex("^\\d+\\..*"))))
            if (isHeading && branches.size < 6) {
                flush()
                currentHeading = line.trimStart('#', ' ', '-', '•').trimEnd(':')
            } else if (currentHeading != null && currentChildren.size < 5 && line.length >= 6) {
                currentChildren.add(MindMapNode(line.trimStart('-', '•', '*').trim().take(48)))
            }
        }
        flush()

        if (branches.isEmpty()) {
            // Fallback: cluster sentences around top keywords
            val keywords = extractTopKeywords(text, 5)
            val sentences = splitSentences(text)
            for (kw in keywords) {
                val matched = sentences
                    .filter { it.lowercase(Locale.US).contains(kw) }
                    .take(3)
                    .map { MindMapNode(it.take(52)) }
                branches.add(MindMapNode(kw.replaceFirstChar { it.uppercase() }, matched))
            }
        }

        if (branches.isEmpty()) {
            branches.add(MindMapNode("Key Points", listOf(MindMapNode("Add headings or paragraphs to expand"))))
        }

        return MindMapNode(title.ifBlank { "Document Mind Map" }.take(36), branches.take(6))
    }

    /**
     * Generates a formatted offline Invoice PDF with automatic subtotal, tax & grand total calculation.
     */
    fun generateInvoicePdf(
        company: String,
        client: String,
        invoiceNo: String,
        date: String,
        currency: String,
        taxPercent: Double,
        itemsSpec: String,
        output: File
    ): File {
        val sym = currency.ifBlank { "$" }
        val parsedItems = itemsSpec.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { line ->
                val parts = line.split(",", "|", ";").map { it.trim() }
                val desc = parts.getOrNull(0) ?: "Service"
                val qty = parts.getOrNull(1)?.toDoubleOrNull() ?: 1.0
                val unit = parts.getOrNull(2)?.toDoubleOrNull() ?: 0.0
                Triple(desc, qty, unit)
            }
            .ifEmpty { listOf(Triple("Consulting Services", 1.0, 250.0)) }

        var subtotal = 0.0
        val rows = mutableListOf<String>()
        rows.add("From: ${company.ifBlank { "My Business" }}   |   Invoice #: ${invoiceNo.ifBlank { "INV-001" }}")
        rows.add("Bill To: ${client.ifBlank { "Client Name" }}   |   Date: ${date.ifBlank { "2026-01-01" }}")
        rows.add("ITEM DESCRIPTION   |   QTY   |   UNIT PRICE   |   LINE TOTAL")
        for ((desc, qty, unit) in parsedItems) {
            val total = qty * unit
            subtotal += total
            rows.add(String.format(Locale.US, "%s   |   %.1f   |   %s%.2f   |   %s%.2f", desc, qty, sym, unit, sym, total))
        }
        val tax = subtotal * (taxPercent.coerceIn(0.0, 50.0) / 100.0)
        val grand = subtotal + tax
        rows.add(String.format(Locale.US, "Subtotal: %s%.2f   |   Tax (%.1f%%): %s%.2f", sym, subtotal, taxPercent, sym, tax))
        rows.add(String.format(Locale.US, "TOTAL DUE: %s%.2f", sym, grand))

        return PdfCoreEngine.createStyledDocumentPdf("INVOICE #${invoiceNo.ifBlank { "INV-001" }}", rows, output)
    }

    /**
     * Generates a structured multi-slide Presentation (.pptx + .pdf) offline from topic and outline.
     */
    fun generatePresentation(
        topic: String,
        outlineText: String,
        pptxOut: File,
        pdfOut: File
    ): Pair<File, File> {
        val slides = mutableListOf<ConversionEngine.TextSlide>()
        slides.add(
            ConversionEngine.TextSlide(
                title = topic.ifBlank { "Offline Presentation" },
                bullets = listOf("Generated 100% Offline with IJ FULL PDF", "Executive Overview & Key Insights")
            )
        )

        val blocks = outlineText.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }
        if (blocks.isEmpty()) {
            slides.add(ConversionEngine.TextSlide("Overview", listOf("Objectives & scope", "Current challenges", "Proposed roadmap")))
            slides.add(ConversionEngine.TextSlide("Key Highlights", listOf("Core deliverables", "Expected impact", "Next steps")))
        } else {
            blocks.forEachIndexed { idx, block ->
                val lines = block.lines().map { it.trim().trimStart('-', '•', '*', '#').trim() }.filter { it.isNotEmpty() }
                val sTitle = lines.firstOrNull() ?: "Slide ${idx + 2}"
                val bullets = lines.drop(1).ifEmpty { listOf(sTitle) }
                slides.add(ConversionEngine.TextSlide(sTitle, bullets))
            }
        }

        ConversionEngine.writeTextPptx(slides, pptxOut)
        val pdfPages = slides.map { s ->
            buildString {
                appendLine(s.title.uppercase())
                appendLine("=".repeat(36))
                appendLine()
                s.bullets.forEach { appendLine("• $it") }
            }
        }
        PdfCoreEngine.createPdfFromPages(pdfPages, pdfOut, title = topic, landscape = true)
        return pptxOut to pdfOut
    }

    /**
     * Built-in 100% offline dictionary + phrase translator with custom glossary override support.
     * Supports English <-> Arabic, Spanish, French, German.
     */
    val englishArabicDictionary: Map<String, String> = linkedMapOf(
        "document" to "مستند", "page" to "صفحة", "pages" to "صفحات", "report" to "تقرير", "summary" to "ملخص",
        "invoice" to "فاتورة", "total" to "الإجمالي", "subtotal" to "المجموع الفرعي", "tax" to "الضريبة",
        "discount" to "الخصم", "date" to "التاريخ", "time" to "الوقت", "name" to "الاسم", "address" to "العنوان",
        "phone" to "الهاتف", "mobile" to "الموبايل", "email" to "البريد الإلكتروني", "company" to "الشركة",
        "client" to "العميل", "customer" to "العميل", "vendor" to "المورد", "supplier" to "المورد",
        "signature" to "التوقيع", "stamp" to "الختم", "contract" to "عقد", "agreement" to "اتفاقية",
        "terms" to "الشروط", "conditions" to "الأحكام", "policy" to "السياسة", "privacy" to "الخصوصية",
        "payment" to "الدفع", "paid" to "مدفوع", "due" to "مستحق", "amount" to "المبلغ", "price" to "السعر",
        "cost" to "التكلفة", "quantity" to "الكمية", "description" to "الوصف", "item" to "البند", "notes" to "ملاحظات",
        "chapter" to "الفصل", "section" to "القسم", "title" to "العنوان", "author" to "المؤلف", "subject" to "الموضوع",
        "introduction" to "المقدمة", "conclusion" to "الخاتمة", "results" to "النتائج", "data" to "البيانات",
        "analysis" to "التحليل", "project" to "المشروع", "plan" to "الخطة", "schedule" to "الجدول الزمني",
        "hello" to "مرحباً", "welcome" to "أهلاً وسهلاً", "thank" to "شكراً", "please" to "من فضلك",
        "yes" to "نعم", "no" to "لا", "approved" to "معتمد", "rejected" to "مرفوض", "pending" to "قيد الانتظار",
        "confidential" to "سري", "secret" to "سري", "draft" to "مسودة", "final" to "نهائي", "official" to "رسمي",
        "receipt" to "إيصال", "order" to "طلب", "purchase" to "شراء", "sale" to "بيع", "bank" to "بنك",
        "statement" to "كشف حساب", "balance" to "الرصيد", "account" to "الحساب", "number" to "الرقم", "file" to "ملف",
        "transfer" to "تحويل", "deposit" to "إيداع", "withdrawal" to "سحب", "credit" to "دائن", "debit" to "مدين",
        "currency" to "العملة", "dollar" to "دولار", "riyal" to "ريال", "salary" to "الراتب", "budget" to "الميزانية",
        "profit" to "الربح", "loss" to "الخسارة", "revenue" to "الإيرادات", "expense" to "المصروفات",
        "certificate" to "شهادة", "license" to "رخصة", "passport" to "جواز سفر", "identity" to "الهوية",
        "nationality" to "الجنسية", "birth" to "الميلاد", "gender" to "الجنس", "male" to "ذكر", "female" to "أنثى",
        "city" to "المدينة", "country" to "الدولة", "street" to "الشارع", "building" to "المبنى",
        "university" to "الجامعة", "college" to "الكلية", "school" to "المدرسة", "student" to "طالب",
        "teacher" to "معلم", "professor" to "أستاذ", "degree" to "الدرجة العلمية", "grade" to "الدرجة",
        "exam" to "اختبار", "research" to "بحث", "study" to "دراسة", "book" to "كتاب", "reference" to "مرجع",
        "medical" to "طبي", "hospital" to "مستشفى", "doctor" to "طبيب", "patient" to "مريض", "diagnosis" to "التشخيص",
        "treatment" to "العلاج", "medicine" to "دواء", "prescription" to "وصفة طبية", "laboratory" to "مختبر",
        "engineering" to "الهندسة", "software" to "برمجيات", "system" to "نظام", "network" to "شبكة",
        "database" to "قاعدة بيانات", "security" to "الأمان", "password" to "كلمة المرور", "backup" to "نسخة احتياطية",
        "airport" to "مطار", "flight" to "رحلة جوية", "airway" to "مسار جوي", "speed" to "السرعة", "distance" to "المسافة",
        "altitude" to "الارتفاع", "weather" to "الطقس", "wind" to "الرياح", "navigation" to "الملاحة",
        "important" to "مهم", "urgent" to "عاجل", "required" to "مطلوب", "optional" to "اختياري",
        "copy" to "نسخة", "original" to "أصل", "attachment" to "مرفق", "table" to "جدول", "figure" to "شكل",
        "image" to "صورة", "text" to "نص", "language" to "اللغة", "arabic" to "العربية", "english" to "الإنجليزية",
        "translation" to "الترجمة", "dictionary" to "القاموس", "search" to "بحث", "edit" to "تعديل", "save" to "حفظ",
        "print" to "طباعة", "share" to "مشاركة", "download" to "تنزيل", "upload" to "رفع", "delete" to "حذف"
    )
    private val enToAr get() = englishArabicDictionary

    private val enToEs = mapOf(
        "document" to "documento", "page" to "página", "report" to "informe", "summary" to "resumen",
        "invoice" to "factura", "total" to "total", "tax" to "impuesto", "date" to "fecha",
        "name" to "nombre", "address" to "dirección", "company" to "empresa", "client" to "cliente",
        "signature" to "firma", "contract" to "contrato", "payment" to "pago", "amount" to "importe",
        "price" to "precio", "quantity" to "cantidad", "description" to "descripción", "notes" to "notas",
        "introduction" to "introducción", "conclusion" to "conclusión", "project" to "proyecto",
        "confidential" to "confidencial", "draft" to "borrador", "receipt" to "recibo", "hello" to "hola"
    )

    private val enToFr = mapOf(
        "document" to "document", "page" to "page", "report" to "rapport", "summary" to "résumé",
        "invoice" to "facture", "total" to "total", "tax" to "taxe", "date" to "date",
        "name" to "nom", "address" to "adresse", "company" to "entreprise", "client" to "client",
        "signature" to "signature", "contract" to "contrat", "payment" to "paiement", "amount" to "montant",
        "price" to "prix", "quantity" to "quantité", "description" to "description", "notes" to "remarques",
        "introduction" to "introduction", "conclusion" to "conclusion", "project" to "projet",
        "confidential" to "confidentiel", "draft" to "brouillon", "receipt" to "reçu", "hello" to "bonjour"
    )

    private val enToDe = mapOf(
        "document" to "Dokument", "page" to "Seite", "report" to "Bericht", "summary" to "Zusammenfassung",
        "invoice" to "Rechnung", "total" to "Gesamt", "tax" to "Steuer", "date" to "Datum",
        "name" to "Name", "address" to "Adresse", "company" to "Unternehmen", "client" to "Kunde",
        "signature" to "Unterschrift", "contract" to "Vertrag", "payment" to "Zahlung", "amount" to "Betrag",
        "price" to "Preis", "quantity" to "Menge", "description" to "Beschreibung", "notes" to "Hinweise",
        "introduction" to "Einleitung", "conclusion" to "Fazit", "project" to "Projekt",
        "confidential" to "Vertraulich", "draft" to "Entwurf", "receipt" to "Quittung", "hello" to "Hallo"
    )

    fun translateOffline(text: String, targetLang: String, customGlossarySpec: String = ""): String {
        val baseDict = when (targetLang.uppercase(Locale.US)) {
            "AR", "ARABIC" -> enToAr
            "ES", "SPANISH" -> enToEs
            "FR", "FRENCH" -> enToFr
            "DE", "GERMAN" -> enToDe
            "EN", "ENGLISH" -> enToAr.entries.associate { (k, v) -> v to k }
            else -> enToAr
        }.toMutableMap()

        // Allow user-supplied custom offline glossary: "source=target" per line
        for (line in customGlossarySpec.lines()) {
            val parts = line.split("=", ":")
            if (parts.size >= 2) {
                val src = parts[0].trim().lowercase(Locale.US)
                val dst = parts[1].trim()
                if (src.isNotEmpty() && dst.isNotEmpty()) baseDict[src] = dst
            }
        }

        val translated = Regex("[\\p{L}]+").replace(text) { match ->
            val word = match.value
            val replacement = baseDict[word.lowercase(Locale.US)]
            replacement ?: word
        }
        return translated
    }
}
