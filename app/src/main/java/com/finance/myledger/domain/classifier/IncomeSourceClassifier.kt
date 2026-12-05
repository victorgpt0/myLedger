package com.finance.myledger.domain.classifier

import com.finance.myledger.domain.model.IncomeSource
import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.model.TransactionKind
import com.finance.myledger.domain.model.TransactionType

/**
 * Guesses where inbound money came from, from the transaction's kind and its **counterparty**.
 *
 * The SMS body is deliberately not keyword-searched: M-PESA appends marketing footers such as
 * "Invest & earn daily interest with ZIIDI" or "Separate personal and business funds through Pochi
 * la Biashara", which made ordinary payments from people look like savings or business income.
 * The only body signal used is structural — "New business balance" marks Pochi la Biashara takings.
 */
object IncomeSourceClassifier {

    private val LOAN = Regex("""\b(fuliza|hustler\s+fund|loan|advance)\b""", RegexOption.IGNORE_CASE)
    private val SAVINGS = Regex("""\b(m-shwari|mshwari|mali|ziidi|kcb\s+m-?pesa|savings|sacco)\b""", RegexOption.IGNORE_CASE)
    private val BANK = Regex("""\b(bank|stanbic|equity|co-?operative|absa|ncba|dtb|i&m)\b""", RegexOption.IGNORE_CASE)
    private val BUSINESS = Regex(
        """\b(ltd|limited|plc|shop|supermarket|enterprises?|trading|company|agency|services|business)\b""",
        RegexOption.IGNORE_CASE
    )
    private val POCHI_TAKINGS = Regex("""New business balance is""", RegexOption.IGNORE_CASE)

    /** True for counterparties that are lenders by name (Fuliza, Hustler Fund, "... loan"). */
    fun isLender(counterparty: String): Boolean = LOAN.containsMatchIn(counterparty)

    fun classify(transaction: Transaction): IncomeSource {
        val name = transaction.counterparty
        return when {
            // The user labelled it a loan, or it came from an account they marked as a lender.
            transaction.kind == TransactionKind.LOAN -> IncomeSource.LOANS
            transaction.kind == TransactionKind.DIVIDEND -> IncomeSource.DIVIDENDS
            transaction.kind == TransactionKind.DEPOSIT -> IncomeSource.CASH
            LOAN.containsMatchIn(name) -> IncomeSource.LOANS
            SAVINGS.containsMatchIn(name) -> IncomeSource.SAVINGS
            POCHI_TAKINGS.containsMatchIn(transaction.rawMessage) -> IncomeSource.BUSINESS
            BANK.containsMatchIn(name) -> IncomeSource.BANK
            BUSINESS.containsMatchIn(name) -> IncomeSource.BUSINESS
            // Money back from an account the user marked as their own.
            transaction.type == TransactionType.TRANSFER -> IncomeSource.SAVINGS
            transaction.kind == TransactionKind.RECEIVED -> IncomeSource.PEOPLE
            else -> IncomeSource.OTHER
        }
    }
}
