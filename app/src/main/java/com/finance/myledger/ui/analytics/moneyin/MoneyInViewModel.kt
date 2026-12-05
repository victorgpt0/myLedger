package com.finance.myledger.ui.analytics.moneyin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finance.myledger.domain.model.DateRange
import com.finance.myledger.domain.usecase.ObserveMoneyInAnalyticsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MoneyInViewModel @Inject constructor(
    observeMoneyInAnalytics: ObserveMoneyInAnalyticsUseCase
) : ViewModel() {

    private val selectedRange = MutableStateFlow<DateRange>(DateRange.Last6Months)
    private val direction = MutableStateFlow(DirectionFilter.MONEY_IN)

    val uiState: StateFlow<MoneyInUiState> = combine(
        selectedRange.flatMapLatest { range ->
            observeMoneyInAnalytics(range).map { analytics -> range to analytics }
        },
        direction
    ) { (range, analytics), selectedDirection ->
        MoneyInUiState.Success(
            selectedRange = range,
            analytics = analytics,
            direction = selectedDirection
        )
    }
        .onStart<MoneyInUiState> { emit(MoneyInUiState.Loading) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MoneyInUiState.Loading
        )

    fun onRangeSelected(range: DateRange) {
        selectedRange.value = range
    }

    fun onDirectionSelected(selected: DirectionFilter) {
        direction.value = selected
    }
}
