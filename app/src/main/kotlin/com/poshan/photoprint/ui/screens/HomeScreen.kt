package com.poshan.photoprint.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poshan.photoprint.ui.PoshanStrings
import com.poshan.photoprint.ui.PoshanUiState

@Composable
fun LanguageChoice(choose: (Boolean) -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("पोषण फोटो प्रिंट", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("अपनी भाषा चुनें", fontSize = 22.sp)
            Text("Choose your language", fontSize = 18.sp)
            Button({ choose(true) }, Modifier.fillMaxWidth().heightIn(min = 64.dp)) { Text("हिन्दी", fontSize = 22.sp) }
            OutlinedButton({ choose(false) }, Modifier.fillMaxWidth().heightIn(min = 64.dp)) { Text("English", fontSize = 22.sp) }
        }
    }
}

@Composable
fun HomeScreen(
    uiState: PoshanUiState,
    onResume: () -> Unit,
    onPhotosSelected: (List<Uri>) -> Unit,
    onNavigateToSavedReports: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val hi = uiState.isHindi
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) {
        if (it.isNotEmpty()) onPhotosSelected(it)
    }
    val count = uiState.photos.size.takeIf { it > 0 } ?: uiState.draft?.photoCount ?: 0
    val action = Modifier.fillMaxWidth().heightIn(min = 60.dp)
    val shape = RoundedCornerShape(16.dp)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(PoshanStrings.appTitle(hi), Modifier.weight(1f), fontWeight = FontWeight.Bold,
                    fontSize = 21.sp, lineHeight = 27.sp)
                TextButton(onClick = onToggleLanguage) { Text(if (hi) "English" else "हिन्दी", fontSize = 17.sp) }
                IconButton(onClick = onToggleTheme) {
                    Icon(if (uiState.isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                        if (hi) "हल्का या गहरा रंग चुनें" else "Switch theme")
                }
            }
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            Text(if (hi) "फोटो से रिपोर्ट बनाएँ" else "Make a photo report",
                fontSize = 25.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
            Text(if (hi) "फोटो चुनें। वे तारीख के हिसाब से A4 पेज पर लग जाएँगी।"
                else "Choose photos to arrange them by date on A4 pages.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 17.sp, lineHeight = 25.sp)
            Spacer(Modifier.height(4.dp))
            Button({ picker.launch("image/*") }, action, enabled = !uiState.isLoading, shape = shape) {
                Icon(Icons.Default.AddPhotoAlternate, null)
                Spacer(Modifier.width(12.dp))
                Text(if (hi) "फोटो चुनें" else "Choose photos", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onNavigateToSavedReports, action, enabled = !uiState.isLoading, shape = shape) {
                Icon(Icons.Default.FolderOpen, null)
                Spacer(Modifier.width(12.dp))
                Text(if (hi) "मेरी रिपोर्ट" else "My reports", fontSize = 18.sp)
                if (uiState.savedReports.isNotEmpty()) Text("  (${uiState.savedReports.size})", fontSize = 17.sp)
            }
            if (uiState.isLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(uiState.loadingMessage)
            } else if (count > 0) {
                Spacer(Modifier.height(6.dp))
                Surface(onClick = onResume, shape = shape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.History, null)
                        Column(Modifier.weight(1f)) {
                            Text(if (hi) "पिछली रिपोर्ट जारी रखें" else "Continue last report",
                                fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                            Text(if (hi) "$count फोटो" else "$count photos", fontSize = 15.sp)
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
                    }
                }
            }
        }
    }
}
