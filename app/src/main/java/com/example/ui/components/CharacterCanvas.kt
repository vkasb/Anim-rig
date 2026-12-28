package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntSize as UnitIntSize
import com.example.data.AssetStore
import com.example.model.BoneId
import com.example.model.CharacterProject
import com.example.model.CustomBoneConfig
import com.example.model.EditMode
import com.example.model.PartConfig
import com.example.model.PartSlot
import com.example.model.PreviewAnim
import com.example.model.ViewSide
import com.example.rig.RigEngine
import com.example.rig.RigMath
import com.example.rig.SolvedRig
import com.example.rig.VectorPartRenderer.drawCustomBoneFallback
import com.example.rig.VectorPartRenderer.drawVectorPart
import com.example.ui.theme.BoneCyan
import com.example.ui.theme.CheckerDark
import com.example.ui.theme.CheckerLight
import com.example.ui.theme.PartAmber
import com.example.ui.theme.StatusViolet
import com.example.ui.theme.StudioObsidian
import kotlin.math.atan2
import kotlin.math.roundToInt

private sealed class RenderItem(val layer: Int) {
    class PartItem(val config: PartConfig, layer: Int) : RenderItem(layer)
    class CustomItem(val config: CustomBoneConfig, val index: Int, layer: Int) : RenderItem(layer)
}

