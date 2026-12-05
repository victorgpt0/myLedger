package com.finance.myledger.ui.analytics.moneyin.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.finance.myledger.domain.model.CounterpartySpend
import com.finance.myledger.domain.model.IncomeSource
import com.finance.myledger.domain.model.MonthlySourceTotal
import com.finance.myledger.domain.model.RecurringExpense
import com.finance.myledger.domain.model.SourceTotal
import com.finance.myledger.domain.model.TwoWayContact
import com.finance.myledger.ui.common.color
import com.finance.myledger.ui.common.countLabel
import com.finance.myledger.ui.common.formatCompact
import com.finance.myledger.ui.common.isIncome
import com.finance.myledger.ui.common.label
import com.finance.myledger.ui.dashboard.components.formatKes
import com.finance.myledger.ui.theme.ExpenseRed
import com.finance.myledger.ui.theme.IncomeGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val MAX_MONTHS = 12

@Composable
private fun SectionCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(modifier = modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun Dot(color: Color, size: Int = 10) {
    Box(Modifier.size(size.dp).background(color, CircleShape))
}

/** Headline for Money out. */
@Composable
fun SpendingSummaryCard(expenseTotal: Double, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                "You spent",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
            Text(
                formatKes(expenseTotal),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                "Money moved to your own accounts isn't counted.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
        }
    }
}

