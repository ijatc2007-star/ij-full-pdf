package com.lightpdf.offline

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.lightpdf.offline.engine.FileStorageHelper
import com.lightpdf.offline.model.ToolSpec
import com.lightpdf.offline.ui.i18n.AppLang
import com.lightpdf.offline.ui.i18n.LanguagePrefs
import com.lightpdf.offline.ui.i18n.LocalAppLang
import com.lightpdf.offline.ui.i18n.tr
import com.lightpdf.offline.ui.screens.CameraLensTranslatorScreen
import com.lightpdf.offline.ui.screens.FilesScreen
import com.lightpdf.offline.ui.screens.HomeScreen
import com.lightpdf.offline.ui.screens.OfflineDictionaryScreen
import com.lightpdf.offline.ui.screens.PdfReaderScreen
import com.lightpdf.offline.ui.screens.ToolWorkspaceScreen
import com.lightpdf.offline.ui.theme.LightPdfOfflineTheme
import java.io.File

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val incomingPdf: File? = if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            try {
                FileStorageHelper.copyUriToWorkFile(this, intent.data!!, "pdf")
            } catch (_: Exception) {
                null
            }
        } else null

        setContent {
            var appLang by remember { mutableStateOf(LanguagePrefs.load(this)) }
            val layoutDir = if (appLang == AppLang.AR) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(
                LocalAppLang provides appLang,
                LocalLayoutDirection provides layoutDir
            ) {
                LightPdfOfflineTheme {
                    var navTab by remember { mutableIntStateOf(if (incomingPdf != null) 2 else 0) }
                    var activeTool by remember { mutableStateOf<ToolSpec?>(null) }
                    var showCameraLens by remember { mutableStateOf(false) }
                    var previewPdfFile by remember { mutableStateOf(incomingPdf) }

                    fun toggleLanguage() {
                        val next = if (appLang == AppLang.AR) AppLang.EN else AppLang.AR
                        appLang = next
                        LanguagePrefs.save(this@MainActivity, next)
                    }

                    when {
                        previewPdfFile != null && (activeTool != null || showCameraLens) -> {
                            PdfReaderScreen(
                                initialFile = previewPdfFile,
                                onBack = { previewPdfFile = null }
                            )
                        }
                        showCameraLens -> {
                            CameraLensTranslatorScreen(
                                onBack = { showCameraLens = false },
                                onPreviewPdf = { file -> previewPdfFile = file }
                            )
                        }
                        activeTool != null -> {
                            ToolWorkspaceScreen(
                                tool = activeTool!!,
                                onBack = { activeTool = null },
                                onPreviewPdf = { file -> previewPdfFile = file },
                                onOpenCameraLens = { showCameraLens = true }
                            )
                        }
                        else -> {
                            Scaffold(
                                bottomBar = {
                                    NavigationBar {
                                        NavigationBarItem(
                                            selected = navTab == 0,
                                            onClick = { navTab = 0 },
                                            icon = { Icon(Icons.Rounded.Apps, contentDescription = "Tools") },
                                            label = { Text(tr(appLang, "107 أداة", "107 Tools")) }
                                        )
                                        NavigationBarItem(
                                            selected = navTab == 1,
                                            onClick = { navTab = 1 },
                                            icon = { Icon(Icons.Rounded.Translate, contentDescription = "Dictionary") },
                                            label = { Text(tr(appLang, "القاموس", "Dictionary")) }
                                        )
                                        NavigationBarItem(
                                            selected = navTab == 2,
                                            onClick = { navTab = 2 },
                                            icon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Reader") },
                                            label = { Text(tr(appLang, "قارئ PDF", "Reader")) }
                                        )
                                        NavigationBarItem(
                                            selected = navTab == 3,
                                            onClick = { navTab = 3 },
                                            icon = { Icon(Icons.Rounded.Folder, contentDescription = "My Files") },
                                            label = { Text(tr(appLang, "ملفاتي", "My Files")) }
                                        )
                                    }
                                }
                            ) { padding ->
                                Box(modifier = Modifier.padding(padding)) {
                                    when (navTab) {
                                        0 -> HomeScreen(
                                            onSelectTool = { activeTool = it },
                                            onToggleLanguage = { toggleLanguage() },
                                            onOpenCameraLens = { showCameraLens = true }
                                        )
                                        1 -> OfflineDictionaryScreen(
                                            onOpenCameraLens = { showCameraLens = true }
                                        )
                                        2 -> PdfReaderScreen(initialFile = previewPdfFile)
                                        3 -> FilesScreen(onPreviewPdf = { file ->
                                            previewPdfFile = file
                                            navTab = 2
                                        })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
