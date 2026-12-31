package com.lightpdf.offline.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object FileStorageHelper {

    fun outputDir(context: Context): File {
        val dir = File(context.filesDir, "outputs")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun workDir(context: Context): File {
        val dir = File(context.cacheDir, "workspace")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun createOutputFile(context: Context, prefix: String, extension: String): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safePrefix = prefix.replace(Regex("[^A-Za-z0-9_\\-]"), "_").take(40)
        val ext = extension.trimStart('.')
        return File(outputDir(context), "${safePrefix}_${stamp}.$ext")
    }

    fun copyUriToWorkFile(context: Context, uri: Uri, fallbackExt: String = "bin"): File {
        val name = getDisplayName(context, uri) ?: "input_${System.currentTimeMillis()}.$fallbackExt"
        val safeName = "${System.currentTimeMillis()}_${name.replace(Regex("[^A-Za-z0-9._\\-]"), "_")}"
        val dest = File(workDir(context), safeName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalArgumentException("Unable to read selected file.")
        return dest
    }

    fun getDisplayName(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return File(uri.path ?: return null).name
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        return uri.lastPathSegment
    }

    fun listSavedOutputs(context: Context): List<File> {
        return outputDir(context)
            .listFiles()
            ?.filter { it.isFile && it.length() > 0 }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun zipFiles(files: List<File>, zipTarget: File): File {
        ZipOutputStream(FileOutputStream(zipTarget)).use { zos ->
            files.forEach { file ->
                zos.putNextEntry(ZipEntry(file.name))
                FileInputStream(file).use { fis -> fis.copyTo(zos) }
                zos.closeEntry()
            }
        }
        return zipTarget
    }

    fun mimeTypeForFile(file: File): String {
        val ext = file.extension.lowercase(Locale.US)
        return when (ext) {
            "pdf" -> "application/pdf"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "txt", "md", "tex", "csv", "json" -> "text/plain"
            "rtf" -> "application/rtf"
            "html", "htm" -> "text/html"
            "zip" -> "application/zip"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }

    fun saveToDownloads(context: Context, source: File): String {
        val mime = mimeTypeForFile(source)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, source.name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/IJ_FULL_PDF")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Failed to create Downloads entry")
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(source).use { it.copyTo(out) }
            }
            "Downloads/IJ_FULL_PDF/${source.name}"
        } else {
            val dlDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "IJ_FULL_PDF"
            )
            if (!dlDir.exists()) dlDir.mkdirs()
            val dest = File(dlDir, source.name)
            source.copyTo(dest, overwrite = true)
            dest.absolutePath
        }
    }

    fun shareFile(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val mime = mimeTypeForFile(file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
    }

    fun openFileExternally(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val mime = mimeTypeForFile(file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Open ${file.name}"))
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.2f MB", mb)
    }
}
