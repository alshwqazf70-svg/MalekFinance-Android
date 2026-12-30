package com.malekfinance

import java.math.BigInteger

/** Read-only UI projection. Never changes ledger rules or persisted records. */
data class FinanceAccountEvent(
    val key: String, val timestamp: Long, val description: String, val amountMinor: Long,
    val credit: Boolean, val purchase: Boolean, val payment: Boolean, val debtId: Long? = null,
    val cashMovement: Boolean = false
)
data class FinanceAccountPosition(val owedToMe: BigInteger, val owedByMe: BigInteger) {
    val net: BigInteger get() = owedToMe - owedByMe
}
object FinanceAccountStatement {
    private data class LegacyDebtMovementKey(
        val accountId: Long,
        val currencyCode: String,
        val amountMinor: Long,
        val createdAt: Long,
        val kind: String
    )

    /**
     * Older databases may have both a debt row and its wallet movement, but the
     * movement may not carry debtId. Match those origin rows once so they are not
     * counted twice; unmatched explicit loan movements remain visible as legacy debts.
     */
    private fun orphanedLegacyDebtTransactions(
        transactions: List<FinanceTransaction>,
        debts: List<FinanceDebt>,
        currency: String,
        accountId: Long? = null,
        asOf: Long = Long.MAX_VALUE
    ): List<FinanceTransaction> {
        val expected = mutableMapOf<LegacyDebtMovementKey, Int>()
        debts.asSequence()
            .filter {
                it.currencyCode == currency &&
                    (accountId == null || it.accountId == accountId) &&
                    it.cashMovementRecorded &&
                    it.createdAt <= asOf
            }
            .forEach { debt ->
                val kind = if (debt.debtType == "OWED_BY_ME") "DEBT_RECEIVED" else "DEBT_ISSUED"
                val key = LegacyDebtMovementKey(debt.accountId, debt.currencyCode, debt.principalMinor, debt.createdAt, kind)
                expected[key] = (expected[key] ?: 0) + 1
            }

        return transactions.filter { transaction ->
            if (
                transaction.currencyCode != currency ||
                (accountId != null && transaction.accountId != accountId) ||
                transaction.accountId == null ||
                transaction.debtId != null ||
                transaction.createdAt > asOf ||
                transaction.kind !in setOf("DEBT_RECEIVED", "DEBT_ISSUED")
            ) return@filter false

            val key = LegacyDebtMovementKey(
                transaction.accountId, transaction.currencyCode, transaction.amountMinor,
                transaction.createdAt, transaction.kind
            )
            val matched = expected[key] ?: 0
            if (matched > 0) {
                expected[key] = matched - 1
                false
            } else {
                true
            }
        }
    }

