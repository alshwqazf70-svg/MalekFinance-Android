package com.malekfinance

import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FinanceAccountEventOperationsTest {
    private lateinit var db: FinanceDb
    private var walletId = 0L
    private var accountId = 0L

    @Before fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FinanceDb::class.java).allowMainThreadQueries().build()
        walletId = db.walletDao().insert(FinanceWallet(name = "نقد", currencyCode = "YER", openingBalanceMinor = 1_000_000))
        accountId = db.accountDao().insert(FinanceAccount(name = "متجر", normalizedName = "متجر", currencyCode = "YER"))
    }
    @After fun close() { if (::db.isInitialized) db.close() }

    private suspend fun purchase(amount: Long): Long = db.debtDao().insert(
        FinanceDebt(personName = "متجر", description = "شراء آجل: مشتريات", debtType = "OWED_BY_ME",
            principalMinor = amount, currencyCode = "YER", walletId = walletId, accountId = accountId,
            cashMovementRecorded = false, createdAt = 1_000L)
    )
    private suspend fun balance() = FinanceLedger.calculateBalance(
        db.walletDao().findById(walletId)!!, db.dao().forWallet(walletId), db.transferDao().forWallet(walletId)
    )

    @Test fun deletingTwoPurchasesRestoresWalletAndRemovesPayments() = runBlocking {
        val first = purchase(150_000); val second = purchase(100_000)
        FinanceDebtPaymentOperations.applyPayment(db, first, 30_000)
        FinanceDebtPaymentOperations.applyPayment(db, second, 20_000)
        FinanceAccountEventOperations.delete(db, accountId, "YER", setOf("debt:$first", "debt:$second"))
        assertTrue(db.debtDao().observeAll().first().isEmpty())
        assertTrue(db.debtPaymentDao().observeAll().first().isEmpty())
        assertTrue(db.dao().forWallet(walletId).isEmpty())
        assertEquals(java.math.BigInteger.valueOf(1_000_000), balance())
    }

    @Test fun deletingOnlyPaymentLeavesFullDebtAndRestoresWallet() = runBlocking {
        val debtId = purchase(150_000)
        FinanceDebtPaymentOperations.applyPayment(db, debtId, 50_000)
        val payment = db.debtPaymentDao().forDebt(debtId).single()
        FinanceAccountEventOperations.delete(db, accountId, "YER", setOf("payment:${payment.id}"))
        assertEquals(150_000L, db.debtDao().findById(debtId)!!.principalMinor)
        assertTrue(db.debtPaymentDao().forDebt(debtId).isEmpty())
        assertEquals(java.math.BigInteger.valueOf(1_000_000), balance())
    }

    @Test fun deletingDebtAlsoDeletesOverpaymentCounterpartAndMovement() = runBlocking {
        val debtId = purchase(100_000)
        FinanceDebtPaymentOperations.applyPayment(db, debtId, 120_000)
        assertEquals(2, db.debtDao().observeAll().first().size)
        assertEquals(2, db.dao().forWallet(walletId).size)
        FinanceAccountEventOperations.delete(db, accountId, "YER", setOf("debt:$debtId"))
        assertTrue(db.debtDao().observeAll().first().isEmpty())
        assertTrue(db.dao().forWallet(walletId).isEmpty())
        assertTrue(db.debtPaymentDao().observeAll().first().isEmpty())
        assertEquals(java.math.BigInteger.valueOf(1_000_000), balance())
    }

    @Test fun missingKeyOrWrongCurrencyNeverDeletesAnything() = runBlocking {
        val debtId = purchase(100_000)
        FinanceDebtPaymentOperations.applyPayment(db, debtId, 20_000)
        val before = db.dao().forWallet(walletId)
        assertTrue(runCatching { FinanceAccountEventOperations.delete(db, accountId, "YER", setOf("debt:$debtId", "payment:999999")) }.isFailure)
        assertTrue(runCatching { FinanceAccountEventOperations.delete(db, accountId, "USD", setOf("debt:$debtId")) }.isFailure)
        assertEquals(before, db.dao().forWallet(walletId))
        assertEquals(1, db.debtDao().observeAll().first().size)
        assertEquals(1, db.debtPaymentDao().observeAll().first().size)
    }
    @Test fun deletingOverpaymentOnlyRemovesCounterpartAndLeavesOriginalDebt() = runBlocking {
        val debtId = purchase(100_000)
        FinanceDebtPaymentOperations.applyPayment(db, debtId, 120_000)
        val payment = db.debtPaymentDao().forDebt(debtId).single()
        FinanceAccountEventOperations.delete(db, accountId, "YER", setOf("payment:${payment.id}"))
        assertEquals(listOf(debtId), db.debtDao().observeAll().first().map { it.id })
        assertTrue(db.debtPaymentDao().forDebt(debtId).isEmpty())
        assertTrue(db.dao().forWallet(walletId).isEmpty())
        assertEquals(java.math.BigInteger.valueOf(1_000_000), balance())
    }

    @Test fun failureDuringDeletionRollsBackEarlierPaymentDelete() = runBlocking {
        val debtId = purchase(100_000)
        FinanceDebtPaymentOperations.applyPayment(db, debtId, 20_000)
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_event_delete BEFORE DELETE ON transactions BEGIN SELECT RAISE(ABORT, 'test rollback'); END")
        assertTrue(runCatching { FinanceAccountEventOperations.delete(db, accountId, "YER", setOf("debt:$debtId")) }.isFailure)
        assertEquals(1, db.debtPaymentDao().forDebt(debtId).size)
        assertEquals(1, db.dao().forWallet(walletId).size)
        assertEquals(1, db.debtDao().observeAll().first().size)
    }

    @Test fun reverseSavingsLinkPreventsOrdinaryTransactionDeletion() = runBlocking {
        val txId = db.dao().insert(FinanceTransaction(amountMinor = 1_000, kind = "EXPENSE", note = "ordinary", walletId = walletId, accountId = accountId))
        val goalId = db.savingsGoalDao().insert(FinanceSavingsGoal(name = "هدف", targetMinor = 10_000, currencyCode = "YER", walletId = walletId))
        db.savingsEntryDao().insert(FinanceSavingsEntry(goalId = goalId, transactionId = txId, entryType = "CONTRIBUTION", amountMinor = 1_000))
        assertTrue(runCatching { FinanceAccountEventOperations.delete(db, accountId, "YER", setOf("transaction:$txId")) }.isFailure)
        assertTrue(db.dao().findById(txId) != null)
        assertEquals(1, db.savingsEntryDao().forGoal(goalId).size)
    }

    @Test fun changedPlanCannotDeleteNewPaymentWithoutAnotherReview() = runBlocking {
        val debtId = purchase(100_000)
        val keys = setOf("debt:$debtId")
        val reviewed = FinanceAccountEventOperations.plan(db, accountId, "YER", keys)
        FinanceDebtPaymentOperations.applyPayment(db, debtId, 20_000)
        assertTrue(runCatching { FinanceAccountEventOperations.delete(db, accountId, "YER", keys, reviewed) }.isFailure)
        assertEquals(1, db.debtPaymentDao().forDebt(debtId).size)
        assertEquals(1, db.dao().forWallet(walletId).size)
        assertTrue(db.debtDao().findById(debtId) != null)
    }

    @Test fun counterpartCannotBeDeletedSeparatelyWhileOriginalExists() = runBlocking {
        val debtId = purchase(100_000)
        FinanceDebtPaymentOperations.applyPayment(db, debtId, 120_000)
        val counterpart = db.debtDao().observeAll().first().single { it.id != debtId }
        assertTrue(runCatching { FinanceAccountEventOperations.delete(db, accountId, "YER", setOf("debt:${counterpart.id}")) }.isFailure)
        assertEquals(2, db.debtDao().observeAll().first().size)
        assertEquals(1, db.debtPaymentDao().forDebt(debtId).size)
        assertEquals(2, db.dao().forWallet(walletId).size)
    }

}
