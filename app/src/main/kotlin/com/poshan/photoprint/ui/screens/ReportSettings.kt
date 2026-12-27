package com.poshan.photoprint.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poshan.photoprint.core.generator.ExportQuality
import com.poshan.photoprint.core.model.PhotoSortOrder
import com.poshan.photoprint.core.model.ReportOptions

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.poshan.photoprint.core.layout.LayoutPreset
import com.poshan.photoprint.core.model.PhotoItem

@Composable
fun PageChoices(hi: Boolean, selected: Int, select: (Int) -> Unit) {
    Row(Modifier.widthIn(max = 500.dp).fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(if (hi) "फोटो / पेज" else "Photos / page", Modifier.weight(1f), maxLines = 2,
            fontSize = 15.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp)
        for (n in listOf(4, 6, 8)) {
            Surface(selected = selected == n, onClick = { select(n) }, shape = RoundedCornerShape(12.dp),
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                color = if (selected == n) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant) {
                Box(contentAlignment = Alignment.Center) { Text("$n", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReportSettings(hi: Boolean, initial: ReportOptions, mode: ExportQuality, preset: LayoutPreset,
                   dismiss: () -> Unit, save: (ReportOptions, ExportQuality, LayoutPreset) -> Unit) {
    var count by rememberSaveable { mutableIntStateOf(initial.perPage) }
    var quality by rememberSaveable { mutableStateOf(mode) }
    var sort by rememberSaveable { mutableStateOf(initial.sortOrder) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf(initial.title) }
    var centre by rememberSaveable { mutableStateOf(initial.centre) }
    var worker by rememberSaveable { mutableStateOf(initial.worker) }
    var code by rememberSaveable { mutableStateOf(initial.code) }
    var month by rememberSaveable { mutableStateOf(initial.month) }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (hi) "रिपोर्ट सेटिंग्स" else "Report settings", Modifier.weight(1f),
                    fontWeight = FontWeight.Bold, fontSize = 21.sp)
                IconButton(dismiss) { Icon(Icons.Default.Close, if (hi) "बंद करें" else "Close") }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PageChoices(hi, count) { count = it }
                if (initial.perPage == 1) Choice(count == 1, if (hi) "एक पेज पर एक फोटो" else "One photo per page") { count = 1 }
                Heading(if (hi) "फोटो का क्रम" else "Photo order")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PhotoSortOrder.entries.forEach { item ->
                        Choice(sort == item, if (hi) item.labelHi else item.labelEn) { sort = item }
                    }
                }
                Heading(if (hi) "PDF और इमेज" else "PDF and images")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Choice(quality == ExportQuality.COMPRESSED, if (hi) "सामान्य · 2 MB तक" else "Compressed · up to 2 MB") { quality = ExportQuality.COMPRESSED }
                    Choice(quality == ExportQuality.ORIGINAL, if (hi) "ओरिजिनल" else "Original") { quality = ExportQuality.ORIGINAL }
                }
                Text(if (quality == ExportQuality.COMPRESSED) {
                    if (hi) "पूरी PDF और हर इमेज 2 MB तक।" else "Up to 2 MB for the PDF and each image."
                } else if (hi) "300 DPI प्रिंट। फ़ाइल बड़ी हो सकती है।" else "300 DPI print. Files may be large.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider()
                TextButton({ expanded = !expanded }, Modifier.fillMaxWidth()) {
                    Text(if (hi) "रिपोर्ट का नाम और विवरण" else "Report name and details", Modifier.weight(1f), fontSize = 17.sp)
                    Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                }
                androidx.compose.animation.AnimatedVisibility(visible = expanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (hi) "जो भरेंगे वही हर पेज पर छपेगा।" else "Filled details print on every page.")
                    Detail(title, if (hi) "रिपोर्ट का नाम" else "Report name") { title = it }
                    Detail(centre, if (hi) "केंद्र का नाम" else "Centre name") { centre = it }
                    Detail(code, if (hi) "केंद्र कोड" else "Centre code") { code = it }
                    Detail(worker, if (hi) "कार्यकर्ता का नाम" else "Worker name") { worker = it }
                    Detail(month, if (hi) "महीना और साल" else "Month and year") { month = it }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(dismiss, Modifier.weight(1f).heightIn(min = 48.dp)) { Text(if (hi) "रद्द करें" else "Cancel") }
                Button({ save(initial.copy(title = title.trim(), centre = centre.trim(), code = code.trim(),
                    worker = worker.trim(), month = month.trim(), perPage = count, sortOrder = sort), quality, preset) },
                    Modifier.weight(1f).heightIn(min = 48.dp)) { Text(if (hi) "लागू करें" else "Apply", fontSize = 17.sp) }
            }
        }
    }
}

@Composable private fun Heading(label: String) {
    Text(label, Modifier.padding(top = 6.dp), fontWeight = FontWeight.Bold, fontSize = 17.sp)
}

@Composable private fun Detail(value: String, label: String, change: (String) -> Unit) {
    OutlinedTextField(value, { change(it.take(48)) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) })
}

