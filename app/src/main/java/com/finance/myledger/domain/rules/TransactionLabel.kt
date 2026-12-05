package com.finance.myledger.domain.rules

import com.finance.myledger.domain.classifier.IncomeSourceClassifier
import com.finance.myledger.domain.model.Direction
import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.model.TransactionKind
import com.finance.myledger.domain.model.TransactionType

/**
 * What the user says a transaction is. One more choice than [TransactionType]: a [LOAN] (money
 * borrowed, e.g. a Fuliza or M-Shwari advance, or repaid) is stored as a [TransactionType.TRANSFER]
 * with [TransactionKind.LOAN], so it never counts as income or spending but still shows as a loan
 * on the People tab.
 */
enum class TransactionLabel(val type: TransactionType) {
    INCOME(TransactionType.INCOME),
    EXPENSE(TransactionType.EXPENSE),
    TRANSFER(TransactionType.TRANSFER),
    LOAN(TransactionType.TRANSFER);

    companion object {
        /** The label a stored transaction currently has; known lenders count as loans. */
        fun of(transaction: Transaction): TransactionLabel = when {
            transaction.kind == TransactionKind.LOAN -> LOAN
            transaction.type == TransactionType.TRANSFER &&
                IncomeSourceClassifier.isLender(transaction.counterparty) -> LOAN
            else -> when (transaction.type) {
                TransactionType.INCOME -> INCOME
                TransactionType.EXPENSE -> EXPENSE
                TransactionType.TRANSFER -> TRANSFER
            }
        }

        /** Stored rule values are label names, which include every [TransactionType] name. */
        fun parse(name: String?): TransactionLabel? = name?.let { runCatching { valueOf(it) }.getOrNull() }
    }
}

/** Applies [label] to a transaction's type, kind and direction (reversal rows keep their kind). */
fun Transaction.withLabel(label: TransactionLabel, guessedDirection: Direction = direction): Transaction =
    copy(
        type = label.type,
        kind = when {
            kind == TransactionKind.REVERSAL -> kind
            label == TransactionLabel.LOAN -> TransactionKind.LOAN
            // Un-labelling a loan: the original M-PESA product is unknown, so fall back to OTHER.
            kind == TransactionKind.LOAN -> TransactionKind.OTHER
            else -> kind
        },
        direction = when (label) {
            TransactionLabel.INCOME -> Direction.IN
            TransactionLabel.EXPENSE -> Direction.OUT
            TransactionLabel.TRANSFER, TransactionLabel.LOAN -> guessedDirection
        }
    )
