package com.finance.myledger.ui.transactions

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import com.finance.myledger.domain.model.Category
import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.model.TransactionKind
import com.finance.myledger.domain.rules.RuleKeys
import com.finance.myledger.domain.rules.TransactionLabel
import com.finance.myledger.ui.common.LabelPicker
import com.finance.myledger.ui.common.describe
import com.finance.myledger.ui.common.label
import com.finance.myledger.ui.dashboard.components.formatKes
import com.finance.myledger.ui.theme.MetaStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finance.myledger.ui.dashboard.components.TransactionRow

/**
 * All Transactions screen — LazyColumn grouped by day with sticky headers.
 * Pull-to-refresh runs incremental sync; list updates via Room Flow.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TransactionsScreen(
    onBack: () -> Unit,
    onReview: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isRefreshing = (uiState as? TransactionsUiState.Success)?.isSyncing == true
    var editing by remember { mutableStateOf<Transaction?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { viewModel.messages.collect { snackbarHostState.showSnackbar(it) } }

    editing?.let { tx ->
        ModalBottomSheet(onDismissRequest = { editing = null }) {
            EditTransactionSheet(
                transaction = tx,
                impactOf = { type, category -> viewModel.impact(tx, type, category) },
                onSave = { type, category ->
                    viewModel.correct(tx, type, category)
                    editing = null
                }
            )
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("All transactions") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    val count = (uiState as? TransactionsUiState.Success)?.needsReviewCount ?: 0
                    if (count > 0) {
                        TextButton(onClick = onReview) { Text("Review ($count)") }
                    }
                }
            )
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.onPullToRefresh() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val state = uiState) {
                TransactionsUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                TransactionsUiState.Empty -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No transactions",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "M-PESA messages you receive will show up here",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is TransactionsUiState.Success -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        state.groups.forEach { group ->
                            stickyHeader {
                                Text(
                                    text = group.dayLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.background)
                                        .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
                                )
                            }
                            items(
                                items = group.transactions,
                                key = { it.id }
                            ) { tx ->
                                TransactionRow(
                                    transaction = tx,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { editing = tx },
                                    contentPadding = 16.dp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Bottom sheet for correcting one transaction: what it is now, then the shared [LabelPicker]. */
@Composable
private fun EditTransactionSheet(
    transaction: Transaction,
    impactOf: suspend (TransactionLabel, Category) -> Int,
    onSave: (TransactionLabel, Category) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
        Text(
            RuleKeys.display(transaction.counterparty),
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        val currentLabel = TransactionLabel.of(transaction)
        val current = currentLabel.describe(transaction.category)
        Text(
            "${formatKes(transaction.amount)} · " +
                SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(transaction.timestamp)) +
                " · now: $current",
            style = MetaStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        Spacer(Modifier.height(20.dp))
        if (transaction.kind == TransactionKind.REVERSAL) {
            Text(
                "This reversal cancels ${transaction.reversesId ?: "an earlier transaction"}. " +
                    "Neither is counted in your totals, so there's nothing to label.",
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            LabelPicker(
                transaction = transaction,
                initialLabel = currentLabel,
                impactOf = impactOf,
                onSave = onSave,
                saveLabel = "Save change",
                learnsShape = transaction.needsReview
            )
        }
    }
}

