package com.camilo.wallet.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch

/**
 * Fluid Long-Press + Drag reorderable vertical container:
 * - Stationary parent-level pointerInput so swapping items NEVER cancels the active gesture.
 * - Notifies [onDraggingStateChange] so parent LazyColumn / verticalScroll locks scrolling during drag.
 * - Uses spring displacement animations so neighboring cards glide smoothly into their new slots.
 */
@Composable
fun <T> ReorderableColumn(
    items: List<T>,
    key: (T) -> Any,
    onReorder: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp,
    onDraggingStateChange: (Boolean) -> Unit = {},
    itemContent: @Composable (item: T, isDragging: Boolean, index: Int, totalCount: Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val spacingPx = with(density) { spacing.toPx() }
    val scope = rememberCoroutineScope()

    val currentOnReorder by rememberUpdatedState(onReorder)
    val currentOnDraggingChange by rememberUpdatedState(onDraggingStateChange)

    var localList by remember { mutableStateOf(items) }
    var draggingKey by remember { mutableStateOf<Any?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val itemTopsPx = remember { mutableStateMapOf<Any, Float>() }
    val itemHeightsPx = remember { mutableStateMapOf<Any, Int>() }
    val displacementAnims = remember { mutableStateMapOf<Any, Animatable<Float, *>>() }

    LaunchedEffect(items, draggingKey) {
        if (draggingKey == null) {
            localList = items
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(spacingPx) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { startOffset ->
                        val hitItem = localList.firstOrNull { candidate ->
                            val k = key(candidate)
                            val top = itemTopsPx[k] ?: return@firstOrNull false
                            val h = itemHeightsPx[k] ?: return@firstOrNull false
                            startOffset.y in (top - 8f)..(top + h + 8f)
                        }
                        if (hitItem != null) {
                            val k = key(hitItem)
                            draggingKey = k
                            dragOffsetY = 0f
                            currentOnDraggingChange(true)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    },
                    onDragEnd = {
                        val activeKey = draggingKey
                        if (activeKey != null) {
                            val residual = dragOffsetY
                            val finalOrder = localList
                            draggingKey = null
                            dragOffsetY = 0f
                            currentOnDraggingChange(false)

                            // Smoothly spring the released item from its finger offset into its slot
                            val anim = displacementAnims.getOrPut(activeKey) {
                                Animatable(0f, Float.VectorConverter)
                            }
                            scope.launch {
                                anim.snapTo(residual)
                                anim.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                            currentOnReorder(finalOrder)
                        }
                    },
                    onDragCancel = {
                        draggingKey = null
                        dragOffsetY = 0f
                        currentOnDraggingChange(false)
                        localList = items
                    },
                    onDrag = { change, dragAmount ->
                        val activeKey = draggingKey ?: return@detectDragGesturesAfterLongPress
                        change.consume()
                        dragOffsetY += dragAmount.y

                        var currentIdx = localList.indexOfFirst { key(it) == activeKey }
                        if (currentIdx < 0) return@detectDragGesturesAfterLongPress

                        val draggedHeight = (itemHeightsPx[activeKey] ?: 140).toFloat()

                        // Check swap downward (can cross one or multiple items smoothly)
                        while (dragOffsetY > 0f && currentIdx < localList.lastIndex) {
                            val nextItem = localList[currentIdx + 1]
                            val nextKey = key(nextItem)
                            val nextHeight = (itemHeightsPx[nextKey] ?: 140).toFloat()
                            val stepPx = nextHeight + spacingPx
                            // Swap as soon as dragged item overlaps past half of the neighbor's height
                            val threshold = (nextHeight * 0.5f) + (spacingPx * 0.5f)

                            if (dragOffsetY > threshold) {
                                val mutable = localList.toMutableList()
                                val moved = mutable.removeAt(currentIdx)
                                mutable.add(currentIdx + 1, moved)
                                localList = mutable
                                currentIdx += 1
                                dragOffsetY -= stepPx

                                // Glide displaced neighbor smoothly upward from +stepPx -> 0f
                                val neighborShift = draggedHeight + spacingPx
                                val anim = displacementAnims.getOrPut(nextKey) {
                                    Animatable(0f, Float.VectorConverter)
                                }
                                scope.launch {
                                    anim.snapTo(neighborShift)
                                    anim.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } else {
                                break
                            }
                        }

                        // Check swap upward
                        while (dragOffsetY < 0f && currentIdx > 0) {
                            val prevItem = localList[currentIdx - 1]
                            val prevKey = key(prevItem)
                            val prevHeight = (itemHeightsPx[prevKey] ?: 140).toFloat()
                            val stepPx = prevHeight + spacingPx
                            val threshold = (prevHeight * 0.5f) + (spacingPx * 0.5f)

                            if (-dragOffsetY > threshold) {
                                val mutable = localList.toMutableList()
                                val moved = mutable.removeAt(currentIdx)
                                mutable.add(currentIdx - 1, moved)
                                localList = mutable
                                currentIdx -= 1
                                dragOffsetY += stepPx

                                // Glide displaced neighbor smoothly downward from -stepPx -> 0f
                                val neighborShift = -(draggedHeight + spacingPx)
                                val anim = displacementAnims.getOrPut(prevKey) {
                                    Animatable(0f, Float.VectorConverter)
                                }
                                scope.launch {
                                    anim.snapTo(neighborShift)
                                    anim.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } else {
                                break
                            }
                        }
                    }
                )
            },
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        localList.forEachIndexed { index, item ->
            val itemKey = key(item)
            key(itemKey) {
                val isDragging = draggingKey == itemKey
                val scale by animateFloatAsState(
                    targetValue = if (isDragging) 1.025f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "drag_scale"
                )
                val settleOffset = displacementAnims[itemKey]?.value ?: 0f

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 20f else if (settleOffset != 0f) 5f else 0f)
                        .onGloballyPositioned { coords ->
                            itemTopsPx[itemKey] = coords.positionInParent().y
                            if (coords.size.height > 0) {
                                itemHeightsPx[itemKey] = coords.size.height
                            }
                        }
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else settleOffset
                            scaleX = scale
                            scaleY = scale
                            shadowElevation = if (isDragging) 24f else 0f
                        }
                ) {
                    itemContent(item, isDragging, index, localList.size)
                }
            }
        }
    }
}
