package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FlutterDash
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AssetStore
import com.example.model.PartSlot
import com.example.model.PreviewAnim
import com.example.model.StudioCategory
import com.example.model.ViewSide
import com.example.ui.components.CategoryPickerDialog
import com.example.ui.components.CharacterCanvas
import com.example.ui.components.ExtraBonesPanel
import com.example.ui.components.PackSettingsPanel
import com.example.ui.components.PartsPanel
import com.example.ui.components.RigInspectorPanel
import com.example.ui.components.StudioTogglePill
import com.example.ui.components.VehicleCanvas
import com.example.ui.components.VehicleWorkbenchPanel
import com.example.ui.theme.BoneCyan
import com.example.ui.theme.PartAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary

@Composable
fun StudioScreen(
    state: StudioUiState,
    assetStore: AssetStore,
    snackbarHostState: SnackbarHostState,
    manifestPreview: Pair<String, String>?,
    onDismissManifestPreview: () -> Unit,
    viewModel: StudioViewModel,
    onPickImage: (PendingImageTarget) -> Unit,
    onExportZip: (isScene: Boolean) -> Unit,
    onShareZip: (isScene: Boolean) -> Unit,
    onImportZip: () -> Unit,
) {
    Scaffold(
        containerColor = StudioObsidian,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            StudioTopBar(
                state = state,
                onSelectCategory = viewModel::selectCategory,
                onOpenCategoryPicker = viewModel::openCategoryPicker,
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                onQuickExport = { onExportZip(false) },
            )

            if (state.isBusy) {
                LinearProgressIndicator(
                    color = BoneCyan,
                    trackColor = StudioSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                )
            }

            BoxWithConstraints(modifier = Modifier.weight(1f)) {
                val isExpanded = maxWidth >= 720.dp
                if (isExpanded) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1.25f)
                                .fillMaxHeight(),
                        ) {
                            CanvasStage(
                                state = state,
                                assetStore = assetStore,
                                viewModel = viewModel,
                            )
                        }
                        Surface(
                            color = StudioSurface,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .weight(0.95f)
                                .fillMaxHeight(),
                        ) {
                            WorkbenchArea(
                                state = state,
                                viewModel = viewModel,
                                onPickImage = onPickImage,
                                onExportZip = onExportZip,
                                onShareZip = onShareZip,
                                onImportZip = onImportZip,
                            )
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.49f),
                        ) {
                            CanvasStage(
                                state = state,
                                assetStore = assetStore,
                                viewModel = viewModel,
                            )
                        }
                        HorizontalDivider(color = StudioOutline, thickness = 1.dp)
                        Surface(
                            color = StudioSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.51f),
                        ) {
                            WorkbenchArea(
                                state = state,
                                viewModel = viewModel,
                                onPickImage = onPickImage,
                                onExportZip = onExportZip,
                                onShareZip = onShareZip,
                                onImportZip = onImportZip,
                            )
                        }
                    }
                }
            }
        }
    }

    if (manifestPreview != null) {
        AlertDialog(
            onDismissRequest = onDismissManifestPreview,
            containerColor = StudioSurfaceElevated,
            title = { Text(manifestPreview.first, color = BoneCyan, style = MaterialTheme.typography.titleMedium) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .background(StudioObsidian, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = manifestPreview.second,
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioTextPrimary,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissManifestPreview) {
                    Text(stringResource(R.string.action_close), color = BoneCyan)
                }
            },
        )
    }
    if (state.showCategoryPicker) {
        CategoryPickerDialog(
            currentCategory = state.activeCategory,
            onSelectCategory = viewModel::chooseInitialCategory,
            onDismiss = viewModel::dismissCategoryPicker,
        )
    }
}

