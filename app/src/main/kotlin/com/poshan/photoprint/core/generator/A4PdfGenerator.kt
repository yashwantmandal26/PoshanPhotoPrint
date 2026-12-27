package com.poshan.photoprint.core.generator

import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import android.content.Context
import com.poshan.photoprint.core.model.ReportOptions
import kotlinx.coroutines.ensureActive
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import com.poshan.photoprint.core.layout.A4LayoutCalculator
import com.poshan.photoprint.core.layout.CellRects
import com.poshan.photoprint.core.layout.LayoutPreset
import com.poshan.photoprint.core.model.PhotoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

data class CompressedJpegImage(
    val width: Int,
    val height: Int,
    val jpegBytes: ByteArray
)

enum class ExportQuality(val labelEn: String, val labelHi: String, val multiplier: Float,
                         val jpegQuality: Int, val targetBytes: Int) {
    COMPRESSED("Compressed (up to 2 MB)", "कंप्रेस्ड (2 MB तक)", 300f / 72f, 97, 2_000_000),
    ORIGINAL("Original quality (no size limit)", "मूल गुणवत्ता (आकार सीमा नहीं)", 300f / 72f, 100, 0);

    companion object {
        // Accept reports saved by older versions without reusing their old PDF cache.
        fun fromSaved(name: String?): ExportQuality? = when (name) {
            "KB200", "KB500", "LOW", "BALANCED", "WHATSAPP", "MB1" -> COMPRESSED
            "HQ_PRINT" -> ORIGINAL
            else -> entries.find { it.name == name }
        }
    }
}

object A4PdfGenerator {

    // Standard ISO A4 dimensions in PDF points (72 points per inch)
    const val A4_WIDTH_POINTS = 595.28f
    const val A4_HEIGHT_POINTS = 841.89f

    private suspend fun renderPage(context: Context, photos: List<PhotoItem>, i: Int,
        pageCount: Int, options: ReportOptions, preset: LayoutPreset, width: Int, ratio: Float): Bitmap {
        val height = (width * ratio).roundToInt()
        val page = createBitmap(width, height)
        try {
            val canvas = Canvas(page)
            canvas.drawColor(Color.WHITE)
            val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val unit = width / 595f
            val header = options.lines.size * 21f * unit
            ink.textAlign = Paint.Align.CENTER
            options.lines.forEachIndexed { line, value ->
                ink.textSize = (if (line == 0) 16f else 13f) * unit
                ink.textScaleX = 1f
                ink.textScaleX = minOf(1f, width * .91f / ink.measureText(value).coerceAtLeast(1f))
                canvas.drawText(value, width / 2f, (28 + 21 * line) * unit, ink)
            }
            ink.textScaleX = 1f
            ink.textSize = 11 * unit
            if (pageCount > 1) canvas.drawText("${i+1} / ${pageCount}", width / 2f, height - 8 * unit, ink)
            val plan = A4LayoutCalculator.computeLayout(photos.map { it.aspectRatio },
                width, (height - header).roundToInt(), 20 * unit, 9 * unit, preset)
            canvas.translate(0f, header)
            photos.forEachIndexed { j, item ->
                kotlin.coroutines.coroutineContext.ensureActive()
                val rect = plan.cells[j].contentBounds.toAndroidRectF()
                val image = requireNotNull(loadOptimizedBitmap(context, item,
                    rect.width().roundToInt(), rect.height().roundToInt()))
                try { canvas.drawBitmap(image, null, rect, ink) } finally { image.recycle() }
            }
            return page
        } catch (error: Throwable) {
            page.recycle()
            throw error
        }
    }

    internal fun pageName(batch: String, index: Int) =
        "Poshan_Report_${batch}_${(index + 1).toString().padStart(3, '0')}.jpg"

