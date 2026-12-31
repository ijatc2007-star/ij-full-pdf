package com.lightpdf.offline.engine

import android.content.Context
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

data class OfflineLangPackStatus(
    val code: String,
    val nameAr: String,
    val nameEn: String,
    val isDownloaded: Boolean
)

object OfflineArabicTranslator {

    private const val PREF_CUSTOM_DICT = "ij_custom_offline_dictionary"
    private const val KEY_ENTRIES = "entries"

    val supportedPacks: List<Triple<String, String, String>> = listOf(
        Triple(TranslateLanguage.ARABIC, "العربية (Arabic)", "Arabic (AR)"),
        Triple(TranslateLanguage.ENGLISH, "الإنجليزية (English)", "English (EN)"),
        Triple(TranslateLanguage.FRENCH, "الفرنسية (French)", "French (FR)"),
        Triple(TranslateLanguage.SPANISH, "الإسبانية (Spanish)", "Spanish (ES)"),
        Triple(TranslateLanguage.GERMAN, "الألمانية (German)", "German (DE)"),
        Triple(TranslateLanguage.TURKISH, "التركية (Turkish)", "Turkish (TR)")
    )

    fun toMlKitCode(code: String): String = when (code.trim().uppercase(Locale.US)) {
        "AR", "ARABIC", "العربية" -> TranslateLanguage.ARABIC
        "EN", "ENGLISH", "الإنجليزية" -> TranslateLanguage.ENGLISH
        "FR", "FRENCH" -> TranslateLanguage.FRENCH
        "ES", "SPANISH" -> TranslateLanguage.SPANISH
        "DE", "GERMAN" -> TranslateLanguage.GERMAN
        "TR", "TURKISH" -> TranslateLanguage.TURKISH
        else -> TranslateLanguage.ARABIC
    }

