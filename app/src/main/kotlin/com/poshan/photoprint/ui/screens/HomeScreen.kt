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
    val action = Modifier.fillMaxWidth().heightIn(min = 62.dp)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onToggleLanguage, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (hi) "English" else "हिन्दी", fontSize = 18.sp)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onToggleTheme) {
                    Icon(if (uiState.isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                        if (hi) "हल्का या गहरा रंग चुनें" else "Switch light or dark theme")
                }
            }
            Text(PoshanStrings.appTitle(hi), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(44.dp))
                    Text(if (hi) "नई रिपोर्ट बनाएँ" else "Create a report", fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
                    Text(if (hi) "फोटो चुनें। हम तारीख के हिसाब से उन्हें पन्नों पर लगा देंगे।" else
                        "Choose photos. We’ll arrange them by date across A4 pages.", fontSize = 18.sp, lineHeight = 27.sp)
                    Button({ picker.launch("image/*") }, action, enabled = !uiState.isLoading) {
                        Text(if (hi) "फोटो चुनें" else "Choose photos", fontSize = 20.sp)
                    }
                }
            }
            if (count > 0) FilledTonalButton(onResume, action, enabled = !uiState.isLoading) {
                Text(if (hi) "पिछला काम जारी रखें ($count फोटो)" else "Continue editing ($count photos)", fontSize = 18.sp)
            }
            OutlinedButton(onNavigateToSavedReports, action, enabled = !uiState.isLoading) {
                Text(if (hi) "मेरी रिपोर्ट (${uiState.savedReports.size})" else "My reports (${uiState.savedReports.size})", fontSize = 18.sp)
            }
            if (uiState.isLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(uiState.loadingMessage)
            }
        }
    }
}
