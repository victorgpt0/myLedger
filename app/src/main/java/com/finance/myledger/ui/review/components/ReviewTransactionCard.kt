package com.finance.myledger.ui.review.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.finance.myledger.domain.model.Category
import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.rules.RuleKeys
import com.finance.myledger.domain.rules.TransactionLabel
import com.finance.myledger.ui.common.LabelPicker
import com.finance.myledger.ui.dashboard.components.formatKes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One message awaiting a label: who/when/how much, the SMS itself, then the shared [LabelPicker]. */
@Composable
fun ReviewTransactionCard(
    transaction: Transaction,
    impactOf: suspend (TransactionLabel, Category) -> Int,
    onSave: (TransactionLabel, Category) -> Unit,
    modifier: Modifier = Modifier
) {
    var showFullMessage by rememberSaveable(transaction.id) { mutableStateOf(false) }

    val identifiable = RuleKeys.isIdentifiable(transaction.counterparty)
    val name = if (identifiable) RuleKeys.display(transaction.counterparty) else "Unknown sender"

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp).animateContentSize()) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        SimpleDateFormat("EEE d MMM · h:mm a", Locale.getDefault()).format(Date(transaction.timestamp)),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(formatKes(transaction.amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(10.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().clickable { showFullMessage = !showFullMessage }
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        transaction.rawMessage,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = if (showFullMessage) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (showFullMessage) "Show less" else "Show full message",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            LabelPicker(
                transaction = transaction,
                initialLabel = null,
                impactOf = impactOf,
                onSave = onSave
            )
        }
    }
}
