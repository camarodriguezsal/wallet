package com.camilo.wallet.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camilo.wallet.designsystem.theme.LocalFinanceColors
import kotlin.math.abs
import kotlin.math.roundToInt

data class ChartCategorySliceUi(
    val label: String,
    val formattedAmount: String,
    val fraction: Float,
    val colorHex: Long
)

data class ChartMonthlyBarUi(
    val monthLabel: String,
    val incomeMajor: Double,
    val expenseMajor: Double
)

data class ChartBalanceTrendPointUi(
    val axisLabel: String,
    val fullDateLabel: String,
    val valueMajor: Double,
    val formattedValue: String
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CategoryDonutChart(
    slices: List<ChartCategorySliceUi>,
    centerLabel: String,
    centerSubLabel: String,
    modifier: Modifier = Modifier
) {
    if (slices.isEmpty()) {
        Text(
            text = "Aún no hay gastos categorizados en este periodo.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 12.dp)
        )
        return
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(136.dp)
                .semantics { contentDescription = "Gráfico de gastos por categoría" },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(124.dp)) {
                val strokeWidth = 20.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                var startAngle = -90f
                for (slice in slices) {
                    val sweep = (slice.fraction * 360f).coerceAtLeast(3f)
                    drawArc(
                        color = Color(slice.colorHex),
                        startAngle = startAngle,
                        sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = centerSubLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = centerLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            slices.take(5).forEach { slice ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(slice.colorHex))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = slice.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier
                            .weight(1f)
                            .basicMarquee(
                                iterations = Int.MAX_VALUE,
                                initialDelayMillis = 3500,
                                repeatDelayMillis = 3500
                            )
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${(slice.fraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun MonthlyCashFlowBarChart(
    points: List<ChartMonthlyBarUi>,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val maxVal = points.maxOfOrNull { maxOf(it.incomeMajor, it.expenseMajor) }
        ?.takeIf { it > 0.0 } ?: 1.0

    val needsHorizontalScroll = points.size > 7
    val rowModifier = if (needsHorizontalScroll) {
        Modifier
            .fillMaxWidth()
            .height(116.dp)
            .horizontalScroll(rememberScrollState())
    } else {
        Modifier
            .fillMaxWidth()
            .height(116.dp)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Evolución de ingresos y gastos" }
    ) {
        Row(
            modifier = rowModifier,
            horizontalArrangement = if (needsHorizontalScroll) Arrangement.spacedBy(12.dp) else Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            points.forEach { pt ->
                val incFrac = (pt.incomeMajor / maxVal).toFloat().coerceIn(0.04f, 1f)
                val expFrac = (pt.expenseMajor / maxVal).toFloat().coerceIn(0.04f, 1f)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier
                        .fillMaxHeight()
                        .then(if (needsHorizontalScroll) Modifier.width(46.dp) else Modifier)
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .fillMaxHeight(if (pt.incomeMajor > 0) incFrac else 0.03f)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(
                                    if (pt.incomeMajor > 0) financeColors.income
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .fillMaxHeight(if (pt.expenseMajor > 0) expFrac else 0.03f)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(
                                    if (pt.expenseMajor > 0) financeColors.expense
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = pt.monthLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun BalanceTrendLineChart(
    points: List<ChartBalanceTrendPointUi>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) {
        Text(
            text = "Sin datos suficientes para graficar la tendencia.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 12.dp)
        )
        return
    }

    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val zeroLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
    val surfaceBg = MaterialTheme.colorScheme.surface

    // Dynamic Y-axis auto-scaling around the actual [min, max] range of the selected period!
    val rawMin = points.minOf { it.valueMajor }
    val rawMax = points.maxOf { it.valueMajor }
    val showZeroLine = rawMin < 0.0
    val rawSpan = rawMax - rawMin
    val pad = if (rawSpan < 0.001) {
        maxOf(abs(rawMax) * 0.08, 1000.0)
    } else {
        rawSpan * 0.14
    }
    val yMin = rawMin - pad
    val yMax = if (showZeroLine) maxOf(rawMax + pad, pad * 0.65) else rawMax + pad
    val ySpan = (yMax - yMin).coerceAtLeast(1.0)
    val yMid = (yMin + yMax) / 2.0
    val zeroNormY = ((0.0 - yMin) / ySpan).toFloat().coerceIn(0f, 1f)

    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }

    // Choose 4 clean X-axis date labels evenly spaced across the period
    val xLabelIndices = remember(points.size) {
        when {
            points.size <= 4 -> points.indices.toList()
            else -> listOf(
                0,
                ((points.size - 1) / 3.0).roundToInt(),
                ((points.size - 1) * 2.0 / 3.0).roundToInt(),
                points.lastIndex
            ).distinct()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Gráfico de tendencia del saldo total" },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Optional selected point pill when the user taps on the chart
        selectedIndex?.let { idx ->
            points.getOrNull(idx)?.let { pt ->
                Surface(
                    color = lineColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${pt.fullDateLabel}: ${pt.formattedValue}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = lineColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Chart Area: Left Y-Axis Labels + Right Trend Line Canvas
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Auto-scaled Y-axis labels (Top, optional Mid, optional Zero break-even, Bottom)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(56.dp)
            ) {
                val density = LocalDensity.current
                val totalHeightPx = with(density) { maxHeight.toPx() }
                val topPadPx = with(density) { 8.dp.toPx() }
                val bottomPadPx = with(density) { 8.dp.toPx() }
                val usableHeightPx = (totalHeightPx - topPadPx - bottomPadPx).coerceAtLeast(1f)
                val zeroYPx = topPadPx + usableHeightPx * (1f - zeroNormY)
                val labelHalfPx = with(density) { 7.dp.toPx() }

                Text(
                    text = formatCompactAxisValue(yMax, currencySymbol),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.TopEnd)
                )
                if (!showZeroLine || abs(zeroNormY - 0.5f) >= 0.22f) {
                    Text(
                        text = formatCompactAxisValue(yMid, currencySymbol),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
                if (showZeroLine && zeroNormY in 0.10f..0.90f) {
                    Text(
                        text = "${currencySymbol}0",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset {
                                IntOffset(
                                    x = 0,
                                    y = (zeroYPx - labelHalfPx)
                                        .roundToInt()
                                        .coerceIn(
                                            (labelHalfPx * 2.4f).roundToInt(),
                                            (totalHeightPx - labelHalfPx * 4.4f).roundToInt().coerceAtLeast(1)
                                        )
                                )
                            }
                    )
                }
                Text(
                    text = formatCompactAxisValue(yMin, currencySymbol),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.BottomEnd)
                )
            }

            // Line + Area Fill Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(points) {
                        detectTapGestures { tapOffset ->
                            if (points.size == 1) {
                                selectedIndex = 0
                            } else {
                                val fraction = (tapOffset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val nearest = (fraction * (points.size - 1)).roundToInt()
                                    .coerceIn(0, points.lastIndex)
                                selectedIndex = if (selectedIndex == nearest) null else nearest
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val topPad = 8.dp.toPx()
                    val bottomPad = 8.dp.toPx()
                    val usableHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val usableWidth = size.width.coerceAtLeast(1f)

                    // 3 horizontal dashed guide lines (top, mid, bottom)
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    listOf(0f, 0.5f, 1f).forEach { frac ->
                        val y = topPad + usableHeight * frac
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(usableWidth, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }

                    // Conditional break-even zero line whenever balance dips below 0
                    if (showZeroLine) {
                        val zeroY = topPad + usableHeight * (1f - zeroNormY)
                        drawLine(
                            color = zeroLineColor,
                            start = Offset(0f, zeroY),
                            end = Offset(usableWidth, zeroY),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                        )
                    }

                    val coords = points.mapIndexed { idx, pt ->
                        val x = if (points.size == 1) {
                            usableWidth / 2f
                        } else {
                            (idx.toFloat() / (points.size - 1).toFloat()) * usableWidth
                        }
                        val normY = ((pt.valueMajor - yMin) / ySpan).toFloat().coerceIn(0f, 1f)
                        val y = topPad + usableHeight * (1f - normY)
                        Offset(x, y)
                    }

                    if (coords.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(coords.first().x, coords.first().y)
                            for (i in 1 until coords.size) {
                                val prev = coords[i - 1]
                                val curr = coords[i]
                                val midX = (prev.x + curr.x) / 2f
                                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(coords.last().x, topPad + usableHeight)
                            lineTo(coords.first().x, topPad + usableHeight)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    lineColor.copy(alpha = 0.24f),
                                    lineColor.copy(alpha = 0.01f)
                                ),
                                startY = topPad,
                                endY = topPad + usableHeight
                            )
                        )

                        drawPath(
                            path = linePath,
                            color = lineColor,
                            style = Stroke(
                                width = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // Draw dots for small series (<= 12 points) or always highlight last/selected point
                    coords.forEachIndexed { idx, pt ->
                        val isSelected = selectedIndex == idx
                        val isLast = idx == coords.lastIndex
                        if (isSelected) {
                            drawLine(
                                color = lineColor.copy(alpha = 0.45f),
                                start = Offset(pt.x, topPad),
                                end = Offset(pt.x, topPad + usableHeight),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawCircle(color = surfaceBg, radius = 6.dp.toPx(), center = pt)
                            drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = pt)
                        } else if (isLast || coords.size <= 10) {
                            drawCircle(color = surfaceBg, radius = 4.dp.toPx(), center = pt)
                            drawCircle(color = lineColor, radius = 2.8.dp.toPx(), center = pt)
                        }
                    }
                }
            }
        }

        // X-Axis Date Labels (aligned under the chart canvas, offset by Y-axis width)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 64.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            xLabelIndices.forEach { idx ->
                Text(
                    text = points[idx].axisLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

private fun formatCompactAxisValue(valueMajor: Double, symbol: String): String {
    val sign = if (valueMajor < 0) "-" else ""
    val absVal = abs(valueMajor)
    return when {
        absVal >= 1_000_000_000.0 -> "$sign$symbol${"%.1f".format(absVal / 1_000_000_000.0)}B"
        absVal >= 1_000_000.0 -> {
            val m = absVal / 1_000_000.0
            val text = if (m >= 100.0) "%.0f".format(m) else "%.1f".format(m)
            "$sign$symbol${text}M"
        }
        absVal >= 1_000.0 -> {
            val k = absVal / 1_000.0
            val text = if (k >= 100.0) "%.0f".format(k) else "%.1f".format(k)
            "$sign$symbol${text}k"
        }
        else -> "$sign$symbol${"%.0f".format(absVal)}"
    }
}
