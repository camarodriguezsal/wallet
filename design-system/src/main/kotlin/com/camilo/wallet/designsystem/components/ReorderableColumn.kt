package com.camilo.wallet.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.mutableIntStateOf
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Zero-jump reorderable vertical container:
 * - Never mutates layout order mid-drag; items glide purely via translationY so there are
 *   zero 1-frame layout teleports during swaps.
 * - Supports BOTH immediate drag when touching the left drag-handle zone ([dragHandleWidth])
 *   AND long-press + drag anywhere else on the card body.
 * - On release, smoothly settles the dragged card into the exact target slot before atomically
 *   committing the new order (0px visual discontinuity) and guards against stale async emits
 *   from DataStore/Room while persistence completes.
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
    var pendingCommittedKeys by remember { mutableStateOf<List<Any>?>(null) }

    var draggingKey by remember { mutableStateOf<Any?>(null) }
    var draggedOriginalIndex by remember { mutableIntStateOf(-1) }
    var targetIndex by remember { mutableIntStateOf(-1) }
    var isSettling by remember { mutableStateOf(false) }

    val dragOffsetY = remember { Animatable(0f, Float.VectorConverter) }
    val itemTopsPx = remember { mutableStateMapOf<Any, Float>() }
    val itemHeightsPx = remember { mutableStateMapOf<Any, Int>() }

    // Frozen geometry captured at drag start so layout callbacks never perturb math mid-drag
    var frozenTops by remember { mutableStateOf<List<Float>>(emptyList()) }
    var frozenHeights by remember { mutableStateOf<List<Float>>(emptyList()) }

    // Synchronize external items cleanly without reverting to stale order right after a drop
    LaunchedEffect(items, draggingKey, isSettling) {
        if (draggingKey != null || isSettling) return@LaunchedEffect
        val pending = pendingCommittedKeys
        if (pending != null) {
            val incomingKeys = items.map(key)
            if (incomingKeys == pending) {
                pendingCommittedKeys = null
                localList = items
            } else if (incomingKeys.toSet() != pending.toSet()) {
                // External add/delete happened
                pendingCommittedKeys = null
                localList = items
            } else {
                // Incoming list is still the stale pre-save order; wait briefly for DataStore/Room
                delay(650L)
                pendingCommittedKeys = null
                localList = items
            }
        } else {
            localList = items
        }
    }

    fun computeTargetIndexForOffset(draggedIdx: Int, offsetY: Float): Int {
        if (draggedIdx !in frozenTops.indices || frozenTops.size <= 1) return draggedIdx
        val draggedCenterY = frozenTops[draggedIdx] + offsetY + (frozenHeights[draggedIdx] / 2f)
        var computed = 0
        for (i in frozenTops.indices) {
            if (i == draggedIdx) continue
            val centerI = frozenTops[i] + (frozenHeights[i] / 2f)
            if (draggedCenterY > centerI) {
                computed++
            }
        }
        return computed.coerceIn(0, frozenTops.lastIndex)
    }

    fun computeRestOffsetY(draggedIdx: Int, finalTargetIdx: Int): Float {
        if (draggedIdx !in frozenTops.indices || finalTargetIdx !in frozenTops.indices || draggedIdx == finalTargetIdx) {
            return 0f
        }
        return if (finalTargetIdx < draggedIdx) {
            frozenTops[finalTargetIdx] - frozenTops[draggedIdx]
        } else {
            val targetBottom = frozenTops[finalTargetIdx] + frozenHeights[finalTargetIdx]
            (targetBottom - frozenHeights[draggedIdx]) - frozenTops[draggedIdx]
        }
    }

    fun updateDragOffset(newOffsetY: Float): Float {
        val draggedIdx = draggedOriginalIndex
        if (draggedIdx !in frozenTops.indices) return 0f

        val topLimit = (frozenTops.first() - frozenTops[draggedIdx]) - 28f
        val bottomLimit = ((frozenTops.last() + frozenHeights.last()) - (frozenTops[draggedIdx] + frozenHeights[draggedIdx])) + 28f
        val clamped = newOffsetY.coerceIn(topLimit, bottomLimit)

        scope.launch { dragOffsetY.snapTo(clamped) }

        val newTarget = computeTargetIndexForOffset(draggedIdx, clamped)
        if (newTarget != targetIndex) {
            targetIndex = newTarget
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        return clamped
    }

    fun settleAndCommit(cancelled: Boolean) {
        val activeKey = draggingKey ?: return
        val fromIdx = draggedOriginalIndex
        val toIdx = if (cancelled) fromIdx else targetIndex.coerceIn(0, localList.lastIndex)
        val restOffsetY = computeRestOffsetY(fromIdx, toIdx)

        isSettling = true
        scope.launch {
            dragOffsetY.animateTo(
                targetValue = restOffsetY,
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
            )
            val didMove = !cancelled && fromIdx in localList.indices && toIdx in localList.indices && fromIdx != toIdx
            val finalOrder = if (didMove) {
                localList.toMutableList().apply {
                    val moved = removeAt(fromIdx)
                    add(toIdx, moved)
                }
            } else {
                localList
            }

            // Atomic commit: new layout order matches the exact settled pixel coordinates (0px jump!)
            if (didMove) {
                pendingCommittedKeys = finalOrder.map(key)
                localList = finalOrder
            }
            draggingKey = null
            draggedOriginalIndex = -1
            targetIndex = -1
            isSettling = false
            dragOffsetY.snapTo(0f)
            currentOnDraggingChange(false)

            if (didMove) {
                currentOnReorder(finalOrder)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(spacingPx, dragHandleWidthPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (isSettling || draggingKey != null) return@awaitEachGesture

                    val hitIdx = localList.indexOfFirst { candidate ->
                        val k = key(candidate)
                        val top = itemTopsPx[k] ?: return@indexOfFirst false
                        val h = itemHeightsPx[k] ?: return@indexOfFirst false
                        down.position.y in (top - 8f)..(top + h + 8f)
                    }
                    if (hitIdx < 0) return@awaitEachGesture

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

                    // Freeze current measured geometry before beginning translation-only drag
                    val snapTops = localList.map { itemTopsPx[key(it)] ?: 0f }
                    val snapHeights = localList.map { (itemHeightsPx[key(it)] ?: 140).toFloat() }
                    frozenTops = snapTops
                    frozenHeights = snapHeights

                    val activeKey = key(localList[hitIdx])
                    draggingKey = activeKey
                    draggedOriginalIndex = hitIdx
                    targetIndex = hitIdx
                    isSettling = false
                    scope.launch { dragOffsetY.snapTo(0f) }
                    currentOnDraggingChange(true)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                    var runningOffset = 0f
                    if (initialOverSlop != 0f) {
                        runningOffset = updateDragOffset(runningOffset + initialOverSlop)
                    }

                    val completed = verticalDrag(startChange.id) { change ->
                        val dy = change.positionChange().y
                        change.consume()
                        runningOffset = updateDragOffset(runningOffset + dy)
                    }
                    settleAndCommit(cancelled = !completed)
                }
            },
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        val draggedStepPx = if (draggedOriginalIndex in frozenHeights.indices) {
            frozenHeights[draggedOriginalIndex] + spacingPx
        } else {
            0f
        }

        localList.forEachIndexed { index, item ->
            val itemKey = key(item)
            key(itemKey) {
                val isDragged = draggingKey == itemKey
                val isActivelyLifted = isDragged && !isSettling
                val scale by animateFloatAsState(
                    targetValue = if (isActivelyLifted) 1.025f else 1f,
                    animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                    label = "drag_scale"
                )
                val elevation by animateFloatAsState(
                    targetValue = if (isActivelyLifted) 22f else 0f,
                    animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                    label = "drag_elevation"
                )

                val desiredNeighborShift = if (
                    draggingKey == null || isDragged || draggedOriginalIndex < 0 || targetIndex < 0
                ) {
                    0f
                } else {
                    when {
                        targetIndex < draggedOriginalIndex && index in targetIndex until draggedOriginalIndex -> draggedStepPx
                        targetIndex > draggedOriginalIndex && index in (draggedOriginalIndex + 1)..targetIndex -> -draggedStepPx
                        else -> 0f
                    }
                }

                val neighborShift = remember { Animatable(0f, Float.VectorConverter) }
                LaunchedEffect(desiredNeighborShift, draggingKey) {
                    if (draggingKey == null) {
                        neighborShift.snapTo(0f)
                    } else if (!isDragged) {
                        neighborShift.animateTo(
                            targetValue = desiredNeighborShift,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragged) 20f else if (desiredNeighborShift != 0f) 5f else 0f)
                        .onGloballyPositioned { coords ->
                            if (draggingKey == null && !isSettling) {
                                itemTopsPx[itemKey] = coords.positionInParent().y
                                if (coords.size.height > 0) {
                                    itemHeightsPx[itemKey] = coords.size.height
                                }
                            }
                        }
                        .graphicsLayer {
                            translationY = when {
                                draggingKey == null -> 0f
                                isDragged -> dragOffsetY.value
                                else -> neighborShift.value
                            }
                            scaleX = scale
                            scaleY = scale
                            shadowElevation = elevation
                        }
                ) {
                    itemContent(item, isActivelyLifted, index, localList.size)
                }
            }
        }
    }
}
