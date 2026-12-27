package com.poshan.photoprint.ui.screens

import androidx.compose.material3.DatePicker
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import java.util.Calendar
import java.util.TimeZone
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DatePickerState
import androidx.compose.runtime.remember
import java.util.Locale
import androidx.compose.runtime.Composable
import com.poshan.photoprint.core.model.PhotoItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateEditDialog(
    photo: PhotoItem,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (newDateMillis: Long) -> Unit
) {
    val initialDate = photo.dateMillis ?: System.currentTimeMillis()
    val local = Calendar.getInstance().apply { timeInMillis = initialDate }
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }
    val datePickerState = remember(photo.id, isHindi) { DatePickerState(
        yearRange = 1900..2199,
        locale = if (isHindi) Locale.forLanguageTag("hi-IN") else Locale.ENGLISH,
        initialSelectedDateMillis = utc.timeInMillis,
        initialDisplayedMonthMillis = utc.timeInMillis
    ) }

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    utc.timeInMillis = datePickerState.selectedDateMillis ?: utc.timeInMillis
                    local.set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
                    onConfirm(local.timeInMillis)
                }
            ) {
                Text(if (isHindi) "सहेजें" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isHindi) "रद्द करें" else "Cancel")
            }
        }
    ) {
        DatePicker(state = datePickerState, title = {
            Text(if (isHindi) "रिपोर्ट की तारीख • असली फोटो नहीं बदलेगी" else "Report date • Original photo stays unchanged",
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        }, headline = {
            val display = java.text.SimpleDateFormat("EEEE, d MMM yyyy", if (isHindi) Locale.forLanguageTag("hi-IN") else Locale.ENGLISH)
            display.timeZone = TimeZone.getTimeZone("UTC")
            Text(display.format(java.util.Date(datePickerState.selectedDateMillis ?: utc.timeInMillis)),
                Modifier.padding(horizontal = 20.dp), style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        }, showModeToggle = false,
            modifier = Modifier.verticalScroll(rememberScrollState()))
    }
}
