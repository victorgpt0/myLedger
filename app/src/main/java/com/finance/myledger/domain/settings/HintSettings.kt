package com.finance.myledger.domain.settings

import kotlinx.coroutines.flow.Flow

/** Persisted dismissals for advisory hints, so a hint the user has dealt with doesn't nag forever. */
interface HintSettings {
    /** [com.finance.myledger.domain.balance.BalanceGap.key]s the user dismissed. */
    val dismissedGapKeys: Flow<Set<String>>
    suspend fun dismissGap(key: String)
}
