package com.camilo.wallet.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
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
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch

/**
 * Fluid reorderable vertical container:
 * - Stationary parent-level pointerInput so swapping items NEVER cancels the active gesture.
 * - Supports BOTH immediate drag when touching the left drag-handle zone ([dragHandleWidth])
 *   AND long-press + drag anywhere else on the card body.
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
    dragHandleWidth: Dp = 0.dp,
    onDraggingStateChange: (Boolean) -> Unit = {},
    itemContent: @Composable (item: T, isDragging: Boolean, index: Int, totalCount: Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val spacingPx = with(density) { spacing.toPx() }
    val dragHandleWidthPx = with(density) { dragHandleWidth.toPx() }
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

    fun applyDragDelta(activeKey: Any, deltaY: Float) {
        dragOffsetY += deltaY

        var currentIdx = localList.indexOfFirst { key(it) == activeKey }
        if (currentIdx < 0) return

        val draggedHeight = (itemHeightsPx[activeKey] ?: 140).toFloat()

        // Check swap downward (can cross one or multiple items smoothly)
        while (dragOffsetY > 0f && currentIdx < localList.lastIndex) {
            val nextItem = localList[currentIdx + 1]
            val nextKey = key(nextItem)
            val nextHeight = (itemHeightsPx[nextKey] ?: 140).toFloat()
            val stepPx = nextHeight + spacingPx
            val threshold = (nextHeight * 0.5f) + (spacingPx * 0.5f)

            if (dragOffsetY > threshold) {
                val mutable = localList.toMutableList()
                val moved = mutable.removeAt(currentIdx)
                mutable.add(currentIdx + 1, moved)
                localList = mutable
                currentIdx += 1
                dragOffsetY -= stepPx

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

    fun finishActiveDrag() {
        val activeKey = draggingKey ?: return
        val residual = dragOffsetY
        val finalOrder = localList
        draggingKey = null
        dragOffsetY = 0f
        currentOnDraggingChange(false)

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

    fun cancelActiveDrag() {
        draggingKey = null
        dragOffsetY = 0f
        currentOnDraggingChange(false)
        localList = items
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(spacingPx, dragHandleWidthPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val hitItem = localList.firstOrNull { candidate ->
                        val k = key(candidate)
                        val top = itemTopsPx[k] ?: return@firstOrNull false
                        val h = itemHeightsPx[k] ?: return@firstOrNull false
                        down.position.y in (top - 8f)..(top + h + 8f)
                    } ?: return@awaitEachGesture

                    val isOnHandle = dragHandleWidthPx > 0f && down.position.x <= dragHandleWidthPx
                    val dragStart = if (isOnHandle) {
                        var initialOverSlop = 0f
                        val startChange = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            change.consume()
                            initialOverSlop = overSlop
                        }
                        if (startChange != null) startChange to initialOverSlop else null
                    } else {
                        val longPress = awaitLongPressOrCancellation(down.id)
                        if (longPress != null) longPress to 0f else null
                    } ?: return@awaitEachGesture

                    val (startChange, initialOverSlop) = dragStart
                    val activeKey = key(hitItem)
                    draggingKey = activeKey
                    dragOffsetY = 0f
                    currentOnDraggingChange(true)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                    if (initialOverSlop != 0f) {
                        applyDragDelta(activeKey, initialOverSlop)
                    }

                    val completed = verticalDrag(startChange.id) { change ->
                        val dy = change.positionChange().y
                        change.consume()
                        applyDragDelta(activeKey, dy)
                    }
                    if (completed) {
                        finishActiveDrag()
                    } else {
                        cancelActiveDrag()
                    }
                }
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