/** Headline for Money in: what was earned, and what came in that isn't earnings. */
@Composable
fun IncomeSummaryCard(incomeTotal: Double, notIncomeTotal: Double, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                "You received",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
            Text(
                formatKes(incomeTotal),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            if (notIncomeTotal > 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Plus ${formatKes(notIncomeTotal)} from your savings and loans, which isn't counted as income.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }
    }
}

/**
 * Income per month, stacked by source (savings and loans excluded). Tap a month for its figures;
 * the latest month is selected by default.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IncomeByMonthChart(rows: List<MonthlySourceTotal>, modifier: Modifier = Modifier) {
    SectionCard("Income by month", "Tap a month to see where it came from", modifier) {
        val income = rows.filter { it.source.isIncome }
        val months = income.map { it.yearMonth }.distinct().sorted().takeLast(MAX_MONTHS)
        if (months.isEmpty()) {
            Text("No income in this range", style = MaterialTheme.typography.bodyMedium)
            return@SectionCard
        }
        val sources = IncomeSource.entries.filter { s -> s.isIncome && income.any { it.source == s } }
        val byMonth = months.associateWith { m -> income.filter { it.yearMonth == m } }
        val totals = months.map { m -> byMonth.getValue(m).sumOf { it.total } }
        val maxTotal = totals.max().coerceAtLeast(1.0)
        var selected by remember(months) { mutableIntStateOf(months.lastIndex) }

        val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
        val highlight = MaterialTheme.colorScheme.surfaceVariant
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .pointerInput(months) {
                    detectTapGestures { offset ->
                        selected = (offset.x / (size.width.toFloat() / months.size)).toInt().coerceIn(0, months.lastIndex)
                    }
                }
        ) {
            val labelH = 20.dp.toPx()
            val topPad = 16.dp.toPx()
            val chartH = size.height - labelH - topPad
            val baseline = topPad + chartH
            val groupW = size.width / months.size
            val barW = (groupW * 0.5f).coerceAtMost(28.dp.toPx())
            val paint = android.graphics.Paint().apply {
                color = labelColor.toArgb()
                textSize = 10.dp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
                isAntiAlias = true
            }
            months.forEachIndexed { i, month ->
                val center = i * groupW + groupW / 2f
                if (i == selected) {
                    drawRoundRect(
                        color = highlight,
                        topLeft = Offset(i * groupW + 2.dp.toPx(), topPad - 4.dp.toPx()),
                        size = Size(groupW - 4.dp.toPx(), chartH + 4.dp.toPx()),
                        cornerRadius = CornerRadius(6.dp.toPx())
                    )
                }
                var top = baseline
                sources.forEach { source ->
                    val value = byMonth.getValue(month).filter { it.source == source }.sumOf { it.total }
                    if (value <= 0) return@forEach
                    val h = (value / maxTotal * chartH).toFloat()
                    drawRect(source.color(), topLeft = Offset(center - barW / 2, top - h), size = Size(barW, h))
                    top -= h
                }
                paint.isFakeBoldText = i == selected
                drawContext.canvas.nativeCanvas.drawText(shortMonth(month), center, size.height - 4.dp.toPx(), paint)
                if (i == selected) {
                    drawContext.canvas.nativeCanvas.drawText(formatCompact(totals[i]), center, top - 4.dp.toPx(), paint)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            sources.forEach { source ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(source.color(), 8)
                    Text(" ${source.label()}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        val month = months[selected.coerceIn(0, months.lastIndex)]
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(longMonth(month), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(formatKes(totals[selected.coerceIn(0, months.lastIndex)]), style = MaterialTheme.typography.labelLarge)
        }
        byMonth.getValue(month).sortedByDescending { it.total }.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Dot(row.source.color(), 8)
                Text(" ${row.source.label()}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(formatKes(row.total), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Where money came from, with income and not-income (savings, loans) kept visibly apart. */
@Composable
fun SourceBreakdownCard(sources: List<SourceTotal>, modifier: Modifier = Modifier) {
    SectionCard("Where it came from", modifier = modifier) {
        if (sources.isEmpty()) {
            Text("Nothing received in this range", style = MaterialTheme.typography.bodyMedium)
            return@SectionCard
        }
        val (income, notIncome) = sources.partition { it.source.isIncome }
        SourceRows(income)
        if (notIncome.isNotEmpty()) {
            Text(
                "Not income",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp)
            )
            Text(
                "Your own money coming back, or money you'll repay.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            SourceRows(notIncome)
        }
    }
}

@Composable
private fun SourceRows(rows: List<SourceTotal>) {
    val total = rows.sumOf { it.total }.coerceAtLeast(0.01)
    rows.sortedByDescending { it.total }.forEach { item ->
        val share = (item.total / total).toFloat()
        Column(Modifier.padding(vertical = 6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Dot(item.source.color())
                Text(
                    "  ${item.source.label()}",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                Text(formatKes(item.total), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            }
            LinearProgressIndicator(
                progress = { share },
                color = item.source.color(),
                strokeCap = StrokeCap.Round,
                drawStopIndicator = {},
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
            Text(
                "${percent(share)} · ${countLabel(item.transactionCount, "payment")}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/** Ranked people/places with each one's share of the listed total. */
@Composable
fun RankedCounterpartiesCard(
    title: String,
    subtitle: String,
    items: List<CounterpartySpend>,
    emptyText: String,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    SectionCard(title, subtitle, modifier) {
        if (items.isEmpty()) {
            Text(emptyText, style = MaterialTheme.typography.bodyMedium)
            return@SectionCard
        }
        val max = items.maxOf { it.total }.coerceAtLeast(0.01)
        items.forEach { item ->
            Column(Modifier.padding(vertical = 6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            item.counterparty,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            countLabel(item.transactionCount, "payment"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(formatKes(item.total), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                }
                LinearProgressIndicator(
                    progress = { (item.total / max).toFloat() },
                    color = barColor,
                    strokeCap = StrokeCap.Round,
                    drawStopIndicator = {},
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                )
            }
        }
    }
}

/** Payments that repeat monthly at a similar amount, e.g. salary or rent. */
@Composable
fun RegularPaymentsCard(
    title: String,
    description: String,
    items: List<RecurringExpense>,
    emptyText: String,
    modifier: Modifier = Modifier
) {
    SectionCard(title, description, modifier) {
        if (items.isEmpty()) {
            Text(emptyText, style = MaterialTheme.typography.bodyMedium)
            return@SectionCard
        }
        val dateFormat = SimpleDateFormat("d MMM", Locale.getDefault())
        items.forEach { item ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        item.counterparty,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "In ${item.monthsSeen} of the last 4 months · last on ${dateFormat.format(Date(item.lastSeenMillis))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("~${formatKes(item.averageAmount)}", style = MaterialTheme.typography.bodyLarge)
                    Text("a month", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** People and places money moves both ways with, and which way it nets out. */
@Composable
fun TwoWayContactsCard(contacts: List<TwoWayContact>, modifier: Modifier = Modifier) {
    SectionCard(
        "Both ways",
        "People and places you've both paid and received from",
        modifier
    ) {
        if (contacts.isEmpty()) {
            Text("No one in this range", style = MaterialTheme.typography.bodyMedium)
            return@SectionCard
        }
        contacts.forEach { contact ->
            val net = contact.net
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        contact.counterparty,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Received ${formatKes(contact.moneyIn)} · sent ${formatKes(contact.moneyOut)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        (if (net >= 0) "+" else "−") + formatKes(abs(net)),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (net >= 0) IncomeGreen else ExpenseRed
                    )
                    Text(
                        if (net >= 0) "net to you" else "net from you",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** "<1%" for a small but non-zero share, so a real source never reads as 0%. */
private fun percent(share: Float): String = when {
    share <= 0f -> "0%"
    share < 0.01f -> "<1%"
    else -> "${(share * 100).toInt()}%"
}

private fun parseYearMonth(yearMonth: String) =
    runCatching { SimpleDateFormat("yyyy-MM", Locale.US).parse(yearMonth) }.getOrNull()

private fun shortMonth(yearMonth: String): String =
    parseYearMonth(yearMonth)?.let { SimpleDateFormat("MMM", Locale.getDefault()).format(it) } ?: yearMonth

private fun longMonth(yearMonth: String): String =
    parseYearMonth(yearMonth)?.let { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(it) } ?: yearMonth