    suspend fun getDownloadedPackCodes(): Set<String> = withContext(Dispatchers.IO) {
        try {
            val manager = RemoteModelManager.getInstance()
            val models = manager.getDownloadedModels(TranslateRemoteModel::class.java).await()
            models.map { it.language }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    suspend fun getPackStatuses(): List<OfflineLangPackStatus> {
        val downloaded = getDownloadedPackCodes()
        return supportedPacks.map { (code, ar, en) ->
            OfflineLangPackStatus(code, ar, en, isDownloaded = code in downloaded)
        }
    }

    suspend fun isArabicEnglishReady(): Boolean {
        val downloaded = getDownloadedPackCodes()
        return TranslateLanguage.ARABIC in downloaded && TranslateLanguage.ENGLISH in downloaded
    }

    /**
     * Downloads the offline language model (e.g. Arabic + English ~30 MB) once over any internet connection.
     * After this completes, all translations run 100% OFFLINE on-device with zero internet required.
     */
    suspend fun downloadLanguagePack(langCode: String, requireWifi: Boolean = false): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val manager = RemoteModelManager.getInstance()
                val conditions = DownloadConditions.Builder().apply {
                    if (requireWifi) requireWifi()
                }.build()
                val model = TranslateRemoteModel.Builder(langCode).build()
                manager.download(model, conditions).await()
                Result.success(langCode)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun downloadArabicAndEnglishPack(requireWifi: Boolean = false): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val manager = RemoteModelManager.getInstance()
                val conditions = DownloadConditions.Builder().apply {
                    if (requireWifi) requireWifi()
                }.build()
                val arModel = TranslateRemoteModel.Builder(TranslateLanguage.ARABIC).build()
                val enModel = TranslateRemoteModel.Builder(TranslateLanguage.ENGLISH).build()
                manager.download(enModel, conditions).await()
                manager.download(arModel, conditions).await()
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun deleteLanguagePack(langCode: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val manager = RemoteModelManager.getInstance()
            val model = TranslateRemoteModel.Builder(langCode).build()
            manager.deleteDownloadedModel(model).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Translates text 100% OFFLINE using the downloaded ML Kit neural Arabic/English model
     * when installed, and seamlessly falls back to the built-in + custom offline dictionary otherwise.
     */
    suspend fun translateTextOffline(
        context: Context,
        text: String,
        targetLangCode: String,
        sourceLangCode: String? = null,
        customGlossarySpec: String = ""
    ): Pair<String, Boolean> = withContext(Dispatchers.IO) {
        if (text.isBlank()) return@withContext "" to false

        val target = toMlKitCode(targetLangCode)
        val source = if (!sourceLangCode.isNullOrBlank() && !sourceLangCode.equals("AUTO", true)) {
            toMlKitCode(sourceLangCode)
        } else {
            if (OcrEngine.containsArabic(text)) {
                if (target == TranslateLanguage.ARABIC) TranslateLanguage.ENGLISH else TranslateLanguage.ARABIC
            } else {
                TranslateLanguage.ENGLISH
            }
        }

        val downloaded = getDownloadedPackCodes()
        if (source != target && source in downloaded && target in downloaded) {
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(target)
                .build()
            val translator = Translation.getClient(options)
            try {
                // Chunk by paragraph so long multi-page PDFs translate reliably without hitting buffer limits
                val paragraphs = text.split("\n")
                val out = StringBuilder()
                for ((idx, line) in paragraphs.withIndex()) {
                    val trimmed = line.trim()
                    if (trimmed.isEmpty()) {
                        out.appendLine()
                    } else {
                        val translatedLine = translator.translate(trimmed).await()
                        out.append(translatedLine)
                        if (idx < paragraphs.lastIndex) out.appendLine()
                    }
                }
                return@withContext out.toString().trim() to true
            } catch (_: Exception) {
                // Fall back to built-in dictionary below
            } finally {
                translator.close()
            }
        }

        // Built-in + user-saved custom offline dictionary fallback
        val savedCustom = loadCustomGlossaryRaw(context)
        val mergedGlossary = listOf(savedCustom, customGlossarySpec).filter { it.isNotBlank() }.joinToString("\n")
        val dictResult = OfflineAiEngine.translateOffline(text, targetLangCode, mergedGlossary)
        return@withContext dictResult to false
    }

    /**
     * Fast batch translator for Live Camera Lens frames: opens ONE ML Kit Translator instance
     * per frame to translate all detected text lines offline with minimal latency.
     */
    suspend fun translateLinesOfflineBatch(
        context: Context,
        lines: List<String>,
        targetLangCode: String,
        sourceLangCode: String? = null
    ): Pair<List<String>, Boolean> = withContext(Dispatchers.IO) {
        if (lines.isEmpty()) return@withContext emptyList<String>() to false

        val combinedSample = lines.joinToString(" ")
        val target = toMlKitCode(targetLangCode)
        val source = if (!sourceLangCode.isNullOrBlank() && !sourceLangCode.equals("AUTO", true)) {
            toMlKitCode(sourceLangCode)
        } else {
            if (OcrEngine.containsArabic(combinedSample)) {
                if (target == TranslateLanguage.ARABIC) TranslateLanguage.ENGLISH else TranslateLanguage.ARABIC
            } else {
                TranslateLanguage.ENGLISH
            }
        }

        val downloaded = getDownloadedPackCodes()
        if (source != target && source in downloaded && target in downloaded) {
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(target)
                .build()
            val translator = Translation.getClient(options)
            try {
                val translated = lines.map { line ->
                    val t = line.trim()
                    if (t.isEmpty()) "" else translator.translate(t).await()
                }
                return@withContext translated to true
            } catch (_: Exception) {
                // Fall back to built-in dictionary
            } finally {
                translator.close()
            }
        }

        val savedCustom = loadCustomGlossaryRaw(context)
        val fallback = lines.map { OfflineAiEngine.translateOffline(it, targetLangCode, savedCustom) }
        return@withContext fallback to false
    }

    fun loadCustomGlossaryRaw(context: Context): String {
        return context.getSharedPreferences(PREF_CUSTOM_DICT, Context.MODE_PRIVATE)
            .getString(KEY_ENTRIES, "") ?: ""
    }

    fun saveCustomGlossaryEntry(context: Context, word: String, translation: String) {
        val w = word.trim()
        val t = translation.trim()
        if (w.isEmpty() || t.isEmpty()) return
        val existing = loadCustomGlossaryRaw(context).lines().filter { it.isNotBlank() }.toMutableList()
        existing.removeAll { it.substringBefore("=").trim().equals(w, ignoreCase = true) }
        existing.add(0, "$w=$t")
        context.getSharedPreferences(PREF_CUSTOM_DICT, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ENTRIES, existing.joinToString("\n"))
            .apply()
    }

    fun searchBuiltInDictionary(context: Context, query: String): List<Pair<String, String>> {
        val q = query.trim().lowercase(Locale.US)
        val combined = linkedMapOf<String, String>()
        // Load custom user words first
        for (line in loadCustomGlossaryRaw(context).lines()) {
            val parts = line.split("=", ":")
            if (parts.size >= 2) {
                combined[parts[0].trim()] = parts[1].trim()
            }
        }
        // Merge rich built-in English-Arabic dictionary
        for ((k, v) in OfflineAiEngine.englishArabicDictionary) {
            combined.putIfAbsent(k, v)
        }
        if (q.isEmpty()) return combined.entries.take(40).map { it.key to it.value }
        return combined.entries
            .filter { it.key.lowercase(Locale.US).contains(q) || it.value.lowercase(Locale.US).contains(q) }
            .take(50)
            .map { it.key to it.value }
    }
}
