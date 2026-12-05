package com.finance.myledger.ui.analytics.moneyin

import com.finance.myledger.domain.model.DateRange
import com.finance.myledger.domain.usecase.ObserveMoneyInAnalyticsUseCase.MoneyInAnalytics

sealed interface MoneyInUiState {
    data object Loading : MoneyInUiState

    data class Success(
        val selectedRange: DateRange,
        val analytics: MoneyInAnalytics,
        val direction: DirectionFilter = DirectionFilter.MONEY_IN
    ) : MoneyInUiState
}

enum class DirectionFilter { MONEY_IN, MONEY_OUT }
