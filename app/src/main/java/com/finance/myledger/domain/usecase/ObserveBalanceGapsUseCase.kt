package com.finance.myledger.domain.usecase

import com.finance.myledger.domain.balance.BalanceChainResolver
import com.finance.myledger.domain.balance.BalanceGap
import com.finance.myledger.domain.repository.TransactionRepository
import com.finance.myledger.domain.settings.HintSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Recent, undismissed breaks in the balance chain — hints that an SMS may be missing.
 *
 * Only the last [WINDOW_DAYS] days count: older gaps usually come from SMS the user deleted long
 * ago and can't be fixed, so showing them forever would just be noise. Dismissed gaps stay hidden.
 */
class ObserveBalanceGapsUseCase @Inject constructor(
    private val repository: TransactionRepository,
    private val hints: HintSettings
) {
    operator fun invoke(nowMillis: () -> Long = System::currentTimeMillis): Flow<List<BalanceGap>> =
        combine(repository.observeAll(), hints.dismissedGapKeys) { rows, dismissed ->
            val since = nowMillis() - TimeUnit.DAYS.toMillis(WINDOW_DAYS)
            BalanceChainResolver.findGaps(rows)
                .filter { it.timestamp >= since && it.key !in dismissed }
                .sortedByDescending { it.timestamp }
        }

    suspend fun dismiss(gap: BalanceGap) = hints.dismissGap(gap.key)

    companion object {
        const val WINDOW_DAYS = 90L
    }
}
