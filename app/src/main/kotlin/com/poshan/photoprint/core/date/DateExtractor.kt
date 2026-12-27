package com.poshan.photoprint.core.date

import androidx.core.graphics.createBitmap
import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.scale
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import android.graphics.BitmapRegionDecoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import com.poshan.photoprint.core.model.DateSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.regex.Pattern
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ExtractedDateResult(
    val dateMillis: Long?,
    val source: DateSource,
    val width: Int,
    val height: Int
)

object DateExtractor {
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    private const val TAG = "DateExtractor"

    private val EXIF_DATE_FORMAT get() = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply { isLenient = false }
    private val EXIF_GPS_DATE_FORMAT get() = SimpleDateFormat("yyyy:MM:dd", Locale.US).apply { isLenient = false }

    // Regex for file names like IMG_20261005_104200.jpg or 20261005_104200.jpg
    private val FILE_NAME_PATTERN_FULL = Pattern.compile(
        "(?<![0-9])((?:19|20|21)\\d{2})[-_.]?([01]\\d)[-_.]?([0-3]\\d)[-_ ]?([0-2]\\d)[-_.]?([0-5]\\d)[-_.]?([0-5]\\d)?(?![0-9])"
    )
    private val FILE_NAME_PATTERN_DATE_ONLY = Pattern.compile(
        "(?<![0-9])((?:19|20|21)\\d{2})[-_.]?([01]\\d)[-_.]?([0-3]\\d)(?![0-9])"
    )

    // 1. Standard dd/MM/yyyy or dd-MM-yyyy or dd.MM.yyyy (supports 4-digit or 2-digit year, optional spaces)
    private val OCR_DATE_DMY = Pattern.compile(
        "\\b([0-3]?\\d)\\s*[/.-]\\s*([0-3]?\\d)\\s*[/.-]\\s*((?:19|20|21)\\d{2}|\\d{2})\\b"
    )
    // 2. yyyy/MM/dd or yyyy-MM-dd
    private val OCR_DATE_YMD = Pattern.compile(
        "\\b((?:19|20|21)\\d{2})\\s*[/.-]\\s*([0-1]?\\d)\\s*[/.-]\\s*([0-3]?\\d)\\b"
    )
    // 3. Textual month (e.g. 16 Mar 2026 or 16 March 2026 or 16-Oct-26)
    private val OCR_DATE_TEXTUAL = Pattern.compile(
        "\\b([0-3]?\\d)[\\s,-]+(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec|January|February|March|April|May|June|July|August|September|October|November|December)[\\s,-]+((?:19|20|21)\\d{2}|\\d{2})\\b",
        Pattern.CASE_INSENSITIVE
    )
    // 4. Month first (e.g. Mar 16, 2026)
    private val OCR_DATE_MONTH_FIRST = Pattern.compile(
        "\\b(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec|January|February|March|April|May|June|July|August|September|October|November|December)[\\s,-]+([0-3]?\\d)[\\s,]+((?:19|20|21)\\d{2}|\\d{2})\\b",
        Pattern.CASE_INSENSITIVE
    )

    // Time pattern: 12-hour (10:55 AM, 10:55:23 AM) and 24-hour (14:35, 14:35:10)
    private val OCR_TIME_PATTERN = Pattern.compile(
        "(?i)\\b([01]?\\d|2[0-3]):([0-5]\\d)(?::([0-5]\\d))?\\s*(AM|PM)?\\b"
    )

    private val MONTH_MAP = mapOf(
        "jan" to 0, "january" to 0,
        "feb" to 1, "february" to 1,
        "mar" to 2, "march" to 2,
        "apr" to 3, "april" to 3,
        "may" to 4,
        "jun" to 5, "june" to 5,
        "jul" to 6, "july" to 6,
        "aug" to 7, "august" to 7,
        "sep" to 8, "september" to 8,
        "oct" to 9, "october" to 9,
        "nov" to 10, "november" to 10,
        "dec" to 11, "december" to 11
    )

