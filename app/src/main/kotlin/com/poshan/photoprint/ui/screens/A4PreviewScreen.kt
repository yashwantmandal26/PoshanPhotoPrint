package com.poshan.photoprint.ui.screens

import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.horizontalScroll
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.activity.compose.BackHandler
import com.poshan.photoprint.core.model.PhotoSortOrder
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.Redo
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import android.net.Uri
import java.io.File
import com.poshan.photoprint.core.model.ReportOptions
import com.poshan.photoprint.core.layout.A4LayoutCalculator
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalDensity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import coil.request.ImageRequest
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.AddPhotoAlternate
import com.poshan.photoprint.core.layout.LayoutPreset
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.poshan.photoprint.core.generator.A4PdfGenerator
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.poshan.photoprint.core.export.ExportHelper
import com.poshan.photoprint.core.generator.ExportQuality
import com.poshan.photoprint.core.model.PhotoItem
import com.poshan.photoprint.ui.PoshanStrings
import com.poshan.photoprint.ui.PoshanUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun A4PreviewScreen(
    uiState: PoshanUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onConfigure: (ReportOptions, ExportQuality, LayoutPreset) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onResetSort: () -> Unit,
    onSwapPhotos: (indexA: Int, indexB: Int) -> Unit,
    onReplaceSinglePhoto: (index: Int, uri: Uri) -> Unit,
    onRemovePhoto: (index: Int) -> Unit,
    onAddPhotos: (List<Uri>) -> Unit,
    onStartCrop: (PhotoItem) -> Unit,
    onStartEditDate: (PhotoItem) -> Unit,
    onClearSnackbar: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val isHindi = uiState.isHindi

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    // Spring-based Pan & Zoom with zero recomposition lag
    val animZoom = remember { Animatable(1f) }
    val animPanX = remember { Animatable(0f) }
    val animPanY = remember { Animatable(0f) }

    // Full Screen Photo Viewer State
    var fullScreenPhotoId by remember { mutableStateOf<String?>(null) }

    var menuId by rememberSaveable { mutableStateOf<String?>(null) }
    var swapId by rememberSaveable { mutableStateOf<String?>(null) }
    val swapIndex = uiState.photos.indexOfFirst { it.id == swapId }
    BackHandler(swapIndex >= 0) { swapId = null }

    // Drag-and-Drop state
    var draggedIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var hoveredTargetIndex by remember { mutableIntStateOf(-1) }
    var isHoveringDeleteZone by remember { mutableStateOf(false) }

    // Single Photo Replacement State
    var targetReplaceIndex by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(-1) }
    var photoIndexToDelete by remember { mutableIntStateOf(-1) }
    val singlePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null && targetReplaceIndex != -1) {
            onReplaceSinglePhoto(targetReplaceIndex, uri)
            targetReplaceIndex = -1
        }
    }

    // Add Photos Picker Launcher (Multi-Photo)
    val addPhotosPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAddPhotos(uris)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    val options = uiState.options
    var settings by rememberSaveable { mutableStateOf(false) }
    var selectedPage by rememberSaveable { mutableIntStateOf(0) }
    val total = maxOf(1, (uiState.photos.size + options.perPage - 1) / options.perPage)
    val pageIndex = selectedPage.coerceIn(0, total - 1)
    val pageStart = pageIndex * options.perPage
    val visible = remember(uiState.photos, pageStart, options.perPage) {
        uiState.photos.subList(pageStart, minOf(pageStart + options.perPage, uiState.photos.size))
    }
    val planForPage = remember(visible, options, uiState.layoutPreset) {
        A4LayoutCalculator.computeLayout(visible.map { it.aspectRatio }, 595, 842 - options.lines.size * 21,
            20f, 9f, uiState.layoutPreset)
    }
    // Keep gesture ownership on the sheet when the source slot leaves composition.
    val turn = remember { Animatable(0f) }
    var lastPage by remember { mutableIntStateOf(pageIndex) }
    LaunchedEffect(pageIndex) {
        if (lastPage != pageIndex) {
            turn.snapTo(if (pageIndex > lastPage) 1f else -1f)
            lastPage = pageIndex
            turn.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
        }
    }
    val currentPlan by rememberUpdatedState(planForPage)
    val currentStart by rememberUpdatedState(pageStart)
    var edge by remember { mutableIntStateOf(0) }
    LaunchedEffect(edge, draggedIndex, pageIndex) {
        if (edge != 0 && draggedIndex >= 0 && pageIndex + edge in 0 until total) {
            kotlinx.coroutines.delay(650)
            if (draggedIndex >= 0 && edge != 0) {
                hoveredTargetIndex = -1
                selectedPage = pageIndex + edge
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }
    fun clearDrag() {
        edge = 0
        draggedIndex = -1
        hoveredTargetIndex = -1
        isHoveringDeleteZone = false
    }
    val dragModifier = Modifier.pointerInput(uiState.photos, options.perPage) {
        fun hit(point: Offset) = currentPlan.photoAt(point.x / size.width, point.y / size.height, currentStart)
        try {
            detectDragGesturesAfterLongPress(
                onDragStart = { point ->
                    draggedIndex = hit(point)
                    dragOffset = point
                    if (draggedIndex >= 0) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onDrag = { change, _ ->
                    if (draggedIndex >= 0) {
                        change.consume()
                        val point = change.position
                        dragOffset = point
                        isHoveringDeleteZone = point.y < 0 || (point.y < 22.dp.toPx() && point.x in size.width * .28f..size.width * .72f)
                        edge = when {
                            point.y !in 0f..size.height.toFloat() -> 0
                            point.x <= size.width * .07f -> -1
                            point.x >= size.width * .93f -> 1
                            else -> 0
                        }
                        val target = hit(point).takeUnless { isHoveringDeleteZone || it == draggedIndex } ?: -1
                        if (target >= 0 && target != hoveredTargetIndex)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        hoveredTargetIndex = target
                    }
                },
                onDragEnd = {
                    val source = draggedIndex
                    val target = hoveredTargetIndex
                    if (source >= 0) {
                        if (isHoveringDeleteZone) photoIndexToDelete = source
                        else if (target >= 0 && target != source) onSwapPhotos(source, target)
                    }
                    clearDrag()
                },
                onDragCancel = { clearDrag() }
            )
        } finally { clearDrag() }
    }
    LaunchedEffect(pageIndex, total) {
        selectedPage = pageIndex
        animZoom.snapTo(1f)
        animPanX.snapTo(0f)
        animPanY.snapTo(0f)
    }
    fun applyOptions(next: ReportOptions, quality: ExportQuality, preset: LayoutPreset) {
        if (next.perPage != options.perPage) selectedPage = pageStart / next.perPage
        if (next.sortOrder != options.sortOrder) selectedPage = 0
        onConfigure(next, quality, preset)
    }
    if (settings) ReportSettings(isHindi, options, uiState.exportQuality, uiState.layoutPreset,
        { settings = false }) { details, quality, preset ->
        settings = false
        applyOptions(details, quality, preset)
    }
    uiState.photos.find { it.id == menuId }?.let { item ->
        val index = uiState.photos.indexOf(item)
        PhotoActions(isHindi, item, index + 1, uiState.photos.size > 1,
            dismiss = { menuId = null },
            view = { menuId = null; fullScreenPhotoId = item.id },
            editDate = { menuId = null; onStartEditDate(item) },
            crop = { menuId = null; onStartCrop(item) },
            replace = {
                menuId = null
                targetReplaceIndex = index
                singlePhotoPickerLauncher.launch("image/*")
            },
            swap = { menuId = null; swapId = item.id },
            remove = { menuId = null; photoIndexToDelete = index })
    }

    val lowRam = remember(context) {
        context.getSystemService(android.app.ActivityManager::class.java)?.isLowRamDevice == true
    }
    var savingImages by remember { mutableStateOf(false) }
    var savingPdf by remember { mutableStateOf(false) }
    var savedPages by rememberSaveable { mutableIntStateOf(0) }
    var imageUri by rememberSaveable { mutableStateOf<String?>(null) }
    var pdfPath by rememberSaveable { mutableStateOf<String?>(null) }
    var matchingPdf by rememberSaveable { mutableStateOf<String?>(null) }
    fun savePdf(file: File, askToOpen: Boolean) {
        if (savingPdf) return
        savingPdf = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { checkNotNull(ExportHelper.savePdfToPublicDownloads(context, file)) }
                if (askToOpen) pdfPath = file.path
                else Toast.makeText(context, if (isHindi) "PDF भी डाउनलोड में सहेजी गई" else "PDF saved to Downloads", Toast.LENGTH_LONG).show()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) {
                Toast.makeText(context, if (isHindi) "PDF नहीं सहेजी गई। खाली जगह जाँचें।" else "Could not save PDF. Check free space.", Toast.LENGTH_LONG).show()
            } finally { savingPdf = false }
        }
    }
    fun saveOutput(pdf: Boolean) {
        val file = uiState.generatedPdfFile
        if (pdf) {
            if (file != null) savePdf(file, true)
            return
        }
        if (savingImages) return
        savingImages = true
        savedPages = 0
        scope.launch {
            try {
                var first: Uri? = null
                A4PdfGenerator.exportImages(context, uiState.photos, options, uiState.layoutPreset, uiState.exportQuality) { page, count ->
                    val saved = checkNotNull(ExportHelper.saveImageToGallery(context, page))
                    if (first == null) first = saved
                    savedPages = count
                }
                matchingPdf = file?.path
                imageUri = first?.toString()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) {
                Toast.makeText(context, if (isHindi) "$total में से $savedPages सहेजे गए। जगह और अनुमति जाँचें।"
                    else "Saved $savedPages of $total. Check storage and permissions.", Toast.LENGTH_LONG).show()
            } finally { savingImages = false }
        }
    }
    imageUri?.let { uri ->
        AlertDialog(onDismissRequest = { imageUri = null },
            title = { Text(if (isHindi) "गैलरी में सहेजा गया" else "Saved to Gallery") },
            text = { Text(if (savedPages > 1) {
                if (isHindi) "$savedPages इमेज सहेजी गईं। पहली इमेज खोलें?" else "$savedPages images saved. Open the first image?"
            } else if (isHindi) "इमेज खोलें?" else "Open the image?") },
            confirmButton = { Button({
                imageUri = null
                ExportHelper.openSavedImage(context, Uri.parse(uri))
            }) { Text(if (isHindi) "हाँ, खोलें" else "Open image") } },
            dismissButton = { TextButton({
                imageUri = null
                matchingPdf?.let { savePdf(File(it), false) }
            }) {
                Text(if (matchingPdf == null) (if (isHindi) "बंद करें" else "Close")
                    else if (isHindi) "नहीं, PDF भी सहेजें" else "No, also save PDF")
            } })
    }
    pdfPath?.let { path ->
        AlertDialog(onDismissRequest = { pdfPath = null },
            title = { Text(if (isHindi) "PDF सहेजी गई" else "PDF saved") },
            text = { Text(if (isHindi) "डाउनलोड में सहेजी गई PDF खोलें?" else "Open the PDF saved to Downloads?") },
            confirmButton = { Button({
                pdfPath = null
                ExportHelper.openPdf(context, File(path))
            }) { Text(if (isHindi) "खोलें" else "Open PDF") } },
            dismissButton = { TextButton({ pdfPath = null }) { Text(if (isHindi) "नहीं" else "No") } })
    }
    var pendingPdf by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) saveOutput(pendingPdf)
        else Toast.makeText(context, if (isHindi) "सहेजने के लिए अनुमति चाहिए" else "Storage permission needed to save", Toast.LENGTH_SHORT).show()
    }
    fun requestSave(pdf: Boolean) {
        val write = android.Manifest.permission.WRITE_EXTERNAL_STORAGE
        if (android.os.Build.VERSION.SDK_INT < 29 && context.checkSelfPermission(write) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingPdf = pdf
            permission.launch(write)
        } else saveOutput(pdf)
    }

    val pdf = uiState.generatedPdfFile
    // Allow a tap during rendering. Clear the request if the user changes the report.
    var queued by remember(uiState.photos, options, uiState.layoutPreset, uiState.exportQuality) {
        mutableStateOf<String?>(null)
    }
    fun perform(action: String) {
        if (uiState.isExporting) {
            queued = action
            return
        }
        when (action) {
            "images" -> requestSave(false)
            "pdf" -> requestSave(true)
            "print" -> pdf?.let { ExportHelper.printDocument(context, it) }
            "share" -> pdf?.let { ExportHelper.shareToWhatsApp(context, it) }
        }
    }
    LaunchedEffect(uiState.isExporting, pdf, queued) {
        if (!uiState.isExporting) queued?.let { action ->
            queued = null
            if (pdf != null || action == "images") perform(action)
        }
    }
    val idle = !savingPdf && !savingImages && queued == null
    val ready = (pdf != null || uiState.isExporting) && idle
    val controls: @Composable () -> Unit = {
        Surface(shadowElevation = 3.dp) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                val availableWidth = maxWidth
                Row(Modifier.horizontalScroll(rememberScrollState()).widthIn(min = availableWidth),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onUndo, enabled = uiState.canUndo) {
                        Icon(Icons.AutoMirrored.Filled.Undo, if (isHindi) "पिछला बदलाव हटाएँ" else "Undo")
                    }
                    IconButton(onRedo, enabled = uiState.canRedo) {
                        Icon(Icons.AutoMirrored.Filled.Redo, if (isHindi) "फिर से करें" else "Redo")
                    }
                    if (total > 1) {
                        IconButton({ selectedPage = pageIndex - 1 }, enabled = pageIndex > 0) {
                            Icon(Icons.Default.ChevronLeft, if (isHindi) "पिछला पेज" else "Previous page")
                        }
                        Text("${pageIndex + 1}/$total", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        IconButton({ selectedPage = pageIndex + 1 }, enabled = pageIndex + 1 < total) {
                            Icon(Icons.Default.ChevronRight, if (isHindi) "अगला पेज" else "Next page")
                        }
                    }
                    if (queued != null || savingPdf) Text(if (isHindi) "तैयार हो रहा है…" else "Preparing…", fontSize = 14.sp)
                    if (!uiState.isExporting && pdf == null && uiState.photos.isNotEmpty()) {
                        TextButton(onRetry, contentPadding = PaddingValues(4.dp)) { Text(if (isHindi) "फिर करें" else "Retry") }
                    } else if (!uiState.isExporting) Text(uiState.progress, Modifier.padding(horizontal = 4.dp), fontSize = 14.sp, lineHeight = 16.sp)
                }
                }
                val missing = uiState.photos.filter { it.dateMillis == null }
                if (missing.isNotEmpty() && swapIndex < 0) {
                    Surface(onClick = { onStartEditDate(missing.first()) }, color = Color(0xFFFFF0C2),
                        contentColor = Color(0xFF654500), shape = RoundedCornerShape(10.dp)) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(if (isHindi) "${missing.size} फोटो की तारीख जाँचें" else "Check missing dates (${missing.size})",
                                Modifier.weight(1f), fontSize = 16.sp)
                            Icon(Icons.Default.ChevronRight, null)
                        }
                    }
                }
                Surface(onClick = { settings = true }, shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .45f))) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Tune, null, Modifier.size(21.dp))
                        Text(if (isHindi) "रिपोर्ट सेटिंग्स" else "Report settings", Modifier.weight(1f),
                            fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(when (options.sortOrder) {
                            PhotoSortOrder.ASCENDING -> if (isHindi) "तारीख ↑" else "Date ↑"
                            PhotoSortOrder.DESCENDING -> if (isHindi) "तारीख ↓" else "Date ↓"
                            PhotoSortOrder.NONE -> if (isHindi) "अपना क्रम" else "Manual"
                        }, fontSize = 14.sp)
                        Icon(Icons.Default.ExpandMore, null)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportButton(Modifier.weight(1f), Icons.Default.Download,
                        if (isHindi) "PDF सहेजें" else "Save PDF", ready, primary = true) { perform("pdf") }
                    ReportButton(Modifier.weight(1f), Icons.Default.Print, PoshanStrings.print(isHindi),
                        ready, primary = true) { perform("print") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportButton(Modifier.weight(1f), Icons.Default.Share, PoshanStrings.whatsApp(isHindi),
                        ready, whatsapp = true) { perform("share") }
                    ReportButton(Modifier.weight(1f), Icons.Default.Image,
                        if (savingImages) "$savedPages / $total" else if (total == 1) PoshanStrings.saveImage(isHindi)
                        else if (isHindi) "$total इमेज सहेजें" else "Save $total images",
                        idle && uiState.photos.isNotEmpty()) { perform("images") }
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                expandedHeight = 52.dp,
                title = {
                    Column {
                        Text(
                            text = if (isHindi) "फोटो रिपोर्ट" else "Photo report",
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp, lineHeight = 22.sp
                        )
                        if (uiState.photos.isNotEmpty()) Text(
                            if (isHindi) "विकल्प के लिए फोटो छुएँ" else "Tap a photo for options",
                            fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isHindi) "वापस" else "Back"
                        )
                    }
                },
                actions = {
                    if (!uiState.isLoading && uiState.photos.isNotEmpty()) {
                        LayoutPill(isHindi, uiState.layoutPreset, options.perPage) { preset, count ->
                            applyOptions(options.copy(perPage = count), uiState.exportQuality, preset)
                        }
                    }
                    IconButton(onClick = { addPhotosPickerLauncher.launch("image/*") }, enabled = !uiState.isLoading) {
                        Icon(Icons.Default.AddPhotoAlternate, if (isHindi) "फोटो जोड़ें" else "Add photos")
                    }
                    // Reset Button: Restores original ascending date sort and smoothly resets zoom
                    IconButton(
                        enabled = !uiState.isLoading,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch {
                                launch { animZoom.animateTo(1f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                launch { animPanX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                launch { animPanY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                            }
                            draggedIndex = -1
                            hoveredTargetIndex = -1
                            isHoveringDeleteZone = false
                            swapId = null
                            selectedPage = 0
                            onResetSort()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = PoshanStrings.resetTooltip(isHindi),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(innerPadding)) {
            val side = maxWidth >= 840.dp || (maxWidth >= 480.dp && maxWidth > maxHeight * 1.18f)
            val panelHeight = maxHeight * 0.48f
            val panelWidth = (maxWidth * 0.40f).coerceIn(276.dp, 400.dp)
            val page: @Composable (Modifier) -> Unit = { area ->
        Box(
            modifier = area
                .clipToBounds()
                .background(if (uiState.isDarkTheme) Color(0xFF14181B) else Color(0xFFEBF1F0))
                // Smooth Spring Pinch-to-Zoom and Pan (Jitter-free, 120fps hardware vsync)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressedChanges = event.changes.filter { it.pressed }
                            if (pressedChanges.size >= 2) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val oldScale = animZoom.value
                                // Allow elastic zoom-out down to 0.75f and zoom-in up to 4.5f
                                val newScale = (oldScale * zoomChange).coerceIn(0.75f, 4.5f)

                                scope.launch {
                                    animZoom.snapTo(newScale)
                                    if (newScale <= 1.15f) {
                                        val factor = ((newScale - 1f) / 0.15f).coerceIn(0f, 1f)
                                        animPanX.snapTo(animPanX.value * factor)
                                        animPanY.snapTo(animPanY.value * factor)
                                    } else {
                                        animPanX.snapTo(animPanX.value + panChange.x)
                                        animPanY.snapTo(animPanY.value + panChange.y)
                                    }
                                }
                                event.changes.forEach { it.consume() }
                            } else if (pressedChanges.size == 1 && draggedIndex == -1 && animZoom.value > 1.05f) {
                                // 1-finger pan while zoomed into the document
                                val panChange = event.calculatePan()
                                scope.launch {
                                    animPanX.snapTo(animPanX.value + panChange.x)
                                    animPanY.snapTo(animPanY.value + panChange.y)
                                }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })

                        // On finger release: snap with smooth spring back to 1.0f and center!
                        if (animZoom.value <= 1.15f) {
                            scope.launch {
                                animZoom.animateTo(
                                    1f,
                                    spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                            scope.launch {
                                animPanX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                animPanY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                            }
                        } else {
                            val maxPanX = (size.width * (animZoom.value - 1f)) / 2f
                            val maxPanY = (size.height * (animZoom.value - 1f)) / 2f
                            val clampedX = animPanX.value.coerceIn(-maxPanX, maxPanX)
                            val clampedY = animPanY.value.coerceIn(-maxPanY, maxPanY)
                            if (clampedX != animPanX.value || clampedY != animPanY.value) {
                                scope.launch {
                                    animPanX.animateTo(clampedX, spring(stiffness = Spring.StiffnessMediumLow))
                                    animPanY.animateTo(clampedY, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                            }
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch {
                                if (animZoom.value > 1.1f) {
                                    launch { animZoom.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) }
                                    launch { animPanX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                    launch { animPanY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                } else {
                                    launch { animZoom.animateTo(2.2f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                }
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            if (uiState.photos.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {

                    Text(
                        text = if (isHindi) "फोटो जोड़ें या पूर्ववत करें" else "Add photos or undo removal",
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp
                    )
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    if (swapIndex >= 0 || draggedIndex >= 0) Box(
                        Modifier.fillMaxWidth().height(48.dp).zIndex(110f),
                        contentAlignment = Alignment.Center) {
                        // Floating Delete Drop Target Zone when dragging
                        androidx.compose.animation.AnimatedVisibility(
                            visible = draggedIndex != -1,
                            enter = fadeIn() + slideInVertically(),
                            exit = fadeOut() + slideOutVertically()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = if (isHoveringDeleteZone) Color(0xFFD32F2F) else Color(0xDD37474F),
                                border = BorderStroke(2.dp, if (isHoveringDeleteZone) Color.White else Color(0xFFE57373)),
                                shadowElevation = if (isHoveringDeleteZone) 14.dp else 4.dp,
                                modifier = Modifier
                                    .padding(top = 8.dp, bottom = 4.dp)
                                    .graphicsLayer {
                                        scaleX = if (isHoveringDeleteZone) 1.08f else 1f
                                        scaleY = if (isHoveringDeleteZone) 1.08f else 1f
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = if (isHoveringDeleteZone)
                                            (if (isHindi) "छोड़ें और हटाएं" else "Release to Remove")
                                        else
                                            (if (total > 1) {
                                                if (isHindi) "ऊपर हटाएँ • किनारे पर पेज बदलें" else "Up to remove · Edge to turn page"
                                            } else if (isHindi) "हटाने के लिए यहाँ लाएँ" else "Drag here to remove"),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                            }
                        }

                        if (draggedIndex == -1) {
                            if (swapIndex >= 0) {
                                Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (isHindi) "अब दूसरी फोटो चुनें" else "Tap another photo to swap",
                                        Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    TextButton({ swapId = null }) { Text(if (isHindi) "रद्द करें" else "Cancel") }
                                }
                            }
                        }
                    }
                    // A4 Paper Sheet (Canvas with true 1:1.414 ratio)
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxHeight()
                            .fillMaxWidth(0.98f)
                            .padding(vertical = 4.dp)
                            .graphicsLayer {
                                scaleX = animZoom.value
                                scaleY = animZoom.value
                                translationX = animPanX.value
                                translationY = animPanY.value
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .aspectRatio(1f / 1.4142f)
                                .graphicsLayer {
                                    translationX = size.width * .16f * turn.value
                                    alpha = 1f - .45f * kotlin.math.abs(turn.value)
                                }
                                .shadow(elevation = 12.dp, shape = RoundedCornerShape(4.dp))
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White)
                                .border(1.dp, Color(0xFFD0D7DE), RoundedCornerShape(4.dp))
                        ) {
                            val plan = planForPage
                            val lineHeight = maxHeight * (21f / 842)
                            val lineFont = with(LocalDensity.current) { (lineHeight * .68f).toSp() }
                            Column(Modifier.fillMaxWidth().padding(top = lineHeight * .5f), horizontalAlignment = Alignment.CenterHorizontally) {
                                options.lines.forEach { line ->
                                    Text(line, color = Color.Black, maxLines = 1, fontSize = lineFont, lineHeight = lineFont,
                                        modifier = Modifier.height(lineHeight), overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                }
                            }
                            if (visible.isNotEmpty()) {
                                BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(top = lineHeight * options.lines.size).then(if (swapIndex < 0) dragModifier else Modifier)) {
                                    val paperWidth = maxWidth
                                    val paperHeight = maxHeight

                                    // Render each photo slot
                                    visible.forEachIndexed { index, photo ->
                                        key(photo.id) {
                                            if (index < plan.cells.size) {
                                                val cell = plan.cells[index]
                                                val normLeft = cell.contentBounds.left / plan.pageWidth
                                                val normTop = cell.contentBounds.top / plan.pageHeight
                                                val normWidth = cell.contentBounds.width / plan.pageWidth
                                                val normHeight = cell.contentBounds.height / plan.pageHeight

                                                // Keep each photo's animation across slot changes and undo/redo.
                                                val motion = tween<androidx.compose.ui.unit.Dp>(320, easing = FastOutSlowInEasing)
                                                val slotX by animateDpAsState(paperWidth * normLeft, motion, label = "photoX")
                                                val slotY by animateDpAsState(paperHeight * normTop, motion, label = "photoY")
                                                val slotW by animateDpAsState(paperWidth * normWidth, motion, label = "photoWidth")
                                                val slotH by animateDpAsState(paperHeight * normHeight, motion, label = "photoHeight")
                                                val enter = remember { Animatable(if (lowRam) 1f else 0f) }
                                                LaunchedEffect(Unit) { enter.animateTo(1f, tween(190)) }

                                                val isBeingDragged = (draggedIndex == pageStart + index)
                                                val isHoveredTarget = (hoveredTargetIndex == pageStart + index && draggedIndex != -1 && draggedIndex != pageStart + index)

                                                val lift by animateFloatAsState(
                                                    if (isHoveredTarget) .93f else if (swapId == photo.id) .96f else 1f,
                                                    spring(stiffness = Spring.StiffnessMedium), label = "lift")
                                                val slotBorderWidth by animateDpAsState(
                                                    targetValue = when {
                                                        swapId == photo.id -> 3.dp
                                                        isHoveredTarget -> 3.dp
                                                        isBeingDragged -> 1.5.dp
                                                        else -> 1.dp
                                                    },
                                                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                                    label = "slotBorderWidth"
                                                )
                                                val slotBorderColor by animateColorAsState(
                                                    targetValue = when {
                                                        swapId == photo.id -> Color(0xFFFFB300)
                                                        isHoveredTarget -> Color(0xFF00C853)
                                                        isBeingDragged -> Color.Gray
                                                        else -> Color(0x33000000)
                                                    },
                                                    animationSpec = tween(120),
                                                    label = "slotBorderColor"
                                                )

                                                Box(
                                                    modifier = Modifier
                                                        .offset { IntOffset(slotX.roundToPx(), slotY.roundToPx()) }
                                                        .size(width = slotW, height = slotH)
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(Color(0xFFFAFAFA))
                                                        .border(
                                                            width = slotBorderWidth,
                                                            color = slotBorderColor,
                                                            shape = RoundedCornerShape(4.dp)
                                                        )
                                                        .graphicsLayer {
                                                            alpha = if (isBeingDragged) 0.22f else enter.value
                                                            scaleX = lift * (.94f + .06f * enter.value)
                                                            scaleY = scaleX
                                                        }
                                                        .clickable(onClickLabel = if (isHindi) "फोटो के विकल्प" else "Photo options") {
                                                            if (draggedIndex == -1) {
                                                                if (swapIndex >= 0) {
                                                                    val target = pageStart + index
                                                                    if (target != swapIndex) onSwapPhotos(swapIndex, target)
                                                                    swapId = null
                                                                } else menuId = photo.id
                                                            }
                                                        }
                                                ) {
                                                    // Zero-crop photo with smooth crossfade
                                                    AsyncImage(
                                                        model = ImageRequest.Builder(LocalContext.current)
                                                            .data(photo.uri)
                                                            .crossfade(!lowRam)
                                                            .build(),
                                                        contentDescription = if (isHindi) "फोटो ${pageStart + index + 1}" else "Photo ${pageStart + index + 1}",
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.fillMaxSize()
                                                    )

                                                    val unknown = photo.dateMillis == null
                                                    Text(
                                                        if (unknown) (if (isHindi) "तारीख जाँचें" else "Check date")
                                                        else PhotoItem.formatDateOnly(photo.dateMillis),
                                                        Modifier.align(Alignment.TopStart).padding(3.dp)
                                                            .background(if (unknown) Color(0xFFFFE9A6) else Color(0xCC102522), RoundedCornerShape(5.dp))
                                                            .padding(horizontal = 5.dp, vertical = 2.dp),
                                                        color = if (unknown) Color(0xFF573800) else Color.White,
                                                        fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, fontWeight = FontWeight.SemiBold
                                                    )

                                                    if (swapId == photo.id) {
                                                        Icon(Icons.Default.SwapHoriz, if (isHindi) "चुनी हुई फोटो" else "Selected photo",
                                                            Modifier.align(Alignment.Center).background(Color(0xFFFFC447), CircleShape)
                                                                .padding(6.dp), tint = Color.Black)
                                                    }
                                                    // "Drop Here" overlay when dragging over this slot
                                                    if (isHoveredTarget) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .background(Color(0xFF00C853).copy(alpha = 0.25f)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Surface(
                                                                color = Color(0xFF00C853),
                                                                shape = RoundedCornerShape(12.dp)
                                                            ) {
                                                                Text(
                                                                    text = PoshanStrings.dropHere(isHindi),
                                                                    color = Color.White,
                                                                    fontWeight = FontWeight.Bold,
                                                                    fontSize = 12.sp,
                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Elevated Floating Dragged Item Preview
                                    val activeDraggedPhoto = uiState.photos.getOrNull(draggedIndex)
                                    if (activeDraggedPhoto != null) {
                                        val slotW = paperWidth * .28f
                                        val slotH = paperHeight * .24f
                                        val dragScale = remember { Animatable(.85f) }
                                        LaunchedEffect(isHoveringDeleteZone) {
                                            dragScale.animateTo(if (isHoveringDeleteZone) .8f else 1.08f,
                                                spring(dampingRatio = .8f, stiffness = 450f))
                                        }
                                        val origSlotX = -slotW / 2
                                        val origSlotY = -slotH / 2

                                        Box(
                                            modifier = Modifier
                                                .offset {
                                                    IntOffset(
                                                        x = (origSlotX.toPx() + dragOffset.x).roundToInt(),
                                                        y = (origSlotY.toPx() + dragOffset.y).roundToInt()
                                                    )
                                                }
                                                .size(width = slotW, height = slotH)
                                                .zIndex(100f)
                                                .graphicsLayer {
                                                    scaleX = dragScale.value
                                                    scaleY = dragScale.value
                                                    alpha = if (isHoveringDeleteZone) 0.7f else 1.0f
                                                }
                                                .shadow(elevation = 16.dp, shape = RoundedCornerShape(6.dp))
                                                .border(
                                                    2.5.dp,
                                                    if (isHoveringDeleteZone) Color(0xFFD32F2F) else MaterialTheme.colorScheme.primary,
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color.White)
                                        ) {
                                            AsyncImage(
                                                model = activeDraggedPhoto.uri,
                                                contentDescription = null,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            // Top Badge
                                            Surface(
                                                color = if (isHoveringDeleteZone) Color(0xFFD32F2F) else MaterialTheme.colorScheme.primary,
                                                shape = RoundedCornerShape(bottomEnd = 6.dp),
                                                modifier = Modifier.align(Alignment.TopStart)
                                            ) {
                                                Text(
                                                    text = if (isHoveringDeleteZone) (if (isHindi) "हटाएँ" else "Delete") else "#${draggedIndex + 1}",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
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
            }
            if (uiState.isLoading) {
                Column(Modifier.align(Alignment.Center).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    androidx.compose.animation.Crossfade(targetState = uiState.loadingMessage,
                        animationSpec = tween(140), label = "reading") { message ->
                        Text(message, Modifier.padding(12.dp))
                    }
                }
            } else if (side) {
                Row(Modifier.fillMaxSize()) {
                    page(Modifier.weight(1f).fillMaxSize())
                    Box(Modifier.width(panelWidth).fillMaxHeight(), contentAlignment = Alignment.Center) { controls() }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    page(Modifier.weight(1f).fillMaxWidth())
                    Box(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 600.dp).heightIn(max = panelHeight)) { controls() }
                }
            }
        }
    }

    // Confirmation Dialog before removing a photo from A4 layout
    if (photoIndexToDelete in uiState.photos.indices) {
        val photo = uiState.photos[photoIndexToDelete]
        val photoNum = photoIndexToDelete + 1
        AlertDialog(
            onDismissRequest = { photoIndexToDelete = -1 },
            title = {
                Text(
                    text = if (isHindi) "फोटो हटाएं?" else "Remove Photo?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isHindi)
                        "क्या आप वाकई फोटो #${photoNum} (${photo.dateMillis?.let { PhotoItem.formatCompactDate(it) } ?: "—"}) को इस A4 रिपोर्ट से हटाना चाहते हैं?"
                    else
                        "Are you sure you want to remove photo #${photoNum} (${photo.dateMillis?.let { PhotoItem.formatCompactDate(it) } ?: "—"}) from this A4 report?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idx = photoIndexToDelete
                        photoIndexToDelete = -1
                        onRemovePhoto(idx)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(if (isHindi) "हाँ, हटाएं" else "Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { photoIndexToDelete = -1 }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }

    // Full Screen Photo Viewer Modal
    val currentFullScreenPhoto = uiState.photos.find { it.id == fullScreenPhotoId }
    if (currentFullScreenPhoto != null) {
        val currIdx = uiState.photos.indexOf(currentFullScreenPhoto)
        FullScreenPhotoViewerDialog(
            photo = currentFullScreenPhoto,
            photoIndex = currIdx,
            totalPhotos = uiState.photos.size,
            isHindi = isHindi,
            onDismiss = { fullScreenPhotoId = null },
            onCrop = {
                val photoToCrop = currentFullScreenPhoto
                fullScreenPhotoId = null
                onStartCrop(photoToCrop)
            },
            onReplace = {
                val idx = currIdx
                fullScreenPhotoId = null
                targetReplaceIndex = idx
                singlePhotoPickerLauncher.launch("image/*")
            },
            onEditDate = {
                val photoToEdit = currentFullScreenPhoto
                fullScreenPhotoId = null
                onStartEditDate(photoToEdit)
            },
            onNavigatePhoto = { nextIdx ->
                if (nextIdx in uiState.photos.indices) {
                    fullScreenPhotoId = uiState.photos[nextIdx].id
                }
            }
        )
    }
}

/**
 * Immersive Full Screen Photo Viewer with Zoom, Pan, Date info and prominent Crop action.
 */
@Composable
fun FullScreenPhotoViewerDialog(
    photo: PhotoItem,
    photoIndex: Int,
    totalPhotos: Int,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onCrop: () -> Unit,
    onReplace: () -> Unit,
    onEditDate: () -> Unit,
    onNavigatePhoto: ((Int) -> Unit)? = null
) {
    val animScale = remember(photo.id) { Animatable(1f) }
    val animOffsetX = remember(photo.id) { Animatable(0f) }
    val animOffsetY = remember(photo.id) { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .safeDrawingPadding().clipToBounds()
        ) {
            // Interactive Zoom & Pan Photo (Spring-Physics & zero-recomposition)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(photo.id) {
                        detectTapGestures(
                            onDoubleTap = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                coroutineScope.launch {
                                    if (animScale.value > 1.1f) {
                                        launch {
                                            animScale.animateTo(
                                                1f,
                                                spring(
                                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        }
                                        launch { animOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                        launch { animOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                    } else {
                                        launch { animScale.animateTo(2.5f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                    }
                                }
                            }
                        )
                    }
                    .pointerInput(photo.id) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pressedChanges = event.changes.filter { it.pressed }
                                if (pressedChanges.size >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val oldScale = animScale.value
                                    val newScale = (oldScale * zoomChange).coerceIn(0.75f, 5f)

                                    coroutineScope.launch {
                                        animScale.snapTo(newScale)
                                        if (newScale <= 1.1f) {
                                            val factor = ((newScale - 1f) / 0.1f).coerceIn(0f, 1f)
                                            animOffsetX.snapTo(animOffsetX.value * factor)
                                            animOffsetY.snapTo(animOffsetY.value * factor)
                                        } else {
                                            animOffsetX.snapTo(animOffsetX.value + panChange.x)
                                            animOffsetY.snapTo(animOffsetY.value + panChange.y)
                                        }
                                    }
                                    event.changes.forEach { it.consume() }
                                } else if (pressedChanges.size == 1 && animScale.value > 1.05f) {
                                    val panChange = event.calculatePan()
                                    coroutineScope.launch {
                                        animOffsetX.snapTo(animOffsetX.value + panChange.x)
                                        animOffsetY.snapTo(animOffsetY.value + panChange.y)
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            } while (event.changes.any { it.pressed })

                            // On finger release: snap with smooth spring back to 1.0f and center if zoomed out
                            if (animScale.value <= 1.1f) {
                                coroutineScope.launch {
                                    launch {
                                        animScale.animateTo(
                                            1f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                    launch { animOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                    launch { animOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                }
                            } else {
                                val maxOffsetX = (size.width * (animScale.value - 1f)) / 2f
                                val maxOffsetY = (size.height * (animScale.value - 1f)) / 2f
                                val clampedX = animOffsetX.value.coerceIn(-maxOffsetX, maxOffsetX)
                                val clampedY = animOffsetY.value.coerceIn(-maxOffsetY, maxOffsetY)
                                if (clampedX != animOffsetX.value || clampedY != animOffsetY.value) {
                                    coroutineScope.launch {
                                        launch { animOffsetX.animateTo(clampedX, spring(stiffness = Spring.StiffnessMediumLow)) }
                                        launch { animOffsetY.animateTo(clampedY, spring(stiffness = Spring.StiffnessMediumLow)) }
                                    }
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(photo.uri)
                        .crossfade(false)
                        .build(),
                    contentDescription = if (isHindi) "फोटो क्रमांक ${photoIndex + 1}" else "Full Screen Photo #${photoIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = animScale.value
                            scaleY = animScale.value
                            translationX = animOffsetX.value
                            translationY = animOffsetY.value
                        }
                )
            }

            // Top Bar Overlay (with statusBarsPadding to avoid overlapping phone status bar)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                color = Color.Black.copy(alpha = 0.85f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (isHindi) "बंद करें" else "Close",
                                tint = Color.White
                            )
                        }
                        Column {
                            Text(
                                text = if (isHindi) "फोटो #${photoIndex + 1} / $totalPhotos" else "Photo #${photoIndex + 1} of $totalPhotos",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = photo.dateMillis?.let { PhotoItem.formatCompactDate(it) } ?: if (isHindi) "तारीख जाँचें" else "Check date",
                                color = Color(0xFFFFEB3B),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Edit Date Action in Full Screen
                    TextButton(
                        onClick = onEditDate,
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFFD54F))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = if (isHindi) "तारीख बदलें" else "Edit Date",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isHindi) "तारीख बदलें" else "Edit Date",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Navigation Arrows (Left / Right) if multiple photos
            if (totalPhotos > 1 && onNavigatePhoto != null) {
                if (photoIndex > 0) {
                    IconButton(
                        onClick = { onNavigatePhoto(photoIndex - 1) },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 12.dp)
                            .size(44.dp)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isHindi) "पिछला" else "Previous",
                            tint = Color.White
                        )
                    }
                }
                if (photoIndex < totalPhotos - 1) {
                    IconButton(
                        onClick = { onNavigatePhoto(photoIndex + 1) },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 12.dp)
                            .size(44.dp)
                            .graphicsLayer { rotationZ = 180f }
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isHindi) "अगला" else "Next",
                            tint = Color.White
                        )
                    }
                }
            }

            // Bottom Actions Bar (Crop Photo & Replace Photo)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                color = Color.Black.copy(alpha = 0.85f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Replace photo button
                    FilledTonalButton(
                        onClick = onReplace,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color(0xFF263238),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = if (isHindi) "बदलें" else "Replace",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isHindi) "फोटो बदलें" else "Replace",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }

                    // CROP PHOTO BUTTON (Highlight primary action)
                    Button(
                        onClick = onCrop,
                        modifier = Modifier.weight(1.3f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Crop,
                            contentDescription = if (isHindi) "फोटो काटें" else "Crop Photo",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "फोटो क्रॉप करें" else "Crop Photo",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun ReportButton(modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String, enabled: Boolean, primary: Boolean = false, whatsapp: Boolean = false, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(onClick = click, enabled = enabled, modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = when { primary -> colors.primary; whatsapp -> Color(0xFFD8F5E4); else -> colors.secondaryContainer },
            contentColor = when { primary -> colors.onPrimary; whatsapp -> Color(0xFF125C33); else -> colors.onSecondaryContainer }
        )) {
        Icon(icon, null, Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
    }
}
