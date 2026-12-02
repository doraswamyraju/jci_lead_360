package com.jci2027.lead360.share

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * Robust Android Share & Download Manager
 * - Saves images safely to device Pictures/Downloads gallery
 * - Dispatches images, SVGs, vCards, and messages to WhatsApp or general system share sheet
 */
object AndroidShareManager {

    fun shareToWhatsApp(
        context: Context,
        imageFile: File,
        caption: String,
        mimeType: String = "image/png"
    ) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imageFile
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            try {
                context.startActivity(intent)
            } catch (e: Exception) {
                shareFile(context, imageFile, caption, mimeType, "Share via JCI LEAD360")
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Sharing failed: ${e.localizedMessage ?: "Unknown error"}", Toast.LENGTH_LONG).show()
        }
    }

    fun shareFile(
        context: Context,
        file: File,
        caption: String = "",
        mimeType: String = "image/png",
        chooserTitle: String = "Share via JCI LEAD360"
    ) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                if (caption.isNotBlank()) {
                    putExtra(Intent.EXTRA_TEXT, caption)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (e: Exception) {
            Toast.makeText(context, "Share failed: ${e.localizedMessage ?: "Unknown error"}", Toast.LENGTH_LONG).show()
        }
    }

    fun shareText(
        context: Context,
        text: String,
        subject: String = "JCI LEAD360",
        chooserTitle: String = "Share via JCI LEAD360"
    ) {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (e: Exception) {
            Toast.makeText(context, "Share failed: ${e.localizedMessage ?: "Unknown error"}", Toast.LENGTH_SHORT).show()
        }
    }

    fun openWhatsAppChat(
        context: Context,
        phone: String?,
        message: String
    ) {
        try {
            val digitsOnly = phone?.filter { it.isDigit() } ?: ""
            val cleanPhone = if (digitsOnly.length == 10) "91$digitsOnly" else digitsOnly
            val encoded = Uri.encode(message)
            val url = if (cleanPhone.isNotBlank()) {
                "https://wa.me/$cleanPhone?text=$encoded"
            } else {
                "https://wa.me/?text=$encoded"
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Unable to open WhatsApp", Toast.LENGTH_SHORT).show()
        }
    }

    fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        filename: String,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG,
        jpegBackgroundColor: Int = Color.WHITE,
        showToast: Boolean = true
    ): Boolean {
        return try {
            val exportBitmap = if (format == Bitmap.CompressFormat.JPEG && bitmap.hasAlpha()) {
                Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).apply {
                    val canvas = Canvas(this)
                    canvas.drawColor(jpegBackgroundColor)
                    canvas.drawBitmap(bitmap, 0f, 0f, null)
                }
            } else {
                bitmap
            }
            val mimeType = if (format == Bitmap.CompressFormat.JPEG) "image/jpeg" else "image/png"
            val quality = if (format == Bitmap.CompressFormat.JPEG) 95 else 100
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/JCI_Lead360")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        exportBitmap.compress(format, quality, out)
                    }
                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, contentValues, null, null)
                    if (showToast) {
                        Toast.makeText(context, "Saved to Pictures/JCI_Lead360: $filename", Toast.LENGTH_SHORT).show()
                    }
                    true
                } else false
            } else {
                val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                val jciDir = File(picturesDir, "JCI_Lead360").apply { mkdirs() }
                val file = File(jciDir, filename)
                FileOutputStream(file).use { out ->
                    exportBitmap.compress(format, quality, out)
                }
                val mediaScanIntent = Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE).apply {
                    data = Uri.fromFile(file)
                }
                context.sendBroadcast(mediaScanIntent)
                if (showToast) {
                    Toast.makeText(context, "Saved to Gallery: $filename", Toast.LENGTH_SHORT).show()
                }
                true
            }
        } catch (e: Exception) {
            if (showToast) {
                Toast.makeText(context, "Save failed: ${e.localizedMessage ?: "Storage error"}", Toast.LENGTH_LONG).show()
            }
            false
        }
    }

    fun saveSvgToDownloads(
        context: Context,
        svgContent: String,
        filename: String,
        showToast: Boolean = true
    ): File? {
        return try {
            val cacheFile = File(context.cacheDir, filename).apply {
                writeText(svgContent, Charsets.UTF_8)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/svg+xml")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/JCI_Lead360")
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(svgContent.toByteArray(Charsets.UTF_8))
                    }
                    if (showToast) {
                        Toast.makeText(context, "Saved SVG to Downloads/JCI_Lead360: $filename", Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val jciDir = File(downloadsDir, "JCI_Lead360").apply { mkdirs() }
                val file = File(jciDir, filename)
                file.writeText(svgContent, Charsets.UTF_8)
                if (showToast) {
                    Toast.makeText(context, "Saved SVG to Downloads: $filename", Toast.LENGTH_SHORT).show()
                }
            }
            cacheFile
        } catch (e: Exception) {
            if (showToast) {
                Toast.makeText(context, "SVG Save failed: ${e.localizedMessage ?: "Storage error"}", Toast.LENGTH_LONG).show()
            }
            null
        }
    }
}
