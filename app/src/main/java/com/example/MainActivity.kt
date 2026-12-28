package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.PendingImageTarget
import com.example.ui.StudioEvent
import com.example.ui.StudioScreen
import com.example.ui.StudioViewModel
import com.example.ui.theme.RigForgeTheme

class MainActivity : ComponentActivity() {
    private val viewModel: StudioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RigForgeTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }
                var manifestPreview by remember { mutableStateOf<Pair<String, String>?>(null) }
                var pendingSceneExport by remember { mutableStateOf(false) }

                // Zero-permission SAF image picker supporting transparent PNG files cleanly
                val imagePickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    if (uri != null) {
                        viewModel.handlePickedImage(uri)
                    }
                }

                // Zero-permission SAF ZIP export launcher
                val exportZipLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("application/zip"),
                ) { uri ->
                    if (uri != null) {
                        viewModel.exportCurrentPackToUri(uri, isScene = pendingSceneExport)
                    }
                }

                // Zero-permission SAF ZIP import launcher
                val importZipLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    if (uri != null) {
                        viewModel.importPackFromUri(uri)
                    }
                }

                LaunchedEffect(Unit) {
                    viewModel.events.collect { event ->
                        when (event) {
                            is StudioEvent.Toast -> snackbarHostState.showSnackbar(event.message)
                            is StudioEvent.ShowManifestPreview -> manifestPreview = event.title to event.json
                            is StudioEvent.ShareZipFile -> {
                                val contentUri = FileProvider.getUriForFile(
                                    this@MainActivity,
                                    "${packageName}.fileprovider",
                                    event.file,
                                )
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/zip"
                                    putExtra(Intent.EXTRA_STREAM, contentUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                startActivity(Intent.createChooser(shareIntent, "Share ${event.title}"))
                            }
                        }
                    }
                }

                StudioScreen(
                    state = state,
                    assetStore = viewModel.assetStore,
                    snackbarHostState = snackbarHostState,
                    manifestPreview = manifestPreview,
                    onDismissManifestPreview = { manifestPreview = null },
                    viewModel = viewModel,
                    onPickImage = { target: PendingImageTarget ->
                        viewModel.setPendingImageTarget(target)
                        imagePickerLauncher.launch(arrayOf("image/png", "image/*"))
                    },
                    onExportZip = { isScene ->
                        pendingSceneExport = isScene
                        exportZipLauncher.launch(viewModel.suggestedExportFileName(isScene))
                    },
                    onShareZip = { isScene ->
                        viewModel.shareCurrentPack(isScene)
                    },
                    onImportZip = {
                        importZipLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                    },
                )
            }
        }
    }
}
