package com.finance.myledger.domain.balance

import com.finance.myledger.domain.model.Direction
import com.finance.myledger.domain.model.Transaction
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * A break in the balance chain: between [fromTimestamp] and [timestamp] the balance moved by
 * [amount] with no stored SMS to explain it (a deleted SMS, an unrecognised one, or money moved
 * outside M-PESA's messages).
 */
data class BalanceGap(
    val betweenIds: Pair<String, String>,
    val amount: Double,
    val direction: Direction,
    /** When the later transaction happened — the gap is noticed here. */
    val timestamp: Long,
    /** When the earlier transaction happened — the gap opened after this. */
    val fromTimestamp: Long = timestamp
) {
    /** Stable identity for "dismiss this hint". */
    val key: String get() = "${betweenIds.first}>${betweenIds.second}"
}

/**
 * Picks the most recent transaction among ones sharing the same timestamp.
 *
 * M-PESA bodies only carry minute precision, so several transactions in one minute tie on
 * timestamp and SQL ordering alone is arbitrary. Each message reports its post-transaction
 * balance, so the true order can be recovered from the balance chain:
 *
 *   balanceBefore = balanceAfter − signedAmount + fee   (OUT is negative, fee always deducted)
 *
 * The latest transaction is the one whose balanceAfter is not any other candidate's
 * balanceBefore. Amounts are compared in cents to avoid floating-point mismatch.
 *
 * Falls back to the first candidate (caller's order) when the chain is ambiguous or broken,
 * e.g. a missing SMS or a cycle such as send 10 / receive 10.
 */

object BalanceChainResolver {

    fun latest(candidates: List<Transaction>): Transaction? {
        val withBalance = candidates.filter { it.balanceAfter != null }
        if (withBalance.size <= 1) return withBalance.firstOrNull()

        val befores = withBalance.map { it.id to balanceBeforeCents(it) }
        val tails = withBalance.filter { tx ->
            val after = cents(tx.balanceAfter!!)
            befores.none { (id, before) -> id != tx.id && before == after }
        }
        return tails.singleOrNull() ?: withBalance.first()
    }

    /**
     * Reorders a newest-first list so that runs sharing a timestamp follow the balance chain.
     * Input must already be sorted by timestamp DESC; only ties are reordered. Within a run,
     * rows without a balance keep their relative order after the chained ones.
     */
    fun orderNewestFirst(transactions: List<Transaction>): List<Transaction> {
        if (transactions.size <= 1) return transactions
        val result = ArrayList<Transaction>(transactions.size)
        var start = 0
        while (start < transactions.size) {
            var end = start + 1
            while (end < transactions.size && transactions[end].timestamp == transactions[start].timestamp) end++
            val run = transactions.subList(start, end)
            if (run.size == 1) result += run else result += orderRun(run)
            start = end
        }
        return result
    }

    /**
     * Finds gaps between consecutive balance-bearing rows in chronological order. For A → B the
     * expected balance before B is A's balanceAfter; the difference is the missing amount and its
     * direction. A tolerance of one cent ignores rounding noise. This is a hint, not a guarantee:
     * an unparsed SMS, an off-device transfer or a malformed chain can all produce a gap.
     */
    fun findGaps(transactions: List<Transaction>): List<BalanceGap> {
        val ordered = orderNewestFirst(transactions)
            .asReversed()
            .filter { it.balanceAfter != null }
        if (ordered.size < 2) return emptyList()

        return ordered.zipWithNext().mapNotNull { (previous, next) ->
            if (previous.source != next.source) return@mapNotNull null
            val difference = balanceBeforeCents(next) - cents(previous.balanceAfter!!)
            if (abs(difference) < 2L) return@mapNotNull null
            BalanceGap(
                betweenIds = previous.id to next.id,
                amount = abs(difference) / 100.0,
                direction = if (difference > 0) Direction.IN else Direction.OUT,
                timestamp = next.timestamp,
                fromTimestamp = previous.timestamp
            )
        }
    }

    // Repeatedly peel off the chain tail. Tie runs are a handful of rows, so O(n²) is fine.
    private fun orderRun(run: List<Transaction>): List<Transaction> {
        val remaining = run.toMutableList()
        val ordered = ArrayList<Transaction>(run.size)
        while (remaining.isNotEmpty()) {
            val next = latest(remaining) ?: break
            ordered += next
            remaining.remove(next)
        }
        return ordered + remaining
    }

    private fun balanceBeforeCents(tx: Transaction): Long {
        val signed = if (tx.direction == Direction.IN) tx.amount else -tx.amount
        return cents(tx.balanceAfter!! - signed + (tx.feeAmount ?: 0.0))
    }

    private fun cents(value: Double): Long = (value * 100).roundToLong()
}
