package com.finance.myledger.ui.dashboard

import com.finance.myledger.domain.balance.BalanceGap
import com.finance.myledger.domain.model.CategorySpend
import com.finance.myledger.domain.model.Transaction

/**
 * Single UiState sealed hierarchy for the dashboard.
 * Extensible later (e.g. sync status) without breaking the Compose contract —
 * add fields to [Success] or new sealed variants as needed.
 */
sealed class DashboardUiState {
    data object Loading : DashboardUiState()
    data object PermissionRequired : DashboardUiState()
    data object Empty : DashboardUiState()

    data class Success(
        val balance: Double?,
        val recentTransactions: List<Transaction>,
        val monthlySpendTotal: Double,
        val categorySpend: List<CategorySpend>,
        val feesPaidThisMonth: Double = 0.0,
        val isBackfilling: Boolean = false,
        val backfillProgress: Float? = null,
        val isSyncing: Boolean = false,
        /** User chose to obscure the balance (persisted); the card shows a pixelated placeholder. */
        val balanceHidden: Boolean = false,
        val balanceGaps: List<BalanceGap> = emptyList(),
        /** Unrecognised M-PESA messages waiting for a label (left out of totals until then). */
        val needsReviewCount: Int = 0
    ) : DashboardUiState()
}