@Composable
fun CharacterCanvas(
    project: CharacterProject,
    viewSide: ViewSide,
    editMode: EditMode,
    previewAnim: PreviewAnim,
    isPlaying: Boolean,
    showSkeleton: Boolean,
    showPivots: Boolean,
    selectedPartSlot: PartSlot,
    selectedBoneId: BoneId,
    selectedCustomBoneId: String?,
    assetStore: AssetStore,
    onSelectPart: (PartSlot) -> Unit,
    onSelectBone: (BoneId) -> Unit,
    onSelectCustomBone: (String?) -> Unit,
    onDragDelta: (screenDeltaPx: Offset, rigHeightPx: Float, frameAngleDeg: Float) -> Unit,
    onDragBoneEndpoint: (boneId: BoneId, newTipScreenPos: Offset, solvedRig: SolvedRig) -> Unit,
    onDragCustomBoneEndpoint: (customBoneId: String, newTipScreenPos: Offset, solvedRig: SolvedRig) -> Unit,
    modifier: Modifier = Modifier,
) {
    var timeSec by remember { mutableFloatStateOf(0f) }
    var canvasSize by remember { mutableStateOf(UnitIntSize.Zero) }
    var lastSolved by remember { mutableStateOf<SolvedRig?>(null) }

    LaunchedEffect(isPlaying, previewAnim) {
        if (!isPlaying) return@LaunchedEffect
        var prevNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (prevNanos != 0L) {
                    val dt = ((nanos - prevNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                    timeSec += dt
                }
                prevNanos = nanos
            }
        }
    }

    val viewRig = project.viewData(viewSide)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .onSizeChanged { canvasSize = it }
            .testTag("character_canvas")
            .pointerInput(viewSide, editMode, project.category, viewRig.customBones.size) {
                detectTapGestures { tapPos ->
                    val solved = lastSolved ?: return@detectTapGestures
                    // Check custom bones first (topmost visual handles)
                    val hitCustom = solved.customBones.minByOrNull { cb ->
                        minOf(
                            (tapPos - cb.end).getDistance(),
                            RigMath.distanceToSegment(tapPos, cb.origin, cb.end),
                        )
                    }
                    if (hitCustom != null && RigMath.distanceToSegment(tapPos, hitCustom.origin, hitCustom.end) < 38f) {
                        onSelectCustomBone(hitCustom.config.id)
                        return@detectTapGestures
                    }

                    if (editMode == EditMode.BONE) {
                        // Prioritize tapping a bone's endpoint knob, then bone body segment.
                        val nearestTip = solved.bones.values.minByOrNull { (tapPos - it.end).getDistance() }
                        if (nearestTip != null && (tapPos - nearestTip.end).getDistance() < 34f) {
                            onSelectBone(nearestTip.boneId)
                            return@detectTapGestures
                        }
                        val nearestBone = solved.bones.values.minByOrNull { b ->
                            RigMath.distanceToSegment(tapPos, b.origin, b.end)
                        }
                        if (nearestBone != null && RigMath.distanceToSegment(tapPos, nearestBone.origin, nearestBone.end) < 52f) {
                            onSelectBone(nearestBone.boneId)
                        }
                    } else {
                        val visibleParts = viewRig.parts.filter { it.visible }
                        val nearestPart = visibleParts.minByOrNull { part ->
                            val pt = solved.projectPartOrigin(part)
                            val (bw, bh) = RigEngine.defaultSlotBoxPx(part.slot, solved.rigHeightPx, project.category)
                            val mid = pt + Offset(0f, (0.5f - part.pivotY) * bh * part.scale)
                            (tapPos - mid).getDistance() / maxOf(bw, bh, 40f)
                        }
                        if (nearestPart != null) {
                            onSelectPart(nearestPart.slot)
                        }
                    }
                }
            }
            .pointerInput(editMode, selectedPartSlot, selectedBoneId, selectedCustomBoneId, viewSide, project.category) {
                var activeTipPos: Offset? = null
                detectDragGestures(
                    onDragStart = {
                        val solved = lastSolved ?: return@detectDragGestures
                        activeTipPos = when {
                            selectedCustomBoneId != null ->
                                solved.customBones.firstOrNull { it.config.id == selectedCustomBoneId }?.end
                            editMode == EditMode.BONE ->
                                solved.bones[selectedBoneId]?.end
                            else -> null
                        }
                    },
                    onDragEnd = { activeTipPos = null },
                    onDragCancel = { activeTipPos = null },
                ) { change, dragAmount ->
                    change.consume()
                    val solved = lastSolved ?: return@detectDragGestures
                    when {
                        selectedCustomBoneId != null -> {
                            val nextTip = (activeTipPos ?: solved.customBones.firstOrNull { it.config.id == selectedCustomBoneId }?.end ?: return@detectDragGestures) + dragAmount
                            activeTipPos = nextTip
                            onDragCustomBoneEndpoint(selectedCustomBoneId, nextTip, solved)
                        }
                        editMode == EditMode.BONE -> {
                            val nextTip = (activeTipPos ?: solved.bones[selectedBoneId]?.end ?: return@detectDragGestures) + dragAmount
                            activeTipPos = nextTip
                            onDragBoneEndpoint(selectedBoneId, nextTip, solved)
                        }
                        else -> {
                            val frameAngle = solved.boneFrameAngle(selectedPartSlot.attachedBone)
                            onDragDelta(dragAmount, solved.rigHeightPx, frameAngle)
                        }
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawStudioCheckerboard(tilePx = 28f)

            val rigH = (size.height * 0.72f).coerceIn(220f, size.width * 1.15f)
            val anchor = Offset(x = size.width * 0.5f, y = size.height * 0.53f)

            // Ground plane & shadow
            val groundY = anchor.y + rigH * 0.38f
            drawLine(
                color = BoneCyan.copy(alpha = 0.2f),
                start = Offset(size.width * 0.12f, groundY),
                end = Offset(size.width * 0.88f, groundY),
                strokeWidth = 1.5f,
            )
            drawOval(
                color = Color.Black.copy(alpha = 0.42f),
                topLeft = Offset(anchor.x - rigH * 0.20f, groundY - rigH * 0.028f),
                size = Size(rigH * 0.40f, rigH * 0.056f),
            )

            // Solve joint-locked live rig (identical for IDLE and all other animations)
            val solved = RigEngine.solveRig(
                viewRig = viewRig,
                category = project.category,
                viewSide = viewSide,
                anchorOrigin = anchor,
                rigHeightPx = rigH,
                anim = previewAnim,
                timeSec = timeSec,
                applyAnimation = true,
            )
            lastSolved = solved

            // Collect and sort all visible parts + custom bones by effective layer order
            val items = mutableListOf<RenderItem>()
            viewRig.parts.forEach { part ->
                if (part.visible) {
                    items.add(RenderItem.PartItem(part, part.slot.defaultLayer + part.layerOffset))
                }
            }
            solved.customBones.forEachIndexed { idx, cb ->
                if (cb.config.visible) {
                    items.add(RenderItem.CustomItem(cb.config, idx, cb.config.layerOffset))
                }
            }
            items.sortBy { it.layer }

            for (item in items) {
                when (item) {
                    is RenderItem.PartItem -> {
                        val part = item.config
                        val bone = solved.bones[part.slot.attachedBone] ?: continue
                        val partOrigin = solved.projectPartOrigin(part)
                        val isSelected = selectedCustomBoneId == null && editMode == EditMode.PART_PNG && part.slot == selectedPartSlot
                        val (baseW, baseH) = RigEngine.defaultSlotBoxPx(part.slot, rigH, project.category)
                        val imageBitmap = if (!part.useVectorFallback) assetStore.loadImageBitmap(part.localAssetId) else null

                        // Preserve natural PNG aspect ratio without stretching!
                        val drawW: Float
                        val drawH: Float
                        if (imageBitmap != null && imageBitmap.width > 0 && imageBitmap.height > 0) {
                            val aspect = imageBitmap.width.toFloat() / imageBitmap.height.toFloat()
                            val fitH = maxOf(baseH, baseW)
                            drawH = fitH * part.scale
                            drawW = drawH * aspect
                        } else {
                            drawW = baseW * part.scale
                            drawH = baseH * part.scale
                        }

                        val pivotPx = Offset(part.pivotX * drawW, part.pivotY * drawH)
                        val totalRot = bone.worldFrameAngleDeg + part.rotationDeg

                        withTransform({
                            translate(left = partOrigin.x, top = partOrigin.y)
                            rotate(degrees = totalRot, pivot = Offset.Zero)
                            if (part.flipH) scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
                        }) {
                            if (imageBitmap != null) {
                                drawImage(
                                    image = imageBitmap,
                                    dstOffset = IntOffset((-pivotPx.x).roundToInt(), (-pivotPx.y).roundToInt()),
                                    dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1)),
                                )
                            } else {
                                drawVectorPart(
                                    slot = part.slot,
                                    project = project,
                                    viewSide = viewSide,
                                    boxW = drawW,
                                    boxH = drawH,
                                    pivotPx = pivotPx,
                                    animPose = solved.animPose,
                                )
                            }

                            if (isSelected) {
                                drawRect(
                                    color = PartAmber,
                                    topLeft = Offset(-pivotPx.x, -pivotPx.y),
                                    size = Size(drawW, drawH),
                                    style = Stroke(width = 2.4f),
                                )
                            }
                        }

                        if (isSelected && showPivots) {
                            drawPivotCrosshair(partOrigin, PartAmber)
                        }
                    }

                    is RenderItem.CustomItem -> {
                        val solvedCb = solved.customBones.getOrNull(item.index) ?: continue
                        val cb = solvedCb.config
                        val isSelected = selectedCustomBoneId == cb.id
                        val img = assetStore.loadImageBitmap(cb.localAssetId)
                        withTransform({
                            translate(left = solvedCb.origin.x, top = solvedCb.origin.y)
                            rotate(degrees = solvedCb.worldFrameAngleDeg, pivot = Offset.Zero)
                            if (cb.flipH) scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
                        }) {
                            if (img != null && img.height > 0) {
                                val aspect = img.width.toFloat() / img.height.toFloat()
                                val h = solvedCb.lengthPx.coerceAtLeast(20f)
                                val w = h * aspect
                                val px = cb.pivotX * w
                                val py = cb.pivotY * h
                                drawImage(
                                    image = img,
                                    dstOffset = IntOffset((-px).roundToInt(), (-py).roundToInt()),
                                    dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                                )
                                if (isSelected) {
                                    drawRect(StatusViolet, Offset(-px, -py), Size(w, h), style = Stroke(2.4f))
                                }
                            } else {
                                drawCustomBoneFallback(
                                    cb = cb,
                                    lengthPx = solvedCb.lengthPx,
                                    accentHex = project.hairColorHex,
                                    outline = if (isSelected) StatusViolet else Color(0xFF0A0D12).copy(alpha = 0.6f),
                                )
                            }
                        }
                        if (isSelected && showPivots) {
                            drawPivotCrosshair(solvedCb.origin, StatusViolet)
                        }
                    }
                }
            }

            // Skeleton overlay with locked start pins & draggable endpoint (tip) handles
            if (showSkeleton) {
                // Draw subtle structural connectors for non-tip-attached children (e.g. shoulders & hips)
                solved.bones.values.forEach { b ->
                    val parent = b.boneId.parent?.let { solved.bones[it] } ?: return@forEach
                    val gap = (b.origin - parent.end).getDistance()
                    if (gap > 6f) {
                        val anchorPt = if (b.boneId == BoneId.UPPER_ARM_L || b.boneId == BoneId.UPPER_ARM_R) parent.end else parent.origin
                        drawLine(
                            color = BoneCyan.copy(alpha = 0.28f),
                            start = anchorPt,
                            end = b.origin,
                            strokeWidth = 1.6f,
                        )
                    }
                }
                solved.bones.values.forEach { b ->
                    val isSelected = selectedCustomBoneId == null && editMode == EditMode.BONE && b.boneId == selectedBoneId
                    drawBoneDiamond(
                        start = b.origin,
                        end = b.end,
                        color = if (isSelected) BoneCyan else BoneCyan.copy(alpha = 0.52f),
                        isSelected = isSelected,
                    )
                }
                solved.customBones.forEach { cb ->
                    val isSelected = selectedCustomBoneId == cb.config.id
                    drawBoneDiamond(
                        start = cb.origin,
                        end = cb.end,
                        color = if (isSelected) StatusViolet else StatusViolet.copy(alpha = 0.65f),
                        isSelected = isSelected,
                    )
                }
            }
        }
    }
}

