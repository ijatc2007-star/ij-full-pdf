package com.lightpdf.offline.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lightpdf.offline.engine.FileStorageHelper
import com.lightpdf.offline.ui.i18n.LocalAppLang
import com.lightpdf.offline.ui.i18n.tr
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    onPreviewPdf: (File) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    var files by remember { mutableStateOf(FileStorageHelper.listSavedOutputs(context)) }
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        tr(lang, "ملفاتي المحفوظة (${files.size})", "My Offline Outputs (${files.size})"),
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = { files = FileStorageHelper.listSavedOutputs(context) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { padding ->
        if (files.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tr(
                        lang,
                        "لا توجد ملفات ناتجة بعد. استخدم أي أداة من الـ 107 أدوات!",
                        "No generated files yet. Run any of the 107 offline tools!"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(files, key = { it.absolutePath }) { file ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = file.name,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${file.extension.uppercase()} • ${FileStorageHelper.formatFileSize(file.length())} • ${fmt.format(Date(file.lastModified()))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (file.extension.equals("pdf", ignoreCase = true)) {
                                    IconButton(onClick = { onPreviewPdf(file) }) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "View PDF")
                                    }
                                }
                                IconButton(onClick = {
                                    try {
                                        val saved = FileStorageHelper.saveToDownloads(context, file)
                                        Toast.makeText(context, tr(lang, "تم الحفظ في $saved", "Saved to $saved"), Toast.LENGTH_LONG).show()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, e.message, Toast.LENGTH_SHORT).show()
                                    }
                                }) {
                                    Icon(Icons.Rounded.Download, contentDescription = "Save to Downloads")
                                }
                                IconButton(onClick = {
                                    try { FileStorageHelper.shareFile(context, file) } catch (_: Exception) {}
                                }) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share")
                                }
                                IconButton(onClick = {
                                    try { FileStorageHelper.openFileExternally(context, file) } catch (_: Exception) {}
                                }) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open")
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                IconButton(onClick = {
                                    file.delete()
                                    files = FileStorageHelper.listSavedOutputs(context)
                                }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
