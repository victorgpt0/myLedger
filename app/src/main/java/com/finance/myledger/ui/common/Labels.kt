package com.finance.myledger.ui.common

import androidx.compose.ui.graphics.Color
import com.finance.myledger.domain.model.Category
import com.finance.myledger.domain.model.IncomeSource
import com.finance.myledger.domain.model.TransactionType
import com.finance.myledger.domain.rules.TransactionLabel

/** User-facing names; never show enum names (e.g. "PERSON_TO_PERSON") in the UI. */
fun Category.label(): String = when (this) {
    Category.AIRTIME -> "Airtime & data"
    Category.UTILITIES -> "Bills & utilities"
    Category.SHOPPING -> "Shopping & food"
    Category.TRANSPORT -> "Transport"
    Category.PERSON_TO_PERSON -> "Sent to people"
    Category.OTHER -> "Other"
}

fun TransactionType.label(): String = when (this) {
    TransactionType.INCOME -> "Money in"
    TransactionType.EXPENSE -> "Spending"
    TransactionType.TRANSFER -> "Between my accounts"
}

/** Long form, for "now: …" and snackbars. */
fun TransactionLabel.label(): String = when (this) {
    TransactionLabel.INCOME -> "Money in"
    TransactionLabel.EXPENSE -> "Spending"
    TransactionLabel.TRANSFER -> "Between my accounts"
    TransactionLabel.LOAN -> "Loan"
}

/** "Spending · Shopping & food", or just the label when the category doesn't apply. */
fun TransactionLabel.describe(category: Category): String =
    if (this == TransactionLabel.EXPENSE) "${label()} · ${category.label()}" else label()

fun IncomeSource.label(): String = when (this) {
    IncomeSource.PEOPLE -> "People"
    IncomeSource.BUSINESS -> "Businesses & employers"
    IncomeSource.BANK -> "Banks"
    IncomeSource.CASH -> "Cash deposits"
    IncomeSource.DIVIDENDS -> "Dividends"
    IncomeSource.OTHER -> "Other"
    IncomeSource.SAVINGS -> "From your savings"
    IncomeSource.LOANS -> "Loans & Fuliza"
}

/** Savings withdrawals and loans move money in but aren't earnings; they're shown apart. */
val IncomeSource.isIncome: Boolean
    get() = this != IncomeSource.SAVINGS && this != IncomeSource.LOANS

/**
 * One fixed colour per source, shared by the monthly chart and the breakdown list so they read
 * together. Mid-tones chosen to stay legible on both light and dark surfaces.
 */
fun IncomeSource.color(): Color = when (this) {
    IncomeSource.PEOPLE -> Color(0xFF2F8F7A)
    IncomeSource.BUSINESS -> Color(0xFF4A6FB5)
    IncomeSource.BANK -> Color(0xFF8A63B8)
    IncomeSource.CASH -> Color(0xFFC9932A)
    IncomeSource.DIVIDENDS -> Color(0xFF4E9F3D)
    IncomeSource.OTHER -> Color(0xFF85908B)
    IncomeSource.SAVINGS -> Color(0xFF5B9BC8)
    IncomeSource.LOANS -> Color(0xFFC8574F)
}

/** "1 payment", "3 payments". */
fun countLabel(count: Int, singular: String, plural: String = singular + "s"): String =
    "$count ${if (count == 1) singular else plural}"
