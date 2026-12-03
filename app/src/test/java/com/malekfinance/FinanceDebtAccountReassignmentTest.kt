package com.malekfinance

import androidx.room.Room
import kotlinx.coroutines.runBlocking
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
            FinanceWallet(name = "النقد", currencyCode = "YER", openingBalanceMinor = 5_000)
        )
    }

    @After
    fun tearDown() {
        if (::db.isInitialized) db.close()
    }

    @Test
    fun reassignmentMovesDebtAndEveryLinkedPaymentTogether() = runBlocking {
        val personAccount = FinanceAccountOperations.getOrCreate(db, "البقالة القديمة", "YER", "PERSON")
        val businessAccount = FinanceAccountOperations.getOrCreate(db, "البقالة", "YER", "BUSINESS")
        val debtId = FinanceDebtOperations.create(
            db, "البقالة القديمة", "شراء قديم", "OWED_BY_ME", 1_000, walletId,
            recordCashMovement = true, accountType = "PERSON"
        )
        val paymentTransactionId = FinanceDebtPaymentOperations.applyPayment(db, debtId, 250)

        val linkedBefore = db.dao().forWallet(walletId).filter { it.debtId == debtId }
        assertEquals(2, linkedBefore.size)
        assertTrue(linkedBefore.all { it.accountId == personAccount })
        assertEquals(personAccount, db.debtDao().findById(debtId)?.accountId)
        assertEquals(personAccount, db.dao().findById(paymentTransactionId)?.accountId)

        FinanceDebtOperations.reassignAccount(db, debtId, businessAccount)

        val linkedAfter = db.dao().forWallet(walletId).filter { it.debtId == debtId }
        assertEquals(2, linkedAfter.size)
        assertTrue(linkedAfter.all { it.accountId == businessAccount })
        assertTrue(linkedAfter.any { it.note == "استلام قرض من: البقالة" })
        assertEquals(businessAccount, db.debtDao().findById(debtId)?.accountId)
        assertEquals("البقالة", db.debtDao().findById(debtId)?.personName)
        assertEquals(businessAccount, db.dao().findById(paymentTransactionId)?.accountId)
        assertEquals("سداد دين: البقالة", db.dao().findById(paymentTransactionId)?.note)
        assertEquals(1, db.debtPaymentDao().forDebt(debtId).size)
    }

    @Test
    fun currencyMismatchDoesNotMoveAnyPartOfTheDebt() = runBlocking {
        val personAccount = FinanceAccountOperations.getOrCreate(db, "عبده", "YER", "PERSON")
        val foreignAccount = FinanceAccountOperations.getOrCreate(db, "عبده", "USD", "BUSINESS")
        val debtId = FinanceDebtOperations.create(
            db, "عبده", "سلفة", "OWED_BY_ME", 1_000, walletId,
            recordCashMovement = false, accountType = "PERSON"
        )

        val result = runCatching { FinanceDebtOperations.reassignAccount(db, debtId, foreignAccount) }

        assertTrue(result.isFailure)
        assertEquals(personAccount, db.debtDao().findById(debtId)?.accountId)
        assertTrue(db.dao().forWallet(walletId).isEmpty())
    }
}
