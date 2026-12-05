package com.finance.myledger.ui.dashboard.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.finance.myledger.ui.common.LedgerCard
import com.finance.myledger.ui.common.countLabel

/**
 * Entry point to the review queue. Without it the queue is only reachable from the transactions
 * list, and unlabelled messages silently stay out of the totals.
 */
@Composable
fun ReviewBanner(count: Int, onReview: () -> Unit, modifier: Modifier = Modifier) {
    if (count <= 0) return
    LedgerCard(modifier = modifier, onClick = onReview, onClickLabel = "Review messages", contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.AutoMirrored.Outlined.Label,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    "${countLabel(count, "message")} need${if (count == 1) "s" else ""} a label",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    "Left out of your totals until you say what ${if (count == 1) "it is" else "they are"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