    /**
     * Extracts date + time and image dimensions using Anganwadi proof hierarchy:
     *
     * Tier 1 (Supreme Ground Truth): ML Kit OCR on the photo's visible GPS Map Camera banner.
     * Tier 2: EXIF TAG_DATETIME_ORIGINAL (Physical camera shutter time from sensor).
     * Tier 3: File Name Pattern (e.g. IMG_20260316_105600.jpg, WhatsApp Image...).
     * Tier 4: EXIF GPS Datestamp + Timestamp.
     * Tier 5: Fallback EXIF TAG_DATETIME (only if not a screenshot/forwarded image).
     */
    suspend fun extract(
        context: Context,
        uri: Uri,
        fileName: String? = null
    ): ExtractedDateResult = withContext(Dispatchers.IO) {
        var detectedDate: Long? = null
        var source = DateSource.UNKNOWN
        var width = 0
        var height = 0
        val rotation = getExifOrientation(context, uri)

        // 1. Determine image dimensions with rotation
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeStream(stream, null, options)
                width = options.outWidth
                height = options.outHeight

                if (rotation == 90 || rotation == 270) {
                    val temp = width
                    width = height
                    height = temp
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decode bounds: ${e.message}")
        }

        // Read the printed stamp before metadata. Stop after the first reliable pass.
        if (width >= 32 && height >= 32) {
            for (pass in 0..3) {
                coroutineContext.ensureActive()
                try {
                    detectedDate = when (pass) {
                        0 -> readBand(context, uri, rotation, StampBand.BOTTOM)
                        1 -> runOcrOnFullPhoto(context, uri, rotation, maxOf(width, height))
                        2 -> readBand(context, uri, rotation, StampBand.TOP)
                        else -> readBand(context, uri, rotation, StampBand.MIDDLE)
                    }
                    if (detectedDate != null) {
                        source = DateSource.OCR
                        break
                    }
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { Log.w(TAG, "Stamp pass $pass unavailable", e) }
            }
        }

        // TIER 2: EXIF TAG_DATETIME_ORIGINAL (Hardware camera shutter time)
        // (Do NOT use TAG_DATETIME here because screenshots and photo editors overwrite it)
        if (detectedDate == null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    val dateOriginal = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    if (!dateOriginal.isNullOrBlank()) {
                        val parsed = EXIF_DATE_FORMAT.parse(dateOriginal)
                        if (parsed != null && Calendar.getInstance().apply { time = parsed }.get(Calendar.YEAR) in 1900..2199) {
                            detectedDate = parsed.time
                            source = DateSource.EXIF
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "EXIF TAG_DATETIME_ORIGINAL read error: ${e.message}")
            }
        }

        // TIER 3: File Name Regex (e.g. IMG_20260316_105600.jpg, WhatsApp Image 2026-03-16...)
        if (detectedDate == null && !fileName.isNullOrBlank() && !isScreenshotOrForwarded(fileName)) {
            val fileDate = parseDateFromFileName(fileName)
            if (fileDate != null) {
                detectedDate = fileDate
                source = DateSource.FILE_NAME
            }
        }

        // TIER 4: EXIF GPS datestamp + timestamp
        if (detectedDate == null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    val gpsDate = exif.getAttribute(ExifInterface.TAG_GPS_DATESTAMP)
                    val gpsTime = exif.getAttribute(ExifInterface.TAG_GPS_TIMESTAMP)
                    if (!gpsDate.isNullOrBlank()) {
                        val parsed = EXIF_GPS_DATE_FORMAT.parse(gpsDate)
                        if (parsed != null && Calendar.getInstance().apply { time = parsed }.get(Calendar.YEAR) in 1900..2199) {
                            val cal = Calendar.getInstance()
                            cal.time = parsed
                            if (!gpsTime.isNullOrBlank()) {
                                val timeParts = gpsTime.split(":")
                                if (timeParts.isNotEmpty()) cal.set(Calendar.HOUR_OF_DAY, timeParts[0].toIntOrNull() ?: 10)
                                if (timeParts.size > 1) cal.set(Calendar.MINUTE, timeParts[1].toIntOrNull() ?: 0)
                                if (timeParts.size > 2) cal.set(Calendar.SECOND, timeParts[2].toIntOrNull() ?: 0)
                            }
                            detectedDate = cal.timeInMillis
                            source = DateSource.EXIF
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "EXIF GPS read error: ${e.message}")
            }
        }

        // TIER 5: Fallback EXIF TAG_DATETIME (only if not screenshot / forwarded)
        if (detectedDate == null && !isScreenshotOrForwarded(fileName)) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    val dateStr = exif.getAttribute(ExifInterface.TAG_DATETIME)
                    if (!dateStr.isNullOrBlank()) {
                        val parsed = EXIF_DATE_FORMAT.parse(dateStr)
                        if (parsed != null && Calendar.getInstance().apply { time = parsed }.get(Calendar.YEAR) in 1900..2199) {
                            detectedDate = parsed.time
                            source = DateSource.EXIF
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "EXIF TAG_DATETIME read error: ${e.message}")
            }
        }

        ExtractedDateResult(
            dateMillis = detectedDate,
            source = source,
            width = width,
            height = height
        )
    }

