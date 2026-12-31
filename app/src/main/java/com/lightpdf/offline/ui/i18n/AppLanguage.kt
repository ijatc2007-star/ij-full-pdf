package com.lightpdf.offline.ui.i18n

import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import com.lightpdf.offline.model.ToolCategory
import com.lightpdf.offline.model.ToolId
import com.lightpdf.offline.model.ToolSpec
import java.util.Locale

enum class AppLang { AR, EN }

val LocalAppLang = compositionLocalOf { AppLang.AR }

object LanguagePrefs {
    private const val PREF_NAME = "ij_full_pdf_prefs"
    private const val KEY_LANG = "app_lang"

    fun load(context: Context): AppLang {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_LANG, null)
        return when (saved) {
            "AR" -> AppLang.AR
            "EN" -> AppLang.EN
            else -> if (Locale.getDefault().language.startsWith("ar")) AppLang.AR else AppLang.EN
        }
    }

    fun save(context: Context, lang: AppLang) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG, lang.name)
            .apply()
    }
}

fun tr(lang: AppLang, ar: String, en: String): String = if (lang == AppLang.AR) ar else en

object ToolLocalization {

    fun categoryTitle(cat: ToolCategory, lang: AppLang): String {
        if (lang == AppLang.EN) return cat.title
        return when (cat) {
            ToolCategory.AI_TOOLS -> "أدوات الذكاء الاصطناعي"
            ToolCategory.IMAGE_TOOLS -> "أدوات الصور"
            ToolCategory.AI_FILE_PROCESSING -> "المعالجة الذكية و OCR"
            ToolCategory.CONVERT -> "التحويل"
            ToolCategory.EDIT_FILES -> "تحرير الملفات"
            ToolCategory.PDF_TOOLS -> "أدوات PDF"
        }
    }

    fun subCategoryTitle(sub: String, lang: AppLang): String {
        if (lang == AppLang.EN) return sub
        return when (sub) {
            "Analyze & Create" -> "التحليل والإنشاء"
            "Translation" -> "الترجمة"
            "Image Cleanup" -> "تنظيف وتحرير الصور"
            "OCR Tools" -> "أدوات التعرف الضوئي OCR"
            "Data Extraction" -> "استخراج البيانات"
            "Scan Enhancement" -> "تحسين المسح الضوئي"
            "Convert from PDF" -> "التحويل من PDF"
            "Convert to PDF" -> "التحويل إلى PDF"
            "Image Conversion" -> "تحويل صيغ الصور"
            "Edit Documents" -> "تحرير المستندات"
            "Forms & Branding" -> "النماذج والعلامات المائية"
            "Organize PDF" -> "تنظيم صفحات PDF"
            "Optimize PDF" -> "تحسين وضغط PDF"
            "PDF Security" -> "الحماية والأمان والتوقيع"
            else -> sub
        }
    }

