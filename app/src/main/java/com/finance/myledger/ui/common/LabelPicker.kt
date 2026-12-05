package com.finance.myledger.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.finance.myledger.domain.model.Category
import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.rules.RuleKeys
import com.finance.myledger.domain.rules.TransactionLabel


/**
 * "What is this?" — shared by the review queue and the edit sheet on the transactions list.
 * The user picks a type, a category only for spending, reads what saving will also change, and
 * only then saves: a choice can relabel past transactions with the same party, so nothing happens
 * on a single tap.
 *
 * @param initialLabel null for a new label (review queue); the current label when correcting.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LabelPicker(
    transaction: Transaction,
    initialLabel: TransactionLabel?,
    impactOf: suspend (TransactionLabel, Category) -> Int,
    onSave: (TransactionLabel, Category) -> Unit,
    modifier: Modifier = Modifier,
    saveLabel: String = "Save",
    learnsShape: Boolean = true
) {
    var choice by rememberSaveable(transaction.id) { mutableStateOf(initialLabel) }
    var category by rememberSaveable(transaction.id) { mutableStateOf(transaction.category) }
    var impact by rememberSaveable(transaction.id) { mutableStateOf<Int?>(null) }
    LaunchedEffect(choice, category) { impact = choice?.let { impactOf(it, category) } }

    val identifiable = RuleKeys.isIdentifiable(transaction.counterparty)
    val name = if (identifiable) RuleKeys.display(transaction.counterparty) else "this sender"
    val unchanged = initialLabel != null && choice == initialLabel &&
        (choice != TransactionLabel.EXPENSE || category == transaction.category)

    Column(modifier) {
        Text("What is this?", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        // Chips rather than a segmented row: four choices don't fit one row on small phones.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TransactionLabel.entries.forEach { option ->
                FilterChip(
                    selected = choice == option,
                    onClick = { choice = option },
                    shape = MaterialTheme.shapes.small,
                    label = { Text(option.chipText(), maxLines = 1) },
                    leadingIcon = if (choice == option) {
                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                    } else null
                )
            }
        }

        if (choice == TransactionLabel.EXPENSE) {
            Spacer(Modifier.height(12.dp))
            Text("Category", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Category.entries.forEach { option ->
                    FilterChip(
                        selected = category == option,
                        onClick = { category = option },
                        shape = MaterialTheme.shapes.small,
                        label = { Text(option.label()) }
                    )
                }
            }
        }

        choice?.takeIf { !unchanged }?.let { selected ->
            Spacer(Modifier.height(12.dp))
            Text(
                impactText(selected, category, name, identifiable, impact, learnsShape),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { choice?.let { onSave(it, category) } },
            enabled = choice != null && !unchanged,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(saveLabel)
        }
    }
}

private fun TransactionLabel.chipText(): String = when (this) {
    TransactionLabel.INCOME -> "Money in"
    TransactionLabel.EXPENSE -> "Spending"
    TransactionLabel.TRANSFER -> "My account"
    TransactionLabel.LOAN -> "Loan"
}

/** Plain-language consequence of saving, so relabelling past rows is never a surprise. */
private fun impactText(
    label: TransactionLabel,
    category: Category,
    name: String,
    identifiable: Boolean,
    others: Int?,
    learnsShape: Boolean
): String {
    val future = if (learnsShape) " Future messages worded like this one will be labelled the same way." else ""
    if (!identifiable) {
        val loan = if (label == TransactionLabel.LOAN) " It's shown as a loan, not income or spending." else ""
        return "Only this message is labelled.$loan$future"
    }
    val earlier = others?.takeIf { it > 0 }?.let { " ${countLabel(it, "earlier transaction")} will change too." } ?: ""
    return when (label) {
        TransactionLabel.TRANSFER ->
            "Marks $name as your own account, so money to and from it isn't counted as spending or income.$earlier"
        TransactionLabel.LOAN ->
            "Marks $name as a lender: money borrowed from it and repaid to it is shown as loans, " +
                "not income or spending.$earlier$future"
        TransactionLabel.EXPENSE -> "Spending with $name will be filed under ${category.label()}.$earlier$future"
        TransactionLabel.INCOME -> "Counted as income.$future"
    }
}