    internal fun parseDateFromFileName(name: String): Long? {
        val fullMatcher = FILE_NAME_PATTERN_FULL.matcher(name)
        if (fullMatcher.find()) {
            try {
                val year = fullMatcher.group(1)?.toIntOrNull() ?: return null
                val month = (fullMatcher.group(2)?.toIntOrNull() ?: 1) - 1
                val day = fullMatcher.group(3)?.toIntOrNull() ?: 1
                val hour = fullMatcher.group(4)?.toIntOrNull() ?: 10
                val min = fullMatcher.group(5)?.toIntOrNull() ?: 0
                val sec = fullMatcher.group(6)?.toIntOrNull() ?: 0

                val cal = Calendar.getInstance()
                cal.isLenient = false
                cal.set(year, month, day, hour, min, sec)
                cal.set(Calendar.MILLISECOND, 0)
                return cal.timeInMillis
            } catch (_: Exception) { }
        }

        val dateMatcher = FILE_NAME_PATTERN_DATE_ONLY.matcher(name)
        if (dateMatcher.find()) {
            try {
                val year = dateMatcher.group(1)?.toIntOrNull() ?: return null
                val month = (dateMatcher.group(2)?.toIntOrNull() ?: 1) - 1
                val day = dateMatcher.group(3)?.toIntOrNull() ?: 1

                val cal = Calendar.getInstance()
                cal.isLenient = false
                cal.set(year, month, day, 10, 0, 0)
                cal.set(Calendar.MILLISECOND, 0)
                return cal.timeInMillis
            } catch (_: Exception) { }
        }
        return null
    }

    private suspend fun recognizeDate(bitmap: Bitmap): Long? {
        val result = suspendCancellableCoroutine<com.google.mlkit.vision.text.Text> { cont ->
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                .addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
                .addOnCanceledListener { if (cont.isActive) cont.resumeWithException(IllegalStateException("OCR task cancelled")) }
        }
        return parseDateAndTimeFromText(result.text)
    }

    // Independent of ML Kit. Bound the additional pixel buffer on large photos.
    private fun readNumericStamp(band: Bitmap): Long? {
        val ratio = minOf(1f, 1200f / band.width, 900f / band.height)
        val w = (band.width * ratio).toInt().coerceAtLeast(1)
        val h = (band.height * ratio).toInt().coerceAtLeast(1)
        val sample = band.scale(w, h)
        val pixels = IntArray(w * h)
        try {
            sample.getPixels(pixels, 0, w, 0, 0, w, h)
        } finally {
            if (sample !== band) sample.recycle()
        }
        val stamp = StampDigits.read(pixels, w, h) ?: return null
        return parseDateAndTimeFromText(stamp)
    }

