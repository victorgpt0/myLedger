package com.finance.myledger.domain.rules

import com.finance.myledger.domain.classifier.CounterpartyName
import com.finance.myledger.domain.model.Category

/**
 * Keys for user rules. Payee keys deliberately drop phone numbers and account numbers so a
 * category correction follows the payer however their number is written. Own-account keys keep
 * the account number: "Stanbic Bank for account 555111" is mine, account 2 might not be.
 */
object RuleKeys {
    /** Counterparty given to a generic capture when no name could be read from the SMS. */
    const val UNKNOWN_PARTY = "Unrecognised M-PESA message"

    /** False for the [UNKNOWN_PARTY] placeholder: rules keyed on it would hit every unknown message. */
    fun isIdentifiable(raw: String): Boolean = raw.isNotBlank() && !raw.equals(UNKNOWN_PARTY, ignoreCase = true)

    private val ACCOUNT = Regex("""(?i)\bfor account\s+([A-Z0-9-]+)""")

    fun payee(raw: String): String = CounterpartyName.key(raw)

    fun account(raw: String): String {
        val account = ACCOUNT.find(raw)?.groupValues?.get(1)?.trim().orEmpty()
        return if (account.isEmpty()) payee(raw) else "${payee(raw)}#$account"
    }

    fun display(raw: String): String = CounterpartyName.display(raw)
}

/** Extension helpers so parsers can consult a snapshot without knowing how rules are stored. */
val RuleSnapshot.ownAccountMatcher: (String) -> Boolean
    get() = { raw -> ownAccountKeys.contains(RuleKeys.account(raw)) }

fun RuleSnapshot.isLoanAccount(raw: String): Boolean = loanAccountKeys.contains(RuleKeys.account(raw))

fun RuleSnapshot.categoryFor(raw: String): Category? = categoryOverrides[RuleKeys.payee(raw)]