@Composable private fun Choice(active: Boolean, label: String, choose: () -> Unit) {
    FilterChip(active, choose, { Text(label, fontSize = 15.sp) }, Modifier.heightIn(min = 48.dp),
        leadingIcon = if (active) { { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) } } else null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoActions(hi: Boolean, photo: PhotoItem, number: Int, canSwap: Boolean, dismiss: () -> Unit,
    view: () -> Unit, editDate: () -> Unit, crop: () -> Unit, replace: () -> Unit,
    swap: () -> Unit, remove: () -> Unit) {
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                coil.compose.AsyncImage(photo.uri, null, Modifier.size(52.dp))
                Text(if (hi) "फोटो $number" else "Photo $number", Modifier.weight(1f).padding(start = 12.dp),
                    fontSize = 20.sp, fontWeight = FontWeight.Bold)
                IconButton(dismiss) { Icon(Icons.Default.Close, if (hi) "बंद करें" else "Close") }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SheetAction(Icons.Default.ZoomIn, if (hi) "बड़ा करके देखें" else "View full photo", view)
            val date = photo.dateMillis?.let { " · " + PhotoItem.formatDateOnly(it) }.orEmpty()
            SheetAction(Icons.Default.CalendarMonth, (if (hi) "रिपोर्ट की तारीख" else "Report date") + date, editDate)
            if (canSwap) SheetAction(Icons.Default.SwapHoriz, if (hi) "जगह बदलें" else "Swap position", swap)
            SheetAction(Icons.Default.Crop, if (hi) "फोटो काटें" else "Crop photo", crop)
            SheetAction(Icons.Default.AddPhotoAlternate, if (hi) "दूसरी फोटो लगाएँ" else "Replace photo", replace)
            HorizontalDivider()
            SheetAction(Icons.Default.DeleteOutline, if (hi) "रिपोर्ट से हटाएँ" else "Remove from report", remove, true)
        }
    }
}

@Composable private fun SheetAction(icon: ImageVector, label: String, action: () -> Unit, danger: Boolean = false) {
    Surface(onClick = action, color = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) {
        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(icon, null)
            Text(label, fontSize = 17.sp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LayoutPill(hi: Boolean, current: LayoutPreset, count: Int, choose: (LayoutPreset, Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    fun label(item: LayoutPreset) = when (item) {
        LayoutPreset.JUSTIFIED -> if (hi) "ग्रिड" else "Grid"
        LayoutPreset.COMPACT -> if (hi) "पास-पास" else "Compact"
        LayoutPreset.LEFT -> if (hi) "बाएँ" else "Left"
        LayoutPreset.CENTER -> if (hi) "बीच में" else "Centre"
        LayoutPreset.RIGHT -> if (hi) "दाएँ" else "Right"
    }
    Box {
        FilledTonalButton({ expanded = true }, contentPadding = PaddingValues(horizontal = 9.dp)) {
            Icon(Icons.Default.GridView, if (hi) "लेआउट चुनें" else "Choose layout", Modifier.size(18.dp))
            Text(" " + label(current) + " · $count", fontSize = 14.sp, maxLines = 1)
            Icon(Icons.Default.ExpandMore, null, Modifier.size(18.dp))
        }
        DropdownMenu(expanded, { expanded = false }, modifier = Modifier.width(302.dp),
            shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.width(302.dp).padding(12.dp)) {
                PageChoices(hi, count) {
                    expanded = false
                    choose(current, it)
                }
                HorizontalDivider(Modifier.padding(vertical = 10.dp))
                Heading(if (hi) "फोटो की जगह" else "Photo layout")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    LayoutPreset.entries.forEach { item ->
                        Choice(current == item, label(item)) {
                            expanded = false
                            choose(item, count)
                        }
                    }
                }
            }
        }
    }
}
