package com.finance.myledger.ui.analytics.moneyin.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finance.myledger.domain.model.CounterpartySpend
import com.finance.myledger.domain.model.IncomeSource
import com.finance.myledger.domain.model.MonthlySourceTotal
import com.finance.myledger.domain.model.RecurringExpense
import com.finance.myledger.domain.model.SourceTotal
import com.finance.myledger.domain.model.TwoWayContact
import com.finance.myledger.ui.common.Dot
import com.finance.myledger.ui.common.DoubleRule
import com.finance.myledger.ui.common.LedgerCard
import com.finance.myledger.ui.common.SectionHeader
import com.finance.myledger.ui.common.ShareBar
import com.finance.myledger.ui.common.color
import com.finance.myledger.ui.common.countLabel
import com.finance.myledger.ui.common.formatCompact
import com.finance.myledger.ui.common.isIncome
import com.finance.myledger.ui.common.label
import com.finance.myledger.ui.common.rememberChartLabelPaint
import com.finance.myledger.ui.dashboard.components.formatKes
import com.finance.myledger.ui.theme.LedgerTheme
import com.finance.myledger.ui.theme.MetaStyle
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
    LedgerCard(modifier = modifier) {
        SectionHeader(title, subtitle)
        Spacer(Modifier.height(16.dp))
        content()
    }
}

