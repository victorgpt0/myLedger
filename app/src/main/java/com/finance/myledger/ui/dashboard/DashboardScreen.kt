package com.finance.myledger.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finance.myledger.ui.dashboard.components.BalanceCard
import com.finance.myledger.ui.dashboard.components.BalanceGapsCard
import com.finance.myledger.ui.dashboard.components.ReviewBanner
import com.finance.myledger.ui.dashboard.components.MonthlySpendChart
import com.finance.myledger.ui.dashboard.components.RecentActivityCard
import com.finance.myledger.ui.common.Spacing
import com.finance.myledger.ui.permission.SmsPermissionScreen

/**
 * Dashboard screen — core baseline ("what's happening right now").
 * Historic analysis lives on the Trends and People tabs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onSeeAllTransactions: () -> Unit,
    onReviewMessages: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }

    when (val state = uiState) {
        DashboardUiState.PermissionRequired -> {
            SmsPermissionScreen(
                onPermissionResult = { viewModel.onPermissionsResult() }
            )
        }
        DashboardUiState.Loading -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
            }
        }
        DashboardUiState.Empty -> {
            Scaffold(
                topBar = { LedgerTopBar() }
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No transactions yet",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No M-PESA messages were found on this phone. New ones are added automatically as they arrive.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = { viewModel.startBackfill() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Scan again")
                    }
                }
            }
        }
        is DashboardUiState.Success -> {
            Scaffold(
                topBar = { LedgerTopBar() }
            ) { padding ->
                PullToRefreshBox(
                    isRefreshing = state.isSyncing,
                    onRefresh = { viewModel.onPullToRefresh() },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = Spacing.page, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(Spacing.between)
                    ) {
                        BalanceCard(
                            balance = state.balance,
                            hidden = state.balanceHidden,
                            onToggleHidden = viewModel::toggleBalanceHidden,
                            feesThisMonth = state.feesPaidThisMonth
                        )

                        // Shown near the top: on first run the import is the main thing happening.
                        if (state.isBackfilling) {
                            Column {
                                Text(
                                    text = "Importing M-PESA messages",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                if (state.backfillProgress != null) {
                                    LinearProgressIndicator(
                                        progress = { state.backfillProgress },
                                        modifier = Modifier.fillMaxWidth(),
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        drawStopIndicator = {}
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                            }
                        }

                        ReviewBanner(count = state.needsReviewCount, onReview = onReviewMessages)

                        BalanceGapsCard(
                            gaps = state.balanceGaps,
                            canReview = state.needsReviewCount > 0,
                            onReview = onReviewMessages,
                            onDismiss = viewModel::dismissGap
                        )

                        RecentActivityCard(
                            transactions = state.recentTransactions,
                            onSeeAll = onSeeAllTransactions
                        )

                        MonthlySpendChart(
                            monthlyTotal = state.monthlySpendTotal,
                            categorySpend = state.categorySpend
                        )

                        // Rarely needed, so it stays at the bottom.
                        if (!state.isBackfilling) {
                            TextButton(
                                onClick = { viewModel.startBackfill() },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text("Rescan all M-PESA messages")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

/** The wordmark in the interface face; no logo tile. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LedgerTopBar() {
    TopAppBar(
        title = { Text("myLedger", style = MaterialTheme.typography.titleLarge) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
    )
}
