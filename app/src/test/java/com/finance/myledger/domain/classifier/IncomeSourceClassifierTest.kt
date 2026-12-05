package com.finance.myledger.domain.classifier

import com.finance.myledger.domain.model.Category
import com.finance.myledger.domain.model.Direction
import com.finance.myledger.domain.model.IncomeSource
import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.model.TransactionKind
import com.finance.myledger.domain.model.TransactionType
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class IncomeSourceClassifierTest {

    private fun received(counterparty: String, body: String, type: TransactionType = TransactionType.INCOME) =
        Transaction(
            id = "ABC1234567", source = "MPESA", amount = 100.0, direction = Direction.IN, type = type,
            kind = TransactionKind.RECEIVED, counterparty = counterparty, category = Category.OTHER,
            balanceAfter = 500.0, feeAmount = null, timestamp = 0L, rawMessage = body
        )

    @Test
    fun marketingFooterMentioningZiidi_doesNotMakeAPersonIntoSavings() {
        val tx = received(
            "JANE  WANJIKU 0700***123",
            "ABC1234567 Confirmed.You have received Ksh360.00 from JANE  WANJIKU 0700***123 on 26/11/26 at 12:27 PM " +
                "New M-PESA balance is Ksh2,847.20. Invest & earn daily interest with ZIIDI on https://saf.cx/x"
        )
        assertThat(IncomeSourceClassifier.classify(tx)).isEqualTo(IncomeSource.PEOPLE)
    }

    @Test
    fun pochiFooterMentioningBusiness_doesNotMakeAPersonIntoBusiness() {
        val tx = received(
            "JOHN DOE 0712345678",
            "ABC1234567 Confirmed. You have received Ksh142.00 from JOHN DOE 0712345678 on 28/7/26 at 4:20 PM. " +
                "New M-PESA balance is Ksh468.00. Separate personal and business funds through Pochi la Biashara on *334#."
        )
        assertThat(IncomeSourceClassifier.classify(tx)).isEqualTo(IncomeSource.PEOPLE)
    }

    @Test
    fun aLabelledLoan_isALoanWhateverTheLenderIsCalled() {
        val tx = received("QUICK CREDIT LIMITED", "…", TransactionType.TRANSFER).copy(kind = TransactionKind.LOAN)
        assertThat(IncomeSourceClassifier.classify(tx)).isEqualTo(IncomeSource.LOANS)
    }

    @Test
    fun bankAndCompanyPayersAreRecognisedFromTheCounterparty() {
        assertThat(IncomeSourceClassifier.classify(received("STANBIC BANK KENYA LTD", "…"))).isEqualTo(IncomeSource.BANK)
        assertThat(IncomeSourceClassifier.classify(received("ACME TRADING LIMITED", "…"))).isEqualTo(IncomeSource.BUSINESS)
    }

    @Test
    fun pochiTakingsAreBusinessIncome() {
        val tx = received(
            "JANE DOE",
            "ABC1234567 Confirmed.You have received Ksh90.00 from JANE DOE on 24/11/23 at 2:44 PM  New business balance is Ksh5,250.00."
        )
        assertThat(IncomeSourceClassifier.classify(tx)).isEqualTo(IncomeSource.BUSINESS)
    }
}
