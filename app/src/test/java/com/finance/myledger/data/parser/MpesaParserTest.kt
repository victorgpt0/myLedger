package com.finance.myledger.data.parser

import com.finance.myledger.domain.classifier.IncomeSourceClassifier
import com.finance.myledger.domain.model.Category
import com.finance.myledger.domain.model.IncomeSource
import com.finance.myledger.domain.model.Direction
import com.finance.myledger.domain.model.TransactionKind
import com.finance.myledger.domain.model.TransactionType
import com.finance.myledger.domain.rules.FakeTransactionRuleStore
import com.finance.myledger.domain.rules.LearnedTemplate
import com.finance.myledger.domain.rules.MessageTemplate
import com.finance.myledger.domain.rules.RuleKeys
import com.finance.myledger.domain.rules.TransactionLabel
import kotlinx.coroutines.test.runTest
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for each M-PESA message shape using sample SMS fixtures.
 */
class MpesaParserTest {

    private lateinit var parser: MpesaParser
    private val smsTimestamp = 1_720_000_000_000L

    @Before
    fun setUp() {
        parser = MpesaParser()
    }

    @Test
    fun matches_mpesaSenderIdVariants() {
        assertThat(parser.matches("MPESA", "anything")).isTrue()
        assertThat(parser.matches("M-PESA", "anything")).isTrue()
        assertThat(parser.matches(" mpesa ", "anything")).isTrue()
        assertThat(parser.matches("BANK", "Hello")).isFalse()
    }

    @Test
    fun matches_rejectsLookAlikeFromOtherSenders() {
        // A forged confirmation texted from an ordinary number must not become a transaction.
        val forged = "ZZZ1234567 Confirmed. You have received Ksh50,000.00 from BOSS on 1/7/26 at 2:00 PM. " +
            "New M-PESA balance is Ksh60,000.00."
        assertThat(parser.matches("+254712345678", forged)).isFalse()
        assertThat(parser.matches("Safaricom", "M-PESA balance")).isFalse()
    }

