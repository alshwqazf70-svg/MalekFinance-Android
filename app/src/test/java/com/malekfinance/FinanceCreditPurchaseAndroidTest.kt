package com.malekfinance

import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.math.BigInteger
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class FinanceCreditPurchaseAndroidTest {
    private lateinit var db: FinanceDb
    private var wallet=0L
    private var account=0L
    @Before fun setup(): Unit = runBlocking {
        db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),FinanceDb::class.java).allowMainThreadQueries().build()
        wallet=db.walletDao().insert(FinanceWallet(name="محفظة اختبار",currencyCode="YER"))
        account=db.accountDao().insert(FinanceAccount(name="البائع التجريبي",normalizedName="البائع التجريبي",currencyCode="YER",accountType="PERSON"))
        Unit
    }
    @After fun close() { if(::db.isInitialized) db.close() }
    private suspend fun expense(): FinanceTransaction {
        val row=FinanceTransaction(amountMinor=150000,kind="EXPENSE",note="مشتريات غير مسددة",category="طعام",walletId=wallet,currencyCode="YER",accountId=account,createdAt=1000)
        return row.copy(id=db.dao().insert(row))
    }
    private suspend fun balance(): BigInteger = FinanceLedger.calculateBalance(db.walletDao().findById(wallet)!!,db.dao().forWallet(wallet),emptyList())
    private suspend fun debts()=db.debtDao().observeAll().first()

    @Test fun correctionRestoresWalletAndCreatesExactlyOneUnpaidPurchase() { runBlocking {
        val original=expense()
        assertEquals(BigInteger.valueOf(-150000),balance())
        val id=FinanceCreditPurchaseOperations.convertExpense(db,original)
        val debt=db.debtDao().findById(id)!!
        assertEquals(BigInteger.ZERO,balance())
        assertNull(db.dao().findById(original.id))
        assertEquals(1,debts().size)
        assertEquals(account,debt.accountId); assertEquals(wallet,debt.walletId)
        assertEquals(150000L,debt.principalMinor); assertEquals(1000L,debt.createdAt)
        assertFalse(debt.cashMovementRecorded); assertEquals("OWED_BY_ME",debt.debtType)
        assertTrue(debt.description.contains(original.note)); assertTrue(debt.description.contains(original.category))
        assertTrue(debt.description.contains("#${original.id}"))
        assertEquals(BigInteger.valueOf(150000),FinanceAccountStatement.position(debts(),emptyList(),"YER",account).owedByMe)
        val events=FinanceAccountStatement.events(db.accountDao().findById(account)!!,db.dao().forWallet(wallet),debts(),emptyList())
        assertEquals(1,events.size); assertTrue(events.single().purchase); assertFalse(events.single().cashMovement)
        assertEquals(BigInteger.ZERO,FinanceExportData.snapshot(db.walletDao().findById(wallet)!!,db.dao().forWallet(wallet),FinanceTransactionSort.NEWEST).expense)
    } }
    @Test fun retryCannotDuplicateTheDebt() { runBlocking {
        val original=expense()
        FinanceCreditPurchaseOperations.convertExpense(db,original)
        assertTrue(runCatching { FinanceCreditPurchaseOperations.convertExpense(db,original) }.isFailure)
        assertEquals(1,debts().size); assertEquals(BigInteger.ZERO,balance())
    } }
    @Test fun changedSnapshotRejectsWithoutMutatingAnything() { runBlocking {
        val original=expense(); val changed=original.copy(note="عُدل السجل")
        db.dao().update(changed)
        assertTrue(runCatching { FinanceCreditPurchaseOperations.convertExpense(db,original) }.isFailure)
        assertEquals(changed,db.dao().findById(original.id)); assertTrue(debts().isEmpty())
    } }
    @Test fun reverseLinkedLegacyPaymentIsNotConverted() { runBlocking {
        val original=expense()
        val debt=db.debtDao().insert(FinanceDebt(personName="اختبار",description="دين سابق",debtType="OWED_BY_ME",principalMinor=300000,currencyCode="YER",walletId=wallet,accountId=account,cashMovementRecorded=false,createdAt=500))
        db.debtPaymentDao().insert(FinanceDebtPayment(debtId=debt,transactionId=original.id,amountMinor=150000,createdAt=1000))
        assertTrue(runCatching { FinanceCreditPurchaseOperations.convertExpense(db,original) }.isFailure)
        assertEquals(original,db.dao().findById(original.id)); assertEquals(1,debts().size)
    } }
    @Test fun failureAfterDebtInsertionRollsBackWholeCorrection() { runBlocking {
        val original=expense()
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_correction BEFORE DELETE ON transactions BEGIN SELECT RAISE(ABORT, 'test failure'); END")
        assertTrue(runCatching { FinanceCreditPurchaseOperations.convertExpense(db,original) }.isFailure)
        assertEquals(original,db.dao().findById(original.id)); assertTrue(debts().isEmpty())
        assertEquals(BigInteger.valueOf(-150000),balance())
    } }
    @Test fun newPurchaseUsesExactSelectedAccountNotSameNameBusiness() { runBlocking {
        val other=db.accountDao().insert(FinanceAccount(name="البائع التجريبي",normalizedName="البائع التجريبي",currencyCode="YER",accountType="BUSINESS"))
        val id=FinanceCreditPurchaseOperations.create(db,account,wallet,150000,"مشتريات","عام",1000)
        assertEquals(account,db.debtDao().findById(id)!!.accountId)
        assertEquals(BigInteger.ZERO,balance()); assertTrue(db.dao().forWallet(wallet).isEmpty())
        assertEquals(BigInteger.ZERO,FinanceAccountStatement.position(debts(),emptyList(),"YER",other).net)
    } }
    @Test fun mismatchedCurrencyFailsWithoutWrites() { runBlocking {
        val foreign=db.accountDao().insert(FinanceAccount(name="اختبار",normalizedName="اختبار",currencyCode="USD"))
        assertTrue(runCatching { FinanceCreditPurchaseOperations.create(db,foreign,wallet,150000,"مشتريات","عام",1000) }.isFailure)
        assertTrue(debts().isEmpty()); assertEquals(BigInteger.ZERO,balance())
    } }

    @Test fun inconsistentLegacyCurrencyCannotBeReclassified() { runBlocking {
        val original=expense(); val changed=original.copy(currencyCode="USD")
        db.dao().update(changed)
        assertTrue(runCatching { FinanceCreditPurchaseOperations.convertExpense(db,changed) }.isFailure)
        assertEquals(changed,db.dao().findById(original.id)); assertTrue(debts().isEmpty())
    } }
    @Test fun correctedPurchaseSupportsPartialThenFullRepaymentWithoutDoubleCounting() { runBlocking {
        db.walletDao().update(db.walletDao().findById(wallet)!!.copy(openingBalanceMinor=200000))
        val original=expense()
        val id=FinanceCreditPurchaseOperations.convertExpense(db,original)
        assertEquals(BigInteger.valueOf(200000),balance())
        FinanceDebtPaymentOperations.applyPayment(db,id,50000)
        assertEquals(BigInteger.valueOf(150000),balance())
        assertEquals(BigInteger.valueOf(100000),FinanceAccountStatement.position(debts(),db.debtPaymentDao().forDebt(id),"YER",account).owedByMe)
        FinanceDebtPaymentOperations.applyPayment(db,id,100000)
        assertEquals(BigInteger.valueOf(50000),balance())
        assertEquals(BigInteger.ZERO,FinanceAccountStatement.position(debts(),db.debtPaymentDao().forDebt(id),"YER",account).owedByMe)
        assertEquals(2,db.dao().forWallet(wallet).size)
        assertTrue(runCatching { FinanceDebtPaymentOperations.applyPayment(db,id,1) }.isFailure)
        assertEquals(2,db.dao().forWallet(wallet).size)
    } }
}
