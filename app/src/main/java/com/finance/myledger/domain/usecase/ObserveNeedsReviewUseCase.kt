package com.finance.myledger.domain.usecase

import com.finance.myledger.domain.repository.TransactionRepository
import com.finance.myledger.domain.model.Transaction
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Generic M-PESA captures awaiting the user's label. */
class ObserveNeedsReviewUseCase @Inject constructor(
    private val repository: TransactionRepository
) {
    operator fun invoke(): Flow<List<Transaction>> = repository.observeNeedsReview()
}
