package com.finance.myledger.domain.usecase

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.finance.myledger.data.local.AppDatabase
import com.finance.myledger.data.mapper.toEntity
import com.finance.myledger.data.repository.TransactionRepositoryImpl
import com.finance.myledger.domain.classifier.CounterpartyName
import com.finance.myledger.domain.model.Category
import com.finance.myledger.domain.model.DateRange
import com.finance.myledger.domain.model.Direction
import com.finance.myledger.domain.model.IncomeSource
import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.model.TransactionKind
import com.finance.myledger.domain.model.TransactionType
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ObserveMoneyInAnalyticsUseCaseTest {

    private lateinit var db: AppDatabase
    private lateinit var useCase: ObserveMoneyInAnalyticsUseCase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repository = TransactionRepositoryImpl(db.transactionDao())
        useCase = ObserveMoneyInAnalyticsUseCase(repository, DetectRecurringExpensesUseCase(repository))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun groupsIncomeSourcesAndTwoWayContacts() = runTest {
        val now = System.currentTimeMillis() - 86_400_000L
        val dao = db.transactionDao()
        listOf(
            tx("SALARY00001", 100_000.0, Direction.IN, TransactionType.INCOME, TransactionKind.RECEIVED, "ACME LTD", now),
            tx("PERSON00001", 500.0, Direction.IN, TransactionType.INCOME, TransactionKind.RECEIVED, "JANE DOE 0712345678", now),
            tx("SPEND000001", 200.0, Direction.OUT, TransactionType.EXPENSE, TransactionKind.SEND_MONEY, "JANE DOE 0755123456", now),
            tx("SAVINGS0001", 2_000.0, Direction.IN, TransactionType.TRANSFER, TransactionKind.WITHDRAWAL, "M-SHWARI", now),
            tx("FULIZA00001", 1_000.0, Direction.IN, TransactionType.TRANSFER, TransactionKind.OTHER, "FULIZA", now),
            tx("CASH0000001", 1_000.0, Direction.IN, TransactionType.INCOME, TransactionKind.DEPOSIT, "AGENT 0712345678", now),
            tx("DIVIDEND001", 300.0, Direction.IN, TransactionType.INCOME, TransactionKind.DIVIDEND, "SAFARICOM DIVIDEND", now)
        ).forEach { dao.insert(it.toEntity()) }

        val analytics = useCase(DateRange.Last6Months).first()

        assertThat(analytics.incomeTotal).isEqualTo(101_800.0)
        assertThat(analytics.savingsAndLoansTotal).isEqualTo(3_000.0)
        assertThat(analytics.bySource.single { it.source == IncomeSource.BUSINESS }.total).isEqualTo(100_000.0)
        assertThat(analytics.bySource.single { it.source == IncomeSource.SAVINGS }.total).isEqualTo(2_000.0)
        assertThat(analytics.bySource.single { it.source == IncomeSource.LOANS }.total).isEqualTo(1_000.0)
        assertThat(analytics.bySource.single { it.source == IncomeSource.CASH }.total).isEqualTo(1_000.0)
        assertThat(analytics.bySource.single { it.source == IncomeSource.DIVIDENDS }.total).isEqualTo(300.0)
        assertThat(analytics.topSenders.first().counterparty).isEqualTo("ACME LTD")
        // A cash deposit is your own cash going in through an agent: a source, not a payer.
        assertThat(analytics.topSenders.map { CounterpartyName.key(it.counterparty) }).doesNotContain("AGENT")
        val twoWay = analytics.twoWayContacts.single { CounterpartyName.key(it.counterparty) == "JANE DOE" }
        assertThat(twoWay.moneyIn).isEqualTo(500.0)
        assertThat(twoWay.moneyOut).isEqualTo(200.0)
        assertThat(twoWay.net).isEqualTo(300.0)
        assertThat(analytics.monthlyBySource).isNotEmpty()
    }

    private fun tx(
        id: String,
        amount: Double,
        direction: Direction,
        type: TransactionType,
        kind: TransactionKind,
        counterparty: String,
        timestamp: Long
    ) = Transaction(
        id = id,
        source = "MPESA",
        amount = amount,
        direction = direction,
        type = type,
        kind = kind,
        counterparty = counterparty,
        category = Category.OTHER,
        balanceAfter = 10_000.0,
        feeAmount = null,
        timestamp = timestamp,
        rawMessage = "raw"
    )
}
