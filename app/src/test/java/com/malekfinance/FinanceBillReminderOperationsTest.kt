package com.malekfinance

import androidx.room.Room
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
class FinanceBillReminderOperationsTest {
    private lateinit var db: FinanceDb
    private var wallet = 0L
    private val changes = mutableListOf<FinanceBill?>()

    @Before fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FinanceDb::class.java).allowMainThreadQueries().build()
        wallet = db.walletDao().insert(FinanceWallet(name = "نقد", currencyCode = "YER", openingBalanceMinor = 1_000_000))
        FinanceBillOperations.setReminderUpdater { database, id -> changes.add(database.billDao().findById(id)) }
    }
    @After fun close() {
        FinanceBillOperations.setReminderUpdater { _, _ -> }
        if (::db.isInitialized) db.close()
    }

    @Test fun createUpdateToggleAndPayReconcileCommittedBillState() = runBlocking {
        val due = System.currentTimeMillis() - 1_000
        val id = FinanceBillOperations.create(db, FinanceBill(title = "كهرباء", categoryName = "عام", amountMinor = 100,
            currencyCode = "YER", walletId = wallet, frequency = "MONTHLY", anchorDay = 1, anchorMonth = 0, nextDueAt = due))
        assertEquals(id, changes.last()!!.id)
        val original = db.billDao().findById(id)!!
        FinanceBillOperations.update(db, original, original.copy(title = "كهرباء المنزل"))
        assertEquals("كهرباء المنزل", changes.last()!!.title)
        assertFalse(FinanceBillOperations.toggle(db, id)); assertFalse(changes.last()!!.isActive)
        assertTrue(FinanceBillOperations.toggle(db, id)); assertTrue(changes.last()!!.isActive)
        FinanceBillOperations.pay(db, id)
        assertTrue(changes.last()!!.nextDueAt > due)
        assertEquals(5, changes.size)
    }

    @Test fun failedEditAndFailedPaymentNeverNotifyOrWrite() = runBlocking {
        val id = FinanceBillOperations.create(db, FinanceBill(title = "فاتورة", categoryName = "عام", amountMinor = 100,
            currencyCode = "YER", walletId = wallet, frequency = "MONTHLY", anchorDay = 1, anchorMonth = 0,
            nextDueAt = System.currentTimeMillis() + 86_400_000))
        val original = db.billDao().findById(id)!!
        assertTrue(runCatching { FinanceBillOperations.update(db, original.copy(title = "stale"), original) }.isFailure)
        assertTrue(runCatching { FinanceBillOperations.pay(db, id) }.isFailure)
        assertEquals(1, changes.size)
        assertEquals(original, db.billDao().findById(id))
        assertTrue(db.dao().forWallet(wallet).isEmpty())
    }
}
