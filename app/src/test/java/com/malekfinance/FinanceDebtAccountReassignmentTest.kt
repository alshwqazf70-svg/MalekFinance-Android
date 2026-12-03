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
}
