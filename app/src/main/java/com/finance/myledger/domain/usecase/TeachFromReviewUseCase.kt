package com.finance.myledger.domain.usecase

import com.finance.myledger.domain.model.Category
import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.model.TransactionKind
import com.finance.myledger.domain.model.TransactionType
import com.finance.myledger.domain.repository.TransactionRepository
import com.finance.myledger.domain.rules.LearnedTemplate
import com.finance.myledger.domain.rules.MessageTemplate
import com.finance.myledger.domain.rules.RuleKeys
import com.finance.myledger.domain.rules.TransactionLabel
import com.finance.myledger.domain.rules.TransactionRuleStore
import com.finance.myledger.domain.rules.withLabel
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Teaches a reviewed message once: the row is labelled, a blanked-out message template is saved
 * for future matches, and — when the counterparty is a real, named party — the choice follows that
 * party into past and future rows:
 *  - Transfer → the account is marked as the user's own; its past rows become transfers.
 *  - Loan → the account is marked as a lender; its past and future rows become loans.
 *  - Spending → the chosen category applies to past and future spending with that payee.
 *  - Income → only this row and its template; a category rule would leak into spending.
 * Nothing party-wide is learned for the [RuleKeys.UNKNOWN_PARTY] placeholder, which would match
 * every unidentified message. All rules stay on the device.
 */
class TeachFromReviewUseCase @Inject constructor(
    private val repository: TransactionRepository,
    private val rules: TransactionRuleStore
) {
    /**
     * @param learnShape save a message-shape template. True for review-queue messages (the parser
     *   couldn't read them); false when correcting an already-recognised transaction, where the
     *   party rules below are enough and a template would only clutter the rules list.
     */
    suspend operator fun invoke(
        transaction: Transaction,
        label: TransactionLabel,
        category: Category,
        learnShape: Boolean = transaction.needsReview
    ) {
        val display = RuleKeys.display(transaction.counterparty)
        val identifiable = RuleKeys.isIdentifiable(transaction.counterparty)
        if (learnShape) {
            rules.learnTemplate(
                LearnedTemplate(
                    pattern = MessageTemplate.build(transaction.rawMessage, transaction.counterparty.takeIf { identifiable }),
                    label = label,
                    category = category,
                    display = if (identifiable) display else snippet(transaction)
                )
            )
        }

        val labelled = transaction.withLabel(label).copy(
            category = category,
            needsReview = false,
            // Keep the displayed counterparty readable even when the raw SMS used a phone number.
            counterparty = if (identifiable && display.isNotBlank()) display else transaction.counterparty
        )
        repository.update(labelled)

        if (!identifiable) return
        when (label) {
            TransactionLabel.TRANSFER -> {
                rules.setOwnAccount(RuleKeys.account(transaction.counterparty), display)
                othersAffected(transaction, label).forEach { repository.update(it.copy(type = TransactionType.TRANSFER)) }
            }
            TransactionLabel.LOAN -> {
                rules.setLoanAccount(RuleKeys.account(transaction.counterparty), display)
                othersAffected(transaction, label).forEach { repository.update(it.withLabel(TransactionLabel.LOAN)) }
            }
            TransactionLabel.EXPENSE -> {
                rules.setCategoryOverride(RuleKeys.payee(transaction.counterparty), display, category)
                othersAffected(transaction, label, category).forEach { repository.update(it.copy(category = category)) }
            }
            TransactionLabel.INCOME -> Unit
        }
    }

    /** How many *other* stored transactions this choice would change — shown before saving. */
    suspend fun affectedOthers(transaction: Transaction, label: TransactionLabel, category: Category): Int =
        if (!RuleKeys.isIdentifiable(transaction.counterparty)) 0
        else othersAffected(transaction, label, category).size

    private suspend fun othersAffected(
        transaction: Transaction,
        label: TransactionLabel,
        category: Category? = null
    ): List<Transaction> {
        val others = repository.observeAll().first().filter { it.id != transaction.id && !it.needsReview }
        return when (label) {
            TransactionLabel.TRANSFER -> {
                val key = RuleKeys.account(transaction.counterparty)
                others.filter { RuleKeys.account(it.counterparty) == key && it.type != TransactionType.TRANSFER }
            }
            TransactionLabel.LOAN -> {
                val key = RuleKeys.account(transaction.counterparty)
                others.filter {
                    RuleKeys.account(it.counterparty) == key &&
                        it.kind != TransactionKind.LOAN && it.kind != TransactionKind.REVERSAL
                }
            }
            TransactionLabel.EXPENSE -> {
                val key = RuleKeys.payee(transaction.counterparty)
                others.filter {
                    RuleKeys.payee(it.counterparty) == key && it.type == TransactionType.EXPENSE &&
                        (category == null || it.category != category)
                }
            }
            TransactionLabel.INCOME -> emptyList()
        }
    }

    /** "…has been paid into your Lock Savings Account" — a recognisable label for an unnamed shape. */
    private fun snippet(transaction: Transaction): String {
        val text = transaction.rawMessage
            .removePrefix(transaction.id).trim()
            .replace(Regex("""^(?i)confirmed[.,]?\s*"""), "")
            .replace(Regex("""\s+"""), " ")
        return if (text.length <= 48) text else "\u201C" + text.take(48).trimEnd() + "\u2026\u201D"
    }
}