internal fun DrawScope.drawStudioCheckerboard(tilePx: Float) {
    drawRect(CheckerDark)
    val cols = (size.width / tilePx).toInt() + 1
    val rows = (size.height / tilePx).toInt() + 1
    for (r in 0..rows) {
        for (c in 0..cols) {
            if ((r + c) % 2 == 0) {
                drawRect(
                    color = CheckerLight,
                    topLeft = Offset(c * tilePx, r * tilePx),
                    size = Size(tilePx, tilePx),
                )
            }
        }
    }
}

private fun DrawScope.drawBoneDiamond(
    start: Offset,
    end: Offset,
    color: Color,
    isSelected: Boolean,
) {
    val diff = end - start
    val len = diff.getDistance()
    if (len < 4f) {
        drawCircle(color, if (isSelected) 9f else 5f, start)
        return
    }
    val angle = atan2(diff.y, diff.x)
    val perp = Offset(-kotlin.math.sin(angle), kotlin.math.cos(angle))
    val mid = start + diff * 0.24f
    val halfW = (len * 0.085f).coerceIn(4f, 10f)
    val path = Path().apply {
        moveTo(start.x, start.y)
        lineTo(mid.x + perp.x * halfW, mid.y + perp.y * halfW)
        lineTo(end.x, end.y)
        lineTo(mid.x - perp.x * halfW, mid.y - perp.y * halfW)
        close()
    }
    drawPath(path, color.copy(alpha = if (isSelected) 0.35f else 0.16f))
    drawPath(path, color, style = Stroke(if (isSelected) 2.5f else 1.4f))
    // Start point = LOCKED anchor pin (attached to parent joint, never dragged independently)
    drawCircle(Color(0xFF0C0F14), if (isSelected) 5.5f else 4f, start)
    drawCircle(color.copy(alpha = if (isSelected) 0.85f else 0.7f), if (isSelected) 5.5f else 4f, start, style = Stroke(1.6f))
    // End point = ONLY ADJUSTABLE DRAG HANDLE on selected bone
    if (isSelected) {
        drawCircle(color.copy(alpha = 0.22f), 20f, end)
        drawCircle(Color(0xFF0C0F14), 10.5f, end)
        drawCircle(color, 10.5f, end, style = Stroke(2.8f))
        drawCircle(Color.White, 3.8f, end)
    } else {
        drawCircle(color.copy(alpha = 0.6f), 3.2f, end)
    }
}

private fun DrawScope.drawPivotCrosshair(pos: Offset, color: Color) {
    val r = 13f
    drawCircle(Color(0xFF0C0F14), r, pos)
    drawCircle(color, r, pos, style = Stroke(2.2f))
    drawLine(color, Offset(pos.x - r - 6f, pos.y), Offset(pos.x + r + 6f, pos.y), strokeWidth = 2f)
    drawLine(color, Offset(pos.x, pos.y - r - 6f), Offset(pos.x, pos.y + r + 6f), strokeWidth = 2f)
}