@Composable
private fun StudioTopBar(
    state: StudioUiState,
    onSelectCategory: (StudioCategory) -> Unit,
    onOpenCategoryPicker: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onQuickExport: () -> Unit,
) {
    Surface(color = StudioSurface, tonalElevation = 4.dp) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.studio_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = StudioTextPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = StatusEmerald.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = "ZIP v4",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusEmerald,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.activeCategory.isCharacter) {
                        IconButton(onClick = onUndo, enabled = state.canUndo) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = if (state.canUndo) StudioTextPrimary else StudioTextMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = onRedo, enabled = state.canRedo) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tint = if (state.canRedo) StudioTextPrimary else StudioTextMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenCategoryPicker,
                        modifier = Modifier.testTag("open_category_picker_button"),
                    ) {
                        Icon(
                            Icons.Filled.Apps,
                            contentDescription = "Choose rig type",
                            tint = BoneCyan,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    IconButton(
                        onClick = onQuickExport,
                        modifier = Modifier.testTag("top_export_zip_button"),
                    ) {
                        Icon(
                            Icons.Filled.Archive,
                            contentDescription = stringResource(R.string.action_export_zip),
                            tint = StatusEmerald,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            // Unified Top Category Switcher: Human | Animal | Bird | Vehicle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StudioCategory.entries.forEach { cat ->
                    val selected = state.activeCategory == cat
                    val icon = when (cat) {
                        StudioCategory.HUMAN -> Icons.Filled.Person
                        StudioCategory.ANIMAL -> Icons.Filled.Pets
                        StudioCategory.BIRD -> Icons.Filled.FlutterDash
                        StudioCategory.VEHICLE -> Icons.Filled.DirectionsCar
                    }
                    Surface(
                        onClick = { onSelectCategory(cat) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) BoneCyan.copy(alpha = 0.2f) else StudioSurfaceElevated,
                        border = BorderStroke(1.dp, if (selected) BoneCyan else StudioOutline),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("category_tab_${cat.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) BoneCyan else StudioTextSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) BoneCyan else StudioTextSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = StudioOutline, thickness = 1.dp)
        }
    }
}

@Composable
private fun CanvasStage(
    state: StudioUiState,
    assetStore: AssetStore,
    viewModel: StudioViewModel,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (state.activeCategory.isCharacter) {
            CharacterCanvas(
                project = state.activeCharacter,
                viewSide = state.activeView,
                editMode = state.editMode,
                previewAnim = state.previewAnim,
                isPlaying = state.isPlaying,
                showSkeleton = state.showSkeleton,
                showPivots = state.showPivots,
                selectedPartSlot = state.selectedPartSlot,
                selectedBoneId = state.selectedBoneId,
                selectedCustomBoneId = state.selectedCustomBoneId,
                assetStore = assetStore,
                onSelectPart = viewModel::selectPart,
                onSelectBone = viewModel::selectBone,
                onSelectCustomBone = viewModel::selectCustomBone,
                onDragDelta = viewModel::applyCanvasDrag,
                onDragBoneEndpoint = viewModel::applyBoneEndpointDrag,
                onDragCustomBoneEndpoint = viewModel::applyCustomBoneEndpointDrag,
            )

            // Top overlay: Side / Front dual-view toggle + Skeleton / Pivot quick toggles
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StudioTogglePill(
                        label = stringResource(R.string.view_side),
                        checked = state.activeView == ViewSide.SIDE,
                        accent = BoneCyan,
                        onToggle = { viewModel.selectView(ViewSide.SIDE) },
                        testTag = "view_side_button",
                    )
                    StudioTogglePill(
                        label = stringResource(R.string.view_front),
                        checked = state.activeView == ViewSide.FRONT,
                        accent = BoneCyan,
                        onToggle = { viewModel.selectView(ViewSide.FRONT) },
                        testTag = "view_front_button",
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Surface(
                        onClick = viewModel::toggleSkeleton,
                        shape = RoundedCornerShape(10.dp),
                        color = StudioSurface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, if (state.showSkeleton) BoneCyan else StudioOutline),
                        modifier = Modifier.testTag("toggle_skeleton_button"),
                    ) {
                        Box(modifier = Modifier.padding(10.dp)) {
                            Icon(
                                Icons.Filled.LinearScale,
                                contentDescription = stringResource(R.string.toggle_skeleton),
                                tint = if (state.showSkeleton) BoneCyan else StudioTextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = viewModel::togglePivots,
                        shape = RoundedCornerShape(10.dp),
                        color = StudioSurface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, if (state.showPivots) PartAmber else StudioOutline),
                        modifier = Modifier.testTag("toggle_pivots_button"),
                    ) {
                        Box(modifier = Modifier.padding(10.dp)) {
                            Icon(
                                Icons.Filled.CenterFocusStrong,
                                contentDescription = stringResource(R.string.toggle_pivots),
                                tint = if (state.showPivots) PartAmber else StudioTextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Bottom overlay: Live Preview Animation Bar (IDLE, WALK, RUN, SIT, WAVE, TALK, DANCE)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(StudioObsidian.copy(alpha = 0.72f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = viewModel::togglePlaying,
                    modifier = Modifier.testTag("play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (state.isPlaying) stringResource(R.string.toggle_pause) else stringResource(R.string.toggle_play),
                        tint = BoneCyan,
                        modifier = Modifier.size(22.dp),
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PreviewAnim.entries) { anim ->
                        StudioTogglePill(
                            label = anim.label,
                            checked = state.previewAnim == anim,
                            accent = if (anim == PreviewAnim.IDLE) StatusEmerald else BoneCyan,
                            onToggle = { viewModel.selectPreviewAnim(anim) },
                            testTag = "anim_chip_${anim.name.lowercase()}",
                        )
                    }
                }
            }
        } else {
            VehicleCanvas(
                vehicle = state.vehicleProject,
                activeTab = state.vehicleTab,
                selectedWheelId = state.selectedWheel?.id,
                spinEnabled = state.wheelSpinEnabled,
                driveSpeed = state.vehicleDriveSpeed,
                assetStore = assetStore,
                onSelectWheel = viewModel::selectWheel,
                onMoveWheel = { id, x, y -> viewModel.updateWheel(id) { it.copy(xNorm = x, yNorm = y) } },
                onMoveRotor = { x, y -> viewModel.updateRotor(xNorm = x, yNorm = y) },
            )
            // Overlay play/pause spin button for vehicle preview
            Surface(
                onClick = viewModel::toggleWheelSpin,
                shape = RoundedCornerShape(10.dp),
                color = StudioSurface.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, if (state.wheelSpinEnabled) StatusEmerald else StudioOutline),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .testTag("vehicle_spin_toggle"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (state.wheelSpinEnabled) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = if (state.wheelSpinEnabled) StatusEmerald else StudioTextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (state.wheelSpinEnabled) "Spinning" else "Paused",
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioTextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkbenchArea(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onPickImage: (PendingImageTarget) -> Unit,
    onExportZip: (isScene: Boolean) -> Unit,
    onShareZip: (isScene: Boolean) -> Unit,
    onImportZip: () -> Unit,
) {
    if (!state.activeCategory.isCharacter) {
        VehicleWorkbenchPanel(
            vehicle = state.vehicleProject,
            activeTab = state.vehicleTab,
            selectedWheel = state.selectedWheel,
            driveSpeed = state.vehicleDriveSpeed,
            estimatedBytes = state.estimatedPackBytes,
            onSelectTab = viewModel::selectVehicleTab,
            onUpdateName = viewModel::updateVehicleMeta,
            onUploadBodyPng = { onPickImage(PendingImageTarget.VEHICLE_BODY) },
            onClearBodyPng = viewModel::clearVehicleBodyPng,
            onUploadRotorPng = { onPickImage(PendingImageTarget.VEHICLE_ROTOR) },
            onClearRotorPng = viewModel::clearVehicleRotorPng,
            onUpdateRotor = viewModel::updateRotor,
            onAddWheel = viewModel::addWheel,
            onSelectWheel = viewModel::selectWheel,
            onUpdateWheel = viewModel::updateWheel,
            onDeleteWheel = viewModel::deleteWheel,
            onUploadWheelCustomPng = { onPickImage(PendingImageTarget.VEHICLE_WHEEL) },
            onSetDriveSpeed = viewModel::setVehicleDriveSpeed,
            onExportZip = { onExportZip(false) },
            onShareZip = { onShareZip(false) },
            onImportZip = onImportZip,
            onPreviewJson = viewModel::openManifestPreview,
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CharacterTab.entries.forEach { tab ->
                StudioTogglePill(
                    label = tab.label,
                    checked = state.characterTab == tab,
                    accent = when (tab) {
                        CharacterTab.PACK -> StatusEmerald
                        CharacterTab.BONES -> com.example.ui.theme.StatusViolet
                        else -> BoneCyan
                    },
                    onToggle = { viewModel.selectCharacterTab(tab) },
                    testTag = "char_tab_${tab.name.lowercase()}",
                    modifier = Modifier.weight(1f),
                )
            }
        }
        HorizontalDivider(color = StudioOutline, thickness = 1.dp)

        when (state.characterTab) {
            CharacterTab.INSPECTOR -> RigInspectorPanel(
                viewRig = state.activeViewRig,
                editMode = state.editMode,
                selectedPart = state.selectedPart,
                selectedBoneId = state.selectedBoneId,
                selectedCustomBone = state.selectedCustomBone,
                fineNudgeMultiplier = state.fineNudgeMultiplier,
                onSetEditMode = viewModel::setEditMode,
                onSelectBone = viewModel::selectBone,
                onCycleMultiplier = viewModel::cycleNudgeStep,
                onNudge = viewModel::nudgeSelection,
                onReset = viewModel::resetSelectedTransform,
                onUploadPartPng = { onPickImage(PendingImageTarget.PART_SLOT) },
                onClearPartPng = viewModel::clearSelectedPartPng,
                onUpdatePart = { fn -> viewModel.updateSelectedPart(fn, pushUndo = false) },
                onUpdateBoneOffset = { x, y -> viewModel.updateSelectedBoneOffset(x, y, pushUndo = false) },
                onUpdateBoneScale = viewModel::updateSelectedBoneScale,
                onUpdateBoneRotation = viewModel::updateSelectedBoneRotation,
                onUpdateCustomBone = { fn ->
                    state.selectedCustomBoneId?.let { viewModel.updateCustomBone(it, pushUndo = false, fn) }
                },
                onUploadCustomBonePng = { onPickImage(PendingImageTarget.CUSTOM_BONE) },
                onClearCustomBonePng = { state.selectedCustomBoneId?.let(viewModel::clearCustomBonePng) },
                onDeleteCustomBone = { state.selectedCustomBoneId?.let(viewModel::deleteCustomBone) },
                modifier = Modifier.weight(1f),
            )

            CharacterTab.PARTS -> PartsPanel(
                viewRig = state.activeViewRig,
                selectedPartSlot = state.selectedPartSlot,
                onSelectPart = { slot: PartSlot ->
                    viewModel.selectPart(slot)
                    viewModel.selectCharacterTab(CharacterTab.INSPECTOR)
                },
                onToggleVisibility = viewModel::togglePartVisibility,
                onSwitchLimbMode = viewModel::switchLimbMode,
                onUploadPngForSlot = { slot ->
                    viewModel.selectPart(slot)
                    onPickImage(PendingImageTarget.PART_SLOT)
                },
                modifier = Modifier.weight(1f),
            )

            CharacterTab.BONES -> ExtraBonesPanel(
                customBones = state.activeViewRig.customBones,
                selectedCustomBoneId = state.selectedCustomBoneId,
                onSelectCustomBone = viewModel::selectCustomBone,
                onAddBone = viewModel::addCustomBone,
                onDeleteBone = viewModel::deleteCustomBone,
                onUpdateSelected = { fn ->
                    state.selectedCustomBoneId?.let { viewModel.updateCustomBone(it, pushUndo = false, fn) }
                },
                onUploadSelectedPng = { onPickImage(PendingImageTarget.CUSTOM_BONE) },
                onClearSelectedPng = { state.selectedCustomBoneId?.let(viewModel::clearCustomBonePng) },
                modifier = Modifier.weight(1f),
            )

            CharacterTab.PACK -> PackSettingsPanel(
                project = state.activeCharacter,
                scene = state.sceneConfig,
                estimatedBytes = state.estimatedPackBytes,
                onUpdateMeta = viewModel::updateCharacterMeta,
                onApplyTemplate = viewModel::applyTemplatePreset,
                onMirrorView = viewModel::mirrorActiveViewToOther,
                onExportCharacterZip = { onExportZip(false) },
                onShareCharacterZip = { onShareZip(false) },
                onImportZip = onImportZip,
                onPreviewManifest = viewModel::openManifestPreview,
                onUpdateScene = viewModel::updateScene,
                onUploadSceneBg = { onPickImage(PendingImageTarget.SCENE_BG) },
                onExportSceneZip = { onExportZip(true) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
