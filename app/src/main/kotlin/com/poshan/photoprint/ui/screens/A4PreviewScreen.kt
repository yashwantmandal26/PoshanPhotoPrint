package com.poshan.photoprint.ui.screens

import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.Redo
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import android.net.Uri
import com.poshan.photoprint.core.model.ReportOptions
import com.poshan.photoprint.core.layout.A4LayoutCalculator
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.platform.LocalDensity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ViewCompact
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
import androidx.compose.runtime.mutableFloatStateOf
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
    onConfigure: (ReportOptions, ExportQuality) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onResetSort: () -> Unit,
    onSwapPhotos: (indexA: Int, indexB: Int) -> Unit,
    onReplaceSinglePhoto: (index: Int, uri: Uri) -> Unit,
    onRemovePhoto: (index: Int) -> Unit,
    onAddPhotos: (List<Uri>) -> Unit,
    onStartCrop: (PhotoItem) -> Unit,
    onSelectLayoutPreset: (LayoutPreset) -> Unit,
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
                        isHoveringDeleteZone = point.y < 0
                        edge = when {
                            point.y !in 0f..size.height.toFloat() -> 0
                            point.x <= size.width * .07f -> -1
                            point.x >= size.width * .93f -> 1
                            else -> 0
                        }
                        val target = hit(point).takeUnless { it == draggedIndex } ?: -1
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
    if (settings) ReportSettings(isHindi, options, uiState.exportQuality, { settings = false }) { details, quality ->
        settings = false
        onConfigure(details, quality)
    }

    val lowRam = remember(context) {
        context.getSystemService(android.app.ActivityManager::class.java)?.isLowRamDevice == true
    }
    var savingImages by remember { mutableStateOf(false) }
    var savedPages by remember { mutableIntStateOf(0) }
    fun saveOutput(pdf: Boolean) {
        if (!pdf) {
            if (savingImages) return
            savingImages = true
            savedPages = 0
            scope.launch {
                try {
                    A4PdfGenerator.exportImages(context, uiState.photos, options, uiState.layoutPreset, uiState.exportQuality) { file, count ->
                        checkNotNull(ExportHelper.saveImageToGallery(context, file))
                        savedPages = count
                    }
                    Toast.makeText(context, if (isHindi) "गैलरी में $savedPages इमेज सहेजी गईं"
                        else "Saved $savedPages images to Gallery", Toast.LENGTH_LONG).show()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    Toast.makeText(context, if (isHindi) "$total में से $savedPages सहेजे गए। जगह और अनुमति जाँचें।"
                        else "Saved $savedPages of $total. Check storage and permissions.", Toast.LENGTH_LONG).show()
                } finally { savingImages = false }
            }
            return
        }
        val file = uiState.generatedPdfFile
        if (file == null) {
            Toast.makeText(context, PoshanStrings.preparingPdf(isHindi), Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ExportHelper.savePdfToPublicDownloads(context, file)
                }.getOrNull()
            }
            when {
                result == null -> Toast.makeText(context, if (isHindi) "सहेज नहीं पाए" else "Save failed", Toast.LENGTH_SHORT).show()
                else -> ExportHelper.openPdf(context, file)
            }
        }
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

    val controls: @Composable () -> Unit = {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 10.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onUndo, enabled = uiState.canUndo) {
                            Icon(Icons.AutoMirrored.Filled.Undo, if (isHindi) "पूर्ववत करें" else "Undo")
                        }
                        IconButton(onClick = onRedo, enabled = uiState.canRedo) {
                            Icon(Icons.AutoMirrored.Filled.Redo, if (isHindi) "दोहराएँ" else "Redo")
                        }
                        val missing = uiState.photos.filter { it.dateMillis == null }
                        if (missing.isNotEmpty()) {
                            TextButton(onClick = { onStartEditDate(missing.first()) }) {
                                Text(if (isHindi) "तारीख जाँचें (${missing.size})" else "Check dates (${missing.size})", color = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (uiState.photos.size > 1) {
                            Text(if (total > 1) {
                                if (isHindi) "पेज बदलने के लिए फोटो किनारे पर रोकें" else "Hold photo at edge to turn page"
                            } else if (isHindi) "क्रम बदलने के लिए फोटो दबाकर खींचें" else "Hold and drag a photo to swap",
                                style = MaterialTheme.typography.labelMedium)
                        }
                        if (uiState.isExporting) CircularProgressIndicator(Modifier.size(20.dp))
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                                .clickable(enabled = !uiState.isLoading, role = androidx.compose.ui.semantics.Role.Button) { settings = true }
                                .heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Tune, null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f)) {
                                Text(if (isHindi) "पेज और PDF सेटिंग्स" else "Pages and PDF settings",
                                    fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(if (isHindi) uiState.exportQuality.labelHi else uiState.exportQuality.labelEn,
                                    style = MaterialTheme.typography.labelSmall)
                            }
                            Text(uiState.progress, fontSize = 15.sp)
                            Icon(Icons.Default.ExpandMore, contentDescription = if (isHindi) "सेटिंग्स खोलें" else "Open settings", tint = MaterialTheme.colorScheme.primary)
                        }
                        if (!uiState.isExporting && uiState.generatedPdfFile == null && uiState.photos.isNotEmpty()) {
                            TextButton(onRetry) { Text(if (isHindi) "फिर कोशिश करें" else "Retry") }
                        }
                    }

                    // Primary Row: Download PDF & Save Image (Both prominent + Open after save)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 1. Download PDF Button (Saves and opens immediately)
                        Button(
                            onClick = {
                                requestSave(true)
                            },
                            enabled = uiState.generatedPdfFile != null && !uiState.isExporting,
                            contentPadding = PaddingValues(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = PoshanStrings.downloadPdf(isHindi),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Save every page to Gallery.
                        FilledTonalButton(
                            onClick = {
                                requestSave(false)
                            },
                            enabled = !savingImages && !uiState.isLoading && uiState.photos.isNotEmpty() && !uiState.isExporting,
                            contentPadding = PaddingValues(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (savingImages) "$savedPages / $total" else if (total == 1) PoshanStrings.saveImage(isHindi) else if (isHindi) "$total इमेज सहेजें" else "Save $total images",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Secondary Row: WhatsApp Share & Direct Print Spooler
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val pdf = uiState.generatedPdfFile
                                if (pdf != null && pdf.exists()) {
                                    ExportHelper.shareToWhatsApp(context, pdf)
                                } else {
                                    Toast.makeText(context, PoshanStrings.preparingPdf(isHindi), Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = uiState.generatedPdfFile != null && !uiState.isExporting,
                            contentPadding = PaddingValues(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFF25D366).copy(alpha = 0.16f),
                                contentColor = Color(0xFF1B8A44)
                            )
                        ) {
                            Icon(imageVector = Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = PoshanStrings.whatsApp(isHindi), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }

                        FilledTonalButton(
                            onClick = {
                                val pdf = uiState.generatedPdfFile
                                if (pdf != null && pdf.exists()) {
                                    ExportHelper.printDocument(context, pdf)
                                } else {
                                    Toast.makeText(context, PoshanStrings.preparingPdf(isHindi), Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = uiState.generatedPdfFile != null && !uiState.isExporting,
                            contentPadding = PaddingValues(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = PoshanStrings.print(isHindi), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        }
                    }
                }
            }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = PoshanStrings.a4Title(isHindi),
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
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
                    // Add Photo Button: Allows appending photos to current A4 sheet
                    IconButton(
                        enabled = !uiState.isLoading,
                        onClick = { addPhotosPickerLauncher.launch("image/*") }
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = if (isHindi) "फोटो जोड़ें" else "Add Photo",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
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
                            onResetSort()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = PoshanStrings.resetTooltip(isHindi),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(innerPadding)) {
            val side = maxWidth >= 720.dp || (maxWidth >= 480.dp && maxHeight < 400.dp)
            val panelHeight = maxHeight * 0.48f
            val panelWidth = (maxWidth * 0.42f).coerceAtMost(380.dp)
            val page: @Composable (Modifier) -> Unit = { area ->
        Box(
            modifier = area
                .clipToBounds()
                .background(if (uiState.isDarkTheme) Color(0xFF14181B) else Color(0xFFE2E7EB))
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
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Keep paper constraints stable so pointerInput survives the toolbar change.
                    Box(Modifier.fillMaxWidth().height(62.dp), contentAlignment = Alignment.Center) {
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
                                            (if (isHindi) "हटाने के लिए यहाँ लाएँ" else "Drag here to Remove"),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                            }
                        }

                        // Layout Presets Row (Justified / Left / Center / Right)
                        if (draggedIndex == -1) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (uiState.isDarkTheme) Color(0xFF1E2429) else Color(0xFFF0F4F8),
                                tonalElevation = 2.dp,
                                shadowElevation = 2.dp,
                                border = BorderStroke(1.dp, if (uiState.isDarkTheme) Color(0xFF333D45) else Color(0xFFCFD8DC)),
                                modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val presets = listOf(
                                        Triple(LayoutPreset.JUSTIFIED, if (isHindi) "ग्रिड" else "Grid", Icons.Default.GridView),
                                        Triple(LayoutPreset.COMPACT, if (isHindi) "सटा हुआ" else "Compact", Icons.Default.ViewCompact),
                                        Triple(LayoutPreset.LEFT, if (isHindi) "बाएं" else "Left", Icons.AutoMirrored.Filled.FormatAlignLeft),
                                        Triple(LayoutPreset.CENTER, if (isHindi) "मध्य" else "Center", Icons.Default.FormatAlignCenter),
                                        Triple(LayoutPreset.RIGHT, if (isHindi) "दाएं" else "Right", Icons.AutoMirrored.Filled.FormatAlignRight)
                                    )

                                    presets.forEach { (preset, label, icon) ->
                                        val isSelected = uiState.layoutPreset == preset
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.Transparent
                                            },
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { onSelectLayoutPreset(preset) }
                                        ) {
                                            Row(
                                                modifier = Modifier.heightIn(min = 46.dp).padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = label,
                                                    tint = if (isSelected) Color.White else (if (uiState.isDarkTheme) Color.LightGray else Color(0xFF546E7A)),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = label,
                                                    fontSize = 15.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) Color.White else (if (uiState.isDarkTheme) Color.LightGray else Color(0xFF546E7A))
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                    }
                    if (total > 1) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            TextButton({ selectedPage = pageIndex - 1 }, enabled = pageIndex > 0) {
                                Text(if (isHindi) "पिछला" else "Previous", fontSize = 16.sp)
                            }
                            Text("${pageIndex + 1} / $total", fontSize = 17.sp)
                            TextButton({ selectedPage = pageIndex + 1 }, enabled = pageIndex + 1 < total) {
                                Text(if (isHindi) "अगला" else "Next", fontSize = 16.sp)
                            }
                        }
                    }
                    // A4 Paper Sheet (Canvas with true 1:1.414 ratio)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(0.94f)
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
                                BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(top = lineHeight * options.lines.size).then(dragModifier)) {
                                    val paperWidth = maxWidth
                                    val paperHeight = maxHeight

                                    // Render each photo slot
                                    visible.forEachIndexed { index, photo ->
                                        if (index < plan.cells.size) {
                                            val cell = plan.cells[index]
                                            val normLeft = cell.contentBounds.left / plan.pageWidth
                                            val normTop = cell.contentBounds.top / plan.pageHeight
                                            val normWidth = cell.contentBounds.width / plan.pageWidth
                                            val normHeight = cell.contentBounds.height / plan.pageHeight

                                            val slotX = paperWidth * normLeft
                                            val slotY = paperHeight * normTop
                                            val slotW = paperWidth * normWidth
                                            val slotH = paperHeight * normHeight

                                            val isBeingDragged = (draggedIndex == pageStart + index)
                                            val isHoveredTarget = (hoveredTargetIndex == pageStart + index && draggedIndex != -1 && draggedIndex != pageStart + index)

                                            val slotBorderWidth by animateDpAsState(
                                                targetValue = when {
                                                    isHoveredTarget -> 3.dp
                                                    isBeingDragged -> 1.5.dp
                                                    else -> 1.dp
                                                },
                                                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                                label = "slotBorderWidth"
                                            )
                                            val slotBorderColor by animateColorAsState(
                                                targetValue = when {
                                                    isHoveredTarget -> Color(0xFF00C853)
                                                    isBeingDragged -> Color.Gray
                                                    else -> Color(0x33000000)
                                                },
                                                animationSpec = tween(120),
                                                label = "slotBorderColor"
                                            )

                                            Box(
                                                modifier = Modifier
                                                    .offset(x = slotX, y = slotY)
                                                    .size(width = slotW, height = slotH)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color(0xFFFAFAFA))
                                                    .border(
                                                        width = slotBorderWidth,
                                                        color = slotBorderColor,
                                                        shape = RoundedCornerShape(4.dp)
                                                    )
                                                    .graphicsLayer {
                                                        alpha = if (isBeingDragged) 0.3f else 1.0f
                                                    }
                                                    // Tap photo to open in Full Screen Viewer
                                                    .pointerInput(photo.id) {
                                                        detectTapGestures(
                                                            onTap = {
                                                                if (draggedIndex == -1) {
                                                                    fullScreenPhotoId = photo.id
                                                                }
                                                            }
                                                        )
                                                    }
                                            ) {
                                                // Zero-crop photo with smooth crossfade
                                                AsyncImage(
                                                    model = ImageRequest.Builder(LocalContext.current)
                                                        .data(photo.uri)
                                                        .crossfade(!lowRam)
                                                        .build(),
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize()
                                                )

                                                // Clean Header Overlay: Slot Badge (#1) + Date + Quick Delete
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .align(Alignment.TopCenter)
                                                        .background(Color.Black.copy(alpha = 0.72f))
                                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        ) {
                                                            // Position Badge (#1, #2...)
                                                            Surface(
                                                                color = MaterialTheme.colorScheme.primary,
                                                                shape = RoundedCornerShape(3.dp)
                                                            ) {
                                                                Text(
                                                                    text = "#${pageStart + index + 1}",
                                                                    color = Color.White,
                                                                    fontWeight = FontWeight.Bold,
                                                                    fontSize = 9.sp,
                                                                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                                                )
                                                            }

                                                            // Date (Direct tap to edit date)
                                                            Surface(
                                                                color = Color(0x44000000),
                                                                shape = RoundedCornerShape(4.dp),
                                                                border = BorderStroke(0.5.dp, Color(0x66FFEB3B)),
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(4.dp))
                                                                    .clickable { onStartEditDate(photo) }
                                                            ) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                                ) {
                                                                    Text(
                                                                        text = if (photo.dateMillis == null) (if (isHindi) "तारीख जाँचें" else "Check date") else PhotoItem.formatDateOnly(photo.dateMillis),
                                                                        color = Color(0xFFFFEB3B),
                                                                        fontWeight = FontWeight.Bold,
                                                                        fontSize = 9.sp,
                                                                        maxLines = 1
                                                                    )
                                                                }
                                                            }
                                                        }

                                                        // Quick Delete (Circle Red Close button)
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = Color(0xFFD32F2F),
                                                            modifier = Modifier
                                                                .size(16.dp)
                                                                .clickable { photoIndexToDelete = pageStart + index }
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Close,
                                                                contentDescription = if (isHindi) "फोटो हटाएँ" else "Remove photo",
                                                                tint = Color.White,
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .padding(2.dp)
                                                                )
                                                        }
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

                                    // Elevated Floating Dragged Item Preview
                                    val activeDraggedPhoto = uiState.photos.getOrNull(draggedIndex)
                                    if (activeDraggedPhoto != null) {
                                        val slotW = paperWidth * .28f
                                        val slotH = paperHeight * .24f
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
                                                    scaleX = if (isHoveringDeleteZone) 0.85f else 1.08f
                                                    scaleY = if (isHoveringDeleteZone) 0.85f else 1.08f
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
                    Text(uiState.loadingMessage, Modifier.padding(12.dp))
                }
            } else if (side) {
                Row(Modifier.fillMaxSize()) {
                    page(Modifier.weight(1f).fillMaxSize())
                    Box(Modifier.width(panelWidth)) { controls() }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    page(Modifier.weight(1f).fillMaxWidth())
                    Box(Modifier.heightIn(max = panelHeight)) { controls() }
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
