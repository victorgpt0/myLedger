package com.finance.myledger.ui.review

import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.rules.RuleSummary

sealed class ReviewUiState {
    data object Loading : ReviewUiState()
    data object Empty : ReviewUiState()

    /** [rules] are shown below the queue so corrections can be removed. */
    data class Success(
        val transactions: List<Transaction>,
        val rules: List<RuleSummary>
    ) : ReviewUiState()
}
