package com.malekfinance

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first

/** Explicit credit purchases only: never infer debt from an account link, name or negative wallet. */
object FinanceCreditPurchaseOperations {
    fun canConvert(row: FinanceTransaction): Boolean = FinanceTransactionOperations.isOrdinary(row) &&
        row.kind == "EXPENSE" && row.amountMinor > 0 && row.accountId != null

    suspend fun create(db: FinanceDb, accountId: Long, walletId: Long, amountMinor: Long,
                       description: String, category: String, createdAt: Long): Long = db.withTransaction {
        val account = db.accountDao().findById(accountId) ?: error("Account not found")
        val wallet = db.walletDao().findById(walletId) ?: error("Wallet not found")
        require(account.currencyCode == wallet.currencyCode) { "Account currency mismatch" }
        require(amountMinor > 0 && description.isNotBlank())
        require(createdAt in 0..System.currentTimeMillis()) { "Invalid purchase timestamp" }
        // Persist to the exact selected identity, including PERSON accounts; no name/type guessing.
        db.debtDao().insert(FinanceDebt(personName=account.name,
            description="شراء آجل: ${description.trim()}\nالتصنيف: ${category.trim()}",
            debtType="OWED_BY_ME",principalMinor=amountMinor,currencyCode=wallet.currencyCode,
            walletId=wallet.id,accountId=account.id,cashMovementRecorded=false,createdAt=createdAt))
    }

    /** User-confirmed reclassification, atomic and stale-snapshot guarded. No new money is added:
     * removing the erroneous cash expense merely undoes its wallet deduction.
     * Original amount/date/note/category/account/wallet are retained in the corrected debt.
     */
    suspend fun convertExpense(db: FinanceDb, expected: FinanceTransaction): Long = db.withTransaction {
        val current=db.dao().findById(expected.id) ?: error("Transaction no longer exists")
        require(current==expected && canConvert(current)) { "Linked, changed or ineligible transaction" }
        require(db.walletDao().findById(current.walletId)?.currencyCode==current.currencyCode &&
            db.accountDao().findById(current.accountId!!)?.currencyCode==current.currencyCode) { "Original currency mismatch" }
        // Also protect imported legacy rows whose reverse links were not populated.
        require(db.debtPaymentDao().observeAll().first().none { it.transactionId==current.id })
        require(db.savingsEntryDao().observeAll().first().none { it.transactionId==current.id })
        require(db.billPaymentDao().observeAll().first().none { it.transactionId==current.id })
        require(db.recurringIncomeEntryDao().observeAll().first().none { it.transactionId==current.id })
        require(db.recurringExpenseEntryDao().observeAll().first().none { it.transactionId==current.id })
        val debtId=create(db,current.accountId!!,current.walletId,current.amountMinor,
            current.note.ifBlank { current.category },current.category,current.createdAt)
        val debt=db.debtDao().findById(debtId) ?: error("Debt insert failed")
        db.debtDao().update(debt.copy(description=debt.description+"\nتصحيح تصنيف العملية النقدية #${current.id}؛ لم تكن مسددة."))
        db.dao().delete(current)
        debtId
    }
}
