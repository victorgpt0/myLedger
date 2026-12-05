package com.finance.myledger.ui.dashboard.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finance.myledger.domain.balance.BalanceGap
import com.finance.myledger.domain.model.Direction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MAX_SHOWN = 3

/**
 * Recent breaks in the balance chain: the balance moved with no M-PESA message to explain it.
 * Each can be dismissed (persisted). The review link only appears when there is something to
 * review — an unlabelled message is the most common explanation and the only one fixable in-app.
 */
@Composable
fun BalanceGapsCard(
    gaps: List<BalanceGap>,
    canReview: Boolean,
    onReview: () -> Unit,
    onDismiss: (BalanceGap) -> Unit,
    modifier: Modifier = Modifier
) {
    if (gaps.isEmpty()) return
    val day = SimpleDateFormat("d MMM", Locale.getDefault())
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 16.dp, bottom = 8.dp)) {
            Text("Money moved without a message", style = MaterialTheme.typography.titleMedium)
            Text(
                "Your balance changed but no M-PESA SMS explains it. Usually a deleted SMS, " +
                    "or one the app couldn't read.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp, top = 2.dp)
            )
            gaps.take(MAX_SHOWN).forEachIndexed { index, gap ->
                if (index > 0) HorizontalDivider(Modifier.padding(end = 12.dp))
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        val went = if (gap.direction == Direction.IN) "came in" else "went out"
                        Text(
                            "${formatKes(gap.amount)} $went",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        val from = day.format(Date(gap.fromTimestamp))
                        val to = day.format(Date(gap.timestamp))
                        Text(
                            if (from == to) "On $to" else "Between $from and $to",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDismiss(gap) }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss this gap")
                    }
                }
            }
            if (gaps.size > MAX_SHOWN) {
                Text(
                    "and ${gaps.size - MAX_SHOWN} more",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (canReview) {
                TextButton(onClick = onReview) { Text("Label unread messages") }
            }
        }
    }
}
