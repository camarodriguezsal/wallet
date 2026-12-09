package com.camilo.wallet.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.camilo.wallet.designsystem.theme.LocalFinanceColors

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
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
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
