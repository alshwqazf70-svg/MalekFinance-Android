package com.malekfinance

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first

/** Atomic debt creation shared by manual and voice-assisted flows. */
object FinanceDebtOperations {
    /** Move a legacy or misclassified debt and every linked payment/origin row together. */
    suspend fun reassignAccount(db: FinanceDb, debtId: Long, newAccountId: Long) = db.withTransaction {
        val debt = db.debtDao().findById(debtId) ?: error("Debt not found")
        val account = db.accountDao().findById(newAccountId) ?: error("Account not found")
        require(account.currencyCode == debt.currencyCode) { "Debt and account currencies do not match" }
        if (debt.accountId == account.id) return@withTransaction
        db.debtDao().update(debt.copy(accountId = account.id, personName = account.name))
        db.dao().updateDebtAccountLinks(debtId, account.id, account.name)
    }

    suspend fun create(
        db: FinanceDb,
        personName: String,
        description: String,
        debtType: String,
        principalMinor: Long,
        walletId: Long,
        recordCashMovement: Boolean = true,
        createdAt: Long = System.currentTimeMillis(),
        accountType: String? = null
    ): Long = db.withTransaction {
        val cleanName = FinancePersonStatements.normalizePerson(personName)
        require(createdAt in 0..System.currentTimeMillis()) { "Debt date cannot be in the future" }
        require(cleanName.length <= 120)
        require(cleanName.isNotBlank()) { "Person name is required" }
        require(debtType == "OWED_BY_ME" || debtType == "OWED_TO_ME") { "Invalid debt direction" }
        require(principalMinor > 0L) { "Debt amount must be positive" }
        val wallet = db.walletDao().findById(walletId) ?: error("Wallet not found")

        if (recordCashMovement && debtType == "OWED_TO_ME") {
            val transactions = db.dao().forWallet(wallet.id)
            val transfers = db.transferDao().forWallet(wallet.id)
            if (!FinanceLedger.hasSufficientFunds(wallet, principalMinor, transactions, transfers)) {
                throw InsufficientWalletFundsException()
            }
        }

        val resolvedAccountType = accountType ?: if (description.trim().startsWith("شراء آجل:")) "BUSINESS" else "PERSON"
        require(resolvedAccountType in setOf("PERSON", "BUSINESS", "ENTITY")) { "Invalid debt account type" }
        val accountId = FinanceAccountOperations.getOrCreate(db, cleanName, wallet.currencyCode, resolvedAccountType)
        val debtId = db.debtDao().insert(
            FinanceDebt(
                personName = cleanName,
                description = description.trim(),
                debtType = debtType,
                principalMinor = principalMinor,
                currencyCode = wallet.currencyCode,
                walletId = wallet.id,
                accountId = accountId,
                cashMovementRecorded = recordCashMovement,
                createdAt = createdAt
            )
        )
        if (recordCashMovement) {
            db.dao().insert(
                FinanceTransaction(
                    amountMinor = principalMinor,
                    kind = if (debtType == "OWED_BY_ME") "DEBT_RECEIVED" else "DEBT_ISSUED",
                    note = (if (debtType == "OWED_BY_ME") "استلام قرض من: " else "إقراض سلفة إلى: ") + cleanName,
                    category = if (debtType == "OWED_BY_ME") "قرض مستلم" else "سلفة ممنوحة",
                    walletId = wallet.id,
                    currencyCode = wallet.currencyCode,
                    accountId = accountId,
                    debtId = debtId,
                    createdAt = createdAt
                )
            )
        }
        debtId
    }
}