/** A headline total set on the page with the double rule under it, like the Home balance. */
@Composable
private fun HeadlineTotal(label: String, amount: Double, note: String?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.width(IntrinsicSize.Max)) {
            Text(formatKes(amount), style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(8.dp))
            DoubleRule(Modifier.fillMaxWidth())
        }
        if (note != null) {
            Text(
                note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}

/** Headline for Money out. */
@Composable
fun SpendingSummaryCard(expenseTotal: Double, modifier: Modifier = Modifier) {
    HeadlineTotal(
        label = "You spent",
        amount = expenseTotal,
        note = "Money moved to your own accounts isn't counted",
        modifier = modifier
    )
}

/** Headline for Money in: what was earned, and what came in that isn't earnings. */
@Composable
fun IncomeSummaryCard(incomeTotal: Double, notIncomeTotal: Double, modifier: Modifier = Modifier) {
    HeadlineTotal(
        label = "You received",
        amount = incomeTotal,
        note = if (notIncomeTotal > 0) {
            "Plus ${formatKes(notIncomeTotal)} from your savings and loans, which isn't counted as income"
        } else null,
        modifier = modifier
    )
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
                .height(180.dp)
                .pointerInput(months) {
                    detectTapGestures { offset ->
                        selected = (offset.x / (size.width.toFloat() / months.size)).toInt().coerceIn(0, months.lastIndex)
                    }
                }
        ) {
            val labelH = 24.dp.toPx()
            val topPad = 20.dp.toPx()
            val chartH = size.height - labelH - topPad
            val baseline = topPad + chartH
            val groupW = size.width / months.size
            val barW = (groupW * 0.45f).coerceAtMost(24.dp.toPx())
            drawLine(gridColor, Offset(0f, baseline), Offset(size.width, baseline), strokeWidth = 1.dp.toPx())
            months.forEachIndexed { i, month ->
                val center = i * groupW + groupW / 2f
                val isSelected = i == selected
                if (isSelected) {
                    drawRoundRect(
                        color = highlight,
                        topLeft = Offset(i * groupW + 2.dp.toPx(), topPad - 4.dp.toPx()),
                        size = Size(groupW - 4.dp.toPx(), chartH + 4.dp.toPx()),
                        cornerRadius = CornerRadius(8.dp.toPx())
                    )
                }
                var top = baseline
                sources.forEach { source ->
                    val value = byMonth.getValue(month).filter { it.source == source }.sumOf { it.total }
                    if (value <= 0) return@forEach
                    val h = (value / maxTotal * chartH).toFloat()
                    // Unselected months step back so the selected one leads.
                    val color = if (isSelected) source.color() else source.color().copy(alpha = 0.45f)
                    drawRect(color, topLeft = Offset(center - barW / 2, top - h), size = Size(barW, h))
                    top -= h
                }
                val canvas = drawContext.canvas.nativeCanvas
                canvas.drawText(shortMonth(month), center, size.height - 6.dp.toPx(), if (isSelected) selectedPaint else paint)
                if (isSelected) {
                    canvas.drawText(formatCompact(totals[i]), center, top - 6.dp.toPx(), selectedPaint)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            sources.forEach { source ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(source.color())
                    Spacer(Modifier.width(8.dp))
                    Text(
                        source.label(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        val month = months[selected.coerceIn(0, months.lastIndex)]
        HorizontalDivider(Modifier.padding(vertical = 16.dp), color = LedgerTheme.colors.hairline)
        Row(Modifier.fillMaxWidth()) {
            Text(longMonth(month), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(formatKes(totals[selected.coerceIn(0, months.lastIndex)]), style = MaterialTheme.typography.titleSmall)
        }
        byMonth.getValue(month).sortedByDescending { it.total }.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Dot(row.source.color())
                Spacer(Modifier.width(8.dp))
                Text(row.source.label(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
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
            SectionHeader(
                "Not income",
                "Your own money coming back, or money you'll repay",
                Modifier.padding(top = 20.dp, bottom = 4.dp)
            )
            SourceRows(notIncome)
        }
    }
}

@Composable
private fun SourceRows(rows: List<SourceTotal>) {
    val total = rows.sumOf { it.total }.coerceAtLeast(0.01)
    rows.sortedByDescending { it.total }.forEach { item ->
        val share = (item.total / total).toFloat()
        Column(Modifier.padding(vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Dot(item.source.color())
                Spacer(Modifier.width(8.dp))
                Text(
                    item.source.label(),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(formatKes(item.total), style = MaterialTheme.typography.titleSmall)
            }
            ShareBar(share, color = item.source.color(), modifier = Modifier.padding(top = 8.dp))
            Text(
                "${percent(share)} · ${countLabel(item.transactionCount, "payment")}",
                style = MetaStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

/** Ranked people/places with each one's share of the listed total. The top one carries the accent. */
@Composable
fun RankedCounterpartiesCard(
    title: String,
    subtitle: String,
    items: List<CounterpartySpend>,
    emptyText: String,
    modifier: Modifier = Modifier
) {
    SectionCard(title, subtitle, modifier) {
        if (items.isEmpty()) {
            Text(emptyText, style = MaterialTheme.typography.bodyMedium)
            return@SectionCard
        }
        val max = items.maxOf { it.total }.coerceAtLeast(0.01)
        items.forEachIndexed { index, item ->
            Column(Modifier.padding(vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            item.counterparty,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            countLabel(item.transactionCount, "payment"),
                            style = MetaStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(formatKes(item.total), style = MaterialTheme.typography.titleSmall)
                }
                ShareBar(
                    fraction = (item.total / max).toFloat(),
                    color = if (index == 0) MaterialTheme.colorScheme.primary else LedgerTheme.colors.chartNeutral,
                    modifier = Modifier.padding(top = 8.dp)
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
        items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = LedgerTheme.colors.hairline)
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        item.counterparty,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${item.monthsSeen} of last 4 months · last ${dateFormat.format(Date(item.lastSeenMillis))}",
                        style = MetaStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("~${formatKes(item.averageAmount)}", style = MaterialTheme.typography.titleSmall)
                    Text("a month", style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        contacts.forEachIndexed { index, contact ->
            if (index > 0) HorizontalDivider(color = LedgerTheme.colors.hairline)
            val net = contact.net
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        contact.counterparty,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Received ${formatKes(contact.moneyIn)} · sent ${formatKes(contact.moneyOut)}",
                        style = MetaStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        (if (net >= 0) "+" else "−") + formatKes(abs(net)),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (net >= 0) LedgerTheme.colors.positive else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        if (net >= 0) "net to you" else "net from you",
                        style = MetaStyle,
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
