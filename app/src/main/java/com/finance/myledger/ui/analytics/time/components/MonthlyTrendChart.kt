package com.finance.myledger.ui.analytics.time.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finance.myledger.domain.model.MonthlyTotal
import com.finance.myledger.ui.common.Dot
import com.finance.myledger.ui.common.LedgerCard
import com.finance.myledger.ui.common.SectionHeader
import com.finance.myledger.ui.common.formatCompact
import com.finance.myledger.ui.common.rememberChartLabelPaint
import com.finance.myledger.ui.dashboard.components.formatKes
import com.finance.myledger.ui.theme.LedgerTheme
import com.finance.myledger.ui.theme.MetaStyle
import java.text.SimpleDateFormat
import java.util.Locale

private const val MAX_MONTHS = 12

/**
 * Received vs spent per month: the main chart of the Trends screen. The selected month's spending
 * carries the accent; every other bar is a neutral step, so the eye lands on one number. Tap a
 * month to see its figures; the latest month is selected by default. Long ranges show the most
 * recent [MAX_MONTHS] months.
 */
@Composable
fun MonthlyTrendChart(
    months: List<MonthlyTotal>,
    modifier: Modifier = Modifier
) {
    LedgerCard(modifier = modifier) {
        SectionHeader(
            "Month by month",
            if (months.size > MAX_MONTHS) "Latest $MAX_MONTHS months · tap a month for details"
            else "Tap a month for details · wallet transfers excluded"
        )
        Spacer(modifier = Modifier.height(16.dp))

        if (months.isEmpty()) {
            Text("No data in this range", style = MaterialTheme.typography.bodyMedium)
            return@LedgerCard
        }

        val shown = months.takeLast(MAX_MONTHS)
        var selected by remember(shown) { mutableIntStateOf(shown.lastIndex) }
        val month = shown[selected.coerceIn(0, shown.lastIndex)]

        MonthDetail(month)
        Spacer(modifier = Modifier.height(20.dp))

        val maxVal = shown.maxOf { maxOf(it.income, it.expense) }.coerceAtLeast(1.0)
        val spent = MaterialTheme.colorScheme.primary
        val spentQuiet = spent.copy(alpha = 0.35f)
        val received = LedgerTheme.colors.chartNeutral
        val receivedSelected = LedgerTheme.colors.muted
        val highlight = MaterialTheme.colorScheme.surfaceVariant
        val gridColor = LedgerTheme.colors.hairline
        val density = LocalDensity.current
        val paint = rememberChartLabelPaint(textSizePx = with(density) { 11.sp.toPx() })
        val selectedPaint = rememberChartLabelPaint(
            color = MaterialTheme.colorScheme.onSurface,
            textSizePx = with(density) { 11.sp.toPx() }
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .pointerInput(shown) {
                    detectTapGestures { offset ->
                        val groupWidth = size.width.toFloat() / shown.size
                        selected = (offset.x / groupWidth).toInt().coerceIn(0, shown.lastIndex)
                    }
                }
        ) {
            val labelH = 24.dp.toPx()
            val topPad = 16.dp.toPx()
            val chartH = size.height - labelH - topPad
            val baseline = topPad + chartH
            val groupWidth = size.width / shown.size
            val barWidth = (groupWidth * 0.3f).coerceAtMost(16.dp.toPx())
            val hairline = 1.dp.toPx()

            // Muted grid: top (max), middle and baseline, with the scale in mono at the top right.
            listOf(topPad, topPad + chartH / 2, baseline).forEach { y ->
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = hairline)
            }
            paint.textAlign = android.graphics.Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText(formatCompact(maxVal), size.width, topPad - 4.dp.toPx(), paint)
            paint.textAlign = android.graphics.Paint.Align.CENTER

            shown.forEachIndexed { index, m ->
                val isSelected = index == selected
                val groupLeft = index * groupWidth
                val center = groupLeft + groupWidth / 2f
                if (isSelected) {
                    drawRoundRect(
                        color = highlight,
                        topLeft = Offset(groupLeft + 2.dp.toPx(), topPad),
                        size = Size(groupWidth - 4.dp.toPx(), chartH),
                        cornerRadius = CornerRadius(8.dp.toPx())
                    )
                }
                val incomeH = (m.income / maxVal * chartH).toFloat()
                val expenseH = (m.expense / maxVal * chartH).toFloat()
                drawRoundRect(
                    color = if (isSelected) receivedSelected else received,
                    topLeft = Offset(center - barWidth - 1.dp.toPx(), baseline - incomeH),
                    size = Size(barWidth, incomeH),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
                drawRoundRect(
                    color = if (isSelected) spent else spentQuiet,
                    topLeft = Offset(center + 1.dp.toPx(), baseline - expenseH),
                    size = Size(barWidth, expenseH),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
                drawContext.canvas.nativeCanvas.drawText(
                    shortMonth(m.yearMonth),
                    center,
                    size.height - 6.dp.toPx(),
                    if (isSelected) selectedPaint else paint
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Legend(received = receivedSelected, spent = spent)
    }
}

@Composable
private fun MonthDetail(month: MonthlyTotal) {
    val net = month.income - month.expense
    Column {
        Text(longMonth(month.yearMonth), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Figure("Received", formatCompact(month.income))
            Figure("Spent", formatCompact(month.expense))
            Figure(
                "Net",
                (if (net >= 0) "+" else "−") + formatCompact(kotlin.math.abs(net)),
                if (net >= 0) LedgerTheme.colors.positive else LedgerTheme.colors.negative
            )
        }
        if (month.fees > 0) {
            Text(
                text = "incl. ${formatKes(month.fees)} in fees",
                style = MetaStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun Figure(label: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, color = color)
    }
}

@Composable
private fun Legend(received: Color, spent: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(received)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Received", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(16.dp))
        Dot(spent)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Spent", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun parseYearMonth(yearMonth: String) =
    runCatching { SimpleDateFormat("yyyy-MM", Locale.US).parse(yearMonth) }.getOrNull()

private fun shortMonth(yearMonth: String): String =
    parseYearMonth(yearMonth)?.let { SimpleDateFormat("MMM", Locale.getDefault()).format(it) } ?: yearMonth

private fun longMonth(yearMonth: String): String =
    parseYearMonth(yearMonth)?.let { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(it) } ?: yearMonth
