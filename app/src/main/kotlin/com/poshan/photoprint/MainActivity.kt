package com.poshan.photoprint

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poshan.photoprint.ui.PoshanViewModel
import com.poshan.photoprint.ui.theme.PoshanPhotoPrintTheme

class MainActivity : ComponentActivity() {

    private val sharedUrisState = mutableStateOf<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null || savedInstanceState.getBoolean("pendingShare")) handleIncomingIntent(intent)

        setContent {
            val viewModel: PoshanViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsState()

            PoshanPhotoPrintTheme(darkTheme = uiState.isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SideEffect {
                        val bars = WindowCompat.getInsetsController(window, window.decorView)
                        bars.isAppearanceLightStatusBars = !uiState.isDarkTheme
                        if (Build.VERSION.SDK_INT >= 26) bars.isAppearanceLightNavigationBars = !uiState.isDarkTheme
                    }
                    Box(Modifier.fillMaxSize().safeDrawingPadding().clipToBounds()) {
                        MainNavigation(sharedUris = sharedUrisState.value, viewModel = viewModel,
                            onConsumed = { sharedUrisState.value = emptyList() })
                        if (uiState.languageChosen && !uiState.isLoading && !uiState.isExporting) {
                            UpdatePrompt(uiState.isHindi)
                        }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("pendingShare", sharedUrisState.value.isNotEmpty())
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        val type = intent.type ?: ""
        if (!type.startsWith("image/")) return

        val uris = mutableListOf<Uri>()
        if (Intent.ACTION_SEND == action) {
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            uri?.let { uris.add(it) }
        } else if (Intent.ACTION_SEND_MULTIPLE == action) {
            val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
            }
            list?.let { uris.addAll(it.filterNotNull()) }
        }

        if (uris.isNotEmpty()) {
            sharedUrisState.value = uris
        }
    }
}
