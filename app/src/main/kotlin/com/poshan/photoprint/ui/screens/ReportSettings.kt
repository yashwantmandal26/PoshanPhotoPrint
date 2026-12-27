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

@Composable
fun ReportSettings(hi: Boolean, initial: ReportOptions, mode: ExportQuality,
                   dismiss: () -> Unit, save: (ReportOptions, ExportQuality) -> Unit) {
    var count by rememberSaveable { mutableIntStateOf(initial.perPage) }
    var quality by rememberSaveable { mutableStateOf(mode) }
    var sort by rememberSaveable { mutableStateOf(initial.sortOrder) }
    AlertDialog(onDismissRequest = dismiss,
        title = { Text(if (hi) "रिपोर्ट सेटिंग्स" else "Report settings") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (hi) "PDF गुणवत्ता / आकार" else "PDF quality / size", fontSize = 17.sp)
                ExportQuality.entries.forEach { q ->
                    FilterChip(quality == q, { quality = q },
                        { Text(if (hi) q.labelHi else q.labelEn, fontSize = 15.sp) },
                        Modifier.fillMaxWidth().heightIn(min = 48.dp))
                }
                Text(if (hi) "कंप्रेस्ड में पूरी PDF और हर इमेज 2 MB तक। ओरिजिनल में 300 DPI और कोई सीमा नहीं।"
                    else "Compressed limits the entire PDF and each saved image to 2 MB. Original uses 300 DPI with no size limit.",
                    style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text(if (hi) "फोटो क्रम" else "Photo sorting", fontSize = 17.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PhotoSortOrder.entries.forEach { order ->
                        FilterChip(sort == order, { sort = order },
                            { Text(if (hi) order.labelHi else order.labelEn, fontSize = 12.sp) },
                            Modifier.weight(1f).heightIn(min = 48.dp))
                    }
                }
                Text(if (hi) "तारीख न मिलने पर फोटो अंत में रहेंगी।"
                    else "Unknown dates stay last. None keeps the current order.",
                    style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text(if (hi) "हर पेज पर फोटो" else "Photos per page", fontSize = 17.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    (if (initial.perPage == 1) listOf(1, 4, 6, 8) else listOf(4, 6, 8)).forEach { n ->
                        FilterChip(count == n, { count = n }, { Text("$n", fontSize = 18.sp) }, Modifier.heightIn(min = 48.dp))
                    }
                }
            }
        },
        confirmButton = { Button({ save(initial.copy(perPage = count, sortOrder = sort), quality) }) {
            Text(if (hi) "लागू करें" else "Apply") } },
        dismissButton = { TextButton(dismiss) { Text(if (hi) "रद्द करें" else "Cancel") } })
}
