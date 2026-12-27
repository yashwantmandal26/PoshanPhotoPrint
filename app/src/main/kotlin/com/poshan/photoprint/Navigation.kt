package com.poshan.photoprint

import android.net.Uri
import androidx.compose.ui.graphics.graphicsLayer
import com.poshan.photoprint.ui.screens.LanguageChoice
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.poshan.photoprint.ui.PoshanViewModel
import com.poshan.photoprint.ui.screens.A4PreviewScreen
import com.poshan.photoprint.ui.screens.DateEditDialog
import com.poshan.photoprint.ui.screens.HomeScreen
import com.poshan.photoprint.ui.screens.ImageCropDialog
import com.poshan.photoprint.ui.screens.SavedReportsScreen

enum class PoshanScreen {
    HOME,
    PREVIEW,
    SAVED_REPORTS
}

@Composable
fun MainNavigation(
    sharedUris: List<Uri> = emptyList(),
    onConsumed: () -> Unit = {},
    viewModel: PoshanViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var currentScreen by rememberSaveable { mutableStateOf(PoshanScreen.HOME) }

    LaunchedEffect(Unit) {
        viewModel.initLanguage(context)
        viewModel.loadSavedReports(context)
        if (currentScreen == PoshanScreen.PREVIEW && uiState.photos.isEmpty() && !uiState.isLoading)
            currentScreen = PoshanScreen.HOME
    }

    if (!uiState.languageChosen) {
        LanguageChoice { viewModel.toggleLanguage(context, it) }
        return
    }

    // Direct launch into A4 Screen when photos are shared from phone Gallery
    LaunchedEffect(sharedUris) {
        if (sharedUris.isNotEmpty()) {
            if (uiState.photos.isEmpty()) viewModel.loadSelectedPhotos(context, sharedUris)
            else viewModel.addPhotosToCurrentReport(context, sharedUris)
            onConsumed()
            currentScreen = PoshanScreen.PREVIEW
        }
    }

    val screen = currentScreen
    val entry = androidx.compose.runtime.remember(screen) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(screen) { entry.animateTo(1f, androidx.compose.animation.core.tween(190)) }
    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.graphicsLayer {
        alpha = .55f + .45f * entry.value
        translationY = (1f - entry.value) * 10f * density
    }) {
        when (screen) {
            PoshanScreen.HOME -> {
                HomeScreen(
                    uiState = uiState,
                    onResume = {
                        if (uiState.photos.isEmpty()) uiState.draft?.let { viewModel.loadReportForEditing(context, it) }
                        currentScreen = PoshanScreen.PREVIEW
                    },
                    onPhotosSelected = { uris ->
                        // Direct sort & immediately display A4 Sheet!
                        viewModel.loadSelectedPhotos(context, uris)
                        currentScreen = PoshanScreen.PREVIEW
                    },
                    onNavigateToSavedReports = {
                        currentScreen = PoshanScreen.SAVED_REPORTS
                    },
                    onToggleLanguage = {
                        viewModel.toggleLanguage(context)
                    },
                    onToggleTheme = {
                        viewModel.toggleTheme(context)
                    }
                )
            }

            PoshanScreen.PREVIEW -> {
                BackHandler {
                    currentScreen = PoshanScreen.HOME
                }

                A4PreviewScreen(
                    uiState = uiState,
                    onBack = { currentScreen = PoshanScreen.HOME },
                    onConfigure = { options, quality, preset -> viewModel.configure(context, options, quality, preset) },
                    onUndo = { viewModel.history(context, false) },
                    onRedo = { viewModel.history(context, true) },
                    onResetSort = { viewModel.resetToDefaultSort(context) },
                    onSwapPhotos = { a, b -> viewModel.swapPhotos(a, b, context) },
                    onReplaceSinglePhoto = { index, uri -> viewModel.replaceSinglePhoto(context, index, uri) },
                    onRemovePhoto = { index -> viewModel.removePhoto(index, context) },
                    onAddPhotos = { uris -> viewModel.addPhotosToCurrentReport(context, uris) },
                    onStartCrop = { photo -> viewModel.startCroppingPhoto(photo) },
                    onRetry = { viewModel.generateA4Files(context) },
                    onStartEditDate = { photo -> viewModel.startEditingDate(photo) },
                    onClearSnackbar = { viewModel.clearSnackbar() }
                )
            }

            PoshanScreen.SAVED_REPORTS -> {
                BackHandler {
                    currentScreen = PoshanScreen.HOME
                }

                SavedReportsScreen(
                    reports = uiState.savedReports,
                    isHindi = uiState.isHindi,
                    onBack = { currentScreen = PoshanScreen.HOME },
                    onOpenReport = { report ->
                        viewModel.loadReportForEditing(context, report)
                        currentScreen = PoshanScreen.PREVIEW
                    },
                    onDeleteReport = { id -> viewModel.deleteSavedReport(context, id) }
                )
            }
        }
    }

    // Modal Date Editor Dialog
    uiState.editingPhoto?.let { photoToEdit ->
        DateEditDialog(
            photo = photoToEdit,
            isHindi = uiState.isHindi,
            onDismiss = { viewModel.cancelEditingDate() },
            onConfirm = { newDateMillis ->
                viewModel.applyDateChange(photoToEdit.id, newDateMillis)
                viewModel.generateA4Files(context)
            }
        )
    }

    // Modal Image Cropper Dialog
    uiState.croppingPhoto?.let { photoToCrop ->
        ImageCropDialog(
            photo = photoToCrop,
            isHindi = uiState.isHindi,
            onDismiss = { viewModel.cancelCroppingPhoto() },
            onConfirmCrop = { newUri ->
                viewModel.applyCroppedPhoto(context, photoToCrop.id, newUri)
            }
        )
    }
}