    fun position(
        debts: List<FinanceDebt>,
        payments: List<FinanceDebtPayment>,
        currency: String,
        accountId: Long? = null,
        asOf: Long = Long.MAX_VALUE,
        transactions: List<FinanceTransaction> = emptyList()
    ): FinanceAccountPosition {
        val matching = debts.filter {
            it.currencyCode == currency && (accountId == null || it.accountId == accountId) && it.createdAt <= asOf
        }
        val paymentsByDebt = payments.filter { it.createdAt <= asOf }.groupBy { it.debtId }
        var mine = BigInteger.ZERO
        var theirs = BigInteger.ZERO
        matching.forEach { debt ->
            val remaining = FinanceDebtPolicy.outstanding(debt.principalMinor, paymentsByDebt[debt.id].orEmpty())
            when (debt.debtType) {
                "OWED_TO_ME" -> mine += remaining
                "OWED_BY_ME" -> theirs += remaining
            }
        }
        // Older/imported loan movements can exist without a debts-table row.
        // Count only explicit loan kinds; never infer debt from an ordinary expense or income.
        orphanedLegacyDebtTransactions(transactions, debts, currency, accountId, asOf)
            .forEach { transaction ->
                when (transaction.kind) {
                    "DEBT_RECEIVED" -> theirs += BigInteger.valueOf(transaction.amountMinor.coerceAtLeast(0L))
                    "DEBT_ISSUED" -> mine += BigInteger.valueOf(transaction.amountMinor.coerceAtLeast(0L))
                }
            }
        return FinanceAccountPosition(mine, theirs)
    }
    fun events(account: FinanceAccount, transactions: List<FinanceTransaction>, debts: List<FinanceDebt>, payments: List<FinanceDebtPayment>): List<FinanceAccountEvent> {
        val ownDebts = debts.filter { it.accountId == account.id && it.currencyCode == account.currencyCode }.associateBy { it.id }
        val ownPayments = payments.filter { it.debtId in ownDebts }
        val paymentTransactionIds = ownPayments.map { it.transactionId }.toSet()
        val events = mutableListOf<FinanceAccountEvent>()
        // Excess amounts are stored as opposite-direction debt rows for correct balances,
        // but their value is already included in the single full-amount payment row below.
        // Hide only these technical counterpart rows from the visible account timeline.
        val excessDebtPattern = Regex("^مبلغ زائد بعد تسوية الدين #(\\d+)$")
        // A description alone is not proof of a technical counterpart. Keep
        // orphaned, inconsistent or ambiguous records visible rather than
        // hiding a real balance or inventing a larger payment.
        val validExcess = ownDebts.values.mapNotNull { excessDebt ->
            val originalId = excessDebtPattern.matchEntire(excessDebt.description)?.groupValues?.getOrNull(1)?.toLongOrNull()
                ?: return@mapNotNull null
            val original = ownDebts[originalId] ?: return@mapNotNull null
            if (original.id == excessDebt.id || original.debtType !in setOf("OWED_BY_ME", "OWED_TO_ME") ||
                excessDebt.debtType != FinanceDebtPolicy.oppositeDirection(original.debtType) ||
                !excessDebt.cashMovementRecorded || excessDebt.walletId != original.walletId || excessDebt.principalMinor <= 0L
            ) return@mapNotNull null
            val payment = ownPayments.singleOrNull { it.debtId == originalId && it.createdAt == excessDebt.createdAt }
                ?: return@mapNotNull null
            if (payment.amountMinor <= 0L || payment.amountMinor > Long.MAX_VALUE - excessDebt.principalMinor) return@mapNotNull null
            originalId to excessDebt
        }.groupBy { (originalId, excessDebt) -> originalId to excessDebt.createdAt }
            .values.mapNotNull { it.singleOrNull() }
        val excessDebtsByOriginalId = validExcess.groupBy({ it.first }, { it.second })
        val hiddenExcessDebtIds = excessDebtsByOriginalId.values.flatten().map { it.id }.toSet()
        ownDebts.values.filterNot { it.id in hiddenExcessDebtIds }.forEach { debt ->
            events += FinanceAccountEvent("debt:${debt.id}",debt.createdAt,debt.description.ifBlank { if(debt.debtType=="OWED_BY_ME") "دين مستحق للحساب" else "دين مستحق لي" },debt.principalMinor,debt.debtType=="OWED_TO_ME",!debt.cashMovementRecorded && debt.debtType=="OWED_BY_ME" && debt.description.startsWith("شراء آجل:"),false,debt.id)
        }
        ownPayments.forEach { payment ->
            val debt = ownDebts.getValue(payment.debtId)
            val excess = excessDebtsByOriginalId[payment.debtId].orEmpty()
                .filter { it.createdAt == payment.createdAt && it.debtType != debt.debtType }
                .fold(BigInteger.ZERO) { total, extra -> total.add(BigInteger.valueOf(extra.principalMinor)) }
            val visibleAmount = BigInteger.valueOf(payment.amountMinor).add(excess).toLong()
            events += FinanceAccountEvent("payment:${payment.id}",payment.createdAt,if(debt.debtType=="OWED_BY_ME") "سداد دين" else "تحصيل دين",visibleAmount,debt.debtType=="OWED_BY_ME",false,true,debt.id)
        }
        val legacyDebtTransactions = orphanedLegacyDebtTransactions(
            transactions, ownDebts.values.toList(), account.currencyCode, account.id
        ).map { it.id }.toSet()
        transactions.filter {
            it.accountId == account.id && it.currencyCode == account.currencyCode &&
                it.id !in paymentTransactionIds && (it.debtId == null) &&
                (it.kind !in setOf("DEBT_RECEIVED", "DEBT_ISSUED") || it.id in legacyDebtTransactions)
        }.forEach { tx ->
                val isLegacyDebt = tx.kind == "DEBT_RECEIVED" || tx.kind == "DEBT_ISSUED"
                events += FinanceAccountEvent(
                    "transaction:${tx.id}", tx.createdAt, tx.note.ifBlank { tx.category }, tx.amountMinor,
                    tx.kind in setOf("INCOME","SAVINGS_WITHDRAWAL","DEBT_ISSUED"),
                    false, false, debtId = null, cashMovement = !isLegacyDebt
                )
            }
        return events.sortedWith(compareByDescending<FinanceAccountEvent> { it.timestamp }.thenBy { it.key })
    }
}


