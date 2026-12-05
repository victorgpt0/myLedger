package com.finance.myledger.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finance.myledger.domain.model.Category
import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.rules.TransactionLabel
import com.finance.myledger.domain.usecase.ObserveNeedsReviewUseCase
import com.finance.myledger.domain.usecase.TeachFromReviewUseCase
import com.finance.myledger.ui.common.countLabel
import com.finance.myledger.ui.common.describe
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import com.finance.myledger.domain.usecase.ObserveTransactionsUseCase
import com.finance.myledger.domain.usecase.SyncTransactionsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * All-transactions ViewModel. Groups by calendar day for sticky headers.
 * Pull-to-refresh triggers incremental [SyncTransactionsUseCase]; Room Flow refreshes the list.
 */
@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val observeTransactions: ObserveTransactionsUseCase,
    private val observeNeedsReview: ObserveNeedsReviewUseCase,
    private val syncTransactions: SyncTransactionsUseCase,
    private val teach: TeachFromReviewUseCase
) : ViewModel() {

    /** One-off confirmations for the snackbar after a correction. */
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** How many earlier transactions a correction would also change. */
    suspend fun impact(transaction: Transaction, label: TransactionLabel, category: Category): Int =
        teach.affectedOthers(transaction, label, category)

    /**
     * Corrects a transaction from the list — e.g. "Stanbic Bank for account …" is my own account,
     * or this shop is Shopping. Same rules as the review queue, without learning a message shape
     * (the parser already reads this one).
     */
    fun correct(transaction: Transaction, label: TransactionLabel, category: Category) {
        viewModelScope.launch {
            val others = teach.affectedOthers(transaction, label, category)
            teach(transaction, label, category)
            val what = label.describe(category)
            _messages.tryEmit(
                if (others > 0) "Changed to $what, with ${countLabel(others, "earlier transaction")}."
                else "Changed to $what."
            )
        }
    }

    private val _uiState = MutableStateFlow<TransactionsUiState>(TransactionsUiState.Loading)
    val uiState: StateFlow<TransactionsUiState> = _uiState.asStateFlow()

    private val isSyncing = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            combine(observeTransactions(), observeNeedsReview(), isSyncing) { list, review, syncing ->
                if (list.isEmpty() && !syncing) {
                    TransactionsUiState.Empty
                } else if (list.isEmpty()) {
                    TransactionsUiState.Success(groups = emptyList(), isSyncing = true)
                } else {
                    TransactionsUiState.Success(
                        groups = groupByDay(list),
                        isSyncing = syncing,
                        needsReviewCount = review.size
                    )
                }
            }.collect { _uiState.value = it }
        }
    }

    fun onPullToRefresh() {
        viewModelScope.launch {
            isSyncing.value = true
            try {
                syncTransactions()
            } finally {
                isSyncing.value = false
            }
        }
    }

    private fun groupByDay(transactions: List<com.finance.myledger.domain.model.Transaction>): List<TransactionDayGroup> {
        val labelFormat = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault())
        return transactions
            .groupBy { dayStart(it.timestamp) }
            .toSortedMap(compareByDescending { it })
            .map { (dayStart, txs) ->
                TransactionDayGroup(
                    dayLabel = labelFormat.format(Date(dayStart)),
                    dayStartMillis = dayStart,
                    transactions = txs
                )
            }
    }

    private fun dayStart(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