    // Render directly from sources so the PDF size budget never affects Gallery images.
    suspend fun exportImages(context: Context, photos: List<PhotoItem>, options: ReportOptions,
        preset: LayoutPreset, quality: ExportQuality, publish: (File, Int) -> Unit) = withContext(Dispatchers.IO) {
        val pages = photos.chunked(options.perPage)
        val batch = System.currentTimeMillis().toString()
        pages.forEachIndexed { index, items ->
            ensureActive()
            val file = File(context.cacheDir, pageName(batch, index))
            try {
                val page = renderPage(context, items, index, pages.size, options, preset,
                    (A4_WIDTH_POINTS * quality.multiplier).roundToInt(), A4_HEIGHT_POINTS / A4_WIDTH_POINTS)
                try {
                    file.writeBytes(encode(page, quality, quality.targetBytes).jpegBytes)
                } finally { page.recycle() }
                ensureActive()
                publish(file, index + 1)
            } finally { file.delete() }
        }
    }

    internal fun pageBudget(count: Int): Int =
        ((ExportQuality.COMPRESSED.targetBytes - 2048) / count - 1024).coerceAtLeast(0)

    private suspend fun encode(page: Bitmap, quality: ExportQuality, budget: Int): CompressedJpegImage {
        val bytes = ByteArrayOutputStream()
        var scaled = page
        try {
            while (true) {
                var low = 72
                var high = quality.jpegQuality
                var q = high
                var best: ByteArray? = null
                while (low <= high) {
                    kotlin.coroutines.coroutineContext.ensureActive()
                    bytes.reset()
                    check(scaled.compress(Bitmap.CompressFormat.JPEG, q, bytes))
                    if (quality == ExportQuality.ORIGINAL || bytes.size() <= budget) {
                        best = bytes.toByteArray()
                        low = q + 1
                    } else {
                        high = q - 1
                    }
                    q = (low + high) / 2
                }
                if (best != null) return CompressedJpegImage(scaled.width, scaled.height, best)
                // Downsample only after exhausting print-friendly JPEG qualities.
                if (scaled.width <= 720) throw PrintBudgetExceeded()
                val ratio = kotlin.math.sqrt(budget.toDouble() / bytes.size()).coerceIn(.45, .94)
                val width = (scaled.width * ratio).roundToInt().coerceAtLeast(720)
                if (scaled !== page) scaled.recycle()
                scaled = page.scale(width,
                    (width * page.height.toFloat() / page.width).roundToInt(), true)
            }
        } finally {
            if (scaled !== page) scaled.recycle()
        }
    }

    class PrintBudgetExceeded : Exception()

    // Each JPEG is released before decoding the next sheet. Android Canvas shapes Hindi glyphs.
    suspend fun generatePdf(
        context: Context, photos: List<PhotoItem>, outputFile: File,
        quality: ExportQuality = ExportQuality.COMPRESSED,
        preset: LayoutPreset = LayoutPreset.JUSTIFIED,
        pageWidthPt: Float = A4_WIDTH_POINTS, pageHeightPt: Float = A4_HEIGHT_POINTS,
        options: ReportOptions = ReportOptions(), cover: File? = null,
        onProgress: ((Int, Int) -> Unit)? = null
    ): File = withContext(Dispatchers.IO) {
        require(photos.isNotEmpty())
        outputFile.parentFile?.mkdirs()
        val pages = photos.chunked(options.perPage)
        // Reserve PDF objects, xref and trailer overhead for the entire document.
        var available = pageBudget(pages.size) * pages.size
        FileOutputStream(outputFile).buffered().use { stream ->
            writePages(pageWidthPt, pageHeightPt, pages.size, stream) { i ->
                ensureActive()
                val page = renderPage(context, pages[i], i, pages.size, options, preset,
                    (pageWidthPt * quality.multiplier).roundToInt(), pageHeightPt / pageWidthPt)
                try {
                    val image = encode(page, quality, available / (pages.size - i))
                    available -= image.jpegBytes.size
                    if (i == 0) cover?.writeBytes(image.jpegBytes)
                    onProgress?.invoke(i+1, pages.size)
                    image
                } finally { page.recycle() }
            }
        }
        if (quality == ExportQuality.COMPRESSED && outputFile.length() > quality.targetBytes)
            throw PrintBudgetExceeded()
        outputFile
    }