    private val arabicTools: Map<ToolId, Pair<String, String>> = mapOf(
        // 1. AI Tools (13)
        ToolId.AI_AGENT to ("الوكيل الذكي IJ FULL PDF" to "تنفيذ سلاسل مهام PDF متعددة الخطوات بالأوامر العربية أو الإنجليزية أوفلاين"),
        ToolId.AI_PDF_GENERATOR to ("منشئ PDF الذكي" to "إنشاء ملفات PDF منسقة متعددة الصفحات من العناوين والقوالب أوفلاين"),
        ToolId.AI_PRESENTATION_MAKER to ("صانع العروض التقديمية" to "إنشاء عروض PPTX و PDF احترافية من الملاحظات أوفلاين"),
        ToolId.AI_INVOICE_GENERATOR to ("منشئ الفواتير الاحترافي" to "إنشاء فواتير PDF مفصلة مع الضريبة والإجمالي تلقائياً أوفلاين"),
        ToolId.CHAT_PDF to ("محادثة مع PDF" to "اسأل أي سؤال حول ملف PDF واحصل على إجابات موثقة بأرقام الصفحات أوفلاين"),
        ToolId.AI_CREATE_MINDMAPS to ("إنشاء خرائط ذهنية" to "تحويل هيكل وعناوين ملفات PDF إلى خريطة ذهنية مرئية تفاعلية"),
        ToolId.AI_SUMMARIZER to ("ملخص المستندات الذكي" to "تلخيص المستندات العربية والإنجليزية واستخراج النقاط الرئيسية أوفلاين"),
        ToolId.AI_ANALYSIS to ("التحليل الذكي للمستندات" to "تقرير شامل بالإحصائيات والكلمات المفتاحية والتواريخ والمبالغ"),
        ToolId.CHAT_YOUTUBE to ("محادثة مع نصوص الفيديو" to "تحليل وتلخيص نصوص وترجمات يوتيوب (SRT/VTT) أوفلاين"),
        ToolId.PDF_FORM_FILLER to ("تعبئة نماذج PDF" to "اكتشاف وتعبئة حقول نماذج PDF التفاعلية مباشرة أوفلاين"),
        ToolId.PDF_TRANSLATION to ("ترجمة ملفات PDF" to "ترجمة PDF أوفلاين بالقاموس المدمج والقاموس المخصص (عربي/إنجليزي/أخرى)"),
        ToolId.IMAGE_TRANSLATION to ("ترجمة الصور" to "قراءة النص العربي/الإنجليزي بالـ OCR ثم ترجمته أوفلاين"),
        ToolId.TRANSLATE_SCANNED_PDF to ("ترجمة PDF الممسوح ضوئياً" to "قراءة الصفحات الممسوحة بالـ OCR وترجمتها إلى PDF جديد أوفلاين"),

        // 2. Image Tools (6)
        ToolId.AI_IMAGE_WATERMARK_REMOVER to ("إزالة العلامة المائية من الصور" to "تحديد العلامة المائية بالفرشاة وترميم الخلفية أوفلاين"),
        ToolId.AI_LOGO_REMOVER to ("إزالة الشعارات من الصور" to "مسح الشعارات من الصور مع إعادة بناء الخلفية أوفلاين"),
        ToolId.AI_STICKER_REMOVER to ("إزالة الملصقات من الصور" to "تحديد الملصقات والرموز وإزالتها بترميم الخلفية أوفلاين"),
        ToolId.IMAGE_TEXT_REMOVER to ("إزالة النصوص من الصور" to "مسح النصوص غير المرغوبة من الصور بفرشاة الترميم أوفلاين"),
        ToolId.IMAGE_TEXT_EDITOR to ("محرر النصوص في الصور" to "تغطية وتعديل النصوص داخل الصور مع مطابقة الخلفية"),
        ToolId.IMAGE_HANDWRITING_REMOVER to ("إزالة خط اليد من الصور" to "إزالة الكتابة الملونة بالقلم مع الإبقاء على النص المطبوع"),

        // 3. AI File Processing (18)
        ToolId.OCR to ("التعرف الضوئي OCR (عربي+إنجليزي)" to "استخراج النصوص العربية والإنجليزية من الصور وملفات PDF الممسوحة 100% أوفلاين"),
        ToolId.IMAGE_TO_TEXT to ("صورة إلى نص (عربي+إنجليزي)" to "تحويل الصور والمستندات المصورة إلى نص عربي وإنجليزي قابل للنسخ أوفلاين"),
        ToolId.JPG_TO_WORD to ("JPG إلى وورد (OCR عربي)" to "قراءة الصورة بالـ OCR العربي/الإنجليزي وتصدير ملف Word (.docx)"),
        ToolId.IMAGE_TO_EXCEL to ("صورة إلى إكسل (OCR عربي)" to "تحويل الجداول المصورة العربية والإنجليزية إلى ملف Excel (.xlsx)"),
        ToolId.SCREENSHOT_TO_TEXT to ("لقطة شاشة إلى نص" to "استخراج النصوص العربية والإنجليزية من لقطات الشاشة بدقة أوفلاين"),
        ToolId.HANDWRITING_TO_TEXT to ("خط اليد إلى نص" to "تحسين ملاحظات خط اليد واستخراج النص منها أوفلاين"),
        ToolId.CURSIVE_TO_TEXT to ("الخط المتصل إلى نص" to "تعزيز تباين الخط المتصل وقراءته بالـ OCR أوفلاين"),
        ToolId.MATH_TO_LATEX to ("المعادلات إلى LaTeX" to "قراءة المعادلات الرياضية وتحويلها إلى كود LaTeX أوفلاين"),
        ToolId.DOCUMENT_DATA_EXTRACTOR to ("مستخرج بيانات المستندات" to "استخراج التواريخ والمبالغ والإيميلات وأرقام المستندات إلى Excel"),
        ToolId.BANK_STATEMENT_TO_EXCEL to ("كشف حساب بنكي إلى إكسل" to "تحويل حركات كشوف الحساب البنكية العربية والإنجليزية إلى Excel"),
        ToolId.INVOICE_TO_EXCEL to ("فاتورة إلى إكسل" to "استخراج بنود الفواتير والضرائب والإجمالي إلى جدول Excel"),
        ToolId.RECEIPT_OCR to ("مسح الإيصالات OCR" to "استخراج بيانات الإيصالات والتواريخ والمبالغ أوفلاين"),
        ToolId.PURCHASE_ORDER_OCR to ("أوامر الشراء OCR" to "استخراج أرقام أوامر الشراء والبنود إلى ملف Excel"),
        ToolId.ENHANCE_SCANNED_PDF to ("تحسين PDF الممسوح ضوئياً" to "زيادة حدة النص وتبييض خلفية الورق وتحسين التباين أوفلاين"),
        ToolId.CLEAN_UP_PDF to ("تنظيف صفحات PDF" to "إزالة البقع والتشويش والخلفيات الرمادية من الصفحات الممسوحة"),
        ToolId.PDF_SHADOW_REMOVER to ("إزالة الظلال من PDF" to "توحيد الإضاءة وإزالة ظلال الكاميرا من المستندات المصورة"),
        ToolId.CROP_SCANNED_PDF to ("قص تلقائي لـ PDF الممسوح" to "اكتشاف حدود الصفحة تلقائياً وقص الهوامش الزائدة"),
        ToolId.HANDWRITTEN_NOTES_ENHANCER to ("تحسين الملاحظات المكتوبة باليد" to "توضيح حبر القلم وتبييض خلفية الدفتر أوفلاين"),

        // 4. Convert (35)
        ToolId.PDF_TO_WORD to ("PDF إلى Word" to "تحويل ملفات PDF إلى مستندات Word (.docx) قابلة للتعديل"),
        ToolId.PDF_TO_PPT to ("PDF إلى PowerPoint" to "تحويل صفحات PDF إلى شرائح عرض PowerPoint (.pptx)"),
        ToolId.PDF_TO_EXCEL to ("PDF إلى Excel" to "استخراج الصفوف والجداول من PDF إلى جدول Excel (.xlsx)"),
        ToolId.PDF_TO_TXT to ("PDF إلى نص TXT" to "استخراج جميع النصوص من PDF إلى ملف نصي عادي"),
        ToolId.PDF_TO_RTF to ("PDF إلى RTF" to "تحويل نص PDF إلى صيغة النص المنسق (.rtf)"),
        ToolId.PDF_TO_PNG to ("PDF إلى صور PNG" to "تحويل كل صفحة PDF إلى صورة PNG عالية الدقة"),
        ToolId.PDF_TO_JPG to ("PDF إلى صور JPG" to "تحويل صفحات PDF إلى صور JPG خفيفة الحجم"),
        ToolId.PDF_TO_LONG_IMAGE to ("PDF إلى صورة طويلة" to "دمج جميع صفحات PDF عمودياً في صورة PNG واحدة متصلة"),
        ToolId.PDF_TO_PDFA to ("PDF إلى PDF/A" to "تحويل PDF إلى صيغة الأرشفة طويلة الأمد PDF/A"),
        ToolId.PDF_TO_MARKDOWN to ("PDF إلى Markdown" to "استخراج العناوين والقوائم والفقرات كملف Markdown (.md)"),
        ToolId.PDF_TO_SCANNED_PDF to ("PDF إلى نسخة ممسوحة ضوئياً" to "إضافة مظهر المسح الضوئي والورق الواقعي لملفات PDF"),
        ToolId.WORD_TO_PDF to ("Word إلى PDF" to "تحويل مستندات Word (.docx) إلى PDF أوفلاين"),
        ToolId.PPT_TO_PDF to ("PowerPoint إلى PDF" to "تحويل عروض PowerPoint (.pptx) إلى ملف PDF"),
        ToolId.EXCEL_TO_PDF to ("Excel إلى PDF" to "تحويل جداول Excel (.xlsx) و CSV إلى ملف PDF منسق"),
        ToolId.TXT_TO_PDF to ("TXT إلى PDF" to "تحويل الملفات النصية إلى PDF منسق ومقسم لصفحات"),
        ToolId.RTF_TO_PDF to ("RTF إلى PDF" to "تحويل ملفات النص المنسق (.rtf) إلى PDF أوفلاين"),
        ToolId.MARKDOWN_TO_PDF to ("Markdown إلى PDF" to "تحويل ملفات Markdown (.md) إلى PDF منسق"),
        ToolId.ODP_TO_PDF to ("ODP إلى PDF" to "تحويل عروض OpenDocument (.odp) إلى PDF"),
        ToolId.ODS_TO_PDF to ("ODS إلى PDF" to "تحويل جداول OpenDocument (.ods) إلى PDF"),
        ToolId.ODT_TO_PDF to ("ODT إلى PDF" to "تحويل مستندات OpenDocument (.odt) إلى PDF"),
        ToolId.HTML_TO_PDF to ("HTML إلى PDF" to "تحويل صفحات الويب المحلية (.html) إلى PDF"),
        ToolId.EPUB_TO_PDF to ("EPUB إلى PDF" to "تحويل الكتب الإلكترونية (.epub) إلى PDF"),
        ToolId.OFD_TO_PDF to ("OFD إلى PDF" to "تحويل مستندات OFD إلى صفحات PDF أوفلاين"),
        ToolId.CAJ_TO_PDF to ("CAJ إلى PDF" to "استخراج وتحويل ملفات CAJ إلى PDF أوفلاين"),
        ToolId.JPG_TO_PDF to ("JPG إلى PDF" to "تحويل صورة أو عدة صور JPG إلى ملف PDF واحد"),
        ToolId.PNG_TO_PDF to ("PNG إلى PDF" to "تحويل صورة أو عدة صور PNG إلى ملف PDF واحد"),
        ToolId.SVG_TO_PDF to ("SVG إلى PDF" to "تحويل الرسوم المتجهة SVG إلى PDF أوفلاين"),
        ToolId.TIFF_TO_PDF to ("TIFF إلى PDF" to "تحويل صور المسح TIFF إلى PDF أوفلاين"),
        ToolId.HEIC_TO_PDF to ("HEIC إلى PDF" to "تحويل صور الآيفون HEIC إلى ملف PDF أوفلاين"),
        ToolId.WEBP_TO_PDF to ("WebP إلى PDF" to "تحويل صور WebP إلى ملف PDF أوفلاين"),
        ToolId.CAD_TO_PDF to ("CAD (DXF) إلى PDF" to "تحويل مخططات ورسومات DXF الهندسية إلى PDF"),
        ToolId.HEIC_TO_JPG to ("HEIC إلى JPG" to "تحويل صور HEIC إلى صور JPG قياسية أوفلاين"),
        ToolId.HEIC_TO_PNG to ("HEIC إلى PNG" to "تحويل صور HEIC إلى صور PNG عالية الجودة"),
        ToolId.WEBP_TO_PNG to ("WebP إلى PNG" to "تحويل صور WebP إلى PNG مع دعم الشفافية"),
        ToolId.PNG_TO_WEBP to ("PNG إلى WebP" to "تحويل صور PNG إلى صيغة WebP خفيفة الحجم"),

        // 5. Edit Files (16)
        ToolId.EDIT_PDF to ("تحرير PDF" to "إضافة نصوص ورسم وتظليل ومسح وتعليق مباشرة على صفحات PDF"),
        ToolId.WORD_EDITOR to ("محرر Word أوفلاين" to "فتح وكتابة وتعديل ملفات DOCX والنصوص وتصديرها"),
        ToolId.MARKDOWN_EDITOR to ("محرر Markdown" to "كتابة وتعديل مستندات Markdown وتصديرها كـ MD و PDF"),
        ToolId.REPLACE_PDF_TEXT to ("استبدال النصوص في PDF" to "البحث عن الكلمات واستبدالها في كامل ملف PDF أوفلاين"),
        ToolId.EDIT_SCANNED_PDF_TEXT to ("تعديل نص PDF الممسوح" to "قراءة النص بالـ OCR العربي/الإنجليزي وتعديله وحفظ PDF جديد"),
        ToolId.SCANNED_PDF_EDITOR to ("محرر PDF الممسوح ضوئياً" to "مسح بصري وإضافة نصوص وتعليقات فوق الصفحات الممسوحة"),
        ToolId.PDF_ERASER to ("ممحاة PDF" to "مسح وتغطية أي محتوى غير مرغوب باللون الأبيض نهائياً"),
        ToolId.PDF_HANDWRITING_REMOVER to ("إزالة خط اليد من PDF" to "إزالة الملاحظات الملونة بخط اليد مع الحفاظ على النص المطبوع"),
        ToolId.REMOVE_PDF_ANNOTATIONS to ("حذف تعليقات PDF" to "إزالة جميع التعليقات والتظليلات والأختام من ملف PDF"),
        ToolId.ANNOTATE_PDF to ("التعليق والشرح على PDF" to "تظليل ورسم ووضع ملاحظات تفاعلية على صفحات PDF"),
        ToolId.MAKE_PDF_FILLABLE to ("جعل PDF قابلاً للتعبئة" to "إضافة حقول نماذج AcroForm تفاعلية داخل ملف PDF"),
        ToolId.FILL_OUT_W9 to ("تعبئة نموذج W-9" to "تعبئة وإنشاء نموذج W-9 الضريبي بصيغة PDF أوفلاين"),
        ToolId.FILL_OUT_W4 to ("تعبئة نموذج W-4" to "تعبئة وإنشاء نموذج W-4 بصيغة PDF أوفلاين"),
        ToolId.WATERMARK_PDF to ("إضافة علامة مائية لـ PDF" to "ختم علامة مائية نصية مائلة مع التحكم بالشفافية أوفلاين"),
        ToolId.PDF_WATERMARK_REMOVER to ("إزالة العلامة المائية من PDF" to "تنظيف وإزالة العلامات المائية الشفافة والخفيفة من PDF"),
        ToolId.METADATA_EDITOR to ("محرر البيانات الوصفية" to "تعديل العنوان والمؤلف والموضوع والكلمات المفتاحية للـ PDF"),

        // 6. PDF Tools (19)
        ToolId.SPLIT_PDF to ("تقسيم PDF" to "استخراج صفحات محددة أو تقسيم كل صفحة لملف PDF مستقل"),
        ToolId.MERGE_PDF to ("دمج PDF" to "دمج عدة ملفات PDF في ملف واحد مرتب أوفلاين"),
        ToolId.CROP_PDF to ("قص هوامش PDF" to "قص الهوامش العلوية والسفلية والجانبية لصفحات PDF"),
        ToolId.CUT_PDF to ("شطر صفحات PDF" to "قص الصفحات العريضة عمودياً أو أفقياً إلى نصفين"),
        ToolId.ROTATE_PDF to ("تدوير PDF" to "تدوير جميع الصفحات أو صفحات محددة بزاوية 90° أو 180° أو 270°"),
        ToolId.REMOVE_PDF_PAGES to ("حذف صفحات من PDF" to "حذف صفحات أو نطاقات غير مرغوبة من ملف PDF"),
        ToolId.DESKEW_PDF to ("تعديل ميلان PDF" to "اكتشاف زاوية الميل تلقائياً وتعديل استقامة الصفحات الممسوحة"),
        ToolId.COMPRESS_PDF to ("ضغط PDF" to "تقليل حجم ملف PDF مع التحكم بمستوى الجودة أوفلاين"),
        ToolId.RESIZE_PDF to ("تغيير مقاس PDF" to "تعديل مقاس الصفحات إلى A4 أو Letter أو Legal أو A3 أو A5"),
        ToolId.PDF_SCANNER to ("ماسح ضوئي PDF" to "تصوير المستندات بالكاميرا أو المعرض وتحسينها وحفظها كـ PDF"),
        ToolId.REPAIR_PDF to ("إصلاح ملفات PDF" to "إعادة بناء الجداول وإصلاح ملفات PDF التالفة أوفلاين"),
        ToolId.FLATTEN_PDF to ("تسطيح PDF" to "دمج الحقول والتعليقات في صفحات ثابتة غير قابلة للتعديل"),
        ToolId.MAKE_PDF_SEARCHABLE to ("جعل PDF قابلاً للبحث (OCR عربي)" to "إضافة طبقة نصية عربية/إنجليزية خفية قابلة للبحث والنسخ داخل PDF"),
        ToolId.TEXT_TO_OUTLINES to ("تحويل النص إلى مخططات" to "تحويل النص القابل للنسخ إلى رسوم مرئية غير قابلة للتعديل"),
        ToolId.PROTECT_PDF to ("حماية PDF بكلمة مرور" to "تشفير ملفات PDF بكلمة مرور قوية وحماية الصلاحيات أوفلاين"),
        ToolId.UNLOCK_PDF to ("فك حماية PDF" to "إزالة كلمة المرور والتشفير عن ملفات PDF المصرح بها"),
        ToolId.SIGN_PDF to ("توقيع PDF باللمس" to "ارسم توقيعك بيدك وضعه في أي مكان داخل ملف PDF"),
        ToolId.PDF_COMPARISON to ("مقارنة ملفي PDF" to "مقارنة ملفين صفحة بصفحة وإظهار جميع الفروقات النصية"),
        ToolId.PDF_REDACTION to ("تعتيم وطمس PDF" to "طمس الكلمات والبيانات الحساسة نهائياً باللون الأسود")
    )

    fun name(tool: ToolSpec, lang: AppLang): String =
        if (lang == AppLang.AR) arabicTools[tool.id]?.first ?: tool.name else tool.name

    fun description(tool: ToolSpec, lang: AppLang): String =
        if (lang == AppLang.AR) arabicTools[tool.id]?.second ?: tool.description else tool.description

    fun matchesSearch(tool: ToolSpec, query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        val arPair = arabicTools[tool.id]
        return tool.name.lowercase().contains(q) ||
            tool.description.lowercase().contains(q) ||
            tool.category.title.lowercase().contains(q) ||
            tool.subCategory.lowercase().contains(q) ||
            (arPair?.first?.lowercase()?.contains(q) == true) ||
            (arPair?.second?.lowercase()?.contains(q) == true) ||
            categoryTitle(tool.category, AppLang.AR).contains(q) ||
            subCategoryTitle(tool.subCategory, AppLang.AR).contains(q)
    }

    fun allArabicToolIds(): Set<ToolId> = arabicTools.keys
}
