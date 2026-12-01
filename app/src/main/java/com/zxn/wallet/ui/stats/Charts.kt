package com.zxn.wallet.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxn.wallet.ui.theme.flatGradient
import com.zxn.wallet.ui.theme.verticalFlat

data class DonutSlice(val value: Long, val color: Color)

/** Flat-gradient donut. [center] is drawn in the hole. */
@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 26.dp,
    center: @Composable () -> Unit = {},
) {
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val topLeft = Offset(stroke / 2, stroke / 2)
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val total = slices.sumOf { it.value }.toFloat()
            if (total <= 0f) {
                drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                return@Canvas
            }
            val gap = if (slices.size > 1) 2.5f else 0f
            var start = -90f
            slices.forEach { s ->
                val sweep = 360f * s.value / total
                drawArc(
                    brush = flatGradient(s.color),
                    startAngle = start + gap / 2,
                    sweepAngle = (sweep - gap).coerceAtLeast(0.5f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke),
                )
                start += sweep
            }
        }
        Box(Modifier.padding(strokeWidth + 8.dp), contentAlignment = Alignment.Center) { center() }
    }
}

/** Grouped income/expense bars with flat gradients; tap a slot to select it. */
@Composable
fun BarChart(
    data: List<BarBucket>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    incomeColor: Color,
    expenseColor: Color,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val highlight = MaterialTheme.colorScheme.surfaceContainerHigh

    Canvas(
        modifier
            .fillMaxWidth()
            .height(200.dp)
            .pointerInput(data.size, selected) {
                detectTapGestures { pos ->
                    if (data.isNotEmpty()) {
                        val i = (pos.x / (size.width.toFloat() / data.size)).toInt().coerceIn(0, data.size - 1)
                        onSelect(if (i == selected) null else i)
                    }
                }
            },
    ) {
        val n = data.size
        if (n == 0) return@Canvas
        val labelH = 22.dp.toPx()
        val chartH = size.height - labelH
        val slot = size.width / n
        val max = data.maxOf { maxOf(it.income, it.expense) }.coerceAtLeast(1L).toFloat()

        drawLine(gridColor, Offset(0f, chartH), Offset(size.width, chartH), strokeWidth = 1.dp.toPx())

        data.forEachIndexed { i, b ->
            val x0 = i * slot
            if (i == selected) drawRoundRect(highlight, Offset(x0, 0f), Size(slot, size.height), CornerRadius(8.dp.toPx()))

            val barW = (slot * 0.32f).coerceAtMost(14.dp.toPx())
            val gap = barW * 0.25f
            val gx = x0 + (slot - (barW * 2 + gap)) / 2

            fun bar(value: Long, color: Color, x: Float) {
                if (value <= 0) return
                val h = (value / max * chartH).coerceAtLeast(3.dp.toPx())
                val top = chartH - h
                drawRoundRect(
                    brush = verticalFlat(color, top, chartH),
                    topLeft = Offset(x, top),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2),
                )
            }
            bar(b.income, incomeColor, gx)
            bar(b.expense, expenseColor, gx + barW + gap)

            if (n <= 12 || i % 5 == 0) {
                val layout = measurer.measure(b.label, labelStyle)
                drawText(layout, topLeft = Offset(x0 + (slot - layout.size.width) / 2, chartH + 4.dp.toPx()))
            }
        }
    }
}

data class LineSeries(val values: List<Long>, val color: Color, val dashed: Boolean = false, val fill: Boolean = false)

/**
 * Simple line chart (custom Canvas, no chart library). All series share one Y scale; X spans [slots] positions so a
 * shorter series (e.g. the current, unfinished month) stops where "today" is.
 */
@Composable
fun LineChart(
    series: List<LineSeries>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    slots: Int = maxOf(labels.size, series.maxOfOrNull { it.values.size } ?: 0),
    height: Dp = 180.dp,
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(height)) {
        if (slots < 2 || series.all { it.values.isEmpty() }) return@Canvas
        val labelH = 22.dp.toPx()
        val top = 6.dp.toPx()
        val chartH = size.height - labelH - top
        val all = series.flatMap { it.values }
        val max = all.maxOrNull()?.coerceAtLeast(1L) ?: 1L
        val min = minOf(0L, all.minOrNull() ?: 0L)
        val span = (max - min).coerceAtLeast(1L).toFloat()
        val stepX = size.width / (slots - 1)
        fun y(v: Long) = top + chartH - (v - min) / span * chartH

        // baseline (zero) + mid grid line
        drawLine(gridColor, Offset(0f, y(0)), Offset(size.width, y(0)), strokeWidth = 1.dp.toPx())
        drawLine(gridColor.copy(alpha = 0.5f), Offset(0f, top + chartH / 2), Offset(size.width, top + chartH / 2), strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))

        series.forEach { s ->
            if (s.values.isEmpty()) return@forEach
            val path = Path()
            s.values.forEachIndexed { i, v ->
                val x = i * stepX
                if (i == 0) path.moveTo(x, y(v)) else path.lineTo(x, y(v))
            }
            if (s.fill && s.values.size > 1) {
                val area = Path().apply {
                    addPath(path)
                    lineTo((s.values.size - 1) * stepX, top + chartH)
                    lineTo(0f, top + chartH)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(s.color.copy(alpha = 0.28f), s.color.copy(alpha = 0.02f)), startY = top, endY = top + chartH))
            }
            drawPath(
                path, s.color,
                style = Stroke(
                    width = if (s.dashed) 2.dp.toPx() else 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round,
                    pathEffect = if (s.dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null,
                ),
            )
            if (!s.dashed) {
                val lx = (s.values.size - 1) * stepX
                drawCircle(s.color, radius = 4.5.dp.toPx(), center = Offset(lx, y(s.values.last())))
            }
        }

        val every = when {
            labels.size <= 12 -> 1
            else -> 5
        }
        labels.forEachIndexed { i, l ->
            if (i % every != 0 && i != labels.size - 1) return@forEachIndexed
            val layout = measurer.measure(l, labelStyle)
            val x = (i * stepX - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
            drawText(layout, topLeft = Offset(x, size.height - labelH + 4.dp.toPx()))
        }
    }
}
