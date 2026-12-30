package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.currency.CurrencyEngine
import com.example.data.model.CategoryBreakdown
import com.example.data.model.MonthlyFlowPoint
import com.example.ui.theme.SmartDaftarColors
import java.math.BigDecimal

@Composable
fun SixMonthFlowBarChart(
    points: List<MonthlyFlowPoint>,
    modifier: Modifier = Modifier
) {
    val fin = SmartDaftarColors.financial
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    val maxVal = points.maxOfOrNull {
        maxOf(it.income.toFloat(), it.expense.toFloat())
    }?.coerceAtLeast(1f) ?: 1f

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
        ) {
            val w = size.width
            val h = size.height
            val bottomPadding = 6.dp.toPx()
            val chartHeight = h - bottomPadding - 8.dp.toPx()

            // Horizontal subtle guide lines
            for (i in 0..3) {
                val y = 8.dp.toPx() + chartHeight * (i / 3f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (points.isEmpty()) return@Canvas
            val groupWidth = w / points.size
            val barWidth = (groupWidth * 0.28f).coerceAtMost(18.dp.toPx())
            val gap = 4.dp.toPx()

            points.forEachIndexed { idx, p ->
                val centerX = groupWidth * idx + groupWidth / 2f
                val incRatio = (p.income.toFloat() / maxVal).coerceIn(0f, 1f)
                val expRatio = (p.expense.toFloat() / maxVal).coerceIn(0f, 1f)

                val incH = (incRatio * chartHeight).coerceAtLeast(if (p.income > BigDecimal.ZERO) 6.dp.toPx() else 2.dp.toPx())
                val expH = (expRatio * chartHeight).coerceAtLeast(if (p.expense > BigDecimal.ZERO) 6.dp.toPx() else 2.dp.toPx())

                // Income bar
                drawRoundRect(
                    color = if (p.income > BigDecimal.ZERO) fin.income else fin.income.copy(alpha = 0.16f),
                    topLeft = Offset(centerX - barWidth - gap / 2f, h - bottomPadding - incH),
                    size = Size(barWidth, incH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                // Expense bar
                drawRoundRect(
                    color = if (p.expense > BigDecimal.ZERO) fin.expense else fin.expense.copy(alpha = 0.16f),
                    topLeft = Offset(centerX + gap / 2f, h - bottomPadding - expH),
                    size = Size(barWidth, expH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { p ->
                Text(
                    text = p.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendDot(color = fin.income, label = "الإيرادات")
            LegendDot(color = fin.expense, label = "المصاريف")
        }
    }
}

@Composable
fun CategoryDonutChart(
    items: List<CategoryBreakdown>,
    baseSymbol: String,
    modifier: Modifier = Modifier
) {
    val total = items.fold(BigDecimal.ZERO) { acc, i -> acc.add(i.totalInBase) }
    val sweepAnim by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(stiffness = 180f, dampingRatio = 0.85f),
        label = "donut_sweep"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(132.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(132.dp)) {
                val strokeWidth = 20.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

                if (items.isEmpty() || total <= BigDecimal.ZERO) {
                    drawArc(
                        color = Color.Gray.copy(alpha = 0.2f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                } else {
                    var startAngle = -90f
                    items.forEach { item ->
                        val sweep = (item.percent / 100f) * 360f * sweepAnim
                        drawArc(
                            color = parseColorHex(item.colorHex),
                            startAngle = startAngle,
                            sweepAngle = sweep.coerceAtLeast(1f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                        startAngle += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "الإجمالي",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    CurrencyEngine.formatAmount(total, ""),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    baseSymbol,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.take(5).forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(parseColorHex(item.colorHex))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.nameAr,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${item.percent.toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun BalanceTrendLineChart(
    values: List<BigDecimal>,
    labels: List<String>,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val fillTop = lineColor.copy(alpha = 0.22f)
    val fillBottom = lineColor.copy(alpha = 0.0f)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .padding(vertical = 4.dp)
        ) {
            if (values.size < 2) return@Canvas
            val minV = values.minOf { it.toFloat() }
            val maxV = values.maxOf { it.toFloat() }
            val range = (maxV - minV).coerceAtLeast(1f)
            val stepX = size.width / (values.size - 1)
            val padY = 12.dp.toPx()
            val usableH = size.height - padY * 2

            val linePath = Path()
            val fillPath = Path()

            values.forEachIndexed { i, v ->
                val x = i * stepX
                val y = padY + usableH * (1f - (v.toFloat() - minV) / range)
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(x, y))
            }

            fillPath.lineTo(size.width, size.height)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(listOf(fillTop, fillBottom))
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            labels.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
