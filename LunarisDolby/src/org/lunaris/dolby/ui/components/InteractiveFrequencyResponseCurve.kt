/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.lunaris.dolby.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.LayoutDirection
import org.lunaris.dolby.R
import kotlinx.coroutines.launch
import org.lunaris.dolby.domain.models.BandGain
import org.lunaris.dolby.utils.HapticFeedbackHelper
import org.lunaris.dolby.utils.rememberHapticFeedback
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun InteractiveFrequencyResponseCurve(
    bandGains: List<BandGain>,
    onBandGainChange: (index: Int, newGain: Int) -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    isEditable: Boolean = true
) {
    val haptic = rememberHapticFeedback()
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val scope = rememberCoroutineScope()
    val currentOnBandGainChange by rememberUpdatedState(onBandGainChange)
    val chartDescription = stringResource(
        if (isEditable) R.string.interactive_frequency_response_summary
        else R.string.frequency_response_ro_summary
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainerColor = MaterialTheme.colorScheme.onPrimaryContainer
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val surfaceContainerLow = MaterialTheme.colorScheme.surfaceContainerLow

    val plotInkColor by animateColorAsState(
        targetValue = if (isActive && isEditable) onPrimaryContainerColor else onSurfaceVariantColor,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "eq_ink_color"
    )
    val curveColor by animateColorAsState(
        targetValue = if (isEditable) primaryColor else secondaryColor,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "eq_curve_color"
    )
    val backgroundColor by animateColorAsState(
        targetValue = if (isActive && isEditable) primaryContainerColor else surfaceContainerLow,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "eq_bg_color"
    )

    var draggedIndex by remember(bandGains.size) { mutableStateOf<Int?>(null) }
    var lastHapticDb by remember { mutableIntStateOf(0) }
    var dragPoints by remember(bandGains.size) {
        mutableStateOf(bandGains.map { it.gain.toFloat() })
    }
    var fromPoints by remember(bandGains.size) {
        mutableStateOf(bandGains.map { it.gain.toFloat() })
    }
    var targetPoints by remember(bandGains.size) {
        mutableStateOf(bandGains.map { it.gain.toFloat() })
    }
    val transitionProgress = remember(bandGains.size) { Animatable(1f) }
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

    LaunchedEffect(bandGains) {
        if (draggedIndex == null) {
            val newTargets = bandGains.map { it.gain.toFloat() }
            if (fromPoints.size == newTargets.size && targetPoints.size == newTargets.size) {
                val t = transitionProgress.value
                val current = List(newTargets.size) { idx ->
                    fromPoints[idx] + (targetPoints[idx] - fromPoints[idx]) * t
                }
                fromPoints = current
                targetPoints = newTargets
                transitionProgress.snapTo(0f)
                transitionProgress.animateTo(1f, animationSpec = spatialSpec)
                fromPoints = newTargets
                dragPoints = newTargets
            } else {
                fromPoints = newTargets
                targetPoints = newTargets
                dragPoints = newTargets
                transitionProgress.snapTo(1f)
            }
        }
    }

    val renderedPoints = if (draggedIndex != null) {
        dragPoints
    } else if (fromPoints.size == targetPoints.size) {
        val t = transitionProgress.value
        List(targetPoints.size) { idx ->
            fromPoints[idx] + (targetPoints[idx] - fromPoints[idx]) * t
        }
    } else {
        bandGains.map { it.gain.toFloat() }
    }

    val shape = MaterialTheme.shapes.extraLarge

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(backgroundColor)
                .semantics { contentDescription = chartDescription }
                .pointerInput(isEditable, bandGains.size, fontScale) {
                    if (isEditable && bandGains.size > 1) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val hPad = 40.dp.toPx()
                                val vPadTop = (48.dp * fontScale).toPx()
                                val vPadBottom = (44.dp * fontScale).toPx()
                                val plotW = (size.width - hPad * 2f).coerceAtLeast(1f)
                                val plotH = (size.height - vPadTop - vPadBottom).coerceAtLeast(1f)
                                val centerY = vPadTop + plotH / 2f
                                val halfPlotH = plotH / 2f
                                val stepX = plotW / (bandGains.size - 1).toFloat()

                                val startSnapshot = if (fromPoints.size == targetPoints.size && targetPoints.size == bandGains.size) {
                                    val t = transitionProgress.value
                                    List(bandGains.size) { idx ->
                                        fromPoints[idx] + (targetPoints[idx] - fromPoints[idx]) * t
                                    }
                                } else {
                                    bandGains.map { it.gain.toFloat() }
                                }

                                var closestIndex = -1
                                var closestDistance = Float.MAX_VALUE

                                bandGains.forEachIndexed { index, _ ->
                                    val x = hPad + index * stepX
                                    val gain = startSnapshot.getOrElse(index) { 0f }
                                    val normalizedGain = (gain / 150f).coerceIn(-1f, 1f)
                                    val y = centerY - (normalizedGain * halfPlotH)

                                    val dx = offset.x - x
                                    val dy = offset.y - y
                                    val distance = sqrt(dx * dx + dy * dy)

                                    if (distance < closestDistance && distance < 36.dp.toPx()) {
                                        closestDistance = distance
                                        closestIndex = index
                                    }
                                }

                                if (closestIndex != -1) {
                                    dragPoints = startSnapshot
                                    draggedIndex = closestIndex
                                    lastHapticDb = (startSnapshot.getOrElse(closestIndex) { 0f } / 10f).roundToInt()
                                    scope.launch {
                                        haptic.performHaptic(HapticFeedbackHelper.HapticIntensity.TICK)
                                    }
                                }
                            },
                            onDrag = { change, _ ->
                                draggedIndex?.let { index ->
                                    val vPadTop = (48.dp * fontScale).toPx()
                                    val vPadBottom = (44.dp * fontScale).toPx()
                                    val plotH = (size.height - vPadTop - vPadBottom).coerceAtLeast(1f)
                                    val centerY = vPadTop + plotH / 2f
                                    val halfPlotH = plotH / 2f
                                    val y = change.position.y
                                    val normalizedGain = ((centerY - y) / halfPlotH).coerceIn(-1f, 1f)
                                    val rawGain = (normalizedGain * 150f).roundToInt().coerceIn(-150, 150)
                                    val snappedGain = if (abs(rawGain) <= 3) 0 else rawGain

                                    val currentDb = (snappedGain / 10f).roundToInt()
                                    if (currentDb != lastHapticDb) {
                                        val intensity = if (snappedGain == 0) {
                                            HapticFeedbackHelper.HapticIntensity.CLICK
                                        } else {
                                            HapticFeedbackHelper.HapticIntensity.TEXTURE_TICK
                                        }
                                        scope.launch { haptic.performHaptic(intensity) }
                                        lastHapticDb = currentDb
                                    }

                                    if (index < dragPoints.size && dragPoints[index].roundToInt() != snappedGain) {
                                        dragPoints = dragPoints.toMutableList().apply {
                                            this[index] = snappedGain.toFloat()
                                        }
                                    }
                                    change.consume()
                                }
                            },
                            onDragEnd = {
                                draggedIndex?.let { index ->
                                    if (index < dragPoints.size) {
                                        fromPoints = dragPoints
                                        targetPoints = dragPoints
                                        currentOnBandGainChange(index, dragPoints[index].roundToInt())
                                    }
                                }
                                draggedIndex = null
                            },
                            onDragCancel = {
                                draggedIndex = null
                            }
                        )
                    }
                }
        ) {
            val hPad = 40.dp.toPx()
            val vPadTop = (48.dp * fontScale).toPx()
            val vPadBottom = (44.dp * fontScale).toPx()
            val plotW = (size.width - hPad * 2f).coerceAtLeast(1f)
            val plotH = (size.height - vPadTop - vPadBottom).coerceAtLeast(1f)
            val centerY = vPadTop + plotH / 2f
            val halfPlotH = plotH / 2f

            val gridColor = plotInkColor.copy(alpha = 0.14f)

            for (step in listOf(-1f, -0.5f, 0.5f, 1f)) {
                val y = centerY - step * halfPlotH
                drawLine(
                    color = gridColor,
                    start = Offset(hPad, y),
                    end = Offset(size.width - hPad, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            drawLine(
                color = plotInkColor.copy(alpha = 0.42f),
                start = Offset(hPad, centerY),
                end = Offset(size.width - hPad, centerY),
                strokeWidth = 1.dp.toPx()
            )

            if (bandGains.size > 1 && renderedPoints.size == bandGains.size) {
                val stepX = plotW / (bandGains.size - 1).toFloat()

                bandGains.forEachIndexed { index, _ ->
                    val x = hPad + index * stepX
                    drawLine(
                        color = plotInkColor.copy(alpha = 0.28f),
                        start = Offset(x, vPadTop + plotH - 3.dp.toPx()),
                        end = Offset(x, vPadTop + plotH + 3.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val path = Path()
                renderedPoints.forEachIndexed { index, gain ->
                    val x = hPad + index * stepX
                    val normalizedGain = (gain / 150f).coerceIn(-1f, 1f)
                    val y = centerY - (normalizedGain * halfPlotH)

                    if (index == 0) {
                        path.moveTo(x, y)
                    } else {
                        val prevX = hPad + (index - 1) * stepX
                        val prevGain = renderedPoints[index - 1]
                        val prevNormalizedGain = (prevGain / 150f).coerceIn(-1f, 1f)
                        val prevY = centerY - (prevNormalizedGain * halfPlotH)

                        val cpX1 = prevX + stepX * 0.42f
                        val cpX2 = x - stepX * 0.42f
                        path.cubicTo(cpX1, prevY, cpX2, y, x, y)
                    }
                }

                drawPath(
                    path = path,
                    color = curveColor,
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                renderedPoints.forEachIndexed { index, gain ->
                    val x = hPad + index * stepX
                    val normalizedGain = (gain / 150f).coerceIn(-1f, 1f)
                    val y = centerY - (normalizedGain * halfPlotH)

                    val isBeingDragged = draggedIndex == index
                    val baseRadius = if (bandGains.size >= 15) 4.5.dp.toPx() else 5.5.dp.toPx()
                    val pointRadius = if (isBeingDragged) 8.dp.toPx() else baseRadius

                    if (isBeingDragged) {
                        drawLine(
                            color = curveColor.copy(alpha = 0.55f),
                            start = Offset(x, centerY),
                            end = Offset(x, y),
                            strokeWidth = 2.dp.toPx()
                        )
                        drawCircle(
                            color = curveColor.copy(alpha = 0.16f),
                            radius = 16.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }

                    drawCircle(
                        color = backgroundColor,
                        radius = pointRadius + 2.dp.toPx(),
                        center = Offset(x, y)
                    )

                    drawCircle(
                        color = if (isBeingDragged) primaryColor else curveColor,
                        radius = pointRadius,
                        center = Offset(x, y)
                    )

                    if (isBeingDragged) {
                        drawCircle(
                            color = onPrimaryColor,
                            radius = 3.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }
            }
        }

        // Frequency runs low to high, independent of the surrounding reading direction.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp, start = 40.dp, end = 40.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                bandGains.firstOrNull()?.let { band ->
                    Text(
                        text = curveFrequencyLabel(band.frequency),
                        style = MaterialTheme.typography.labelMedium,
                        color = plotInkColor
                    )
                }
                if (bandGains.size > 1) {
                    Text(
                        text = curveFrequencyLabel(bandGains.last().frequency),
                        style = MaterialTheme.typography.labelMedium,
                        color = plotInkColor
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(AbsoluteAlignment.CenterLeft)
                .fillMaxHeight()
                .padding(start = 8.dp, top = 40.dp * fontScale, bottom = 36.dp * fontScale),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "+15",
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = plotInkColor.copy(alpha = 0.72f),
                fontSize = 10.sp
            )
            Text(
                text = "0",
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = plotInkColor.copy(alpha = 0.85f),
                fontSize = 10.sp
            )
            Text(
                text = "−15",
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = plotInkColor.copy(alpha = 0.72f),
                fontSize = 10.sp
            )
        }

        AnimatedVisibility(
            visible = draggedIndex != null,
            enter = scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()) +
                fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
            exit = scaleOut(MaterialTheme.motionScheme.fastSpatialSpec()) +
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
        ) {
            val activeIdx = draggedIndex ?: 0
            if (activeIdx in bandGains.indices && activeIdx < renderedPoints.size) {
                val freq = bandGains[activeIdx].frequency
                val freqLabel = curveFrequencyLabel(freq)
                val gainDb = renderedPoints[activeIdx] / 10f
                val sign = if (gainDb > 0.05f) "+" else ""

                Surface(
                    shape = CircleShape,
                    color = primaryColor,
                    contentColor = onPrimaryColor
                ) {
                    Text(
                        text = "$freqLabel · $sign%.1f dB".format(gainDb + 0f),
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

private fun curveFrequencyLabel(frequency: Int): String =
    if (frequency >= 1000) "%.1f kHz".format(frequency / 1000f) else "$frequency Hz"

@Composable
fun CompactFrequencyResponseCurve(
    bandGains: List<BandGain>,
    modifier: Modifier = Modifier,
    curveColor: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    showGrid: Boolean = true
) {
    val plotInkColor = MaterialTheme.colorScheme.onSurfaceVariant

    Canvas(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(containerColor)
    ) {
        val hPad = 8.dp.toPx()
        val vPad = 8.dp.toPx()
        val plotW = (size.width - hPad * 2f).coerceAtLeast(1f)
        val plotH = (size.height - vPad * 2f).coerceAtLeast(1f)
        val centerY = vPad + plotH / 2f
        val halfPlotH = plotH / 2f

        if (showGrid) {
            drawLine(
                color = plotInkColor.copy(alpha = 0.35f),
                start = Offset(hPad, centerY),
                end = Offset(size.width - hPad, centerY),
                strokeWidth = 1.dp.toPx()
            )
            for (step in listOf(-0.5f, 0.5f)) {
                val y = centerY - step * halfPlotH
                drawLine(
                    color = plotInkColor.copy(alpha = 0.14f),
                    start = Offset(hPad, y),
                    end = Offset(size.width - hPad, y),
                    strokeWidth = 0.8.dp.toPx()
                )
            }
        }

        if (bandGains.size > 1) {
            val path = Path()
            val stepX = plotW / (bandGains.size - 1).toFloat()

            bandGains.forEachIndexed { index, bandGain ->
                val x = hPad + index * stepX
                val normalizedGain = (bandGain.gain / 150f).coerceIn(-1f, 1f)
                val y = centerY - (normalizedGain * halfPlotH * 0.9f)

                if (index == 0) {
                    path.moveTo(x, y)
                } else {
                    val prevX = hPad + (index - 1) * stepX
                    val prevNormalized = (bandGains[index - 1].gain / 150f).coerceIn(-1f, 1f)
                    val prevY = centerY - (prevNormalized * halfPlotH * 0.9f)
                    val cpX1 = prevX + stepX * 0.42f
                    val cpX2 = x - stepX * 0.42f
                    path.cubicTo(cpX1, prevY, cpX2, y, x, y)
                }
            }

            drawPath(
                path = path,
                color = curveColor,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}
