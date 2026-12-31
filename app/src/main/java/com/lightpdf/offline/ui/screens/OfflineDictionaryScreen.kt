package com.lightpdf.offline.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightpdf.offline.engine.OfflineArabicTranslator
import com.lightpdf.offline.engine.OfflineLangPackStatus
import com.lightpdf.offline.ui.i18n.AppLang
import com.lightpdf.offline.ui.i18n.LocalAppLang
import com.lightpdf.offline.ui.i18n.tr
import com.lightpdf.offline.ui.theme.BrandBlue
import com.lightpdf.offline.ui.theme.BrandEmerald
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineDictionaryScreen(
    onOpenCameraLens: () -> Unit = {}
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var packStatuses by remember { mutableStateOf<List<OfflineLangPackStatus>>(emptyList()) }
    var isArabicReady by remember { mutableStateOf(false) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadStatusText by remember { mutableStateOf<String?>(null) }

    var inputText by remember { mutableStateOf("") }
    var translatedText by remember { mutableStateOf("") }
    var usedNeuralModel by remember { mutableStateOf(false) }
    var targetLang by remember { mutableStateOf("AR") }
    var isTranslating by remember { mutableStateOf(false) }

    var dictSearch by remember { mutableStateOf("") }
    var customWord by remember { mutableStateOf("") }
    var customMeaning by remember { mutableStateOf("") }
    var dictVersion by remember { mutableStateOf(0) }

    suspend fun refreshPacks() {
        packStatuses = OfflineArabicTranslator.getPackStatuses()
        isArabicReady = OfflineArabicTranslator.isArabicEnglishReady()
    }

    LaunchedEffect(Unit) {
        refreshPacks()
    }

    val dictEntries = remember(dictSearch, dictVersion) {
        OfflineArabicTranslator.searchBuiltInDictionary(context, dictSearch)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            tr(lang, "القاموس والترجمة العربية أوفلاين", "Offline Arabic Dictionary & Translator"),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (isArabicReady)
                                tr(lang, "حزمة العربية + الإنجليزية محمّلة • جاهز 100% أوفلاين", "Arabic + English Pack Installed • 100% Offline Ready")
                            else
                                tr(lang, "القاموس المدمج جاهز • نزّل الحزمة العصبية للترجمة الكاملة أوفلاين", "Built-in Dictionary Ready • Download Neural Pack for Full Translation"),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isArabicReady) BrandEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onOpenCameraLens,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Translate, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = tr(lang, "📷 فتح عدسة الكاميرا للترجمة الفورية أوفلاين", "📷 Open Live Camera Lens Translator"),
                    fontWeight = FontWeight.Bold
                )
            }

            // 1. Downloadable Offline Arabic Pack Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isArabicReady) BrandEmerald.copy(alpha = 0.10f) else BrandBlue.copy(alpha = 0.08f)
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isArabicReady) Icons.Rounded.CheckCircle else Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            tint = if (isArabicReady) BrandEmerald else BrandBlue
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isArabicReady)
                                tr(lang, "القاموس العصبي العربي ↔ الإنجليزي جاهز أوفلاين!", "Offline Arabic ↔ English Neural Pack Installed!")
                            else
                                tr(lang, "تنزيل القاموس والترجمة العربية أوفلاين (~30 MB)", "Download Offline Arabic Translation Pack (~30 MB)"),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Text(
                        text = tr(
                            lang,
                            "قم بتنزيل الحزمة مرة واحدة عبر الإنترنت، وبعدها ستعمل ترجمة الجمل والفقرات وملفات PDF والصور بالكامل 100% بدون إنترنت.",
                            "Download once over the internet, then translate full sentences, PDFs, scanned documents & images 100% offline forever."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        enabled = !isDownloading,
                        onClick = {
                            scope.launch {
                                isDownloading = true
                                downloadStatusText = tr(lang, "جاري تنزيل حزمة العربية والإنجليزية (~30 MB)...", "Downloading Arabic & English offline pack (~30 MB)...")
                                val res = OfflineArabicTranslator.downloadArabicAndEnglishPack(requireWifi = false)
                                refreshPacks()
                                isDownloading = false
                                downloadStatusText = if (res.isSuccess) {
                                    tr(lang, "تم تنزيل القاموس العربي والإنجليزي بنجاح! يمكنك الآن إغلاق الإنترنت واستخدامه أوفلاين.", "Downloaded! You can now turn off internet and translate 100% offline.")
                                } else {
                                    tr(lang, "تعذر التنزيل (تأكد من الاتصال بالإنترنت أثناء التنزيل الأول فقط): ${res.exceptionOrNull()?.message}", "Download failed (internet needed once): ${res.exceptionOrNull()?.message}")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.height(18.dp).width(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(tr(lang, "جاري التنزيل...", "Downloading..."))
                        } else {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (isArabicReady)
                                    tr(lang, "تحديث / التحقق من حزمة العربية أوفلاين", "Verify / Update Offline Arabic Pack")
                                else
                                    tr(lang, "تنزيل حزمة العربية + الإنجليزية الآن", "Download Arabic + English Offline Pack")
                            )
                        }
                    }

                    downloadStatusText?.let { msg ->
                        Text(text = msg, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }

                    // Individual extra language packs
                    if (packStatuses.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            packStatuses.forEach { p ->
                                FilterChip(
                                    selected = p.isDownloaded,
                                    onClick = {
                                        if (!isDownloading) {
                                            scope.launch {
                                                isDownloading = true
                                                if (p.isDownloaded && p.code !in setOf("ar", "en")) {
                                                    OfflineArabicTranslator.deleteLanguagePack(p.code)
                                                } else if (!p.isDownloaded) {
                                                    OfflineArabicTranslator.downloadLanguagePack(p.code)
                                                }
                                                refreshPacks()
                                                isDownloading = false
                                            }
                                        }
                                    },
                                    label = {
                                        Text("${if (lang == AppLang.AR) p.nameAr else p.nameEn} ${if (p.isDownloaded) "✓" else "⬇"}")
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 2. Instant Offline Translator Box
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        tr(lang, "ترجمة فورية أوفلاين (عربي ↔ إنجليزي ولغات أخرى)", "Instant Offline Translator"),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("AR" to "إلى العربية", "EN" to "To English", "FR" to "French", "ES" to "Spanish", "DE" to "German", "TR" to "Turkish").forEach { (code, lbl) ->
                            FilterChip(selected = targetLang == code, onClick = { targetLang = code }, label = { Text(lbl) })
                        }
                    }
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        label = { Text(tr(lang, "اكتب أو الصق نصاً للترجمة أوفلاين", "Type or paste text to translate offline")) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !isTranslating && inputText.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    isTranslating = true
                                    val (res, neural) = OfflineArabicTranslator.translateTextOffline(context, inputText, targetLang)
                                    translatedText = res
                                    usedNeuralModel = neural
                                    isTranslating = false
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Translate, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr(lang, "ترجمة أوفلاين", "Translate Offline"))
                        }
                        OutlinedButton(onClick = {
                            targetLang = if (targetLang == "AR") "EN" else "AR"
                            if (translatedText.isNotBlank()) {
                                inputText = translatedText
                                translatedText = ""
                            }
                        }) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap")
                        }
                    }
                    if (translatedText.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (usedNeuralModel)
                                        tr(lang, "ترجمة عصبية كاملة أوفلاين ✓", "Full Offline Neural Translation ✓")
                                    else
                                        tr(lang, "ترجمة القاموس المدمج (نزّل الحزمة بالأعلى للترجمة العصبية الكاملة)", "Built-in Dictionary (download pack above for full sentences)"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrandBlue
                                )
                                IconButton(onClick = {
                                    clipboard.setText(AnnotatedString(translatedText))
                                    Toast.makeText(context, tr(lang, "تم النسخ", "Copied"), Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                                }
                            }
                            Text(text = translatedText, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            // 3. Built-in & Custom Offline Arabic Dictionary Lookup
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        tr(lang, "القاموس العربي ↔ الإنجليزي المدمج (يعمل فوراً بدون تنزيل)", "Built-in Arabic ↔ English Dictionary"),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    OutlinedTextField(
                        value = dictSearch,
                        onValueChange = { dictSearch = it },
                        label = { Text(tr(lang, "ابحث عن كلمة بالعربية أو الإنجليزية...", "Search word in Arabic or English...")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Add custom word to offline dictionary
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customWord,
                            onValueChange = { customWord = it },
                            placeholder = { Text(tr(lang, "كلمة جديدة", "New word")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customMeaning,
                            onValueChange = { customMeaning = it },
                            placeholder = { Text(tr(lang, "الترجمة", "Meaning")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            if (customWord.isNotBlank() && customMeaning.isNotBlank()) {
                                OfflineArabicTranslator.saveCustomGlossaryEntry(context, customWord, customMeaning)
                                customWord = ""
                                customMeaning = ""
                                dictVersion++
                                Toast.makeText(context, tr(lang, "تمت الإضافة لقاموسك أوفلاين", "Saved to offline dictionary"), Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add")
                        }
                    }

                    HorizontalDivider()

                    dictEntries.take(25).forEach { (en, ar) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = en, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text(text = ar, color = BrandBlue, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
