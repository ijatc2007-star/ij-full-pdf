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
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.lightpdf.offline.engine.FileStorageHelper
import com.lightpdf.offline.model.ToolSpec
import com.lightpdf.offline.ui.screens.FilesScreen
import com.lightpdf.offline.ui.screens.HomeScreen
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
            LightPdfOfflineTheme {
                var navTab by remember { mutableIntStateOf(if (incomingPdf != null) 1 else 0) }
                var activeTool by remember { mutableStateOf<ToolSpec?>(null) }
                var previewPdfFile by remember { mutableStateOf(incomingPdf) }

                when {
                    previewPdfFile != null && activeTool != null -> {
                        PdfReaderScreen(
                            initialFile = previewPdfFile,
                            onBack = { previewPdfFile = null }
                        )
                    }
                    activeTool != null -> {
                        ToolWorkspaceScreen(
                            tool = activeTool!!,
                            onBack = { activeTool = null },
                            onPreviewPdf = { file -> previewPdfFile = file }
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
                                        label = { Text("107 Tools") }
                                    )
                                    NavigationBarItem(
                                        selected = navTab == 1,
                                        onClick = { navTab = 1 },
                                        icon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Reader") },
                                        label = { Text("PDF Reader") }
                                    )
                                    NavigationBarItem(
                                        selected = navTab == 2,
                                        onClick = { navTab = 2 },
                                        icon = { Icon(Icons.Rounded.Folder, contentDescription = "My Files") },
                                        label = { Text("My Files") }
                                    )
                                }
                            }
                        ) { padding ->
                            Box(modifier = Modifier.padding(padding)) {
                                when (navTab) {
                                    0 -> HomeScreen(onSelectTool = { activeTool = it })
                                    1 -> PdfReaderScreen(initialFile = previewPdfFile)
                                    2 -> FilesScreen(onPreviewPdf = { file ->
                                        previewPdfFile = file
                                        navTab = 1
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