/** Applies a partial or final debt payment and its wallet movement atomically. */
object FinanceDebtPaymentOperations {
    suspend fun applyPayment(db: FinanceDb, debtId: Long, amountMinor: Long): Long = db.withTransaction {
        require(amountMinor > 0L) { "Debt payment must be positive" }
        val debt = db.debtDao().findById(debtId) ?: error("Debt not found")
        require(debt.debtType == "OWED_BY_ME" || debt.debtType == "OWED_TO_ME") {
            "Invalid debt direction"
        }
        val payments = db.debtPaymentDao().forDebt(debt.id)
        val split = FinanceDebtPolicy.splitPayment(debt.principalMinor, payments, amountMinor)
        check(split.settledMinor > 0L) { "Debt has no outstanding balance" }
        val wallet = db.walletDao().findById(debt.walletId) ?: error("Wallet not found")
        check(wallet.currencyCode == debt.currencyCode) { "Debt wallet currency mismatch" }

        if (debt.debtType == "OWED_BY_ME") {
            val transactions = db.dao().forWallet(wallet.id)
            val transfers = db.transferDao().forWallet(wallet.id)
            if (!FinanceLedger.hasSufficientFunds(wallet, amountMinor, transactions, transfers)) {
                throw InsufficientWalletFundsException()
            }
        }

        val now = System.currentTimeMillis()
        require(now >= debt.createdAt) { "Payment precedes debt" }
        val transactionId = db.dao().insert(
            FinanceTransaction(
                amountMinor = split.settledMinor,
                kind = if (debt.debtType == "OWED_BY_ME") "EXPENSE" else "INCOME",
                note = (if (debt.debtType == "OWED_BY_ME") "سداد دين: " else "تحصيل دين: ") + debt.personName,
                category = if (debt.debtType == "OWED_BY_ME") "سداد دين" else "تحصيل دين",
                walletId = wallet.id,
                currencyCode = wallet.currencyCode,
                accountId = debt.accountId,
                debtId = debt.id,
                createdAt = now
            )
        )
        db.debtPaymentDao().insert(
            FinanceDebtPayment(
                debtId = debt.id,
                transactionId = transactionId,
                amountMinor = split.settledMinor,
                createdAt = now
            )
        )
        if (split.excessMinor > 0L) {
            val oppositeType = FinanceDebtPolicy.oppositeDirection(debt.debtType)
            val advanceDebtId = db.debtDao().insert(
                FinanceDebt(
                    personName = debt.personName,
                    description = "مبلغ زائد بعد تسوية الدين #${debt.id}",
                    debtType = oppositeType,
                    principalMinor = split.excessMinor,
                    currencyCode = debt.currencyCode,
                    walletId = wallet.id,
                    accountId = debt.accountId,
                    cashMovementRecorded = true,
                    createdAt = now
                )
            )
            db.dao().insert(
                FinanceTransaction(
                    amountMinor = split.excessMinor,
                    kind = if (oppositeType == "OWED_BY_ME") "DEBT_RECEIVED" else "DEBT_ISSUED",
                    note = if (oppositeType == "OWED_BY_ME") "مبلغ زائد مستلم من: ${debt.personName}" else "سلفة إضافية مقدمة إلى: ${debt.personName}",
                    category = if (oppositeType == "OWED_BY_ME") "قرض مستلم" else "سلفة ممنوحة",
                    walletId = wallet.id,
                    currencyCode = wallet.currencyCode,
                    accountId = debt.accountId,
                    debtId = advanceDebtId,
                    createdAt = now
                )
            )
        }
        transactionId
    }
}


/** Explicit account repayment, allocated oldest debt first; every write rolls back together. */
object FinancePersonSettlementOperations {
    suspend fun pay(
        db: FinanceDb, personName: String, currencyCode: String, walletId: Long, amountMinor: Long, accountId: Long
    ) = db.withTransaction {
        val now = System.currentTimeMillis()
        val debts = db.debtDao().observeAll().first()
        val payments = db.debtPaymentDao().observeAll().first()
        val plan = FinancePersonStatements.settlementPlan(personName, currencyCode, debts, payments, amountMinor, now, accountId)
        check(plan.isNotEmpty()) { "Account has no outstanding debt" }
        val settledTotal = plan.fold(java.math.BigInteger.ZERO) { total, item ->
            total.add(java.math.BigInteger.valueOf(item.second))
        }
        val excess = java.math.BigInteger.valueOf(amountMinor).subtract(settledTotal).longValueExact()
        val wallet = db.walletDao().findById(walletId) ?: error("Wallet not found")
        require(wallet.currencyCode == currencyCode)
        if (!FinanceLedger.hasSufficientFunds(wallet, amountMinor, db.dao().forWallet(wallet.id), db.transferDao().forWallet(wallet.id))) {
            throw InsufficientWalletFundsException()
        }
        plan.forEach { (debtId, amount) ->
            val linkedAccountId = debts.firstOrNull { candidate -> candidate.id == debtId }?.accountId
                ?: error("Settlement plan references a missing debt")
            val transactionId = db.dao().insert(FinanceTransaction(
                amountMinor = amount, kind = "EXPENSE", note = "سداد حساب: " + FinancePersonStatements.normalizePerson(personName),
                category = "سداد دين", walletId = wallet.id, currencyCode = currencyCode, accountId = linkedAccountId, debtId = debtId, createdAt = now
            ))
            db.debtPaymentDao().insert(FinanceDebtPayment(
                debtId = debtId, transactionId = transactionId, amountMinor = amount, createdAt = now
            ))
        }
        if (excess > 0L) {
            val normalizedPerson = FinancePersonStatements.normalizePerson(personName)
            val advanceDebtId = db.debtDao().insert(
                FinanceDebt(
                    personName = normalizedPerson,
                    description = "مبلغ زائد بعد تسوية الحساب",
                    debtType = "OWED_TO_ME",
                    principalMinor = excess,
                    currencyCode = currencyCode,
                    walletId = wallet.id,
                    accountId = accountId,
                    cashMovementRecorded = true,
                    createdAt = now
                )
            )
            db.dao().insert(FinanceTransaction(
                amountMinor = excess,
                kind = "DEBT_ISSUED",
                note = "سلفة إضافية مقدمة إلى: $normalizedPerson",
                category = "سلفة ممنوحة",
                walletId = wallet.id,
                currencyCode = currencyCode,
                accountId = accountId,
                debtId = advanceDebtId,
                createdAt = now
            ))
        }
    }
}
