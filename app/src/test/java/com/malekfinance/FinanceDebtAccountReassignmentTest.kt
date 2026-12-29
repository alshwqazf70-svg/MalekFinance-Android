package com.malekfinance

import androidx.room.Room
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FinanceDebtAccountReassignmentTest {
    private lateinit var db: FinanceDb
    private var walletId = 0L

    @Before
    fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FinanceDb::class.java)
            .allowMainThreadQueries().build()
        walletId = db.walletDao().insert(
            FinanceWallet(name = "النقد", currencyCode = "YER", openingBalanceMinor = 500_000)
        )
    }

    @After
    fun tearDown() {
        if (::db.isInitialized) db.close()
    }

    private suspend fun account(name: String, currency: String, type: String): Long =
        db.accountDao().insert(
            FinanceAccount(
                name = name,
                normalizedName = FinanceAccountOperations.normalizeName(name),
                currencyCode = currency,
                accountType = type,
                createdAt = 1_000L
            )
        )

    @Test(timeout = 20_000)
    fun reassignmentMovesDebtAndEveryLinkedTransactionTogether() = runBlocking {
        val personAccount = account("البقالة القديمة", "YER", "PERSON")
        val businessAccount = account("البقالة", "YER", "BUSINESS")
        val debtId = db.debtDao().insert(
            FinanceDebt(
                personName = "البقالة القديمة", description = "شراء قديم", debtType = "OWED_BY_ME",
                principalMinor = 1_000, currencyCode = "YER", walletId = walletId,
                accountId = personAccount, cashMovementRecorded = true, createdAt = 1_000L
            )
        )
        db.dao().insert(
            FinanceTransaction(
                amountMinor = 1_000, kind = "DEBT_RECEIVED", note = "استلام قرض من: البقالة القديمة",
                walletId = walletId, currencyCode = "YER", debtId = debtId, accountId = personAccount,
                createdAt = 1_000L
            )
        )
        val paymentTransactionId = db.dao().insert(
            FinanceTransaction(
                amountMinor = 250, kind = "EXPENSE", note = "سداد دين: البقالة القديمة",
                walletId = walletId, currencyCode = "YER", debtId = debtId, accountId = personAccount,
                createdAt = 2_000L
            )
        )

        val linkedBefore = db.dao().forWallet(walletId).filter { it.debtId == debtId }
        assertEquals(2, linkedBefore.size)
        assertTrue(linkedBefore.all { it.accountId == personAccount })

        FinanceDebtOperations.reassignAccount(db, debtId, businessAccount)

        val linkedAfter = db.dao().forWallet(walletId).filter { it.debtId == debtId }
        assertEquals(2, linkedAfter.size)
        assertTrue(linkedAfter.all { it.accountId == businessAccount })
        assertTrue(linkedAfter.any { it.note == "استلام قرض من: البقالة" })
        assertEquals(businessAccount, db.debtDao().findById(debtId)?.accountId)
        assertEquals("البقالة", db.debtDao().findById(debtId)?.personName)
        assertEquals(businessAccount, db.dao().findById(paymentTransactionId)?.accountId)
        assertEquals("سداد دين: البقالة", db.dao().findById(paymentTransactionId)?.note)
    }

    @Test(timeout = 20_000)
    fun currencyMismatchDoesNotMoveAnyPartOfTheDebt() = runBlocking {
        val personAccount = account("عبده", "YER", "PERSON")
        val foreignAccount = account("عبده", "USD", "BUSINESS")
        val debtId = db.debtDao().insert(
            FinanceDebt(
                personName = "عبده", description = "سلفة", debtType = "OWED_BY_ME",
                principalMinor = 1_000, currencyCode = "YER", walletId = walletId,
                accountId = personAccount, cashMovementRecorded = false, createdAt = 1_000L
            )
        )

        val result = runCatching { FinanceDebtOperations.reassignAccount(db, debtId, foreignAccount) }

        assertTrue(result.isFailure)
        assertEquals(personAccount, db.debtDao().findById(debtId)?.accountId)
        assertTrue(db.dao().forWallet(walletId).isEmpty())
    }

    @Test(timeout = 20_000)
    fun repaymentOverpaymentClosesOriginalDebtAndCreatesReceivableForExcess() = runBlocking {
        val accountId = account("مالك", "YER", "PERSON")
        val debtId = db.debtDao().insert(
            FinanceDebt(
                personName = "مالك", description = "دين سابق", debtType = "OWED_BY_ME",
                principalMinor = 100_000, currencyCode = "YER", walletId = walletId,
                accountId = accountId, cashMovementRecorded = false, createdAt = 1_000L
            )
        )

        FinanceDebtPaymentOperations.applyPayment(db, debtId, 120_000)

        val allDebts = db.debtDao().observeAll().first()
        val original = db.debtDao().findById(debtId)!!
        val excessDebt = allDebts.single { it.id != debtId }
        val payments = db.debtPaymentDao().forDebt(debtId)
        val transactions = db.dao().forWallet(walletId)
        val wallet = db.walletDao().findById(walletId)!!

        assertEquals(100_000L, payments.single().amountMinor)
        assertEquals(java.math.BigInteger.ZERO, FinanceDebtPolicy.outstanding(original.principalMinor, payments))
        assertEquals("OWED_TO_ME", excessDebt.debtType)
        assertEquals(20_000L, excessDebt.principalMinor)
        assertEquals(accountId, excessDebt.accountId)
        assertEquals(walletId, excessDebt.walletId)
        assertTrue(excessDebt.cashMovementRecorded)
        assertTrue(transactions.any { it.debtId == debtId && it.kind == "EXPENSE" && it.amountMinor == 100_000L })
        assertTrue(transactions.any { it.debtId == excessDebt.id && it.kind == "DEBT_ISSUED" && it.amountMinor == 20_000L })
        assertEquals(java.math.BigInteger.valueOf(380_000), FinanceLedger.calculateBalance(wallet, transactions, emptyList()))
    }

    @Test(timeout = 20_000)
    fun collectionOverpaymentCreatesPayableForExcessAndAddsFullCashAmount() = runBlocking {
        val accountId = account("مالك", "YER", "PERSON")
        val debtId = db.debtDao().insert(
            FinanceDebt(
                personName = "مالك", description = "مبلغ لي عنده", debtType = "OWED_TO_ME",
                principalMinor = 100_000, currencyCode = "YER", walletId = walletId,
                accountId = accountId, cashMovementRecorded = false, createdAt = 1_000L
            )
        )

        FinanceDebtPaymentOperations.applyPayment(db, debtId, 120_000)

        val allDebts = db.debtDao().observeAll().first()
        val excessDebt = allDebts.single { it.id != debtId }
        val payments = db.debtPaymentDao().forDebt(debtId)
        val transactions = db.dao().forWallet(walletId)
        val wallet = db.walletDao().findById(walletId)!!

        assertEquals(100_000L, payments.single().amountMinor)
        assertEquals("OWED_BY_ME", excessDebt.debtType)
        assertEquals(20_000L, excessDebt.principalMinor)
        assertEquals(accountId, excessDebt.accountId)
        assertEquals(walletId, excessDebt.walletId)
        assertTrue(transactions.any { it.debtId == debtId && it.kind == "INCOME" && it.amountMinor == 100_000L })
        assertTrue(transactions.any { it.debtId == excessDebt.id && it.kind == "DEBT_RECEIVED" && it.amountMinor == 20_000L })
        assertEquals(java.math.BigInteger.valueOf(620_000), FinanceLedger.calculateBalance(wallet, transactions, emptyList()))
    }

    @Test(timeout = 20_000)
    fun insufficientFundsRejectFullOverpaymentWithoutWritingAnyPart() = runBlocking {
        val accountId = account("مالك", "YER", "PERSON")
        val debtId = db.debtDao().insert(
            FinanceDebt(
                personName = "مالك", description = "دين سابق", debtType = "OWED_BY_ME",
                principalMinor = 100_000, currencyCode = "YER", walletId = walletId,
                accountId = accountId, cashMovementRecorded = false, createdAt = 1_000L
            )
        )
        db.dao().insert(
            FinanceTransaction(
                amountMinor = 450_000, kind = "EXPENSE", note = "مصروف سابق",
                walletId = walletId, currencyCode = "YER", createdAt = 2_000L
            )
        )

        val result = runCatching { FinanceDebtPaymentOperations.applyPayment(db, debtId, 120_000) }

        assertTrue(result.exceptionOrNull() is InsufficientWalletFundsException)
        assertTrue(db.debtPaymentDao().forDebt(debtId).isEmpty())
        assertEquals(1, db.debtDao().observeAll().first().size)
        assertEquals(1, db.dao().forWallet(walletId).size)
    }


    @Test(timeout = 20_000)
    fun deletingAccountMovesItsEntireHistoryToSameCurrencyAccountWithoutLosingRecords() = runBlocking {
        val sourceId = account("المحل القديم", "YER", "BUSINESS")
        val targetId = account("المحل الجديد", "YER", "BUSINESS")
        val debtId = db.debtDao().insert(
            FinanceDebt(
                personName = "المحل القديم", description = "شراء آجل", debtType = "OWED_BY_ME",
                principalMinor = 50_000, currencyCode = "YER", walletId = walletId,
                accountId = sourceId, cashMovementRecorded = false, createdAt = 1_000L
            )
        )
        val ordinaryId = db.dao().insert(
            FinanceTransaction(
                amountMinor = 12_000, kind = "EXPENSE", note = "شراء نقدي",
                walletId = walletId, currencyCode = "YER", accountId = sourceId, createdAt = 2_000L
            )
        )

        FinanceAccountOperations.delete(db, sourceId, targetId)

        assertTrue(db.accountDao().findById(sourceId) == null)
        assertEquals(targetId, db.debtDao().findById(debtId)?.accountId)
        assertEquals("المحل الجديد", db.debtDao().findById(debtId)?.personName)
        assertEquals(targetId, db.dao().findById(ordinaryId)?.accountId)
    }

    @Test(timeout = 20_000)
    fun deletingAccountWithHistoryWithoutDestinationIsRejectedAndLeavesAllDataIntact() = runBlocking {
        val sourceId = account("حساب لا يحذف", "YER", "PERSON")
        val transactionId = db.dao().insert(
            FinanceTransaction(
                amountMinor = 3_000, kind = "EXPENSE", note = "عملية محفوظة",
                walletId = walletId, currencyCode = "YER", accountId = sourceId, createdAt = 2_000L
            )
        )

        val result = runCatching { FinanceAccountOperations.delete(db, sourceId) }

        assertTrue(result.isFailure)
        assertTrue(db.accountDao().findById(sourceId) != null)
        assertEquals(sourceId, db.dao().findById(transactionId)?.accountId)
    }

    @Test(timeout = 20_000)
    fun deletingOrdinaryTransactionFromAccountRemovesOnlyThatTransaction() = runBlocking {
        val accountId = account("حساب العمليات", "YER", "PERSON")
        val transactionId = db.dao().insert(
            FinanceTransaction(
                amountMinor = 4_500, kind = "EXPENSE", note = "مصروف قابل للحذف",
                walletId = walletId, currencyCode = "YER", accountId = accountId, createdAt = 2_000L
            )
        )
        val expected = db.dao().findById(transactionId)!!

        FinanceTransactionOperations.delete(db, expected)

        assertTrue(db.dao().findById(transactionId) == null)
        assertTrue(db.accountDao().findById(accountId) != null)
    }

}
