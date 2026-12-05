package com.finance.myledger.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finance.myledger.domain.rules.TransactionLabel
import com.finance.myledger.domain.rules.RuleKind
import com.finance.myledger.domain.rules.RuleSummary
import com.finance.myledger.ui.common.countLabel
import com.finance.myledger.ui.common.label
import com.finance.myledger.ui.review.components.ReviewTransactionCard

/**
 * M-PESA messages the app recognised as financial but couldn't read, waiting for the user to say
 * what they are. They're left out of totals until labelled; each label also teaches a local rule,
 * listed at the bottom where it can be removed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    onBack: () -> Unit,
    viewModel: ReviewViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Needs a label") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        when (val state = uiState) {
            ReviewUiState.Loading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            ReviewUiState.Empty -> AllCaughtUp(Modifier.fillMaxSize().padding(padding).padding(24.dp))

            is ReviewUiState.Success -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.transactions.isEmpty()) {
                    item { AllCaughtUp(Modifier.fillMaxWidth().padding(vertical = 24.dp)) }
                } else {
                    item {
                        Column {
                            Text(
                                "${countLabel(state.transactions.size, "M-PESA message")} the app couldn't read",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "They're left out of your totals until you say what they are. " +
                                    "The app remembers your choice for messages like them.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(state.transactions, key = { it.id }) { tx ->
                        ReviewTransactionCard(
                            transaction = tx,
                            impactOf = { type, category -> viewModel.impact(tx, type, category) },
                            onSave = { type, category -> viewModel.save(tx, type, category) }
                        )
                    }
                }
                if (state.rules.isNotEmpty()) {
                    item {
                        Column(Modifier.padding(top = 20.dp)) {
                            Text("What the app has learned", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Removing one stops it applying to new messages. Past transactions keep their labels.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(state.rules, key = { it.id }) { rule -> RuleRow(rule, onDelete = viewModel::removeRule) }
                }
            }
        }
    }
}

@Composable
private fun AllCaughtUp(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Outlined.TaskAlt, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("All caught up", style = MaterialTheme.typography.titleLarge)
        Text(
            "If M-PESA sends a message the app doesn't recognise, it will wait here for you to label it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RuleRow(rule: RuleSummary, onDelete: (Long) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(rule.display.ifBlank { "Saved rule" }, style = MaterialTheme.typography.titleSmall)
            Text(
                text = when (rule.kind) {
                    RuleKind.TEMPLATE -> "Messages like this are " + when (rule.label) {
                        TransactionLabel.EXPENSE -> "spending · ${rule.category?.label() ?: "Other"}"
                        TransactionLabel.LOAN -> "loans · not spending or income"
                        null -> "labelled automatically"
                        else -> rule.label.label().lowercase()
                    }
                    RuleKind.OWN_ACCOUNT -> "Your own account · not spending or income"
                    RuleKind.LOAN_ACCOUNT -> "A lender · borrowing and repayments aren't spending or income"
                    RuleKind.CATEGORY -> "Spending here is ${rule.category?.label() ?: "Other"}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = { onDelete(rule.id) }) {
            Icon(
                Icons.Outlined.Delete,
                contentDescription = "Remove rule for ${rule.display}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
