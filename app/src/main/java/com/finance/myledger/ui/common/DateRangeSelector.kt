package com.finance.myledger.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.finance.myledger.domain.model.DateRange
import com.finance.myledger.ui.theme.LedgerTheme

/**
 * Shared date-range selector for the Trends and People screens: a quiet button naming the
 * period, opening a menu of presets.
 */
@Composable
fun DateRangeSelector(
    selected: DateRange,
    onSelected: (DateRange) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val options = remember {
        listOf(
            DateRange.ThisMonth,
            DateRange.LastMonth,
            DateRange.Last3Months,
            DateRange.Last6Months,
            DateRange.ThisYear,
            DateRange.AllTime
        )
    }

    Box(modifier.padding(horizontal = Spacing.page)) {
        OutlinedButton(
            onClick = { expanded = true },
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, LedgerTheme.colors.hairline),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            contentPadding = PaddingValues(start = 16.dp, end = 12.dp)
        ) {
            Text(selected.label(), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Outlined.ExpandMore,
                contentDescription = "Change date range",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label()) },
                    trailingIcon = if (option == selected) {
                        { Icon(Icons.Filled.Check, contentDescription = "Selected", modifier = Modifier.size(18.dp)) }
                    } else null,
                    onClick = {
                        onSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

fun DateRange.label(): String = when (this) {
    DateRange.ThisMonth -> "This month"
    DateRange.LastMonth -> "Last month"
    DateRange.Last3Months -> "Last 3 months"
    DateRange.Last6Months -> "Last 6 months"
    DateRange.ThisYear -> "This year"
    DateRange.AllTime -> "All time"
    is DateRange.Custom -> "Custom"
}
