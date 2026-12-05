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
 * together. Inks rather than brights: low saturation, similar weight, legible on both themes.
 * People (the most common source) takes the app accent's hue and leads.
 */
fun IncomeSource.color(): Color = when (this) {
    IncomeSource.PEOPLE -> Color(0xFF3F7F6B)
    IncomeSource.BUSINESS -> Color(0xFF5B7199)
    IncomeSource.BANK -> Color(0xFF7D6A93)
    IncomeSource.CASH -> Color(0xFFB08A45)
    IncomeSource.DIVIDENDS -> Color(0xFF6E8A4E)
    IncomeSource.OTHER -> Color(0xFF8A8A8F)
    IncomeSource.SAVINGS -> Color(0xFF6C8EA6)
    IncomeSource.LOANS -> Color(0xFFA8645C)
}

/** "1 payment", "3 payments". */
fun countLabel(count: Int, singular: String, plural: String = singular + "s"): String =
    "$count ${if (count == 1) singular else plural}"