/** Complete, account-scoped statement suitable for sending to the customer or supplier. */
object FinanceAccountShareReport {
    fun build(
        account: FinanceAccount,
        events: List<FinanceAccountEvent>,
        generatedAt: Long = System.currentTimeMillis(),
        balanceContext: List<FinanceAccountEvent> = events
    ): String {
        val ordered = events.sortedWith(compareBy<FinanceAccountEvent> { it.timestamp }.thenBy { it.key })
        val balancesAfterEvent = mutableMapOf<String, java.math.BigInteger>()
        var runningBalance = java.math.BigInteger.ZERO
        balanceContext.sortedWith(compareBy<FinanceAccountEvent> { it.timestamp }.thenBy { it.key }).forEach { event ->
            if (!event.cashMovement) {
                val amount = java.math.BigInteger.valueOf(event.amountMinor)
                runningBalance = if (event.credit) runningBalance + amount else runningBalance - amount
            }
            balancesAfterEvent[event.key] = runningBalance
        }
        val currentBalance = runningBalance
        var totalOwedToMe = java.math.BigInteger.ZERO
        var totalOwedByMe = java.math.BigInteger.ZERO
        var cashIncome = java.math.BigInteger.ZERO
        var cashExpense = java.math.BigInteger.ZERO
        val body = ordered.mapIndexed { index, event ->
            val amount = java.math.BigInteger.valueOf(event.amountMinor)
            val balanceAfterEvent = balancesAfterEvent[event.key] ?: java.math.BigInteger.ZERO
            val direction = when {
                event.cashMovement && event.credit -> "دخل نقدي مسجل"
                event.cashMovement -> "مصروف نقدي مسجل"
                event.payment && event.credit -> "سداد مني"
                event.payment -> "سداد مستلم"
                event.purchase -> "شراء آجل / مبلغ مستحق"
                event.credit -> "مبلغ مستحق لي"
                else -> "مبلغ مستحق عليّ"
            }
            if (event.cashMovement && event.credit) cashIncome += amount
            if (event.cashMovement && !event.credit) cashExpense += amount
            if (!event.cashMovement && event.credit && !event.payment) totalOwedToMe += amount
            if (!event.cashMovement && !event.credit && !event.payment) totalOwedByMe += amount
            val formattedTimestamp = FinancePersonStatements.dateTime(event.timestamp)
            val dayName = formattedTimestamp.substringBefore("|").trim()
            val dateAndTime = formattedTimestamp.substringAfter("|", formattedTimestamp).trim()
            val date = dateAndTime.substringBefore(" ")
            val time = dateAndTime.substringAfter(" ", "")
            buildString {
                appendLine("العملية رقم: ${index + 1}")
                appendLine("اليوم: $dayName")
                appendLine("التاريخ: $date")
                appendLine("الوقت: $time")
                appendLine("نوع العملية: $direction")
                appendLine("الوصف والتفاصيل: ${event.description}")
                appendLine("المبلغ: ${java.math.BigDecimal(amount, 2).toPlainString()} ${account.currencyCode}")
                append("رصيد المستحقات بعد الحركة: ${java.math.BigDecimal(balanceAfterEvent, 2).toPlainString()} ${account.currencyCode}")
            }
        }
        return buildString {
            val generatedTimestamp = FinancePersonStatements.dateTime(generatedAt)
            appendLine("كشف حساب تفصيلي — MK Finance")
            appendLine("════════════════════════════════")
            appendLine("بيانات الحساب")
            appendLine("اسم الحساب: ${account.name}")
            appendLine("التصنيف: ${FinanceExportData.accountType(account)}")
            appendLine("العملة: ${account.currencyCode}")
            appendLine("تاريخ إعداد الكشف: ${generatedTimestamp.substringAfter("|", generatedTimestamp).trim().substringBefore(" ")}")
            appendLine("وقت إعداد الكشف: ${generatedTimestamp.substringAfterLast(" ")}")
            appendLine("اليوم: ${generatedTimestamp.substringBefore("|").trim()}")
            appendLine("عدد العمليات: ${ordered.size}")
            appendLine("════════════════════════════════")
            appendLine("تفاصيل العمليات — كل عملية في قسم مستقل")
            appendLine("────────────────────────────────")
            if (body.isEmpty()) appendLine("لا توجد عمليات مسجلة.")
            else body.forEachIndexed { index, item ->
                appendLine(item)
                if (index != body.lastIndex) {
                    appendLine()
                    appendLine("════════════════════════════════")
                    appendLine()
                }
            }
            appendLine()
            appendLine("════════════════════════════════")
            appendLine("الملخص النهائي")
            appendLine("إجمالي الحركات التي أضافت مستحقاً لي: ${java.math.BigDecimal(totalOwedToMe, 2).toPlainString()} ${account.currencyCode}")
            appendLine("إجمالي الحركات التي أضافت مستحقاً عليّ: ${java.math.BigDecimal(totalOwedByMe, 2).toPlainString()} ${account.currencyCode}")
            appendLine("إجمالي الدخل النقدي المسجل: ${java.math.BigDecimal(cashIncome, 2).toPlainString()} ${account.currencyCode}")
            appendLine("إجمالي المصروف النقدي المسجل: ${java.math.BigDecimal(cashExpense, 2).toPlainString()} ${account.currencyCode}")
            appendLine("صافي المستحقات الحالي بعد السداد: ${java.math.BigDecimal(currentBalance, 2).toPlainString()} ${account.currencyCode}")
            appendLine("هذا كشف بالسجلات المدخلة في التطبيق للمراجعة بين الطرفين، وليس إثباتاً مصرفياً.")
        }
    }
}
