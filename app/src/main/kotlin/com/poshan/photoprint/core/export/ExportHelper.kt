package com.poshan.photoprint.core.export

import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import com.poshan.photoprint.core.storage.AppPreferenceManager
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ExportHelper {
    private fun label(context: Context, hi: String, en: String) =
        if (context.getSharedPreferences("poshan_prefs", Context.MODE_PRIVATE).getBoolean("is_hindi", true)) hi else en

    /**
     * 1-Tap direct share of A4 PDF to WhatsApp (or WhatsApp Business) for CDPO/Supervisor.
     */
    fun shareToWhatsApp(context: Context, pdfFile: File) {
        if (!pdfFile.exists()) {
            Toast.makeText(context, label(context, "PDF फाइल नहीं मिली", "PDF not found"), Toast.LENGTH_SHORT).show()
            return
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )

        // Try standard WhatsApp first
        val waIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, label(context, "आँगनवाड़ी केंद्र की फोटो रिपोर्ट", "Anganwadi photo report"))
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        try {
            context.startActivity(waIntent)
            return
        } catch (_: Exception) { }

        // Try WhatsApp Business next
        val waBusinessIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, label(context, "आँगनवाड़ी केंद्र की फोटो रिपोर्ट", "Anganwadi photo report"))
            setPackage("com.whatsapp.w4b")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        try {
            context.startActivity(waBusinessIntent)
            return
        } catch (_: Exception) { }

        // Fallback to standard Android Share Sheet
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(shareIntent, label(context, "रिपोर्ट भेजें", "Share PDF")))
        } catch (_: android.content.ActivityNotFoundException) {
            Toast.makeText(context, label(context, "भेजने के लिए ऐप नहीं मिला", "No sharing app found"), Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Native Android Print Spooler integration for direct wireless/OTG cable printing.
     */
    fun printDocument(context: Context, pdfFile: File, jobName: String = "Poshan_A4_Report") {
        if (!pdfFile.exists()) {
            Toast.makeText(context, label(context, "प्रिंट करने के लिए PDF नहीं मिली", "PDF not found"), Toast.LENGTH_SHORT).show()
            return
        }

        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            Toast.makeText(context, label(context, "फोन में प्रिंट सेवा उपलब्ध नहीं है", "Printing is unavailable"), Toast.LENGTH_SHORT).show()
            return
        }

        val printAdapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                Thread {
                var input: FileInputStream? = null
                var output: FileOutputStream? = null
                try {
                    input = FileInputStream(pdfFile)
                    output = FileOutputStream(destination?.fileDescriptor)
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } >= 0) {
                        if (cancellationSignal?.isCanceled == true) {
                            callback?.onWriteCancelled()
                            return@Thread
                        }
                        output.write(buffer, 0, bytesRead)
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                } finally {
                    input?.close()
                    output?.close()
                }
                }.start()
            }
        }

        val printAttributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .build()

        printManager.print(jobName, printAdapter, printAttributes)
    }

    /**
     * Saves PDF to public Downloads using MediaStore (Android 10+) or standard Downloads dir.
     */
    fun savePdfToPublicDownloads(context: Context, pdfFile: File): Uri? {
        if (!pdfFile.exists()) return null

        val fileName = pdfFile.name
        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/PoshanReports")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val itemUri = resolver.insert(collection, contentValues) ?: return null

            try {
                checkNotNull(resolver.openOutputStream(itemUri)).use { out ->
                    pdfFile.inputStream().use { check(it.copyTo(out) == pdfFile.length()) }
                }
                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                check(resolver.update(itemUri, contentValues, null, null) == 1)
                return itemUri
            } catch (e: Exception) {
                resolver.delete(itemUri, null, null)
                throw e
            }
        } else {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val subDir = File(downloadsDir, "PoshanReports").apply { mkdirs() }
            val dest = File(subDir, fileName)
            pdfFile.copyTo(dest, overwrite = true)
            return Uri.fromFile(dest)
        }
    }

    /**
     * Saves high-res image to the phone's Gallery album ("Poshan Photo Print").
     */
    fun saveImageToGallery(context: Context, imageFile: File): Uri? {
        if (!imageFile.exists()) return null

        val fileName = imageFile.name
        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PoshanPhotoPrint")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }

            val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val itemUri = resolver.insert(collection, contentValues) ?: return null

            try {
                checkNotNull(resolver.openOutputStream(itemUri)).use { out ->
                    imageFile.inputStream().use { check(it.copyTo(out) == imageFile.length()) }
                }
                contentValues.clear()
                contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                check(resolver.update(itemUri, contentValues, null, null) == 1)
                return itemUri
            } catch (e: Exception) {
                resolver.delete(itemUri, null, null)
                throw e
            }
        } else {
            val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val subDir = File(picturesDir, "PoshanPhotoPrint").apply { mkdirs() }
            val dest = File(subDir, fileName)
            try {
                imageFile.copyTo(dest, overwrite = false)
            } catch (e: java.io.IOException) {
                if (e !is kotlin.io.FileAlreadyExistsException) dest.delete()
                throw e
            }
            android.media.MediaScannerConnection.scanFile(context, arrayOf(dest.path), arrayOf("image/jpeg"), null)
            return Uri.fromFile(dest)
        }
    }

    /**
     * Opens PDF in the device's default or saved preferred PDF viewer.
     * Uses saved preference to launch instantly without repeatedly prompting the user.
     */
    fun openPdf(context: Context, pdfFile: File) {
        if (!pdfFile.exists()) return
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            // If user already picked and saved a preferred viewer, launch directly!
            val preferredPkg = AppPreferenceManager.getPreferredPdfPackage(context)
            if (preferredPkg != null) {
                intent.setPackage(preferredPkg)
                try {
                    context.startActivity(intent)
                    return
                } catch (_: android.content.ActivityNotFoundException) { intent.setPackage(null) }
            }

            // First time: prompt with chooser and automatically remember the user's choice
            val receiverIntent = Intent(context, AppChooserReceiver::class.java).apply {
                action = AppChooserReceiver.ACTION_VIEWER_CHOSEN
                putExtra(AppChooserReceiver.EXTRA_MIME_TYPE, "application/pdf")
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                101,
                receiverIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            )
            val chooser = Intent.createChooser(intent, label(context, "पीडीएफ खोलें", "Open PDF"), pendingIntent.intentSender).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, label(context, "पीडीएफ खोलने वाला ऐप नहीं मिला", "No PDF viewer app found"), Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Opens Image in the device's default or saved preferred Gallery / Photo Viewer.
     * Uses saved preference to launch instantly without repeatedly prompting the user.
     */
    fun openImage(context: Context, imageFile: File) {
        if (!imageFile.exists()) return
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imageFile)
            openSavedImage(context, uri)
        } catch (_: Exception) {
            Toast.makeText(context, label(context, "फोटो नहीं खुली", "Unable to open image"), Toast.LENGTH_SHORT).show()
        }
    }

    fun openSavedImage(context: Context, saved: Uri) {
        try {
            if (saved.scheme == "file") {
                openImage(context, File(checkNotNull(saved.path)))
                return
            }
            val uri = saved
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "image/jpeg")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            // If user already picked and saved a preferred viewer, launch directly!
            val preferredPkg = AppPreferenceManager.getPreferredImagePackage(context)
            if (preferredPkg != null) {
                intent.setPackage(preferredPkg)
                try {
                    context.startActivity(intent)
                    return
                } catch (_: android.content.ActivityNotFoundException) { intent.setPackage(null) }
            }

            // First time: prompt with chooser and automatically remember the user's choice
            val receiverIntent = Intent(context, AppChooserReceiver::class.java).apply {
                action = AppChooserReceiver.ACTION_VIEWER_CHOSEN
                putExtra(AppChooserReceiver.EXTRA_MIME_TYPE, "image/jpeg")
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                102,
                receiverIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            )
            val chooser = Intent.createChooser(intent, label(context, "फोटो खोलें", "Open Image"), pendingIntent.intentSender).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, label(context, "फोटो खोलने वाला ऐप नहीं मिला", "No photo viewer found"), Toast.LENGTH_SHORT).show()
        }
    }
}
