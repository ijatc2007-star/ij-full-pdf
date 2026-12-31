package com.lightpdf.offline.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Merge
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightpdf.offline.model.ToolBadge
import com.lightpdf.offline.model.ToolCategory
import com.lightpdf.offline.model.ToolId
import com.lightpdf.offline.model.ToolSpec
import com.lightpdf.offline.ui.i18n.AppLang
import com.lightpdf.offline.ui.i18n.LocalAppLang
import com.lightpdf.offline.ui.i18n.ToolLocalization
import com.lightpdf.offline.ui.theme.BrandCoral
import com.lightpdf.offline.ui.theme.BrandEmerald

fun iconForTool(tool: ToolSpec): ImageVector = when (tool.id) {
    ToolId.CHAT_PDF, ToolId.CHAT_YOUTUBE -> Icons.AutoMirrored.Rounded.Chat
    ToolId.AI_SUMMARIZER, ToolId.AI_ANALYSIS -> Icons.Rounded.Summarize
    ToolId.PDF_TRANSLATION, ToolId.IMAGE_TRANSLATION, ToolId.TRANSLATE_SCANNED_PDF -> Icons.Rounded.Translate
    ToolId.AI_INVOICE_GENERATOR, ToolId.INVOICE_TO_EXCEL, ToolId.RECEIPT_OCR, ToolId.PURCHASE_ORDER_OCR -> Icons.AutoMirrored.Rounded.ReceiptLong
    ToolId.AI_PRESENTATION_MAKER, ToolId.PDF_TO_PPT, ToolId.PPT_TO_PDF, ToolId.ODP_TO_PDF -> Icons.Rounded.Slideshow
    ToolId.PDF_TO_EXCEL, ToolId.EXCEL_TO_PDF, ToolId.IMAGE_TO_EXCEL, ToolId.BANK_STATEMENT_TO_EXCEL, ToolId.ODS_TO_PDF -> Icons.Rounded.GridOn
    ToolId.OCR, ToolId.IMAGE_TO_TEXT, ToolId.SCREENSHOT_TO_TEXT, ToolId.HANDWRITING_TO_TEXT, ToolId.CURSIVE_TO_TEXT, ToolId.MAKE_PDF_SEARCHABLE -> Icons.Rounded.DocumentScanner
    ToolId.PDF_SCANNER -> Icons.Rounded.CameraAlt
    ToolId.MERGE_PDF -> Icons.Rounded.Merge
    ToolId.SPLIT_PDF, ToolId.CUT_PDF -> Icons.Rounded.Splitscreen
    ToolId.ROTATE_PDF, ToolId.DESKEW_PDF -> Icons.AutoMirrored.Rounded.RotateRight
    ToolId.CROP_PDF, ToolId.CROP_SCANNED_PDF -> Icons.Rounded.Crop
    ToolId.COMPRESS_PDF -> Icons.Rounded.Compress
    ToolId.PROTECT_PDF -> Icons.Rounded.Lock
    ToolId.UNLOCK_PDF -> Icons.Rounded.LockOpen
    ToolId.SIGN_PDF, ToolId.ANNOTATE_PDF, ToolId.PDF_ERASER -> Icons.Rounded.Draw
    ToolId.PDF_COMPARISON -> Icons.AutoMirrored.Rounded.CompareArrows
    ToolId.PDF_REDACTION -> Icons.Rounded.VisibilityOff
    ToolId.REPLACE_PDF_TEXT -> Icons.Rounded.FindReplace
    ToolId.ENHANCE_SCANNED_PDF, ToolId.CLEAN_UP_PDF, ToolId.PDF_SHADOW_REMOVER, ToolId.HANDWRITTEN_NOTES_ENHANCER -> Icons.Rounded.AutoFixHigh
    else -> when (tool.category) {
        ToolCategory.AI_TOOLS -> Icons.Rounded.AutoAwesome
        ToolCategory.IMAGE_TOOLS -> Icons.Rounded.Image
        ToolCategory.AI_FILE_PROCESSING -> Icons.Rounded.DocumentScanner
        ToolCategory.CONVERT -> Icons.Rounded.SwapHoriz
        ToolCategory.EDIT_FILES -> Icons.Rounded.Edit
        ToolCategory.PDF_TOOLS -> Icons.Rounded.PictureAsPdf
    }
}

@Composable
fun ToolCard(
    tool: ToolSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLang.current
    val accent = Color(tool.category.accentHex)
    val title = ToolLocalization.name(tool, lang)
    val desc = ToolLocalization.description(tool, lang)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForTool(tool),
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                if (tool.badge != ToolBadge.NONE) {
                    val badgeColor = if (tool.badge == ToolBadge.HOT) BrandCoral else BrandEmerald
                    val badgeLabel = when {
                        lang == AppLang.AR && tool.badge == ToolBadge.HOT -> "شائع"
                        lang == AppLang.AR && tool.badge == ToolBadge.NEW -> "جديد"
                        else -> tool.badge.name
                    }
                    Text(
                        text = badgeLabel,
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeColor)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
        }
    }
}
