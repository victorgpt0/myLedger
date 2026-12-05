package com.finance.myledger.ui.dashboard.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.finance.myledger.domain.model.CategorySpend
import com.finance.myledger.ui.common.LedgerCard
import com.finance.myledger.ui.common.ShareBar
import com.finance.myledger.ui.common.label
import com.finance.myledger.ui.theme.LedgerTheme

/**
 * This month's spend and how it splits by category. A share reads best as a ranked list with
 * thin bars: the largest category carries the accent, the rest stay neutral.
 */
@Composable
fun MonthlySpendChart(
    monthlyTotal: Double,
    categorySpend: List<CategorySpend>,
    modifier: Modifier = Modifier
) {
    LedgerCard(modifier = modifier) {
        Text(
            text = "Spent this month",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = formatKes(monthlyTotal), style = MaterialTheme.typography.headlineLarge)
        Spacer(modifier = Modifier.height(16.dp))

        if (categorySpend.isEmpty()) {
            Text(
                text = "No spending this month",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@LedgerCard
        }

        val ranked = categorySpend.sortedByDescending { it.total }
        val total = ranked.sumOf { it.total }.coerceAtLeast(0.01)
        ranked.forEachIndexed { index, spend ->
            Column(Modifier.padding(vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        spend.category.label(),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${(spend.total / total * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                    Text(formatAmount(spend.total), style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.height(8.dp))
                ShareBar(
                    fraction = (spend.total / total).toFloat(),
                    color = if (index == 0) MaterialTheme.colorScheme.primary
                    else LedgerTheme.colors.chartNeutral
                )
            }
        }
    }
}