    private enum class StampBand { TOP, MIDDLE, BOTTOM }

    // Decode only the stamp region so tiny lettering survives large camera images.
    @Suppress("DEPRECATION")
    private suspend fun readBand(context: Context, uri: Uri, rotation: Int, position: StampBand): Long? {
        val raw = context.contentResolver.openInputStream(uri)?.use { input ->
            val decoder = BitmapRegionDecoder.newInstance(input, false) ?: return null
            try {
                val w = decoder.width
                val h = decoder.height
                val sideways = rotation == 90 || rotation == 270
                val length = if (sideways) w else h
                val span = (length * .40f).toInt().coerceIn(32, length)
                val reversed = rotation == 180 || rotation == 270
                val start = when (position) {
                    StampBand.BOTTOM -> if (reversed) 0 else length - span
                    StampBand.TOP -> if (reversed) length - span else 0
                    StampBand.MIDDLE -> (length - span) / 2
                }
                val rect = if (sideways) Rect(start, 0, start + span, h) else Rect(0, start, w, start + span)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = 1
                    while (maxOf(rect.width(), rect.height()) / inSampleSize > 3600 ||
                        rect.width().toLong() * rect.height() / inSampleSize / inSampleSize > 4200000)
                        inSampleSize *= 2
                }
                decoder.decodeRegion(rect, opts)
            } finally { decoder.recycle() }
        } ?: return null
        val band = if (rotation == 0) raw else try {
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height,
                Matrix().apply { postRotate(rotation.toFloat()) }, true)
        } finally { raw.recycle() }
        try {
            if (band.width < 32 || band.height < 32) return null
            val detected = try {
                recognizeDate(band)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            } catch (_: LinkageError) {
                null
            }
            detected?.let { return it }
            if (position == StampBand.BOTTOM) readNumericStamp(band)?.let { return it }
            // Retry white-on-dark and dark-on-light stamps without stretching glyphs.
            for (invert in listOf(true, false)) {
                coroutineContext.ensureActive()
                val scale = minOf((2200f / band.width).coerceIn(1f, 4f), 2600f / band.width, 1500f / band.height)
                val w = (band.width * scale).toInt()
                val h = (band.height * scale).toInt()
                if (minOf(w, h) < 32) continue
                val enhanced = createBitmap(w, h)
                try {
                    val k = if (invert) -1.65f else 1.8f
                    val bias = 128f * (1f - k)
                    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                        colorFilter = ColorMatrixColorFilter(floatArrayOf(
                            .3f*k, .59f*k, .11f*k, 0f, bias,
                            .3f*k, .59f*k, .11f*k, 0f, bias,
                            .3f*k, .59f*k, .11f*k, 0f, bias,
                            0f, 0f, 0f, 1f, 0f
                        ))
                    }
                    Canvas(enhanced).drawBitmap(band, null, Rect(0, 0, w, h), paint)
                    recognizeDate(enhanced)?.let { return it }
                } finally { enhanced.recycle() }
            }
            return null
        } finally { band.recycle() }
    }

    private suspend fun runOcrOnFullPhoto(
        context: Context,
        uri: Uri,
        rotation: Int, longest: Int
    ): Long? {
        return try {
            val options = BitmapFactory.Options().apply {
                inSampleSize = 1
                while (longest / inSampleSize > 2048) inSampleSize *= 2
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            } ?: return null

            val orientedBitmap = if (rotation != 0) {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                val rotated = Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                if (rotated != rawBitmap) rawBitmap.recycle()
                rotated
            } else {
                rawBitmap
            }

            try {
                recognizeDate(orientedBitmap)
            } finally {
                orientedBitmap.recycle()
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            Log.e(TAG, "runOcrOnFullPhoto failed: ${e.message}")
            null
        }
    }

    private val weekdays = Regex("""(?i)\b(mon(day)?|tue(sday)?|wed(nesday)?|thu(rsday)?|fri(day)?|sat(urday)?|sun(day)?)\b|वार|शनिवार""")
    private val stampWords = Regex("""(?i)\b(gmt|utc|captured|timestamp|gps|date)\b|तारीख""")
    private val hindiMonths = listOf("जनवरी", "फरवरी", "मार्च", "अप्रैल", "मई", "जून",
        "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर")
    private val shortMonths = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private val datePatterns = listOf(OCR_DATE_DMY, OCR_DATE_YMD, OCR_DATE_TEXTUAL, OCR_DATE_MONTH_FIRST)
    private val spacedYear = Regex("""(?<=\d[/.-])([12])\s*([90])\s*(\d)\s*(\d)(?![\d:])""")
    private val numericStamp = Regex("""(?<!\w)([0-9OoIl|]{1,4})\s*([/.-])\s*([0-9OoIl|]{1,2})\s*[/.-]\s*([0-9OoIl|]{1,4})(?!\w)""")

    fun parseDateAndTimeFromText(text: String): Long? {
        if (text.isBlank()) return null
        var normalized = normalizeHindiDigits(text)
            .replace(Regex("[／⁄∕\\\\]"), "/").replace(Regex("[–—‑−]"), "-")
            .replace('：', ':').replace('\u00a0', ' ')
            .replace(Regex("""(?<=\d{4})(?=\d{1,2}:\d{2})"""), " ")
            .replace(Regex("""(?i)(?<=\d)(?=am\b|pm\b)"""), " ")
            .replace(Regex("""(?i)(?<=\d)(?=gmt|utc)"""), " ")
            .replace(Regex("""(?<=\d)\s*:\s*(?=\d)"""), ":")
            .replace(Regex("""(?i)(?<=\d)(st|nd|rd|th)\b"""), "")
            .replace(Regex("""(?i)\bsept\.?(?=\s)"""), "Sep")
            .replace(Regex("""(?i)\b([a-z]{3})\.(?=\s+\d)"""), "$1")
            .replace(Regex("""(?<=\d)\s*([/.-])\s*(?=\d)"""), "$1")
            .replace(spacedYear, "$1$2$3$4")
            .replace(Regex("""(?<!\d)(\d{1,2})\s+(\d{1,2})\s+((?:19|20|21)\d\d)(?!\d)"""), "$1/$2/$3")
        normalized = numericStamp.replace(normalized) { match ->
            if (match.value.count { it.isDigit() } < 4) match.value
            else match.value.replace(Regex("[Oo]"), "0").replace(Regex("[Il|]"), "1")
        }
        hindiMonths.forEachIndexed { i, name ->
            normalized = normalized.replace(name, shortMonths[i])
        }
        val lines = normalized.lines().map { it.trim() }
        val scores = mutableMapOf<Long, Int>()
        for ((index, line) in lines.withIndex()) {
            val next = lines.getOrNull(index + 1).orEmpty()
            val adjacentTime = if (OCR_TIME_PATTERN.matcher(next).lookingAt()) next else ""
            val stamp = "$line $adjacentTime"
            val clock = OCR_TIME_PATTERN.matcher(stamp.replace(Regex("""[+-]\d\d:\d\d"""), ""))
            val time = if (clock.find()) clock.group() else ""
            for (pattern in datePatterns) {
                val matcher = pattern.matcher(line)
                while (matcher.find()) {
                    val token = matcher.group()
                    val millis = extractFromSingleLine("$token $time") ?: continue
                    var score = if (time.isNotEmpty()) 5 else 0
                    if (weekdays.containsMatchIn(line)) score += 3
                    if (stampWords.containsMatchIn(stamp)) score += 2
                    if (Regex("""\d{4}""").containsMatchIn(token)) score++
                    scores[millis] = maxOf(scores[millis] ?: 0, score)
                }
            }
        }
        val best = scores.values.maxOrNull() ?: return null
        return scores.filterValues { it == best }.keys.singleOrNull()
    }

    private fun extractFromSingleLine(line: String): Long? {
        var day: Int? = null
        var month: Int? = null
        var year: Int? = null

        // 1. Try DD/MM/YYYY or DD-MM-YYYY
        val dmyMatcher = OCR_DATE_DMY.matcher(line)
        if (dmyMatcher.find()) {
            val first = dmyMatcher.group(1)?.toIntOrNull() ?: return null
            val second = dmyMatcher.group(2)?.toIntOrNull() ?: return null
            val monthFirst = second > 12 && first in 1..12
            day = if (monthFirst) second else first
            month = (if (monthFirst) first else second) - 1
            year = dmyMatcher.group(3)?.toIntOrNull()
        }

        // 2. Try YYYY/MM/DD
        if (year == null) {
            val ymdMatcher = OCR_DATE_YMD.matcher(line)
            if (ymdMatcher.find()) {
                year = ymdMatcher.group(1)?.toIntOrNull()
                month = (ymdMatcher.group(2)?.toIntOrNull() ?: 1) - 1
                day = ymdMatcher.group(3)?.toIntOrNull()
            }
        }

        // 3. Try textual month (e.g. 16 Mar 2026 or 16-March-2026)
        if (year == null) {
            val textMatcher = OCR_DATE_TEXTUAL.matcher(line)
            if (textMatcher.find()) {
                day = textMatcher.group(1)?.toIntOrNull()
                val monthStr = textMatcher.group(2)?.lowercase(Locale.US) ?: ""
                month = MONTH_MAP[monthStr] ?: 0
                year = textMatcher.group(3)?.toIntOrNull()
            }
        }

        // 4. Try month first (e.g. Mar 16, 2026)
        if (year == null) {
            val monthFirstMatcher = OCR_DATE_MONTH_FIRST.matcher(line)
            if (monthFirstMatcher.find()) {
                val monthStr = monthFirstMatcher.group(1)?.lowercase(Locale.US) ?: ""
                month = MONTH_MAP[monthStr] ?: 0
                day = monthFirstMatcher.group(2)?.toIntOrNull()
                year = monthFirstMatcher.group(3)?.toIntOrNull()
            }
        }

        if (year != null && year < 100) year += 2000
        if (day == null || month == null || year == null) return null
        if (day !in 1..31 || month !in 0..11) return null

        // Look for exact time in the same line
        var hour = 10
        var minute = 0
        var second = 0

        val timeMatcher = OCR_TIME_PATTERN.matcher(line)
        if (timeMatcher.find()) {
            var parsedHour = timeMatcher.group(1)?.toIntOrNull() ?: 10
            val parsedMinute = timeMatcher.group(2)?.toIntOrNull() ?: 0
            val parsedSecond = timeMatcher.group(3)?.toIntOrNull() ?: 0
            val ampm = timeMatcher.group(4)?.uppercase(Locale.US)

            if (ampm == "PM" && parsedHour < 12) parsedHour += 12
            if (ampm == "AM" && parsedHour == 12) parsedHour = 0

            hour = parsedHour.coerceIn(0, 23)
            minute = parsedMinute.coerceIn(0, 59)
            second = parsedSecond.coerceIn(0, 59)
        }

        val cal = Calendar.getInstance()
        cal.isLenient = false
        cal.set(year, month, day, hour, minute, second)
        cal.set(Calendar.MILLISECOND, 0)
        return runCatching { cal.timeInMillis }.getOrNull()
    }

    /**
     * Converts Devanagari numerals (०, १, २, ३, ४, ५, ६, ७, ८, ९) to ASCII (0-9).
     */
    fun normalizeHindiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch.isDigit()) {
                sb.append(ch.digitToInt())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun isScreenshotOrForwarded(name: String?): Boolean {
        if (name == null) return false
        val lower = name.lowercase(Locale.US)
        return lower.contains("screenshot") || lower.contains("screen_") ||
               lower.contains("-wa") || lower.contains("whatsapp") ||
               lower.contains("telegram") || lower.contains("received")
    }

    fun getExifOrientation(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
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
}