    internal inline fun writePages(w: Float, h: Float, count: Int, stream: OutputStream,
                                  imageAt: (Int) -> CompressedJpegImage) {
        val out = CountingOutputStream(stream)
        val offsets = LongArray(3 + count * 3)
        val write: (String) -> Unit = { out.write(it.toByteArray(Charsets.US_ASCII)) }
        val start: (Int) -> Unit = { offsets[it] = out.bytesWritten; write("$it 0 obj\n") }
        write("%PDF-1.4\n")
        start(1)
        write("<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
        start(2)
        val kids = (0 until count).joinToString(" ") { "${3 + 3 * it} 0 R" }
        write("<< /Type /Pages /Count $count /Kids [$kids] >>\nendobj\n")
        for (i in 0 until count) {
            val id = 3 + 3 * i
            val img = imageAt(i)
            start(id)
            write("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $w $h] /Resources << /XObject << /Im1 ${id+1} 0 R >> >> /Contents ${id+2} 0 R >>\nendobj\n")
            start(id+1)
            write("<< /Type /XObject /Subtype /Image /Width ${img.width} /Height ${img.height} /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${img.jpegBytes.size} >>\nstream\n")
            out.write(img.jpegBytes)
            write("\nendstream\nendobj\n")
            start(id+2)
            val draw = "q $w 0 0 $h 0 0 cm /Im1 Do Q\n"
            write("<< /Length ${draw.length} >>\nstream\n${draw}endstream\nendobj\n")
        }
        val xref = out.bytesWritten
        write("xref\n0 ${offsets.size}\n0000000000 65535 f \n")
        for (id in 1 until offsets.size) write(String.format(Locale.US, "%010d 00000 n \n", offsets[id]))
        write("trailer\n<< /Size ${offsets.size} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        out.flush()
    }

    /**
     * Direct PDF Writer writing standard ISO 32000-1 compliant PDF stream with /DCTDecode images.
     */
    fun writePdfStream(
        pageWidthPt: Float,
        pageHeightPt: Float,
        images: List<CompressedJpegImage>,
        cells: List<CellRects>,
        outputStream: OutputStream
    ) {
        val countingOut = CountingOutputStream(outputStream)
        val imageCount = images.size

        // Object IDs:
        // 1: Catalog
        // 2: Pages
        // 3: Page
        // 4 .. (3 + imageCount): Images
        // (4 + imageCount): Content stream
        val totalObjs = 4 + imageCount
        val contentObjId = totalObjs
        val offsets = LongArray(totalObjs + 1)

        // 1. PDF Header
        countingOut.write("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n".toByteArray(Charsets.ISO_8859_1))

        // 2. Object 1: Catalog
        offsets[1] = countingOut.bytesWritten
        countingOut.write("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n".toByteArray(Charsets.US_ASCII))

        // 3. Object 2: Pages
        offsets[2] = countingOut.bytesWritten
        countingOut.write("2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n".toByteArray(Charsets.US_ASCII))

        // 4. Object 3: Page
        offsets[3] = countingOut.bytesWritten
        val pageObjHeader = buildString {
            append("3 0 obj\n<<\n")
            append("  /Type /Page\n")
            append("  /Parent 2 0 R\n")
            append(String.format(Locale.US, "  /MediaBox [0 0 %.2f %.2f]\n", pageWidthPt, pageHeightPt))
            append("  /Resources <<\n")
            append("    /ProcSet [/PDF /ImageC]\n")
            append("    /XObject <<\n")
            for (i in 0 until imageCount) {
                append("      /Im${i + 1} ${4 + i} 0 R\n")
            }
            append("    >>\n")
            append("  >>\n")
            append("  /Contents $contentObjId 0 R\n")
            append(">>\nendobj\n")
        }
        countingOut.write(pageObjHeader.toByteArray(Charsets.US_ASCII))

        // 5. Image Objects (4 .. 3 + imageCount)
        for (i in 0 until imageCount) {
            val objId = 4 + i
            val img = images[i]
            offsets[objId] = countingOut.bytesWritten
            val imgHeader = buildString {
                append("$objId 0 obj\n<<\n")
                append("  /Type /XObject\n")
                append("  /Subtype /Image\n")
                append("  /Width ${img.width}\n")
                append("  /Height ${img.height}\n")
                append("  /ColorSpace /DeviceRGB\n")
                append("  /BitsPerComponent 8\n")
                append("  /Filter /DCTDecode\n")
                append("  /Length ${img.jpegBytes.size}\n")
                append(">>\nstream\r\n")
            }
            countingOut.write(imgHeader.toByteArray(Charsets.US_ASCII))
            countingOut.write(img.jpegBytes)
            countingOut.write("\r\nendstream\nendobj\n".toByteArray(Charsets.US_ASCII))
        }

        // 6. Object (4 + imageCount): Page Content Stream
        offsets[contentObjId] = countingOut.bytesWritten
        val contentBuilder = StringBuilder()
        // Fill clean white background
        contentBuilder.append(String.format(Locale.US, "q 1 1 1 rg 0 0 %.2f %.2f re f Q\n", pageWidthPt, pageHeightPt))

        for (i in 0 until minOf(imageCount, cells.size)) {
            val rect = cells[i].contentBounds
            val x = rect.left
            val y = pageHeightPt - rect.bottom
            val w = rect.width
            val h = rect.height

            // Draw Image
            contentBuilder.append(String.format(Locale.US, "q %.2f 0 0 %.2f %.2f %.2f cm /Im%d Do Q\n", w, h, x, y, i + 1))
            // Subtle 0.5pt border around photo
            contentBuilder.append(String.format(Locale.US, "q 0.85 0.85 0.85 RG 0.5 w %.2f %.2f %.2f %.2f re S Q\n", x, y, w, h))
        }

        val contentBytes = contentBuilder.toString().toByteArray(Charsets.US_ASCII)
        val contentHeader = "$contentObjId 0 obj\n<< /Length ${contentBytes.size} >>\nstream\r\n"
        countingOut.write(contentHeader.toByteArray(Charsets.US_ASCII))
        countingOut.write(contentBytes)
        countingOut.write("\r\nendstream\nendobj\n".toByteArray(Charsets.US_ASCII))

        // 7. XRef Table
        val startXref = countingOut.bytesWritten
        countingOut.write("xref\n0 ${totalObjs + 1}\n".toByteArray(Charsets.US_ASCII))
        countingOut.write("0000000000 65535 f \r\n".toByteArray(Charsets.US_ASCII))
        for (i in 1..totalObjs) {
            val entry = String.format(Locale.US, "%010d 00000 n \r\n", offsets[i])
            countingOut.write(entry.toByteArray(Charsets.US_ASCII))
        }

        // 8. Trailer & EOF
        val trailer = buildString {
            append("trailer\n<<\n")
            append("  /Size ${totalObjs + 1}\n")
            append("  /Root 1 0 R\n")
            append(">>\n")
            append("startxref\n")
            append("$startXref\n")
            append("%%EOF\r\n")
        }
        countingOut.write(trailer.toByteArray(Charsets.US_ASCII))
        countingOut.flush()
    }

    private fun loadOptimizedBitmap(
        context: Context,
        photo: PhotoItem,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? {
        return try {
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(photo.uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }

            val rawWidth = boundsOptions.outWidth
            val rawHeight = boundsOptions.outHeight
            if (rawWidth <= 0 || rawHeight <= 0) return null

            var inSampleSize = 1
            val maxTarget = max(targetWidth, targetHeight).coerceAtLeast(1)
            val maxRaw = max(rawWidth, rawHeight)
            while ((maxRaw / (inSampleSize * 2)) >= maxTarget) {
                inSampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val decodedBitmap = context.contentResolver.openInputStream(photo.uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return null

            val rotationAngle = getOrientationAngle(context, photo)
            if (rotationAngle != 0) {
                val matrix = Matrix().apply { postRotate(rotationAngle.toFloat()) }
                val rotated = Bitmap.createBitmap(
                    decodedBitmap,
                    0,
                    0,
                    decodedBitmap.width,
                    decodedBitmap.height,
                    matrix,
                    true
                )
                if (rotated != decodedBitmap) {
                    decodedBitmap.recycle()
                }
                rotated
            } else {
                decodedBitmap
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getOrientationAngle(context: Context, photo: PhotoItem): Int {
        return try {
            context.contentResolver.openInputStream(photo.uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (_: Exception) {
            0
        }
    }

    internal class CountingOutputStream(private val out: OutputStream) : OutputStream() {
        var bytesWritten: Long = 0L
            private set

        override fun write(b: Int) {
            out.write(b)
            bytesWritten++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            bytesWritten += len
        }

        override fun flush() {
            out.flush()
        }

        override fun close() {
            out.close()
        }
    }
}
