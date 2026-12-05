package com.finance.myledger.ui.analytics.moneyin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finance.myledger.ui.analytics.moneyin.components.IncomeByMonthChart
import com.finance.myledger.ui.analytics.moneyin.components.IncomeSummaryCard
import com.finance.myledger.ui.analytics.moneyin.components.RankedCounterpartiesCard
import com.finance.myledger.ui.analytics.moneyin.components.RegularPaymentsCard
import com.finance.myledger.ui.analytics.moneyin.components.SourceBreakdownCard
import com.finance.myledger.ui.analytics.moneyin.components.SpendingSummaryCard
import com.finance.myledger.ui.analytics.moneyin.components.TwoWayContactsCard
import com.finance.myledger.ui.common.DateRangeSelector
import com.finance.myledger.ui.theme.LedgerTheme
import com.finance.myledger.ui.common.Spacing

/**
 * People & places: who money comes from and goes to. One switch flips between Money in and
 * Money out; the date range applies to both. (Replaces the separate Merchants tab, whose content
 * is the Money out view.)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneyInScreen(
    viewModel: MoneyInViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text("People & places") }) }
    ) { padding ->
        when (val state = uiState) {
            MoneyInUiState.Loading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            is MoneyInUiState.Success -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.between)
            ) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth().padding(start = Spacing.page, end = Spacing.page, top = 4.dp)
                ) {
                    DirectionFilter.entries.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = state.direction == option,
                            onClick = { viewModel.onDirectionSelected(option) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index,
                                DirectionFilter.entries.size,
                                baseShape = MaterialTheme.shapes.small
                            ),
                            colors = SegmentedButtonDefaults.colors(
                                inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                activeBorderColor = LedgerTheme.colors.hairline,
                                inactiveBorderColor = LedgerTheme.colors.hairline
                            )
                        ) {
                            Text(if (option == DirectionFilter.MONEY_IN) "Money in" else "Money out")
                        }
                    }
                }
                DateRangeSelector(selected = state.selectedRange, onSelected = viewModel::onRangeSelected)

                val a = state.analytics
                val pad = Modifier.padding(horizontal = Spacing.page)
                if (state.direction == DirectionFilter.MONEY_IN) {
                    IncomeSummaryCard(a.incomeTotal, a.savingsAndLoansTotal, pad)
                    IncomeByMonthChart(a.monthlyBySource, pad)
                    SourceBreakdownCard(a.bySource, pad)
                    RankedCounterpartiesCard(
                        title = "Who pays you most",
                        subtitle = "Income only",
                        items = a.topSenders,
                        emptyText = "No income in this range",
                        modifier = pad
                    )
                    RegularPaymentsCard(
                        title = "Regular income",
                        description = "Same sender most months at a similar amount, like a salary",
                        items = a.regularIncome,
                        emptyText = "Nothing regular yet. It needs 3 of the last 4 months.",
                        modifier = pad
                    )
                } else {
                    SpendingSummaryCard(a.expenseTotal, pad)
                    RankedCounterpartiesCard(
                        title = "Where your money goes",
                        subtitle = "Spending only",
                        items = a.topPayees,
                        emptyText = "No spending in this range",
                        modifier = pad
                    )
                    RegularPaymentsCard(
                        title = "Regular payments",
                        description = "Same payee most months at a similar amount, like rent or bills",
                        items = a.regularExpenses,
                        emptyText = "Nothing regular yet. It needs 3 of the last 4 months.",
                        modifier = pad
                    )
                }
                TwoWayContactsCard(a.twoWayContacts, pad)
                Text(
                    "Names are grouped even when M-PESA writes them differently or hides part of the phone number.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.page)
                )
                Spacer(Modifier.height(Spacing.page))
            }
        }
    }
}
