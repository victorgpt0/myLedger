package com.finance.myledger.ui.dashboard.components

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.finance.myledger.ui.common.DoubleRule
import com.finance.myledger.ui.common.PixelatedText
import com.finance.myledger.ui.theme.MetaStyle
import java.text.NumberFormat
import java.util.Locale

/**
 * Fixed stand-in shown (pixelated) while the balance is hidden. Never derived from the real
 * balance, so the mosaic can't leak its size or digit count.
 */
private const val HIDDEN_PLACEHOLDER = "88,888.88"

/**
 * The closing line of the ledger: latest M-PESA balance from the most recent parsed SMS, set
 * large on the page with the double rule under it. The eye button hides it behind a pixelated
 * placeholder (persisted, so it stays hidden across launches).
 */
@Composable
fun BalanceCard(
    balance: Double?,
    hidden: Boolean,
    onToggleHidden: () -> Unit,
    feesThisMonth: Double,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "M-PESA balance",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onToggleHidden) {
                Icon(
                    imageVector = if (hidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    contentDescription = if (hidden) "Show balance" else "Hide balance",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Column(Modifier.width(IntrinsicSize.Max)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "Ksh",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Spacer(Modifier.width(8.dp))
                val style = MaterialTheme.typography.displayLarge
                val color = MaterialTheme.colorScheme.onSurface
                Crossfade(targetState = hidden, label = "balanceVisibility") { isHidden ->
                    if (isHidden) {
                        PixelatedText(
                            text = HIDDEN_PLACEHOLDER,
                            style = style,
                            color = color,
                            modifier = Modifier.semantics { contentDescription = "Balance hidden" }
                        )
                    } else {
                        Text(text = formatAmount(balance), style = style, color = color)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            DoubleRule(Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "${formatKes(feesThisMonth)} in fees this month",
            style = MetaStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** "12,345.00" with no currency, for places that set "Ksh" apart. */
internal fun formatAmount(amount: Double?): String {
    if (amount == null) return "—"
    val nf = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    return nf.format(amount)
}

internal fun formatKes(amount: Double?): String =
    if (amount == null) "—" else "Ksh ${formatAmount(amount)}"
