package com.finance.myledger.ui.dashboard.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.finance.myledger.domain.classifier.CounterpartyName
import com.finance.myledger.domain.model.Direction
import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.model.TransactionKind
import com.finance.myledger.domain.model.TransactionType
import com.finance.myledger.ui.common.LedgerCard
import com.finance.myledger.ui.common.Spacing
import com.finance.myledger.ui.theme.LedgerTheme
import com.finance.myledger.ui.theme.MetaStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Recent activity card — last few transactions with See all navigation.
 */
@Composable
fun RecentActivityCard(
    transactions: List<Transaction>,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    LedgerCard(
        modifier = modifier,
        contentPadding = PaddingValues(start = Spacing.card, end = 8.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Recent activity", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onSeeAll) { Text("See all") }
        }
        Column(Modifier.padding(end = 12.dp)) {
            if (transactions.isEmpty()) {
                Text(
                    text = "No transactions yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            } else {
                transactions.forEachIndexed { index, tx ->
                    if (index > 0) HorizontalDivider(color = LedgerTheme.colors.hairline)
                    TransactionRow(transaction = tx, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/**
 * One ledger line: who, when (mono meta), and the amount in a right-aligned figure column.
 * Money in is green, spending red (toned to the palette), transfers neutral.
 */
@Composable
fun TransactionRow(
    transaction: Transaction,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 0.dp
) {
    val amountColor = when (transaction.type) {
        TransactionType.INCOME -> LedgerTheme.colors.positive
        TransactionType.EXPENSE -> LedgerTheme.colors.negative
        TransactionType.TRANSFER -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val sign = when (transaction.direction) {
        Direction.IN -> "+"
        Direction.OUT -> "−"
    }
    Row(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 64.dp)
            .padding(horizontal = contentPadding, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                // Cleaned name: no masked phone numbers, paybill accounts or doubled spaces.
                text = CounterpartyName.display(transaction.counterparty),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = buildString {
                append(formatTime(transaction.timestamp))
                when {
                    transaction.kind == TransactionKind.LOAN -> append(" · Loan")
                    transaction.type == TransactionType.TRANSFER -> append(" · Transfer")
                }
                if (transaction.needsReview) append(" · Needs a label")
                transaction.feeAmount?.takeIf { it > 0 }?.let {
                    append(" · Fee ${formatAmount(it)}")
                }
            }
            Text(
                text = subtitle,
                style = MetaStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Text(
            text = "$sign${formatAmount(transaction.amount)}",
            style = MaterialTheme.typography.titleSmall,
            color = amountColor
        )
    }
}

private fun formatTime(millis: Long): String {
    val fmt = SimpleDateFormat("d MMM, h:mm a", Locale.getDefault())
    return fmt.format(Date(millis))
}
