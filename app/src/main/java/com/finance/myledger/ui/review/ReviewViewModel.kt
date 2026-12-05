package com.finance.myledger.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finance.myledger.domain.model.Category
import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.rules.RuleKeys
import com.finance.myledger.domain.rules.TransactionLabel
import com.finance.myledger.domain.rules.TransactionRuleStore
import com.finance.myledger.domain.usecase.ObserveNeedsReviewUseCase
import com.finance.myledger.domain.usecase.TeachFromReviewUseCase
import com.finance.myledger.ui.common.countLabel
import com.finance.myledger.ui.common.describe
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ReviewViewModel @Inject constructor(
    observeNeedsReview: ObserveNeedsReviewUseCase,
    private val teachFromReview: TeachFromReviewUseCase,
    private val rules: TransactionRuleStore
) : ViewModel() {

    private val _uiState = MutableStateFlow<ReviewUiState>(ReviewUiState.Loading)
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()

    /** One-off confirmations for the snackbar after saving. */
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            combine(observeNeedsReview(), rules.observeRules()) { transactions, snapshot ->
                if (transactions.isEmpty() && snapshot.rules.isEmpty()) {
                    ReviewUiState.Empty
                } else {
                    ReviewUiState.Success(transactions, snapshot.rules)
                }
            }.collect { _uiState.value = it }
        }
    }

    /** How many earlier transactions a choice would also change — shown before the user saves. */
    suspend fun impact(transaction: Transaction, label: TransactionLabel, category: Category): Int =
        teachFromReview.affectedOthers(transaction, label, category)

    fun save(transaction: Transaction, label: TransactionLabel, category: Category) {
        viewModelScope.launch {
            val others = teachFromReview.affectedOthers(transaction, label, category)
            teachFromReview(transaction, label, category)
            val what = label.describe(category)
            val name = RuleKeys.display(transaction.counterparty)
            _messages.tryEmit(
                if (others > 0) "Saved as $what. Also updated ${countLabel(others, "earlier transaction")} with $name."
                else "Saved as $what."
            )
        }
    }

    fun removeRule(id: Long) {
        viewModelScope.launch {
            rules.removeRule(id)
            _messages.tryEmit("Rule removed. Past transactions keep their labels.")
        }
    }
}
