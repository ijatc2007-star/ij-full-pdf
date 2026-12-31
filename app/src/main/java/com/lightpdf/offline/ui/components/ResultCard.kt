package com.lightpdf.offline.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightpdf.offline.engine.FileStorageHelper
import com.lightpdf.offline.model.ToolExecutionResult
import com.lightpdf.offline.ui.i18n.LocalAppLang
import com.lightpdf.offline.ui.i18n.tr
import com.lightpdf.offline.ui.theme.BrandCoral
import com.lightpdf.offline.ui.theme.BrandEmerald
import java.io.File

@Composable
fun ResultCard(
    result: ToolExecutionResult,
    onPreviewPdf: (File) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val lang = LocalAppLang.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (result.success) BrandEmerald.copy(alpha = 0.08f) else BrandCoral.copy(alpha = 0.10f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (result.success) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                    contentDescription = null,
                    tint = if (result.success) BrandEmerald else BrandCoral
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = result.message,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (result.outputFiles.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                result.outputFiles.forEach { file ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = file.name,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "${file.extension.uppercase()} • ${FileStorageHelper.formatFileSize(file.length())}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (file.extension.equals("pdf", ignoreCase = true)) {
                                    Button(onClick = { onPreviewPdf(file) }) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(tr(lang, "عرض", "View"))
                                    }
                                }
                                OutlinedButton(onClick = {
                                    try {
                                        val savedPath = FileStorageHelper.saveToDownloads(context, file)
                                        Toast.makeText(context, tr(lang, "تم الحفظ في $savedPath", "Saved to $savedPath"), Toast.LENGTH_LONG).show()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, e.message, Toast.LENGTH_SHORT).show()
                                    }
                                }) {
                                    Icon(Icons.Rounded.Download, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(tr(lang, "حفظ", "Save"))
                                }
                                OutlinedButton(onClick = {
                                    try { FileStorageHelper.shareFile(context, file) } catch (_: Exception) {}
                                }) {
                                    Icon(Icons.Rounded.Share, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(tr(lang, "مشاركة", "Share"))
                                }
                                OutlinedButton(onClick = {
                                    try { FileStorageHelper.openFileExternally(context, file) } catch (_: Exception) {}
                                }) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(tr(lang, "فتح", "Open"))
                                }
                            }
                        }
                    }
                }
            }

            if (result.mindMapRoot != null) {
                Spacer(modifier = Modifier.height(12.dp))
                MindMapView(root = result.mindMapRoot)
            }

            if (result.tableRows.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = tr(lang, "معاينة الجدول المستخرج", "Extracted Table Preview"),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .horizontalScroll(rememberScrollState())
                        .padding(8.dp)
                ) {
                    result.tableRows.take(25).forEachIndexed { idx, row ->
                        Row(modifier = Modifier.padding(vertical = 4.dp)) {
                            row.forEach { cell ->
                                Text(
                                    text = cell,
                                    fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .width(120.dp)
                                        .padding(end = 8.dp)
                                )
                            }
                        }
                        if (idx == 0) HorizontalDivider()
                    }
                }
            }

            if (!result.textOutput.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr(lang, "النص المستخرج", "Output Text"),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    OutlinedButton(onClick = {
                        clipboard.setText(AnnotatedString(result.textOutput))
                        Toast.makeText(context, tr(lang, "تم النسخ إلى الحافظة", "Copied to clipboard"), Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(tr(lang, "نسخ", "Copy"))
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = result.textOutput.take(8000),
                    fontFamily = FontFamily.Default,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(10.dp)
                )
            }
        }
    }
}