    @Test
    fun parse_sentToPerson_capturesFee_andIsExpense() {
        val body =
            "TX04TEST04 Confirmed. Ksh500.00 sent to JOHN DOE 0712345678 on 1/7/26 at 3:15 PM. " +
                "New M-PESA balance is Ksh1,200.00. Transaction cost, Ksh15.00."

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.id).isEqualTo("TX04TEST04")
        assertThat(tx.amount).isEqualTo(500.0)
        assertThat(tx.direction).isEqualTo(Direction.OUT)
        assertThat(tx.type).isEqualTo(TransactionType.EXPENSE)
        assertThat(tx.feeAmount).isEqualTo(15.0)
        assertThat(tx.category).isEqualTo(Category.PERSON_TO_PERSON)
    }

    @Test
    fun parse_receivedFromPerson_noFee_isIncome() {
        val body =
            "ABC12DE34F Confirmed. You have received Ksh1,000.00 from JANE DOE 0722334455 on 1/7/26 at 2:00 PM. " +
                "New M-PESA balance is Ksh2,200.00."

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.type).isEqualTo(TransactionType.INCOME)
        assertThat(tx.feeAmount).isNull()
        assertThat(tx.direction).isEqualTo(Direction.IN)
    }

    @Test
    fun parse_paybillTill_isExpense() {
        val body =
            "XYZ98AB76C Confirmed. Ksh450.00 paid to KPLC PREPAID. on 1/7/26 at 10:00 AM. " +
                "New M-PESA balance is Ksh750.00. Transaction cost, Ksh7.00."

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.type).isEqualTo(TransactionType.EXPENSE)
        assertThat(tx.feeAmount).isEqualTo(7.0)
        assertThat(tx.category).isEqualTo(Category.UTILITIES)
    }

    @Test
    fun parse_withdrawal_isExpense() {
        val body =
            "QWE11RTY22 Confirmed. Ksh2,000.00 withdrawn from Agent AMOS SHOP on 1/7/26 at 4:30 PM. " +
                "New M-PESA balance is Ksh500.00. Transaction cost, Ksh28.00."

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.type).isEqualTo(TransactionType.EXPENSE)
        assertThat(tx.feeAmount).isEqualTo(28.0)
    }

    @Test
    fun parse_airtime_isExpense() {
        val body =
            "AIR55TIME66 Confirmed. You bought Ksh100.00 of airtime on 1/7/26 at 9:00 AM. " +
                "New M-PESA balance is Ksh400.00."

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.type).isEqualTo(TransactionType.EXPENSE)
        assertThat(tx.category).isEqualTo(Category.AIRTIME)
    }

    @Test
    fun parse_sentToMali_isTransfer_notExpense() {
        // Self-transfer fix: wallet top-ups must not inflate expense totals.
        val body =
            "MALI123456 Confirmed. Ksh1,000.00 sent to MALI on 1/7/26 at 3:15 PM. " +
                "New M-PESA balance is Ksh500.00. Transaction cost, Ksh0.00."

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.type).isEqualTo(TransactionType.TRANSFER)
        assertThat(tx.direction).isEqualTo(Direction.OUT)
        assertThat(SelfTransferDetector.isSelfTransfer(tx.counterparty)).isTrue()
    }

    @Test
    fun parse_receivedFromZiidi_isTransfer_notIncome() {
        val body =
            "ZIIDI98765 Confirmed. You have received Ksh500.00 from ZIIDI on 1/7/26 at 2:00 PM. " +
                "New M-PESA balance is Ksh1,000.00."

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.type).isEqualTo(TransactionType.TRANSFER)
        assertThat(tx.direction).isEqualTo(Direction.IN)
    }

    @Test
    fun parse_sentToMshwari_isTransfer() {
        val body =
            "MSHWAR1234 Confirmed. Ksh2,000.00 sent to M-SHWARI on 1/7/26 at 1:00 PM. " +
                "New M-PESA balance is Ksh100.00. Transaction cost, Ksh0.00."

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.type).isEqualTo(TransactionType.TRANSFER)
    }

    @Test
    fun parse_ordinaryPaybill_isNotTransfer() {
        val body =
            "XYZ98AB76C Confirmed. Ksh450.00 paid to KPLC PREPAID. on 1/7/26 at 10:00 AM. " +
                "New M-PESA balance is Ksh750.00."

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.type).isEqualTo(TransactionType.EXPENSE)
        assertThat(SelfTransferDetector.isSelfTransfer(tx.counterparty)).isFalse()
    }

    @Test
    fun parse_unmatched_returnsNull() {
        val body = "Your OTP is 123456. Do not share."
        assertThat(parser.parse("MPESA", body, smsTimestamp)).isNull()
    }

    @Test
    fun parse_sameMinuteMessages_allUseBodyTimestamp() {
        // Regression: "paid to MERCHANT. on <date>" used to drop the body date and fall back to
        // the SMS delivery time, making it sort after same-minute siblings (wrong latest balance).
        val paid = "UX02TEST02 Confirmed. Ksh535.00 paid to SUNRISE DELIVERY ENTERPRISE. on 26/11/26 at 12:27 PM." +
            "New M-PESA balance is Ksh2,487.20. Transaction cost, Ksh0.00. Amount you can transact within the day is 499,395.00."
        val received = "UX01TEST01 Confirmed.You have received Ksh360.00 from Jane  Wanjiku 0700***123 on 26/11/26 at 12:27 PM  " +
            "New M-PESA balance is Ksh2,847.20. Invest & earn daily interest with ZIIDI on https://saf.cx/cF6ir"
        val sent = "UX03TEST03 Confirmed. Ksh10.00 sent to ZIIDI on 26/11/26 at 12:27 PM New M-PESA balance is Ksh2,837.20. " +
            "Transaction cost, Ksh0.00.Amount you can transact within the day is 499,385.00."

        val txs = listOf(paid, received, sent).map { parser.parse("MPESA", it, smsTimestamp)!! }

        assertThat(txs.map { it.timestamp }.toSet()).hasSize(1)
        assertThat(txs[0].timestamp).isNotEqualTo(smsTimestamp)
        assertThat(txs[0].counterparty).isEqualTo("SUNRISE DELIVERY ENTERPRISE")
        assertThat(txs.map { it.balanceAfter }).containsExactly(2487.2, 2847.2, 2837.2).inOrder()
    }

    @Test
    fun parse_setsKindPerMessageShape() {
        fun kindOf(body: String) = parser.parse("MPESA", body, smsTimestamp)!!.kind
        assertThat(kindOf("TX04TEST04 Confirmed. Ksh500.00 sent to JOHN DOE 0712345678 on 1/7/26 at 3:15 PM. New M-PESA balance is Ksh1,200.00."))
            .isEqualTo(TransactionKind.SEND_MONEY)
        assertThat(kindOf("TX05TEST05 Confirmed. Ksh450.00 sent to KPLC PREPAID for account 1234 on 1/7/26 at 10:00 AM. New M-PESA balance is Ksh750.00. Transaction cost, Ksh5.00."))
            .isEqualTo(TransactionKind.PAYBILL)
        assertThat(kindOf("XYZ98AB76C Confirmed. Ksh450.00 paid to KPLC PREPAID. on 1/7/26 at 10:00 AM. New M-PESA balance is Ksh750.00."))
            .isEqualTo(TransactionKind.BUY_GOODS)
        assertThat(kindOf("ABC12DE34F Confirmed. You have received Ksh1,000.00 from JANE DOE 0722334455 on 1/7/26 at 2:00 PM. New M-PESA balance is Ksh2,200.00."))
            .isEqualTo(TransactionKind.RECEIVED)
        assertThat(kindOf("QWE11RTY22 Confirmed. Ksh2,000.00 withdrawn from Agent AMOS SHOP on 1/7/26 at 4:30 PM. New M-PESA balance is Ksh500.00. Transaction cost, Ksh28.00."))
            .isEqualTo(TransactionKind.WITHDRAWAL)
        assertThat(kindOf("AIR55TIME6 Confirmed. You bought Ksh100.00 of airtime on 1/7/26 at 9:00 AM. New M-PESA balance is Ksh400.00."))
            .isEqualTo(TransactionKind.AIRTIME)
    }

    // --- Real samples (inflows, bank transfers, reversals) ---------------------------------------

    @Test
    fun parse_cashDeposit_isIncomeWithAgentAndBodyTime() {
        val body = "UX06TEST06 Confirmed. On 25/10/26 at 6:27 PM Give Ksh1,500.00 cash to Corner Shop Agent " +
            "along Main Road New M-PESA balance is Ksh1,616.20. You can now access M-PESA via *334#"
        val tx = parser.parse("MPESA", body, smsTimestamp)!!
        assertThat(tx.id).isEqualTo("UX06TEST06")
        assertThat(tx.amount).isEqualTo(1_500.0)
        assertThat(tx.direction).isEqualTo(Direction.IN)
        assertThat(tx.type).isEqualTo(TransactionType.INCOME)
        assertThat(tx.kind).isEqualTo(TransactionKind.DEPOSIT)
        assertThat(tx.counterparty).isEqualTo("Corner Shop Agent along Main Road")
        assertThat(tx.balanceAfter).isEqualTo(1_616.2)
        assertThat(tx.timestamp).isNotEqualTo(smsTimestamp)
    }

    @Test
    fun parse_cashDeposit_companyAgent() {
        val body = "UX20TEST20 Confirmed. On 25/8/26 at 3:59 PM Give Ksh2,000.00 cash to ACME LTD AGENT SHOP " +
            "MAIN RD NRB New M-PESA balance is Ksh2,139.00. You can now access M-PESA via *334#"
        val tx = parser.parse("MPESA", body, smsTimestamp)!!
        assertThat(tx.amount).isEqualTo(2_000.0)
        assertThat(tx.kind).isEqualTo(TransactionKind.DEPOSIT)
        assertThat(tx.balanceAfter).isEqualTo(2_139.0)
    }

    @Test
    fun parse_dividend_usesAccountBalanceLineAndDividendName() {
        val body = "UX07TEST07 Confirmed.  You have received a dividend payment from 2026 Safaricom Final Dividend " +
            "from Stanbic Bank of Ksh38.20 on 2/9/26  at 12:14 PM. Your new Account balance is Ksh1,334.20."
        val tx = parser.parse("MPESA", body, smsTimestamp)!!
        assertThat(tx.id).isEqualTo("UX07TEST07")
        assertThat(tx.amount).isEqualTo(38.2)
        assertThat(tx.type).isEqualTo(TransactionType.INCOME)
        assertThat(tx.kind).isEqualTo(TransactionKind.DIVIDEND)
        assertThat(tx.counterparty).isEqualTo("2026 Safaricom Final Dividend")
        assertThat(tx.balanceAfter).isEqualTo(1_334.2)
        assertThat(tx.timestamp).isNotEqualTo(smsTimestamp)
    }

    @Test
    fun parse_bankToMpesa_isReceived() {
        val body = "UX21TEST21 Confirmed. You have received Ksh142.00 from STANBIC BANK KENYA LTD on 28/7/26 at 4:20 PM. " +
            "New M-PESA balance is Ksh468.00. Separate personal and business funds through Pochi la Biashara on *334#."
        val tx = parser.parse("MPESA", body, smsTimestamp)!!
        assertThat(tx.amount).isEqualTo(142.0)
        assertThat(tx.kind).isEqualTo(TransactionKind.RECEIVED)
        assertThat(tx.counterparty).isEqualTo("STANBIC BANK KENYA LTD")
        assertThat(tx.balanceAfter).isEqualTo(468.0)
    }

    @Test
    fun parse_mpesaToBank_isPaybill() {
        val body = "UX22TEST22 Confirmed. Ksh40.00 sent to Stanbic Bank for account 555111 on 15/5/26 at 11:52 AM " +
            "New M-PESA balance is Ksh2,102.00. Transaction cost, Ksh0.00.Amount you can transact within the day is " +
            "499,860.00. Save frequent paybills for quick payment on M-PESA app https://bit.ly/mpesalnk"
        val tx = parser.parse("MPESA", body, smsTimestamp)!!
        assertThat(tx.amount).isEqualTo(40.0)
        assertThat(tx.kind).isEqualTo(TransactionKind.PAYBILL)
        assertThat(tx.balanceAfter).isEqualTo(2_102.0)
        assertThat(tx.feeAmount).isEqualTo(0.0)
    }

    @Test
    fun parse_reversalDebited_linksOriginalAndIsOutbound() {
        val body = "UX09TEST09  confirmed. Reversal of transaction UX10TEST10 has been successfully reversed  on 21/1/26  " +
            "at 5:02 PM and Ksh50.00 is debited from your M-PESA account. New M-PESA account balance is Ksh1,052.16."
        val tx = parser.parse("MPESA", body, smsTimestamp)!!
        assertThat(tx.id).isEqualTo("UX09TEST09")
        assertThat(tx.kind).isEqualTo(TransactionKind.REVERSAL)
        assertThat(tx.reversesId).isEqualTo("UX10TEST10")
        assertThat(tx.amount).isEqualTo(50.0)
        assertThat(tx.direction).isEqualTo(Direction.OUT)
        assertThat(tx.balanceAfter).isEqualTo(1_052.16)
    }

    @Test
    fun parse_reversalCredited_isInbound() {
        val body = "UX11TEST11 confirmed. Reversal of transaction UX08TEST08 has been successfully reversed  on 19/3/26  " +
            "at 8:05 AM and Ksh544.00 is credited to your M-PESA account. New M-PESA account balance is Ksh3,057.75."
        val tx = parser.parse("MPESA", body, smsTimestamp)!!
        assertThat(tx.reversesId).isEqualTo("UX08TEST08")
        assertThat(tx.amount).isEqualTo(544.0)
        assertThat(tx.direction).isEqualTo(Direction.IN)
        assertThat(tx.balanceAfter).isEqualTo(3_057.75)
    }

    @Test
    fun parse_unknownShape_isCapturedForReview() {
        val body = "ABC12DEF34 Confirmed. Ksh300.00 received from Pochi la Biashara 0712345678 " +
            "on 3/6/24 at 5:00 PM. New M-PESA balance is Ksh1,250.00."

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.id).isEqualTo("ABC12DEF34")
        assertThat(tx.amount).isEqualTo(300.0)
        assertThat(tx.direction).isEqualTo(Direction.IN)
        assertThat(tx.balanceAfter).isEqualTo(1_250.0)
        assertThat(tx.kind).isEqualTo(TransactionKind.OTHER)
        assertThat(tx.needsReview).isTrue()
        assertThat(tx.timestamp).isNotEqualTo(smsTimestamp)
    }

    @Test
    fun parse_taughtTemplate_classifiesFutureMessages() = runTest {
        val body = "ABC12DEF34 Confirmed. Ksh300.00 received from Pochi la Biashara 0712345678 " +
            "on 3/6/24 at 5:00 PM. New M-PESA balance is Ksh1,250.00."
        val store = FakeTransactionRuleStore()
        store.learnTemplate(
            LearnedTemplate(
                pattern = MessageTemplate.build(body, "Pochi la Biashara 0712345678"),
                label = TransactionLabel.INCOME,
                category = Category.UTILITIES,
                display = "Pochi la Biashara"
            )
        )
        val taughtParser = MpesaParser(store)
        val future = "XYZ98AA765 Confirmed. Ksh900.50 received from John Doe 0722000000 " +
            "on 4/9/26 at 8:15 AM. New M-PESA balance is Ksh2,000.00."

        val tx = taughtParser.parse("MPESA", future, smsTimestamp)!!

        assertThat(tx.type).isEqualTo(TransactionType.INCOME)
        assertThat(tx.category).isEqualTo(Category.UTILITIES)
        assertThat(tx.needsReview).isFalse()
        assertThat(tx.amount).isEqualTo(900.5)
    }

    @Test
    fun parse_taughtLoanTemplate_isALoanTransferNotIncome() = runTest {
        val body = "QWE12RTY34 Confirmed. Ksh2,000.00 advanced to you by Quick Lender " +
            "on 3/6/24 at 9:00 AM. New M-PESA balance is Ksh2,100.00."
        val store = FakeTransactionRuleStore()
        store.learnTemplate(
            LearnedTemplate(MessageTemplate.build(body), TransactionLabel.LOAN, Category.OTHER, "Quick Lender")
        )
        val future = "ZXC98VBN76 Confirmed. Ksh500.00 advanced to you by Quick Lender " +
            "on 4/6/24 at 9:30 AM. New M-PESA balance is Ksh600.00."

        val tx = MpesaParser(store).parse("MPESA", future, smsTimestamp)!!

        assertThat(tx.type).isEqualTo(TransactionType.TRANSFER)
        assertThat(tx.kind).isEqualTo(TransactionKind.LOAN)
        assertThat(tx.needsReview).isFalse()
    }

    @Test
    fun parse_paymentToALabelledLender_isALoanRepayment() = runTest {
        val store = FakeTransactionRuleStore()
        store.setLoanAccount(RuleKeys.account("QUICK LENDER for account 12345"), "Quick Lender")
        val body = "UKAB22CDEF Confirmed. Ksh1,000.00 sent to QUICK LENDER for account 12345 " +
            "on 5/6/24 at 1:00 PM New M-PESA balance is Ksh900.00. Transaction cost, Ksh0.00."

        val tx = MpesaParser(store).parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.type).isEqualTo(TransactionType.TRANSFER)
        assertThat(tx.kind).isEqualTo(TransactionKind.LOAN)
    }

    @Test
    fun parse_ratibaStandingOrder_isPaybillExpense() {
        val body = "UX23TEST23 Confirmed M-PESA Ratiba. Ksh500.00 sent to ICEA Lion Life Assurance Ltd-PRS " +
            "for account 80000/00000 on 10/11/26 at 3:00 PM New M-PESA balance is Ksh770.20. " +
            "Transaction cost Ksh10.00.Amount. you can transact within the day is 499,500.00."

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.id).isEqualTo("UX23TEST23")
        assertThat(tx.amount).isEqualTo(500.0)
        assertThat(tx.direction).isEqualTo(Direction.OUT)
        assertThat(tx.type).isEqualTo(TransactionType.EXPENSE)
        assertThat(tx.kind).isEqualTo(TransactionKind.PAYBILL)
        assertThat(tx.category).isEqualTo(Category.UTILITIES)
        assertThat(tx.counterparty).isEqualTo("ICEA Lion Life Assurance Ltd-PRS for account 80000/00000")
        assertThat(tx.balanceAfter).isEqualTo(770.20)
        assertThat(tx.feeAmount).isEqualTo(10.0)
        assertThat(tx.needsReview).isFalse()
        assertThat(tx.timestamp).isNotEqualTo(smsTimestamp)
    }

    @Test
    fun parse_balanceEnquiry_isIgnored() {
        val body = "SX16TEST16 Confirmed. Your account balance was: M-PESA Account : Ksh148.63 " +
            "Business Account : Ksh0.00 on 26/7/24 at 5:17 PM. Send Kes200 or more on MPESA " +
            "for a chance to win 1M WEEKLY with Shine Kenya Mamili!"

        assertThat(parser.parse("MPESA", body, smsTimestamp)).isNull()
    }

    @Test
    fun parse_balanceEnquiryWithMpesaPrefix_isIgnored() {
        val body = "SX16TEST16 Confirmed. Your M-PESA account balance is Ksh148.63 on 26/7/24 at 5:17 PM."

        assertThat(parser.parse("MPESA", body, smsTimestamp)).isNull()
    }

    @Test
    fun parse_miniStatement_isIgnored() {
        val body = "UX12TEST12\n" +
            "[20260608; ;Unit Trust Invest; 4145555 - ZIIDI MMF;Ksh10.00]Completed " +
            "[20260608; ;Pay Bill Online; 4139267 - CARATA LIMITED;Ksh373.00]Completed " +
            "[20260608; ;Customer Send Money; 07***ngi;Ksh320.00]Completed " +
            "[20260607; ;Unit Trust Invest; 4145555 - ZIIDI MMF;Ksh10.00]Completed " +
            "[20260607; ;Customer Send Money; 25***NDA;Ksh80.00]Completed \n" +
            "Transaction cost, Ksh0.00."

        assertThat(parser.parse("MPESA", body, smsTimestamp)).isNull()
    }

    @Test
    fun parse_miniStatementWithConfirmedAndPeriods_isIgnored() {
        val body = "UX12TEST12 Confirmed." +
            "[20260608; ;Unit Trust Invest; 4145555 - ZIIDI MMF;Ksh10.00]Completed. " +
            "[20260608; ;Pay Bill Online; 4139267 - CARATA LIMITED;Ksh373.00]Completed.\n" +
            "Transaction cost, Ksh0.00."

        assertThat(parser.parse("MPESA", body, smsTimestamp)).isNull()
    }

    @Test
    fun parse_mShwariLoanDisbursement_isTransferCountedAsLoan() {
        val body = "SX15TEST15 Confirmed. Your M-Shwari loan has been approved on 29/11/24 3:07 PM " +
            "and Ksh2,955.00 less excise duty has been deposited to your M-PESA account. " +
            "New M-PESA balance is Ksh3,116.66. Did you know you can top up your M-Shwari loan " +
            "once within the first 20 days?"

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.id).isEqualTo("SX15TEST15")
        assertThat(tx.amount).isEqualTo(2_955.0)
        assertThat(tx.direction).isEqualTo(Direction.IN)
        assertThat(tx.type).isEqualTo(TransactionType.TRANSFER)
        assertThat(tx.kind).isEqualTo(TransactionKind.OTHER)
        assertThat(tx.counterparty).isEqualTo("M-Shwari loan")
        assertThat(tx.balanceAfter).isEqualTo(3_116.66)
        assertThat(tx.needsReview).isFalse()
        assertThat(IncomeSourceClassifier.classify(tx)).isEqualTo(IncomeSource.LOANS)
        assertThat(tx.timestamp).isNotEqualTo(smsTimestamp)
    }

    @Test
    fun parse_mShwariSavingsTransfer_isTransferCountedAsSavings() {
        val body = "SX14TEST14 Confirmed.Ksh225.00 transferred to M-Shwari account on 29/11/24 at 3:06 PM. " +
            "M-PESA balance is Ksh161.66 .New M-Shwari saving account balance is Ksh225.00. " +
            "Transaction cost Ksh.0.00"

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.id).isEqualTo("SX14TEST14")
        assertThat(tx.amount).isEqualTo(225.0)
        assertThat(tx.direction).isEqualTo(Direction.OUT)
        assertThat(tx.type).isEqualTo(TransactionType.TRANSFER)
        assertThat(tx.kind).isEqualTo(TransactionKind.OTHER)
        assertThat(tx.counterparty).isEqualTo("M-Shwari account")
        assertThat(tx.balanceAfter).isEqualTo(161.66)
        assertThat(tx.feeAmount).isEqualTo(0.0)
        assertThat(tx.needsReview).isFalse()
        assertThat(IncomeSourceClassifier.classify(tx)).isEqualTo(IncomeSource.SAVINGS)
        assertThat(tx.timestamp).isNotEqualTo(smsTimestamp)
    }

    @Test
    fun parse_dateFirstWithdrawal_isWithdrawalExpense() {
        val body = "TX13TEST13 Confirmed.on 31/5/25 at 4:10 PMWithdraw Ksh1,600.00 from " +
            "2003643 - Rossnet ltd Testimony Enterprises Agg New M-PESA balance is Ksh3,219.12. " +
            "Transaction cost, Ksh29.00. Amount you can transact within the day is 497,970.00. " +
            "Sign up for Lipa Na M-PESA Till online https://m-pesaforbusiness.co.ke"

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.id).isEqualTo("TX13TEST13")
        assertThat(tx.amount).isEqualTo(1_600.0)
        assertThat(tx.direction).isEqualTo(Direction.OUT)
        assertThat(tx.type).isEqualTo(TransactionType.EXPENSE)
        assertThat(tx.kind).isEqualTo(TransactionKind.WITHDRAWAL)
        assertThat(tx.counterparty).isEqualTo("2003643 - Rossnet ltd Testimony Enterprises Agg")
        assertThat(tx.balanceAfter).isEqualTo(3_219.12)
        assertThat(tx.feeAmount).isEqualTo(29.0)
        assertThat(tx.needsReview).isFalse()
        assertThat(tx.timestamp).isNotEqualTo(smsTimestamp)
    }

    @Test
    fun parse_pochiSendFromBusinessAccount_isExpenseWithNoMpesaBalance() {
        val body = "RX17TEST17 Confirmed. Ksh650.00 sent to JOHN  KAMAU on 17/12/23 at 2:58 PM. " +
            "New business balance is Ksh463.00. Transaction cost, Ksh13.00. " +
            "Amount you can transact within the day is 499,350.00."

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.id).isEqualTo("RX17TEST17")
        assertThat(tx.amount).isEqualTo(650.0)
        assertThat(tx.direction).isEqualTo(Direction.OUT)
        assertThat(tx.type).isEqualTo(TransactionType.EXPENSE)
        assertThat(tx.kind).isEqualTo(TransactionKind.SEND_MONEY)
        assertThat(tx.counterparty).isEqualTo("JOHN  KAMAU")
        assertThat(tx.balanceAfter).isNull()
        assertThat(tx.feeAmount).isEqualTo(13.0)
        assertThat(tx.needsReview).isFalse()
        assertThat(tx.timestamp).isNotEqualTo(smsTimestamp)
    }

    @Test
    fun parse_pochiTransferFromMpesa_isSelfTransfer() {
        val body = "RX18TEST18 Confirmed, Ksh210.00 has been moved from your M-PESA account to your business account " +
            "on 24/11/23 at 2:54 PM.. New business balance is Ksh5,460.00. New M-PESA balance is Ksh1,311.00. " +
            "Transaction cost, Ksh0.00."

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.id).isEqualTo("RX18TEST18")
        assertThat(tx.amount).isEqualTo(210.0)
        assertThat(tx.direction).isEqualTo(Direction.OUT)
        assertThat(tx.type).isEqualTo(TransactionType.TRANSFER)
        assertThat(tx.kind).isEqualTo(TransactionKind.OTHER)
        assertThat(tx.counterparty).isEqualTo("Business account")
        assertThat(tx.balanceAfter).isEqualTo(1_311.0)
        assertThat(tx.feeAmount).isEqualTo(0.0)
        assertThat(tx.needsReview).isFalse()
        assertThat(tx.timestamp).isNotEqualTo(smsTimestamp)
    }

    @Test
    fun parse_pochiReceiveIntoBusinessAccount_isIncomeWithNoMpesaBalance() {
        val body = "RX19TEST19 Confirmed.You have received Ksh90.00 from MARY  ATIENO on 24/11/23 at 2:44 PM  " +
            "New business balance is Ksh5,250.00. To access your funds, Dial *334#,select Pochi la Biashara " +
            "& Withdraw funds. others"

        val tx = parser.parse("MPESA", body, smsTimestamp)!!

        assertThat(tx.id).isEqualTo("RX19TEST19")
        assertThat(tx.amount).isEqualTo(90.0)
        assertThat(tx.direction).isEqualTo(Direction.IN)
        assertThat(tx.type).isEqualTo(TransactionType.INCOME)
        assertThat(tx.kind).isEqualTo(TransactionKind.RECEIVED)
        assertThat(tx.counterparty).isEqualTo("MARY  ATIENO")
        assertThat(tx.balanceAfter).isNull()
        assertThat(tx.needsReview).isFalse()
        assertThat(tx.timestamp).isNotEqualTo(smsTimestamp)
    }

    // --- Generic capture guards ----------------------------------------------------------------

    @Test
    fun genericCapture_ignoresTenLetterWordsThatAreNotTransactionCodes() {
        // "Additional" is 10 letters: it must not be taken as a reference code.
        val promo = "Additional bundles now available. Buy 1GB at Ksh50 via *544# and enjoy browsing all day."
        assertThat(parser.parse("MPESA", promo, smsTimestamp)).isNull()
    }

    @Test
    fun genericCapture_onlyTrustsTheMpesaBalance() {
        // An unknown shape that reports a different wallet's balance must not feed the M-PESA balance chain.
        val body = "ZQX1A2B3C4 Confirmed. Ksh300.00 moved to your Lock Savings account on 2/12/26 at 9:00 AM. " +
            "Your Lock Savings balance is Ksh1,300.00."
        val tx = parser.parse("MPESA", body, smsTimestamp)!!
        assertThat(tx.needsReview).isTrue()
        assertThat(tx.balanceAfter).isNull()
    }

    @Test
    fun genericCapture_keepsAnExplicitMpesaBalance() {
        val body = "ZQX1A2B3C5 Confirmed. Ksh300.00 moved to your Lock Savings account on 2/12/26 at 9:00 AM. " +
            "New M-PESA balance is Ksh700.00. Lock Savings balance is Ksh1,300.00."
        val tx = parser.parse("MPESA", body, smsTimestamp)!!
        assertThat(tx.balanceAfter).isEqualTo(700.0)
    }

    @Test
    fun genericCapture_ignoresDueDatesAndUsesTheSmsTime() {
        // The only date here is when the loan is due; it must not become the transaction date.
        val body = "SDA1B2C3F1 Confirmed. Fuliza M-PESA amount is Ksh 300.00. Access Fee charged Ksh 3.00. " +
            "Total Fuliza M-PESA outstanding amount is Ksh303.00 due on 26/12/26."
        val tx = parser.parse("MPESA", body, smsTimestamp)!!
        assertThat(tx.needsReview).isTrue()
        assertThat(tx.timestamp).isEqualTo(smsTimestamp)
    }

    @Test
    fun genericCapture_usesATransactionDateWithItsTime() {
        val body = "ZQX1A2B3C6 Confirmed. Ksh300.00 moved to your Lock Savings account on 2/6/24 at 9:00 AM. " +
            "New M-PESA balance is Ksh700.00."
        val tx = parser.parse("MPESA", body, smsTimestamp)!!
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = tx.timestamp }
        assertThat(cal.get(java.util.Calendar.HOUR_OF_DAY)).isEqualTo(9)
        assertThat(cal.get(java.util.Calendar.DAY_OF_MONTH)).isEqualTo(2)
    }
}
