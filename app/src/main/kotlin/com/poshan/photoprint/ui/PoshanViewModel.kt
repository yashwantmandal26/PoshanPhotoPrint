package com.poshan.photoprint.ui

import androidx.core.net.toUri
import androidx.core.graphics.createBitmap
import androidx.core.content.edit
import android.content.Context
import com.poshan.photoprint.core.model.ReportOptions
import com.poshan.photoprint.core.model.PhotoSortOrder
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import java.security.DigestInputStream
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.poshan.photoprint.core.date.DateExtractor
import com.poshan.photoprint.core.generator.A4PdfGenerator
import com.poshan.photoprint.core.generator.ExportQuality
import com.poshan.photoprint.core.layout.A4LayoutCalculator
import com.poshan.photoprint.core.layout.A4PagePlan
import com.poshan.photoprint.core.layout.LayoutPreset
import com.poshan.photoprint.core.model.DateSource
import com.poshan.photoprint.core.model.PhotoItem
import com.poshan.photoprint.core.model.ReportRecord
import com.poshan.photoprint.core.sorter.ChronologicalSorter
import com.poshan.photoprint.core.storage.ReportDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class PoshanUiState(
    val photos: List<PhotoItem> = emptyList(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val draft: ReportRecord? = null,
    val isLoading: Boolean = false,
    val loadingMessage: String = "",
    val a4Plan: A4PagePlan? = null,
    val generatedPdfFile: File? = null,
    val generatedImageFile: File? = null,
    val isExporting: Boolean = false,
    val editingPhoto: PhotoItem? = null,
    val replacingIndex: Int? = null,
    val snackbarMessage: String? = null,
    val savedReports: List<ReportRecord> = emptyList(),
    val options: ReportOptions = ReportOptions(),
    val progress: String = "",
    val languageChosen: Boolean = false,
    val isHindi: Boolean = true,
    val isDarkTheme: Boolean = false, // White theme mode by default
    val exportQuality: ExportQuality = ExportQuality.COMPRESSED,
    val layoutPreset: LayoutPreset = LayoutPreset.JUSTIFIED,
    val croppingPhoto: PhotoItem? = null
)

class PoshanViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(PoshanUiState())
    val uiState: StateFlow<PoshanUiState> = _uiState.asStateFlow()

    fun initLanguage(context: Context) {
        val prefs = context.getSharedPreferences("poshan_prefs", Context.MODE_PRIVATE)
        val savedIsHindi = prefs.getBoolean("is_hindi", true)
        val savedIsDark = prefs.getBoolean("is_dark_theme", false) // White theme default
        _uiState.update { it.copy(languageChosen = prefs.contains("is_hindi"), isHindi = savedIsHindi, isDarkTheme = savedIsDark) }
    }

    fun toggleLanguage(context: Context, next: Boolean = !_uiState.value.isHindi) {
        val prefs = context.getSharedPreferences("poshan_prefs", Context.MODE_PRIVATE)
        prefs.edit { putBoolean("is_hindi", next) }
        _uiState.update { it.copy(isHindi = next, languageChosen = true) }
    }

    fun toggleTheme(context: Context) {
        val next = !_uiState.value.isDarkTheme
        val prefs = context.getSharedPreferences("poshan_prefs", Context.MODE_PRIVATE)
        prefs.edit { putBoolean("is_dark_theme", next) }
        _uiState.update { it.copy(isDarkTheme = next) }
    }

    fun configure(context: Context, options: ReportOptions, quality: ExportQuality, preset: LayoutPreset) {
        if (_uiState.value.isLoading) return
        if (_uiState.value.options == options && _uiState.value.exportQuality == quality && _uiState.value.layoutPreset == preset) return
        _uiState.update {
            val photos = if (it.options.sortOrder != options.sortOrder)
                ChronologicalSorter.sort(it.photos, options.sortOrder) else it.photos
            it.copy(options = options, exportQuality = quality, photos = photos, layoutPreset = preset,
                a4Plan = A4LayoutCalculator.computeLayout(photos.map { p -> p.aspectRatio }, preset = preset))
        }
        generateA4Files(context)
    }

    private data class Edit(val photos: List<PhotoItem>, val preset: LayoutPreset, val quality: ExportQuality, val options: ReportOptions)
    private val undo = ArrayDeque<Edit>()
    private val redo = ArrayDeque<Edit>()
    private var previous: Edit? = null
    private var session = UUID.randomUUID().toString()
    // File references only. Keep recently rendered layouts for instant switching.
    private val rendered = LinkedHashMap<Edit, ReportRecord>(6, .75f, true)
    private var render: Job? = null
    private val renderLock = Mutex()
    private val draftLock = Mutex()
    @Volatile private var revision = 0L

    private fun newSession() {
        session = UUID.randomUUID().toString()
        undo.clear()
        rendered.clear()
        redo.clear()
        previous = null
    }

    fun history(context: Context, forward: Boolean) {
        if (_uiState.value.isLoading) return
        val from = if (forward) redo else undo
        val to = if (forward) undo else redo
        val current = previous ?: return
        val next = from.removeLastOrNull() ?: return
        to.addLast(current)
        previous = next
        _uiState.update { it.copy(photos = next.photos, layoutPreset = next.preset,
            exportQuality = next.quality, options = next.options, a4Plan = A4LayoutCalculator.computeLayout(
                next.photos.map { p -> p.aspectRatio }, preset = next.preset)) }
        generateA4Files(context)
    }

    fun loadSelectedPhotos(context: Context, uris: List<Uri>) = importPhotos(context, uris, fresh = true)
    fun addPhotosToCurrentReport(context: Context, newUris: List<Uri>) = importPhotos(context, newUris)
    fun replaceSinglePhoto(context: Context, index: Int, newUri: Uri) {
        if (index in _uiState.value.photos.indices) importPhotos(context, listOf(newUri), replace = index)
    }

    private val fingerprints = mutableMapOf<String, String>()

    private fun fingerprint(context: Context, uri: Uri): String {
        fingerprints[uri.toString()]?.let { return it }
        val hash = MessageDigest.getInstance("SHA-256")
        DigestInputStream(requireNotNull(context.contentResolver.openInputStream(uri)), hash).use {
            val buffer = ByteArray(65536)
            while (it.read(buffer) != -1) { /* DigestInputStream updates the hash. */ }
        }
        return android.util.Base64.encodeToString(hash.digest(), android.util.Base64.NO_WRAP).also { fingerprints[uri.toString()] = it }
    }

    private fun importPhotos(context: Context, uris: List<Uri>, fresh: Boolean = false, replace: Int? = null) {
        val state = _uiState.value
        if (uris.isEmpty() || state.isLoading) return
        val app = context.applicationContext
        val hi = state.isHindi
        _uiState.update { it.copy(isLoading = true, loadingMessage = if (hi) "फोटो पढ़ रहे हैं…" else "Reading photos…") }
        viewModelScope.launch {
            val items = if (fresh) mutableListOf() else state.photos.toMutableList()
            var duplicates = 0
            var failed = 0
            withContext(Dispatchers.IO) {
                val seen = items.mapNotNull { runCatching { fingerprint(app, it.uri) }.getOrNull() }.toMutableSet()
                uris.forEachIndexed { i, uri ->
                    ensureActive()
                    _uiState.update { it.copy(loadingMessage = if (hi) "फोटो ${i+1} / ${uris.size}" else "Processing ${i+1} of ${uris.size}") }
                    try {
                        val id = UUID.randomUUID().toString()
                        val name = getFileName(app, uri)
                        val (local, key) = persistPhotoLocally(app, uri, id)
                        if (key in seen) {
                            duplicates++
                            return@forEachIndexed
                        }
                        val result = DateExtractor.extract(app, local, name)
                        require(result.width > 0 && result.height > 0)
                        seen.add(key)
                        val photo = PhotoItem(id = id, uri = local, dateMillis = result.dateMillis,
                            dateSource = result.source, width = result.width, height = result.height,
                            orderIndex = replace ?: items.size)
                        if (replace == null) items.add(photo) else items[replace] = photo
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { failed++ }
                }
            }
            val message = if (duplicates + failed == 0) null else if (hi)
                "डुप्लिकेट: $duplicates • पढ़ नहीं पाए: $failed" else "Duplicates skipped: $duplicates • Unreadable: $failed"
            if (duplicates + failed == uris.size) {
                _uiState.update { it.copy(isLoading = false, snackbarMessage = message) }
                return@launch
            }
            if (fresh) newSession()
            val options = if (fresh) ReportOptions() else state.options
            val photos = ChronologicalSorter.sort(items, options.sortOrder)
            val preset = if (fresh) LayoutPreset.JUSTIFIED else state.layoutPreset
            _uiState.update { it.copy(photos = photos, layoutPreset = preset, options = options, exportQuality = if (fresh) ExportQuality.COMPRESSED else it.exportQuality, isLoading = false, replacingIndex = null,
                snackbarMessage = message, a4Plan = A4LayoutCalculator.computeLayout(
                    photos.map { p -> p.aspectRatio }, preset = preset)) }
            generateA4Files(app)
        }
    }

    fun reorderPhoto(fromIndex: Int, toIndex: Int) {
        val current = _uiState.value.photos
        val reordered = ChronologicalSorter.reorder(current, fromIndex, toIndex)
        val plan = A4LayoutCalculator.computeLayout(reordered.map { it.aspectRatio }, preset = _uiState.value.layoutPreset)

        _uiState.update {
            it.copy(photos = reordered, a4Plan = plan, options = it.options.copy(sortOrder = PhotoSortOrder.NONE))
        }
    }

    fun swapPhotos(indexA: Int, indexB: Int, context: Context) {
        val current = _uiState.value.photos.toMutableList()
        if (indexA in current.indices && indexB in current.indices && indexA != indexB) {
            val temp = current[indexA]
            current[indexA] = current[indexB].copy(orderIndex = indexA)
            current[indexB] = temp.copy(orderIndex = indexB)

            val plan = A4LayoutCalculator.computeLayout(current.map { it.aspectRatio }, preset = _uiState.value.layoutPreset)
            val isHindi = _uiState.value.isHindi
            _uiState.update {
                it.copy(
                    photos = current,
                    options = it.options.copy(sortOrder = PhotoSortOrder.NONE),
                    a4Plan = plan,
                    snackbarMessage = PoshanStrings.swapNotification(isHindi, indexA + 1, indexB + 1)
                )
            }
            generateA4Files(context)
        }
    }

    fun resetToDefaultSort(context: Context) {
        val current = _uiState.value.photos
        val sorted = ChronologicalSorter.sortByAscendingDate(current)
        val plan = A4LayoutCalculator.computeLayout(sorted.map { it.aspectRatio }, preset = _uiState.value.layoutPreset)
        val isHindi = _uiState.value.isHindi
        _uiState.update {
            it.copy(
                photos = sorted,
                options = it.options.copy(sortOrder = PhotoSortOrder.ASCENDING),
                a4Plan = plan,
                snackbarMessage = PoshanStrings.resetNotification(isHindi)
            )
        }
        generateA4Files(context)
    }

    fun movePhotoUp(index: Int) {
        if (index > 0) {
            reorderPhoto(index, index - 1)
        }
    }

    fun movePhotoDown(index: Int) {
        if (index < _uiState.value.photos.size - 1) {
            reorderPhoto(index, index + 1)
        }
    }

    fun startEditingDate(photo: PhotoItem) {
        _uiState.update { it.copy(editingPhoto = photo) }
    }

    fun cancelEditingDate() {
        _uiState.update { it.copy(editingPhoto = null) }
    }

    fun applyDateChange(photoId: String, newDateMillis: Long) {
        val updated = _uiState.value.photos.map { item ->
            if (item.id == photoId) {
                item.copy(
                    dateMillis = newDateMillis,
                    dateDisplay = PhotoItem.formatDateDisplay(newDateMillis),
                    dateSource = DateSource.MANUAL
                )
            } else {
                item
            }
        }

        _uiState.update {
            val sorted = ChronologicalSorter.sort(updated, it.options.sortOrder)
            it.copy(
                photos = sorted,
                a4Plan = A4LayoutCalculator.computeLayout(sorted.map { p -> p.aspectRatio }, preset = it.layoutPreset),
                editingPhoto = null,
                snackbarMessage = if (it.isHindi) "तारीख सहेजी गई" else "Date saved"
            )
        }
    }

    fun setExportQuality(quality: ExportQuality, context: Context) {
        if (_uiState.value.exportQuality != quality) {
            _uiState.update { it.copy(exportQuality = quality) }
            generateA4Files(context)
        }
    }

    fun setLayoutPreset(preset: LayoutPreset, context: Context) {
        if (_uiState.value.layoutPreset != preset) {
            _uiState.update { it.copy(layoutPreset = preset) }
            val photos = _uiState.value.photos
            if (photos.isNotEmpty()) {
                val plan = A4LayoutCalculator.computeLayout(
                    photos.map { it.aspectRatio },
                    preset = preset
                )
                _uiState.update { it.copy(a4Plan = plan) }
                generateA4Files(context)
            }
        }
    }

    fun startReplacingPhoto(index: Int) {
        _uiState.update { it.copy(replacingIndex = index) }
    }

    fun replacePhoto(context: Context, newUri: Uri) {
        _uiState.value.replacingIndex?.let { replaceSinglePhoto(context, it, newUri) }
    }

    fun startCroppingPhoto(photo: PhotoItem) {
        _uiState.update { it.copy(croppingPhoto = photo) }
    }

    fun cancelCroppingPhoto() {
        _uiState.update { it.copy(croppingPhoto = null) }
    }

    fun applyCroppedPhoto(context: Context, photoId: String, newUri: Uri) {
        val currentPhotos = _uiState.value.photos
        val index = currentPhotos.indexOfFirst { it.id == photoId }
        if (index == -1) return

        viewModelScope.launch {
            val appContext = context.applicationContext
            val targetPhoto = currentPhotos[index]

            var w = targetPhoto.width
            var h = targetPhoto.height
            try {
                withContext(Dispatchers.IO) { appContext.contentResolver.openInputStream(newUri)?.use { stream ->
                    val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeStream(stream, null, opts)
                    w = opts.outWidth
                    h = opts.outHeight
                } }
            } catch (_: Exception) { }

            val updatedPhoto = targetPhoto.copy(
                uriString = newUri.toString(),
                width = w,
                height = h
            )

            val mutable = currentPhotos.toMutableList()
            mutable[index] = updatedPhoto
            val plan = A4LayoutCalculator.computeLayout(mutable.map { it.aspectRatio }, preset = _uiState.value.layoutPreset)

            val isHindi = _uiState.value.isHindi
            _uiState.update {
                it.copy(
                    photos = mutable,
                    a4Plan = plan,
                    croppingPhoto = null,
                    snackbarMessage = if (isHindi) "फोटो क्रॉप हो गई" else "Photo cropped successfully"
                )
            }
            generateA4Files(appContext)
        }
    }

    fun removePhoto(index: Int, context: Context) {
        val mutable = _uiState.value.photos.toMutableList()
        if (index in mutable.indices) {
            mutable.removeAt(index)
            val reIndexed = mutable.mapIndexed { idx, item -> item.copy(orderIndex = idx) }
            val plan = A4LayoutCalculator.computeLayout(reIndexed.map { it.aspectRatio }, preset = _uiState.value.layoutPreset)
            val isHindi = _uiState.value.isHindi
            _uiState.update {
                it.copy(
                    photos = reIndexed,
                    a4Plan = plan,
                    snackbarMessage = if (isHindi) "फोटो #${index + 1} हटा दी गई" else "Photo #${index + 1} removed"
                )
            }
            generateA4Files(context)
        }
    }

    fun generateA4Files(context: Context, onComplete: ((pdf: File, img: File) -> Unit)? = null) {
        val app = context.applicationContext
        val state = _uiState.value
        val edit = Edit(state.photos, state.layoutPreset, state.exportQuality, state.options)
        previous?.takeIf { it != edit }?.let {
            undo.addLast(it)
            if (undo.size > 30) undo.removeFirst()
            redo.clear()
        }
        previous = edit
        val token = ++revision
        val id = session
        render?.cancel()
        _uiState.update { it.copy(canUndo = undo.isNotEmpty(), canRedo = redo.isNotEmpty(),
            progress = "", generatedPdfFile = null, generatedImageFile = null, isExporting = edit.photos.isNotEmpty()) }
        render = viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    val data = serializePhotosToJson(edit.photos, edit.options.json().put("renderVersion", 2).put("reportId", id).put("quality", edit.quality.name).put("preset", edit.preset.name))
                    draftLock.withLock {
                        if (token == revision) {
                            val prefs = app.getSharedPreferences("draft", Context.MODE_PRIVATE)
                            // KTX edit(commit = true) discards the result. A failed draft write must stop export.
                            val draft = prefs.edit()
                            draft.putString("photos", data)
                            draft.putString("layout", edit.preset.name)
                            draft.putString("quality", edit.quality.name)
                            check(draft.commit()) { "Draft write failed" }
                        }
                    }
                    data
                }
                _uiState.update { it.copy(draft = null) }
                if (edit.photos.isEmpty()) return@launch
                val cached = rendered[edit] ?: state.savedReports.firstOrNull { it.id == id && it.photosJson == json }
                if (cached != null && cached.imagePath != null) {
                    val pdf = File(cached.pdfPath)
                    val img = File(cached.imagePath)
                    val reports = renderLock.withLock {
                        withContext(Dispatchers.IO) {
                            if (pdf.length() == 0L || img.length() == 0L) return@withContext null
                            val db = ReportDatabase.getInstance(app)
                            if (token != revision) return@withContext null
                            db.saveReport(cached.copy(photosJson = json))
                            db.getAllReports()
                        }
                    }
                    if (reports != null && token == revision) {
                        rendered[edit] = cached
                        _uiState.update { it.copy(generatedPdfFile = pdf, generatedImageFile = img,
                            savedReports = reports, isExporting = false, progress = "${(pdf.length()+999)/1000} KB") }
                        onComplete?.invoke(pdf, img)
                        return@launch
                    }
                }
                // Let quick taps settle without delaying the interactive preview.
                delay(100)
                renderLock.withLock {
                    val now = System.currentTimeMillis()
                    val fileId = "$now-$token"
                    val dir = File(app.filesDir, "reports").apply { mkdirs() }
                    val pdf = File(dir, "Poshan_Report_$fileId.pdf")
                    val img = File(dir, "Poshan_Report_$fileId.jpg")
                    val reports = withContext(Dispatchers.IO) {
                        A4PdfGenerator.generatePdf(app, edit.photos, pdf, quality = edit.quality,
                            preset = edit.preset, options = edit.options, cover = img) { page, total ->
                            if (token == revision) _uiState.update { it.copy(progress = "$page / $total") }
                        }
                        ensureActive()
                        val db = ReportDatabase.getInstance(app)
                        val count = edit.photos.size
                        db.saveReport(ReportRecord(id = id, title = edit.options.lines.firstOrNull() ?: "",
                            createdAtMillis = now, photoCount = count, pdfPath = pdf.path, imagePath = img.path, photosJson = json))
                        db.getAllReports()
                    }
                    if (token == revision) {
                        reports.firstOrNull { it.id == id }?.let { rendered[edit] = it }
                        while (rendered.size > 5) rendered.remove(rendered.keys.first())
                        _uiState.update { it.copy(generatedPdfFile = pdf, generatedImageFile = img,
                            savedReports = reports, isExporting = false, progress = "${(pdf.length()+999)/1000} KB") }
                        onComplete?.invoke(pdf, img)
                    }
                }
            } catch (e: A4PdfGenerator.PrintBudgetExceeded) {
                if (token == revision) _uiState.update { it.copy(isExporting = false,
                    snackbarMessage = if (it.isHindi) "2 MB में प्रिंट साफ़ नहीं रहेगा। ओरिजिनल चुनें या कम पेज रखें।"
                        else "Too many pages for a clear 2 MB print. Choose Original or fewer pages.") }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (token == revision) _uiState.update { it.copy(isExporting = false,
                    snackbarMessage = if (it.isHindi) "रिपोर्ट सहेज नहीं पाए। जगह जाँचें।" else "Could not save report. Check available storage.") }
            }
        }
    }

    private fun serializePhotosToJson(photos: List<PhotoItem>, settings: JSONObject? = null): String {
        val arr = JSONArray()
        photos.forEach { photo ->
            val obj = JSONObject().apply {
                put("id", photo.id)
                put("uri", photo.uriString)
                put("dateMillis", photo.dateMillis ?: JSONObject.NULL)
                put("dateDisplay", photo.dateDisplay)
                put("dateSource", photo.dateSource.name)
                put("width", photo.width)
                put("height", photo.height)
                put("orderIndex", photo.orderIndex)
            }
            if (arr.length() == 0 && settings != null) obj.put("settings", settings)
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun canReadUri(context: Context, uri: Uri): Boolean {
        return try {
            if (uri.scheme == "file") {
                val f = File(uri.path ?: "")
                f.exists() && f.canRead() && f.length() > 0
            } else {
                context.contentResolver.openInputStream(uri)?.use { true } ?: false
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun persistPhotoLocally(context: Context, sourceUri: Uri, photoId: String): Pair<Uri, String> {
        val dir = File(context.filesDir, "report_photos").apply { mkdirs() }
        val temp = File(dir, "$photoId.part")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            DigestInputStream(requireNotNull(context.contentResolver.openInputStream(sourceUri)), digest).use { input ->
                temp.outputStream().use { input.copyTo(it, 65536) }
            }
            check(temp.length() > 0)
            val key = android.util.Base64.encodeToString(digest.digest(), android.util.Base64.NO_WRAP)
            val target = File(dir, key.replace('/', '_') + ".jpg")
            if (target.length() != temp.length()) check(temp.renameTo(target)) else target.setLastModified(System.currentTimeMillis())
            val uri = Uri.fromFile(target)
            fingerprints[uri.toString()] = key
            return uri to key
        } finally {
            temp.delete()
        }
    }

    private fun storeRecovered(bitmap: Bitmap, dir: File): Uri {
        val file = File(dir, UUID.randomUUID().toString() + ".jpg")
        try {
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 97, it)) }
            return Uri.fromFile(file)
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    fun loadReportForEditing(context: Context, report: ReportRecord) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, loadingMessage = if (it.isHindi) "रिपोर्ट खोल रहे हैं…" else "Opening report…") }
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = context.getSharedPreferences("draft", Context.MODE_PRIVATE)
            val settings = runCatching { JSONArray(report.photosJson ?: "[]").optJSONObject(0)?.optJSONObject("settings") }.getOrNull()
            var options = ReportOptions.read(settings)
            val preset = LayoutPreset.entries.find { it.name == settings?.optString("preset") } ?: if (report.id == "draft") LayoutPreset.entries.find { it.name == prefs.getString("layout", "") } else null
            val quality = ExportQuality.fromSaved(settings?.optString("quality"))
                ?: if (report.id == "draft") ExportQuality.fromSaved(prefs.getString("quality", "")) else null

            val appContext = context.applicationContext
            val photosDir = File(appContext.filesDir, "report_photos").apply { mkdirs() }
            val loadedPhotos = mutableListOf<PhotoItem>()
            if (!report.photosJson.isNullOrBlank()) {
                try {
                    val jsonArr = JSONArray(report.photosJson)
                    for (i in 0 until jsonArr.length()) {
                        val obj = jsonArr.getJSONObject(i)
                        val id = obj.optString("id", UUID.randomUUID().toString())
                        val uriStr = obj.getString("uri")
                        val dateMillis = if (obj.has("dateMillis") && !obj.isNull("dateMillis")) obj.getLong("dateMillis") else null
                        val dateSourceStr = obj.optString("dateSource", "UNKNOWN")
                        val dateSource = try { DateSource.valueOf(dateSourceStr) } catch (_: Exception) { DateSource.UNKNOWN }
                        val width = obj.optInt("width", 0)
                        val height = obj.optInt("height", 0)
                        val orderIndex = obj.optInt("orderIndex", i)
                        val dateDisplay = if (obj.has("dateDisplay")) obj.getString("dateDisplay") else PhotoItem.formatDateDisplay(dateMillis)

                        var finalUriStr = uriStr
                        val parsedUri = uriStr.toUri()
                        if (!canReadUri(appContext, parsedUri)) {
                            // Check if photo was already extracted or saved under filesDir
                            val candidate = File(photosDir, "${id}.jpg")
                            if (candidate.exists() && candidate.length() > 0) {
                                finalUriStr = Uri.fromFile(candidate).toString()
                            }
                        }

                        loadedPhotos.add(
                            PhotoItem(
                                id = id,
                                uriString = finalUriStr,
                                dateMillis = dateMillis,
                                dateDisplay = dateDisplay,
                                dateSource = dateSource,
                                width = width,
                                height = height,
                                orderIndex = orderIndex
                            )
                        )
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            // A draft may refer to an earlier render. Only use an exact match.
            val backup = if (report.id == "draft") {
                ReportDatabase.getInstance(appContext).getAllReports().firstOrNull {
                    it.id == settings?.optString("reportId") && it.photosJson == report.photosJson
                }
            } else report
            val missing = loadedPhotos.indices.filter { !canReadUri(appContext, loadedPhotos[it].uri) }
            val sheetsOnly = loadedPhotos.isEmpty()
            if (backup != null && (missing.isNotEmpty() || sheetsOnly)) {
                val pageSize = if (settings == null) maxOf(1, loadedPhotos.size) else options.perPage
                val oldGrid = (settings?.optInt("renderVersion") ?: 0) < 2
                fun recover(index: Int, page: Bitmap) {
                    if (sheetsOnly) {
                        val uri = storeRecovered(page, photosDir)
                        loadedPhotos.add(PhotoItem(uri = uri, width = page.width, height = page.height,
                            orderIndex = index))
                        return
                    }
                    val start = index * pageSize
                    if (start >= loadedPhotos.size) return
                    val items = loadedPhotos.subList(start, minOf(start + pageSize, loadedPhotos.size))
                    val unit = page.width / 595f
                    val header = (options.lines.size * 21 * unit).toInt()
                    val plan = A4LayoutCalculator.computeLayout(items.map { it.aspectRatio },
                        page.width, page.height - header,
                        if (settings == null) 60f else 20 * unit,
                        if (settings == null) 24f else 9 * unit,
                        preset ?: LayoutPreset.JUSTIFIED, legacyGrid = oldGrid)
                    items.forEachIndexed { slot, item ->
                        if (start + slot !in missing || canReadUri(appContext, item.uri)) return@forEachIndexed
                        val rect = plan.cells[slot].contentBounds
                        val x = rect.left.toInt().coerceIn(0, page.width - 1)
                        val y = (header + rect.top.toInt()).coerceIn(0, page.height - 1)
                        val w = rect.width.toInt().coerceIn(1, page.width - x)
                        val h = rect.height.toInt().coerceIn(1, page.height - y)
                        val crop = Bitmap.createBitmap(page, x, y, w, h)
                        try {
                            items[slot] = item.copy(uriString = storeRecovered(crop, photosDir).toString(),
                                width = w, height = h)
                        } finally { if (crop !== page) crop.recycle() }
                    }
                }
                val pdf = File(backup.pdfPath)
                if (pdf.isFile) {
                    try {
                        android.os.ParcelFileDescriptor.open(pdf, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                            android.graphics.pdf.PdfRenderer(fd).use { renderer ->
                                for (index in 0 until renderer.pageCount) {
                                    ensureActive()
                                    if (!sheetsOnly && missing.none { it / pageSize == index }) continue
                                    try {
                                        renderer.openPage(index).use { sheet ->
                                            val bitmap = createBitmap(2024, 2863)
                                            try {
                                                bitmap.eraseColor(android.graphics.Color.WHITE)
                                                sheet.render(bitmap, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                                recover(index, bitmap)
                                            } finally { bitmap.recycle() }
                                        }
                                    } catch (e: Exception) {
                                        android.util.Log.w("ReportRecovery", "Could not restore page $index", e)
                                    }
                                }
                            }
                        }
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { android.util.Log.w("ReportRecovery", "PDF unavailable", e) }
                }
                if (loadedPhotos.isEmpty() || loadedPhotos.take(pageSize).any { !canReadUri(appContext, it.uri) }) {
                    backup.imagePath?.let { path ->
                        try {
                            BitmapFactory.decodeFile(path)?.let { cover ->
                                try { recover(0, cover) } finally { cover.recycle() }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            android.util.Log.w("Poshan", "Could not restore report cover", e)
                        }
                    }
                }
            }
            val recovered = missing.count { canReadUri(appContext, loadedPhotos[it].uri) }
            if (sheetsOnly) options = ReportOptions(perPage = 1, sortOrder = PhotoSortOrder.NONE)
            loadedPhotos.removeAll { !canReadUri(appContext, it.uri) }
            // Retry missing dates in older drafts without overwriting user corrections.
            for ((index, photo) in loadedPhotos.withIndex()) {
                if (sheetsOnly || photo.dateMillis != null) continue
                val result = DateExtractor.extract(appContext, photo.uri)
                val date = result.dateMillis ?: continue
                loadedPhotos[index] = photo.copy(dateMillis = date,
                    dateDisplay = PhotoItem.formatDateDisplay(date), dateSource = result.source)
            }
            if (loadedPhotos.isNotEmpty()) {
                val layout = preset ?: _uiState.value.layoutPreset
                val sortedPhotos = ChronologicalSorter.sort(loadedPhotos, options.sortOrder)
                val plan = A4LayoutCalculator.computeLayout(sortedPhotos.map { it.aspectRatio }, preset = layout)
                withContext(Dispatchers.Main) {
                    newSession()
                    val savedId = settings?.optString("reportId").orEmpty()
                    if (!sheetsOnly && missing.isEmpty() && loadedPhotos.size == report.photoCount && savedId.isNotBlank() &&
                        (savedId == report.id || report.id == "draft")) session = savedId
                    _uiState.update { it.copy(photos = sortedPhotos, a4Plan = plan, layoutPreset = layout,
                        options = options, exportQuality = quality ?: ExportQuality.COMPRESSED, isLoading = false, loadingMessage = "",
                        snackbarMessage = when {
                            sheetsOnly -> if (it.isHindi) "पुराने पेज इमेज के रूप में खुले" else "Restored available pages as images"
                            loadedPhotos.size < report.photoCount -> if (it.isHindi) "कुछ फोटो नहीं मिलीं" else "Some photos could not be restored"
                            recovered > 0 -> if (it.isHindi) "$recovered फोटो रिपोर्ट से वापस मिलीं" else "Recovered $recovered photos from the report"
                            else -> null
                        }) }
                    generateA4Files(appContext)
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadingMessage = "",
                        snackbarMessage = if (it.isHindi) "इस रिपोर्ट में फोटो नहीं मिलीं" else "No photos found in this report"
                    )
                }
            }
        }
    }

    private var opened = false
    fun loadSavedReports(context: Context) {
        if (opened) return
        opened = true
        viewModelScope.launch(Dispatchers.IO) {
            val db = ReportDatabase.getInstance(context.applicationContext)
            val list = db.getAllReports()
            val app = context.applicationContext
            withContext(Dispatchers.IO) {
                val data = app.getSharedPreferences("draft", Context.MODE_PRIVATE).getString("photos", "[]") ?: "[]"
                val count = runCatching { JSONArray(data).length() }.getOrDefault(0)
                val draft = if (count == 0) null else ReportRecord(id = "draft", title = "Draft",
                    photoCount = count, pdfPath = "", photosJson = data)
                _uiState.update { it.copy(savedReports = list, draft = if (it.photos.isEmpty()) draft else null) }
                // Only prune old generated outputs. Keep every referenced file and all source images.
                val kept = list.flatMap { listOfNotNull(it.pdfPath, it.imagePath) }.toMutableSet()
                // Skip photo pruning if even one legacy record cannot be interpreted.
                val canPrune = runCatching {
                    for (raw in list.map { it.photosJson } + data) {
                        val arr = JSONArray(requireNotNull(raw))
                        for (index in 0 until arr.length()) {
                            val item = arr.getJSONObject(index)
                            item.getString("uri").toUri().path?.let { kept.add(it) }
                            kept.add(File(app.filesDir, "report_photos/${item.getString("id")}.jpg").path)
                        }
                    }
                }.isSuccess
                val cutoff = System.currentTimeMillis() - 48L * 3600000
                if (canPrune) {
                    for (folder in listOf("report_photos", "cropped_photos")) {
                        File(app.filesDir, folder).listFiles()?.filter {
                            it.isFile && it.lastModified() < cutoff && it.path !in kept
                        }?.forEach { it.delete() }
                    }
                }
                for (dir in listOf(File(app.filesDir, "reports"), File(app.cacheDir, "generated_reports"))) {
                    dir.listFiles()?.filter { it.isFile && it.name.startsWith("Poshan_Report_") &&
                        it.lastModified() < cutoff && it.path !in kept }?.forEach { it.delete() }
                }
            }
        }
    }

    fun deleteSavedReport(context: Context, reportId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val db = ReportDatabase.getInstance(context.applicationContext)
            db.deleteReport(reportId)
            val list = db.getAllReports()
            _uiState.update {
                it.copy(
                    savedReports = list,
                    snackbarMessage = PoshanStrings.deleteConfirm(it.isHindi)
                )
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        var name: String? = null
        if (uri.scheme == "content") {
            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1 && cursor.moveToFirst()) {
                        name = cursor.getString(nameIndex)
                    }
                }
            } catch (_: Exception) { }
        }
        if (name == null) {
            name = uri.lastPathSegment
        }
        return name
    }
}
