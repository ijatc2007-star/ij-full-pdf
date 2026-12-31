package com.lightpdf.offline.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightpdf.offline.model.ToolCatalog
import com.lightpdf.offline.model.ToolCategory
import com.lightpdf.offline.model.ToolSpec
import com.lightpdf.offline.ui.components.ToolCard
import com.lightpdf.offline.ui.i18n.AppLang
import com.lightpdf.offline.ui.i18n.LocalAppLang
import com.lightpdf.offline.ui.i18n.ToolLocalization
import com.lightpdf.offline.ui.i18n.tr
import com.lightpdf.offline.ui.theme.BrandBlue
import com.lightpdf.offline.ui.theme.BrandBlueDark
import com.lightpdf.offline.ui.theme.BrandEmerald

private enum class HomeTab(val labelAr: String, val labelEn: String, val category: ToolCategory? = null) {
    ALL("جميع الأدوات", "All Tools"),
    POPULAR("الأكثر استخداماً", "Popular"),
    AI_TOOLS("أدوات الذكاء", "AI Tools", ToolCategory.AI_TOOLS),
    IMAGE_TOOLS("أدوات الصور", "Image Tools", ToolCategory.IMAGE_TOOLS),
    AI_FILE_PROCESSING("OCR والمعالجة", "AI File Processing", ToolCategory.AI_FILE_PROCESSING),
    CONVERT("التحويل", "Convert", ToolCategory.CONVERT),
    EDIT_FILES("تحرير الملفات", "Edit Files", ToolCategory.EDIT_FILES),
    PDF_TOOLS("أدوات PDF", "PDF Tools", ToolCategory.PDF_TOOLS)
}

@Composable
fun HomeScreen(
    onSelectTool: (ToolSpec) -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenCameraLens: () -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    var searchQuery by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(HomeTab.ALL) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val filteredTools = remember(searchQuery, activeTab) {
        val base = when (activeTab) {
            HomeTab.ALL -> ToolCatalog.allTools
            HomeTab.POPULAR -> ToolCatalog.popularTools()
            else -> ToolCatalog.byCategory(activeTab.category!!)
        }
        if (searchQuery.isBlank()) base
        else base.filter { ToolLocalization.matchesSearch(it, searchQuery) }
    }

    val grouped = remember(filteredTools, lang) {
        filteredTools.groupBy {
            "${ToolLocalization.categoryTitle(it.category, lang)} • ${ToolLocalization.subCategoryTitle(it.subCategory, lang)}"
        }
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("IJ FULL PDF v1.3.0", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tr(
                            lang,
                            "برنامج شامل يضم جميع أدوات PDF والصور والتحويل والـ OCR العربي والإنجليزي أوفلاين (107 أداة) — مجاني بالكامل ويعمل 100% بدون إنترنت.",
                            "Comprehensive 100% free & offline suite with all 107 PDF, Image, Conversion, Arabic+English Tesseract 5 OCR, and On-Device AI tools."
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = tr(lang, "برمجة: إبراهيم محمد جابر", "Developer: Ibrahim Mohammed Jaber"),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = tr(lang, "موبايل: 779794004", "Mobile: 779794004"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = BrandBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:779794004")))
                    } catch (_: Exception) {
                    }
                }) {
                    Icon(Icons.Rounded.Phone, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(tr(lang, "اتصال 779794004", "Call 779794004"))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAboutDialog = false }) {
                    Text(tr(lang, "إغلاق", "Close"))
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(colors = listOf(BrandBlue, BrandBlueDark)))
                    .padding(horizontal = 16.dp, vertical = 18.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "IJ FULL PDF",
                                color = Color.White,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = tr(
                                    lang,
                                    "107 أداة • عربي + إنجليزي OCR • مجاني وأوفلاين",
                                    "107 Tools • Arabic+English OCR • Free & Offline"
                                ),
                                color = Color.White.copy(alpha = 0.90f),
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tr(
                                    lang,
                                    "برمجة: إبراهيم محمد جابر • موبايل: 779794004",
                                    "By Ibrahim Mohammed Jaber • Mobile: 779794004"
                                ),
                                color = Color(0xFFDBEAFE),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // One-tap Bilingual Toggle (العربية <-> EN)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(BrandEmerald)
                                    .clickable { onToggleLanguage() }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = "Language",
                                    tint = Color.White,
                                    modifier = Modifier.height(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (lang == AppLang.AR) "EN" else "عربي",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp
                                )
                            }
                            IconButton(onClick = { showAboutDialog = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = tr(lang, "حول البرنامج", "About"),
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                tr(
                                    lang,
                                    "ابحث في جميع الـ 107 أداة (دمج، OCR، وورد، توقيع...)",
                                    "Search all 107 tools (Merge, OCR, Arabic, Word, W-9...)"
                                )
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable { onOpenCameraLens() }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Rounded.CameraAlt,
                                contentDescription = "Camera Lens Translate",
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = tr(lang, "الترجمة عبر توجيه عدسة الكاميرا", "Live Camera Lens Translator"),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                                Text(
                                    text = tr(lang, "وجّه الكاميرا نحو أي نص إنجليزي أو عربي للترجمة المباشرة أوفلاين", "Point camera at any printed text to translate live offline"),
                                    color = Color(0xFFDBEAFE),
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Text(
                            text = tr(lang, "فتح", "OPEN"),
                            color = BrandBlueDark,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Category Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HomeTab.entries.forEach { tab ->
                    val count = when (tab) {
                        HomeTab.ALL -> ToolCatalog.allTools.size
                        HomeTab.POPULAR -> ToolCatalog.popularTools().size
                        else -> ToolCatalog.byCategory(tab.category!!).size
                    }
                    val tabLabel = if (lang == AppLang.AR) tab.labelAr else tab.labelEn
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text("$tabLabel ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        if (grouped.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tr(lang, "لا توجد أدوات مطابقة لـ \"$searchQuery\".", "No tools matched \"$searchQuery\"."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            grouped.forEach { (sectionTitle, tools) ->
                item(key = "header_$sectionTitle") {
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
                    )
                }

                val rows = tools.chunked(2)
                items(
                    count = rows.size,
                    key = { idx -> "${sectionTitle}_row_$idx" }
                ) { rowIdx ->
                    val pair = rows[rowIdx]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ToolCard(
                            tool = pair[0],
                            onClick = { onSelectTool(pair[0]) },
                            modifier = Modifier.weight(1f)
                        )
                        if (pair.size > 1) {
                            ToolCard(
                                tool = pair[1],
                                onClick = { onSelectTool(pair[1]) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Developer Footer Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = tr(lang, "IJ FULL PDF • مجاني بالكامل وبدون إنترنت", "IJ FULL PDF • 100% Free & Offline"),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = BrandBlue
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = tr(
                            lang,
                            "برمجة: إبراهيم محمد جابر  •  موبايل: 779794004",
                            "Programming: Ibrahim Mohammed Jaber  •  Mobile: 779794004"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
