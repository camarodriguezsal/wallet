package com.camilo.wallet.presentation.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

/**
 * Deterministic, zero-jitter bottom sheet built to avoid Material 3 1.4.x
 * ModalBottomSheet AnchoredDraggable + verticalScroll oscillation bugs (b/486562294 / b/467297218).
 *
 * Guarantees:
 * - Uniform max height (88% of viewport) so sheets never creep into the status bar.
 * - Strictly non-bouncy tween animations (FastOutSlowInEasing) that always settle cleanly.
 * - Clamped downward drag (offsetY >= 0f) so upward swipes can never bounce or shake the sheet.
 * - Smooth swipe-down-to-dismiss from either the top handle or scrolled-to-top content.
 */
@Composable
fun WalletModalSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
    headerContent: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dismissThresholdPx = with(density) { 105.dp.toPx() }

    val slideProgress = remember { Animatable(1f) }
    val dragOffsetY = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        slideProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
        )
    }

    val animateDismiss: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            scope.launch {
                val targetHeight = sheetHeightPx.coerceAtLeast(600f)
                dragOffsetY.animateTo(
                    targetValue = targetHeight,
                    animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
                )
                onDismissRequest()
            }
        }
    }

    val settleDrag: (Float) -> Unit = { velocityY ->
        if (!isDismissing) {
            if (dragOffsetY.value > dismissThresholdPx || velocityY > 900f) {
                animateDismiss()
            } else {
                scope.launch {
                    dragOffsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                    )
                }
            }
        }
    }

    val scrollState = rememberScrollState()
    val sheetNestedScroll = remember(scrollState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (isDismissing) return Offset.Zero
                // If user pulled sheet down and now drags back up before releasing, close the gap first
                if (dragOffsetY.value > 0f && available.y < 0f) {
                    val delta = available.y.coerceAtLeast(-dragOffsetY.value)
                    scope.launch {
                        dragOffsetY.snapTo((dragOffsetY.value + delta).coerceAtLeast(0f))
                    }
                    return Offset(0f, delta)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (isDismissing) return Offset.Zero
                // Only pull sheet down when scrolled to very top and user drags downward
                if (source == NestedScrollSource.UserInput && available.y > 0f && scrollState.value == 0) {
                    scope.launch {
                        dragOffsetY.snapTo((dragOffsetY.value + available.y).coerceAtLeast(0f))
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragOffsetY.value > 0f) {
                    settleDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (dragOffsetY.value > 0f) {
                    settleDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    Dialog(
        onDismissRequest = animateDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentAlignment = Alignment.BottomCenter
        ) {
            val maxSheetHeight = maxHeight * 0.88f
            val fallbackHeightPx = with(density) { (maxHeight * 0.65f).toPx() }
            val effectiveHeightPx = if (sheetHeightPx > 0f) sheetHeightPx else fallbackHeightPx
            val scrimAlpha = (1f - slideProgress.value) *
                (1f - (dragOffsetY.value / effectiveHeightPx).coerceIn(0f, 1f)) * 0.58f

            // Dimmed scrim outside the sheet
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha.coerceIn(0f, 0.58f)))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = animateDismiss
                    )
            )

            Surface(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
                ),
                shadowElevation = 12.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .onSizeChanged { size -> sheetHeightPx = size.height.toFloat() }
                    .graphicsLayer {
                        translationY = (slideProgress.value * effectiveHeightPx) + dragOffsetY.value
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    // Draggable handle + optional pinned header
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .draggable(
                                orientation = Orientation.Vertical,
                                state = rememberDraggableState { delta ->
                                    if (!isDismissing) {
                                        scope.launch {
                                            dragOffsetY.snapTo((dragOffsetY.value + delta).coerceAtLeast(0f))
                                        }
                                    }
                                },
                                onDragStopped = { velocity -> settleDrag(velocity) }
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(38.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                            )
                        }
                        if (headerContent != null) {
                            headerContent()
                        }
                    }

                    // Scrollable or fixed sheet body
                    val bodyModifier = if (scrollable) {
                        Modifier
                            .fillMaxWidth()
                            .nestedScroll(sheetNestedScroll)
                            .verticalScroll(scrollState, overscrollEffect = null)
                    } else {
                        Modifier.fillMaxWidth()
                    }
                    Column(
                        modifier = bodyModifier,
                        content = content
                    )
                }
            }
        }
    }
}
