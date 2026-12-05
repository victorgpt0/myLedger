package com.finance.myledger.domain.usecase

import com.finance.myledger.domain.classifier.CounterpartyName
import com.finance.myledger.domain.classifier.IncomeSourceClassifier
import com.finance.myledger.domain.model.CounterpartySpend
import com.finance.myledger.domain.model.DateRange
import com.finance.myledger.domain.model.Direction
import com.finance.myledger.domain.model.IncomeSource
import com.finance.myledger.domain.model.MonthlySourceTotal
import com.finance.myledger.domain.model.RecurringExpense
import com.finance.myledger.domain.model.SourceTotal
import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.model.TransactionKind
import com.finance.myledger.domain.model.TransactionType
import com.finance.myledger.domain.model.TwoWayContact
import com.finance.myledger.domain.model.toBounds
import com.finance.myledger.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject

/** Money-in analytics plus the money-out view used by the People & places switch. */
class ObserveMoneyInAnalyticsUseCase @Inject constructor(
    private val repository: TransactionRepository,
    private val detectRecurring: DetectRecurringExpensesUseCase
) {
    data class MoneyInAnalytics(
        val incomeTotal: Double,
        /** Spending in range (transfers to own accounts excluded) — the Money out headline. */
        val expenseTotal: Double,
        val savingsAndLoansTotal: Double,
        val bySource: List<SourceTotal>,
        val topSenders: List<CounterpartySpend>,
        val topPayees: List<CounterpartySpend>,
        val twoWayContacts: List<TwoWayContact>,
        val monthlyBySource: List<MonthlySourceTotal>,
        val regularIncome: List<RecurringExpense>,
        val regularExpenses: List<RecurringExpense>
    )

    operator fun invoke(range: DateRange, topLimit: Int = 10): Flow<MoneyInAnalytics> {
        val bounds = range.toBounds()
        return combine(
            repository.observeCountedInRange(bounds),
            detectRecurring(type = TransactionType.EXPENSE),
            detectRecurring(type = TransactionType.INCOME)
        ) { rows, regularExpenses, regularIncome ->
            build(rows, regularExpenses, regularIncome, topLimit)
        }
    }

    private fun build(
        rows: List<Transaction>,
        regularExpenses: List<RecurringExpense>,
        regularIncome: List<RecurringExpense>,
        topLimit: Int
    ): MoneyInAnalytics {
        val inbound = rows.filter { it.direction == Direction.IN }
        val incomeRows = inbound.filter { it.type == TransactionType.INCOME }
        val walletRows = inbound.filter { it.type == TransactionType.TRANSFER }
        val expenseRows = rows.filter {
            it.direction == Direction.OUT && it.type == TransactionType.EXPENSE
        }

        val bySource = (incomeRows + walletRows)
            .groupBy { IncomeSourceClassifier.classify(it) }
            .map { (source, txs) -> SourceTotal(source, txs.sumOf { it.amount }, txs.size) }
            .sortedByDescending { it.total }

        // Cash deposits are the user's own cash going in via an agent: a source, not a payer.
        val payerRows = incomeRows.filter { it.kind != TransactionKind.DEPOSIT }
        val topSenders = groupedTop(payerRows, topLimit)
        val topPayees = groupedTop(expenseRows, topLimit)

        val incomeByKey = payerRows.groupBy { CounterpartyName.key(it.counterparty) }
        val expenseByKey = expenseRows.groupBy { CounterpartyName.key(it.counterparty) }
        val twoWayContacts = incomeByKey.keys.intersect(expenseByKey.keys)
            .map { key ->
                val incoming = incomeByKey.getValue(key)
                val outgoing = expenseByKey.getValue(key)
                TwoWayContact(
                    counterparty = CounterpartyName.bestDisplay(incoming.map { it.counterparty } + outgoing.map { it.counterparty }),
                    moneyIn = incoming.sumOf { it.amount },
                    moneyOut = outgoing.sumOf { it.amount }
                )
            }
            .sortedByDescending { kotlin.math.abs(it.net) }

        val monthlyBySource = (incomeRows + walletRows)
            .groupBy { yearMonth(it.timestamp) to IncomeSourceClassifier.classify(it) }
            .map { (key, txs) -> MonthlySourceTotal(key.first, key.second, txs.sumOf { it.amount }) }
            .sortedWith(compareBy<MonthlySourceTotal> { it.yearMonth }.thenByDescending { it.total })

        return MoneyInAnalytics(
            incomeTotal = incomeRows.sumOf { it.amount },
            expenseTotal = expenseRows.sumOf { it.amount },
            savingsAndLoansTotal = walletRows.sumOf { it.amount },
            bySource = bySource,
            topSenders = topSenders,
            topPayees = topPayees,
            twoWayContacts = twoWayContacts,
            monthlyBySource = monthlyBySource,
            regularIncome = regularIncome,
            regularExpenses = regularExpenses
        )
    }

    private fun groupedTop(rows: List<Transaction>, limit: Int): List<CounterpartySpend> =
        rows.groupBy { CounterpartyName.key(it.counterparty) }
            .map { (_, txs) ->
                CounterpartySpend(
                    counterparty = CounterpartyName.bestDisplay(txs.map { it.counterparty }),
                    total = txs.sumOf { it.amount },
                    transactionCount = txs.size
                )
            }
            .sortedByDescending { it.total }
            .take(limit)

    private fun yearMonth(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(Locale.ROOT, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }
}
