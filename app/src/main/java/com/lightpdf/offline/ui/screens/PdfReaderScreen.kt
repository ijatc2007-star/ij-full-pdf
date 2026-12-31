package com.lightpdf.offline.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lightpdf.offline.engine.FileStorageHelper
import com.lightpdf.offline.engine.PdfCoreEngine
import com.lightpdf.offline.ui.i18n.LocalAppLang
import com.lightpdf.offline.ui.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    initialFile: File?,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val scope = rememberCoroutineScope()
    var currentFile by remember(initialFile) { mutableStateOf(initialFile) }
    var pageCount by remember { mutableIntStateOf(0) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var searchTerm by remember { mutableStateOf("") }
    var searchHits by remember { mutableStateOf<List<Int>>(emptyList()) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val f = withContext(Dispatchers.IO) {
                        FileStorageHelper.copyUriToWorkFile(context, uri, "pdf")
                    }
                    currentFile = f
                    pageIndex = 0
                    searchHits = emptyList()
                } catch (e: Exception) {
                    errorMsg = e.message
                }
            }
        }
    }

    LaunchedEffect(currentFile, pageIndex) {
        val file = currentFile ?: return@LaunchedEffect
        isLoading = true
        errorMsg = null
        try {
            val (cnt, bmp) = withContext(Dispatchers.IO) {
                val c = PdfCoreEngine.getPageCount(file)
                val b = PdfCoreEngine.renderPageBitmap(file, pageIndex, scale = 2.0f)
                c to b
            }
            pageBitmap?.recycle()
            pageCount = cnt
            pageBitmap = bmp
        } catch (e: Exception) {
            errorMsg = e.message ?: tr(lang, "تعذر عرض ملف PDF", "Unable to render PDF")
        } finally {
            isLoading = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { pageBitmap?.recycle() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = currentFile?.name ?: tr(lang, "قارئ PDF أوفلاين", "Offline PDF Reader"),
                        maxLines = 1,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { picker.launch(arrayOf("application/pdf")) }) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = "Open PDF")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(12.dp)
        ) {
            if (currentFile == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = tr(lang, "قارئ PDF مدمج يعمل بدون إنترنت", "Built-in Offline PDF Reader"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = tr(
                                lang,
                                "افتح أي ملف PDF من جهازك للقراءة والتكبير والبحث النصي أوفلاين.",
                                "Open any PDF from your device to read, zoom & search offline."
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { picker.launch(arrayOf("application/pdf")) }) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr(lang, "فتح ملف PDF", "Open PDF File"))
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchTerm,
                        onValueChange = { searchTerm = it },
                        placeholder = { Text(tr(lang, "ابحث داخل ملف PDF...", "Search text in PDF...")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        val file = currentFile ?: return@Button
                        if (searchTerm.isBlank()) return@Button
                        scope.launch {
                            val pages = withContext(Dispatchers.IO) { PdfCoreEngine.extractTextPerPage(file) }
                            val hits = pages.mapIndexedNotNull { idx, t ->
                                if (t.contains(searchTerm, ignoreCase = true)) idx else null
                            }
                            searchHits = hits
                            if (hits.isNotEmpty()) pageIndex = hits.first()
                        }
                    }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                    }
                }

                if (searchHits.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(tr(lang, "النتائج:", "Matches:"), modifier = Modifier.align(Alignment.CenterVertically))
                        searchHits.forEach { hit ->
                            OutlinedButton(onClick = { pageIndex = hit }) {
                                Text(tr(lang, "ص.${hit + 1}", "P.${hit + 1}"))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE2E8F0))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isLoading -> CircularProgressIndicator()
                            errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error)
                            pageBitmap != null -> {
                                val baseWidth = 340.dp * zoom
                                Image(
                                    bitmap = pageBitmap!!.asImageBitmap(),
                                    contentDescription = "PDF Page ${pageIndex + 1}",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier
                                        .width(baseWidth)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row {
                        IconButton(onClick = { zoom = (zoom - 0.25f).coerceAtLeast(0.75f) }) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out")
                        }
                        IconButton(onClick = { zoom = (zoom + 0.25f).coerceAtMost(2.5f) }) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (pageIndex > 0) pageIndex-- },
                            enabled = pageIndex > 0
                        ) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous") }
                        Text(
                            text = "${if (pageCount > 0) pageIndex + 1 else 0} / $pageCount",
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = { if (pageIndex + 1 < pageCount) pageIndex++ },
                            enabled = pageIndex + 1 < pageCount
                        ) { Icon(Icons.Rounded.ChevronRight, contentDescription = "Next") }
                    }
                }
            }
        }
    }
}
