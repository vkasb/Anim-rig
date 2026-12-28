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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.data.AssetStore
import com.example.model.VehicleProject
import com.example.model.WheelStyle
import com.example.rig.VehicleRenderer.drawProceduralBodyPlaceholder
import com.example.rig.VehicleRenderer.drawProceduralRotor
import com.example.rig.VehicleRenderer.drawProceduralWheel
import com.example.ui.VehicleTab
import com.example.ui.theme.BoneCyan
import com.example.ui.theme.PartAmber
import com.example.ui.theme.StudioObsidian
import kotlin.math.roundToInt

@Composable
fun VehicleCanvas(
    vehicle: VehicleProject,
    activeTab: VehicleTab,
    selectedWheelId: String?,
    spinEnabled: Boolean,
    driveSpeed: Float,
    assetStore: AssetStore,
    onSelectWheel: (String) -> Unit,
    onMoveWheel: (id: String, xNorm: Float, yNorm: Float) -> Unit,
    onMoveRotor: (xNorm: Float, yNorm: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var timeSec by remember { mutableFloatStateOf(0f) }
    var bodyRect by remember { mutableStateOf(Rect.Zero) }

    LaunchedEffect(spinEnabled, driveSpeed) {
        if (!spinEnabled) return@LaunchedEffect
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .testTag("vehicle_canvas")
            .pointerInput(vehicle.wheels, activeTab) {
                detectTapGestures { pos ->
                    if (bodyRect.isEmpty) return@detectTapGestures
                    val hitWheel = vehicle.wheels.minByOrNull { w ->
                        val center = Offset(
                            bodyRect.left + w.xNorm * bodyRect.width,
                            bodyRect.top + w.yNorm * bodyRect.height,
                        )
                        (pos - center).getDistance()
                    }
                    if (hitWheel != null) {
                        val center = Offset(
                            bodyRect.left + hitWheel.xNorm * bodyRect.width,
                            bodyRect.top + hitWheel.yNorm * bodyRect.height,
                        )
                        val r = hitWheel.radiusNorm * bodyRect.height
                        if ((pos - center).getDistance() <= maxOf(r * 1.4f, 44f)) {
                            onSelectWheel(hitWheel.id)
                        }
                    }
                }
            }
            .pointerInput(activeTab, selectedWheelId, vehicle.rotorXNorm, vehicle.rotorYNorm) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    if (bodyRect.width <= 1f || bodyRect.height <= 1f) return@detectDragGestures
                    val dxNorm = dragAmount.x / bodyRect.width
                    val dyNorm = dragAmount.y / bodyRect.height
                    if (activeTab == VehicleTab.ROTOR) {
                        onMoveRotor(
                            (vehicle.rotorXNorm + dxNorm).coerceIn(0f, 1f),
                            (vehicle.rotorYNorm + dyNorm).coerceIn(0f, 1f),
                        )
                    } else if (selectedWheelId != null) {
                        val w = vehicle.wheels.firstOrNull { it.id == selectedWheelId } ?: return@detectDragGestures
                        onMoveWheel(
                            w.id,
                            (w.xNorm + dxNorm).coerceIn(0f, 1f),
                            (w.yNorm + dyNorm).coerceIn(0f, 1f),
                        )
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawStudioCheckerboard(tilePx = 28f)

            val bodyImg = assetStore.loadImageBitmap(vehicle.bodyAssetId)
            val maxW = size.width * 0.78f
            val maxH = size.height * 0.56f
            val (bw, bh) = if (bodyImg != null && bodyImg.height > 0) {
                val aspect = bodyImg.width.toFloat() / bodyImg.height.toFloat()
                if (maxW / maxH > aspect) (maxH * aspect) to maxH else maxW to (maxW / aspect)
            } else {
                maxW to (maxW * 0.44f).coerceAtMost(maxH)
            }
            val origin = Offset((size.width - bw) * 0.5f, (size.height - bh) * 0.52f)
            bodyRect = Rect(origin, Size(bw, bh))

            // Ground line & subtle shadow
            val roadY = origin.y + bh * 0.99f
            drawLine(BoneCyan.copy(alpha = 0.25f), Offset(0f, roadY), Offset(size.width, roadY), strokeWidth = 2f)
            drawOval(
                color = Color.Black.copy(alpha = 0.35f),
                topLeft = Offset(origin.x + bw * 0.06f, roadY - bh * 0.06f),
                size = Size(bw * 0.88f, bh * 0.12f),
            )

            val wheelAngleBase = timeSec * driveSpeed * 220f

            // Back wheels
            vehicle.wheels.filter { !it.inFrontOfBody }.forEach { w ->
                val center = Offset(origin.x + w.xNorm * bw, origin.y + w.yNorm * bh)
                val rad = w.radiusNorm * bh
                val img = if (w.style == WheelStyle.CUSTOM_PNG) assetStore.loadImageBitmap(w.customImageAssetId) else null
                drawSingleWheel(center, rad, w.style, wheelAngleBase * w.spinMultiplier, img, w.id == selectedWheelId)
            }

            // Body
            if (bodyImg != null) {
                drawImage(
                    image = bodyImg,
                    dstOffset = IntOffset(origin.x.roundToInt(), origin.y.roundToInt()),
                    dstSize = IntSize(bw.roundToInt().coerceAtLeast(1), bh.roundToInt().coerceAtLeast(1)),
                )
            } else {
                drawProceduralBodyPlaceholder(Size(bw, bh), origin)
            }

            // Front wheels
            vehicle.wheels.filter { it.inFrontOfBody }.forEach { w ->
                val center = Offset(origin.x + w.xNorm * bw, origin.y + w.yNorm * bh)
                val rad = w.radiusNorm * bh
                val img = if (w.style == WheelStyle.CUSTOM_PNG) assetStore.loadImageBitmap(w.customImageAssetId) else null
                drawSingleWheel(center, rad, w.style, wheelAngleBase * w.spinMultiplier, img, w.id == selectedWheelId)
            }

            // Rotor
            val rotorImg = assetStore.loadImageBitmap(vehicle.rotorAssetId)
            if (rotorImg != null || vehicle.rotorSpinSpeed != 0f || activeTab == VehicleTab.ROTOR) {
                val rCenter = Offset(origin.x + vehicle.rotorXNorm * bw, origin.y + vehicle.rotorYNorm * bh)
                val rRadius = bh * 0.38f * vehicle.rotorScale
                val rAngle = timeSec * vehicle.rotorSpinSpeed * 120f
                if (rotorImg != null && rotorImg.height > 0) {
                    val aspect = rotorImg.width.toFloat() / rotorImg.height.toFloat()
                    val rh = rRadius * 0.8f
                    val rw = rh * aspect
                    withTransform({
                        rotate(rAngle, rCenter)
                    }) {
                        drawImage(
                            image = rotorImg,
                            dstOffset = IntOffset((rCenter.x - rw * 0.5f).roundToInt(), (rCenter.y - rh * 0.5f).roundToInt()),
                            dstSize = IntSize(rw.roundToInt().coerceAtLeast(1), rh.roundToInt().coerceAtLeast(1)),
                        )
                    }
                } else {
                    drawProceduralRotor(rCenter, rRadius, rAngle)
                }
                if (activeTab == VehicleTab.ROTOR) {
                    drawCircle(BoneCyan, 10f, rCenter, style = Stroke(2.2f))
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSingleWheel(
    center: Offset,
    radius: Float,
    style: WheelStyle,
    angleDeg: Float,
    customBitmap: androidx.compose.ui.graphics.ImageBitmap?,
    isSelected: Boolean,
) {
    if (customBitmap != null) {
        withTransform({
            rotate(angleDeg, center)
        }) {
            val d = (radius * 2f).roundToInt().coerceAtLeast(1)
            drawImage(
                image = customBitmap,
                dstOffset = IntOffset((center.x - radius).roundToInt(), (center.y - radius).roundToInt()),
                dstSize = IntSize(d, d),
            )
        }
    } else {
        drawProceduralWheel(center, radius, style, angleDeg)
    }
    if (isSelected) {
        drawCircle(PartAmber, radius + 4f, center, style = Stroke(2.5f))
    }
}
