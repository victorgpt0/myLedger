package com.finance.myledger.domain.usecase

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.finance.myledger.data.local.AppDatabase
import com.finance.myledger.data.repository.TransactionRepositoryImpl
import com.finance.myledger.domain.model.Category
import com.finance.myledger.domain.model.Direction
import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.model.TransactionKind
import com.finance.myledger.domain.model.TransactionType
import com.finance.myledger.domain.rules.FakeTransactionRuleStore
import com.finance.myledger.domain.rules.RuleKeys
import com.finance.myledger.domain.rules.TransactionLabel
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TeachFromReviewUseCaseTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: TransactionRepositoryImpl
    private lateinit var rules: FakeTransactionRuleStore
    private lateinit var teach: TeachFromReviewUseCase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repository = TransactionRepositoryImpl(db.transactionDao())
        rules = FakeTransactionRuleStore()
        teach = TeachFromReviewUseCase(repository, rules)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun unidentifiedCounterparty_teachesOnlyThisMessageNotEveryUnknownOne() = runTest {
        val a = tx("UNK0000001", RuleKeys.UNKNOWN_PARTY, needsReview = true)
        val b = tx("UNK0000002", RuleKeys.UNKNOWN_PARTY, needsReview = true)
        repository.insert(a); repository.insert(b)

        assertThat(teach.affectedOthers(a, TransactionLabel.TRANSFER, Category.OTHER)).isEqualTo(0)
        teach(a, TransactionLabel.TRANSFER, Category.OTHER)

        assertThat(rules.snapshot.ownAccountKeys).isEmpty()
        assertThat(rules.snapshot.categoryOverrides).isEmpty()
        val rows = repository.observeAll().first().associateBy { it.id }
        assertThat(rows.getValue("UNK0000001").type).isEqualTo(TransactionType.TRANSFER)
        assertThat(rows.getValue("UNK0000002").needsReview).isTrue()
        assertThat(rows.getValue("UNK0000002").type).isEqualTo(TransactionType.EXPENSE)
    }

    @Test
    fun income_doesNotCreateACategoryRuleThatWouldLeakIntoSpending() = runTest {
        val gift = tx("INC0000001", "JANE DOE", needsReview = true, direction = Direction.IN)
        repository.insert(gift)

        teach(gift, TransactionLabel.INCOME, Category.OTHER)

        assertThat(rules.snapshot.categoryOverrides).isEmpty()
        assertThat(repository.observeAll().first().single().type).isEqualTo(TransactionType.INCOME)
    }

    @Test
    fun ownAccountTransfer_reclassifiesPastRowsForThatAccount() = runTest {
        val review = tx("REV0000001", "Stanbic Bank for account 555111", needsReview = true)
        val older = tx("OLD0000001", "Stanbic Bank for account 555111")
        val otherAccount = tx("OLD0000002", "Stanbic Bank for account 999")
        listOf(review, older, otherAccount).forEach { repository.insert(it) }

        assertThat(teach.affectedOthers(review, TransactionLabel.TRANSFER, Category.OTHER)).isEqualTo(1)
        teach(review, TransactionLabel.TRANSFER, Category.OTHER)

        val rows = repository.observeAll().first().associateBy { it.id }
        assertThat(rows.getValue("OLD0000001").type).isEqualTo(TransactionType.TRANSFER)
        assertThat(rows.getValue("OLD0000002").type).isEqualTo(TransactionType.EXPENSE)
        assertThat(rules.snapshot.ownAccountKeys).containsExactly(RuleKeys.account("Stanbic Bank for account 555111"))
    }

    @Test
    fun spendingCategory_followsThePayeeIntoPastSpending() = runTest {
        val review = tx("REV0000002", "MAMA MBOGA", needsReview = true)
        val older = tx("OLD0000003", "MAMA MBOGA")
        repository.insert(review); repository.insert(older)

        assertThat(teach.affectedOthers(review, TransactionLabel.EXPENSE, Category.SHOPPING)).isEqualTo(1)
        teach(review, TransactionLabel.EXPENSE, Category.SHOPPING)

        assertThat(repository.observeAll().first().map { it.category }.toSet()).containsExactly(Category.SHOPPING)
    }

    @Test
    fun correctingARecognisedTransaction_learnsPartyRulesButNoMessageShape() = runTest {
        val parsed = tx("PAR0000001", "Stanbic Bank for account 555111")
        repository.insert(parsed)

        teach(parsed, TransactionLabel.TRANSFER, Category.OTHER)

        assertThat(rules.snapshot.templates).isEmpty()
        assertThat(rules.snapshot.ownAccountKeys).hasSize(1)
        assertThat(repository.observeAll().first().single().type).isEqualTo(TransactionType.TRANSFER)
    }

    @Test
    fun loan_marksTheLenderAndTurnsItsRowsIntoLoans() = runTest {
        val advance = tx("LON0000001", "QUICK LENDER", needsReview = true, direction = Direction.IN)
        val repayment = tx("LON0000002", "QUICK LENDER")
        repository.insert(advance); repository.insert(repayment)

        assertThat(teach.affectedOthers(advance, TransactionLabel.LOAN, Category.OTHER)).isEqualTo(1)
        teach(advance, TransactionLabel.LOAN, Category.OTHER)

        val rows = repository.observeAll().first().associateBy { it.id }
        rows.values.forEach {
            assertThat(it.type).isEqualTo(TransactionType.TRANSFER)
            assertThat(it.kind).isEqualTo(TransactionKind.LOAN)
            assertThat(TransactionLabel.of(it)).isEqualTo(TransactionLabel.LOAN)
        }
        assertThat(rows.getValue("LON0000001").direction).isEqualTo(Direction.IN)
        assertThat(rows.getValue("LON0000001").needsReview).isFalse()
        assertThat(rules.snapshot.loanAccountKeys).containsExactly(RuleKeys.account("QUICK LENDER"))
        assertThat(rules.snapshot.templates.single().label).isEqualTo(TransactionLabel.LOAN)
    }

    @Test
    fun loan_fromAnUnknownSenderLabelsOnlyThatMessage() = runTest {
        val a = tx("UNK0000003", RuleKeys.UNKNOWN_PARTY, needsReview = true, direction = Direction.IN)
        repository.insert(a)

        teach(a, TransactionLabel.LOAN, Category.OTHER)

        assertThat(rules.snapshot.loanAccountKeys).isEmpty()
        assertThat(repository.observeAll().first().single().kind).isEqualTo(TransactionKind.LOAN)
    }

    private fun tx(
        id: String,
        counterparty: String,
        needsReview: Boolean = false,
        direction: Direction = Direction.OUT
    ) = Transaction(
        id = id, source = "MPESA", amount = 100.0, direction = direction,
        type = if (direction == Direction.IN) TransactionType.INCOME else TransactionType.EXPENSE,
        kind = TransactionKind.OTHER, counterparty = counterparty, category = Category.OTHER,
        balanceAfter = null, feeAmount = null, timestamp = 1_000L, rawMessage = "$id Confirmed. Ksh100.00 x",
        needsReview = needsReview
    )
}
