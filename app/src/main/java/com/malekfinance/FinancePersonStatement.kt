package com.malekfinance

import java.math.BigDecimal
import java.math.BigInteger
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class FinanceStatementLine(
    val timestamp: Long,
    val reference: String,
    val description: String,
    val debit: BigInteger,
    val payment: BigInteger,
    val balance: BigInteger
)

data class FinancePersonStatement(
    val person: String,
    val currency: String,
    val lines: List<FinanceStatementLine>,
    val totalDebt: BigInteger,
    val totalPaid: BigInteger,
    val outstanding: BigInteger,
    val generatedAt: Long,
    val timeZoneId: String = TimeZone.getDefault().id,
    val startInclusive: Long? = null,
    val endExclusive: Long? = null,
    val openingBalance: BigInteger = BigInteger.ZERO,
    val periodDebt: BigInteger = totalDebt,
    val periodPaid: BigInteger = totalPaid,
    val closingBalance: BigInteger = outstanding,
    val debtType: String = "OWED_BY_ME"
) {
    fun asText(): String = buildString {
        appendLine("MK Finance — كشف حساب ديون ومشتريات آجلة")
        appendLine("الشخص: $person")
        appendLine(if (debtType == "OWED_BY_ME") "الاتجاه: مبالغ مستحقة عليّ لهذا الشخص" else "الاتجاه: مبالغ مستحقة لي على هذا الشخص")
        appendLine("العملة: $currency — لا يشمل أي عملة أخرى")
        appendLine("أُعدّ الكشف: ${FinancePersonStatements.dateTime(generatedAt, timeZoneId)}")
        if (startInclusive != null && endExclusive != null) {
            appendLine("الفترة: ${FinancePersonStatements.dateTime(startInclusive, timeZoneId)} إلى ${FinancePersonStatements.dateTime(endExclusive - 1, timeZoneId)}")
            appendLine("الرصيد قبل بداية الفترة: ${amount(openingBalance)}")
        } else appendLine("يشمل جميع سجلات هذا الشخص بهذه العملة، بما فيها المسددة والقروض إن وُجدت.")
        appendLine("────────────────────")
        lines.forEachIndexed { index, line ->
            appendLine("${index + 1}. ${FinancePersonStatements.dateTime(line.timestamp, timeZoneId)}")
            appendLine("${line.reference} — ${line.description}")
            appendLine(if (line.debit.signum() > 0) { if (debtType == "OWED_BY_ME") "دين/شراء: ${amount(line.debit)}" else "مبلغ مستحق لي: ${amount(line.debit)}" } else { if (debtType == "OWED_BY_ME") "سداد: ${amount(line.payment)}" else "تحصيل: ${amount(line.payment)}" })
            appendLine("الرصيد المتبقي بعد الحركة: ${amount(line.balance)}")
            appendLine("────────────────────")
        }
        appendLine(if (debtType == "OWED_BY_ME") "إجمالي الديون والمشتريات: ${amount(totalDebt)}" else "إجمالي المبالغ المستحقة لي: ${amount(totalDebt)}")
        appendLine(if (debtType == "OWED_BY_ME") "إجمالي السداد: ${amount(totalPaid)}" else "إجمالي التحصيل: ${amount(totalPaid)}")
        appendLine(if (debtType == "OWED_BY_ME") "المتبقي عليّ إجمالاً: ${amount(outstanding)}" else "المتبقي لي إجمالاً: ${amount(outstanding)}")
        if (startInclusive != null && endExclusive != null) {
            appendLine(if (debtType == "OWED_BY_ME") "ديون/مشتريات داخل الفترة: ${amount(periodDebt)}" else "مبالغ مستحقة لي داخل الفترة: ${amount(periodDebt)}")
            appendLine(if (debtType == "OWED_BY_ME") "سداد داخل الفترة: ${amount(periodPaid)}" else "تحصيل داخل الفترة: ${amount(periodPaid)}")
            appendLine("الرصيد في نهاية الفترة: ${amount(closingBalance)}")
        }
        append("كشف من السجلات المدخلة في التطبيق، وليس إثباتاً بتحويل مصرفي أو إقراراً من الطرف الآخر.")
    }
    private fun amount(value: BigInteger) = BigDecimal(value, 2).toPlainString() + " " + currency
}

object FinancePersonStatements {
    fun normalizePerson(value: String) = value.trim().replace(Regex("\\s+"), " ")

    fun dateTime(timestamp: Long, zone: String = TimeZone.getDefault().id): String {
        val timeZone = TimeZone.getTimeZone(zone)
        val day = SimpleDateFormat("EEEE", Locale("ar")).apply { this.timeZone = timeZone }.format(Date(timestamp))
        val date = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).apply { this.timeZone = timeZone }.format(Date(timestamp))
        return "$day | $date"
    }

    fun settlementPlan(
        person: String, currency: String, debts: List<FinanceDebt>, payments: List<FinanceDebtPayment>,
        amountMinor: Long, now: Long = System.currentTimeMillis(), accountId: Long? = null
    ): List<Pair<Long, Long>> {
        val matchingDebts = debts.filter { FinanceAccountOperations.normalizeName(it.personName) == FinanceAccountOperations.normalizeName(person) && it.currencyCode == currency && it.debtType == "OWED_BY_ME" && (accountId == null || it.accountId == accountId) }
        // A name is not an account identity. Require individual-debt payment when names collide.
        require(matchingDebts.map { it.accountId }.distinct().size <= 1) {
            "توجد حسابات مستقلة بالاسم نفسه؛ سدّد الدين المحدد من قسم الديون بدلاً من السداد بالاسم."
        }
        require(amountMinor > 0) { "Payment must be positive" }
        val statement = build(person, currency, debts, payments, now, accountId = accountId)
        require(statement.outstanding.signum() > 0) { "Account has no outstanding debt" }
        var left = minOf(amountMinor, statement.outstanding.min(BigInteger.valueOf(Long.MAX_VALUE)).longValueExact())
        return buildList {
            matchingDebts.sortedWith(compareBy<FinanceDebt> { it.createdAt }.thenBy { it.id }).forEach { debt ->
                    if (left > 0) {
                        val remaining = FinanceDebtPolicy.outstanding(debt.principalMinor, payments.filter { it.debtId == debt.id }).toLong()
                        val allocated = minOf(left, remaining)
                        if (allocated > 0) { add(debt.id to allocated); left -= allocated }
                    }
                }
            // Any unallocated amount is intentionally handled as an opposite-direction advance
            // by FinancePersonSettlementOperations, not attached to an already-settled debt.
        }
    }

    fun build(
        personName: String,
        currencyCode: String,
        debts: List<FinanceDebt>,
        payments: List<FinanceDebtPayment>,
        generatedAt: Long = System.currentTimeMillis(),
        zone: String = FinanceTime.ZONE_ID,
        startInclusive: Long? = null,
        endExclusive: Long? = null,
        debtType: String = "OWED_BY_ME",
        accountId: Long? = null
    ): FinancePersonStatement {
        val person = normalizePerson(personName)
        require(person.isNotBlank())
        require(currencyCode in setOf("YER", "USD", "SAR", "AED"))
        require(debtType == "OWED_BY_ME" || debtType == "OWED_TO_ME")
        require(zone == TimeZone.getDefault().id)
        require((startInclusive == null) == (endExclusive == null))
        if (startInclusive != null && endExclusive != null) require(endExclusive > startInclusive)
        val selected = debts.filter {
            FinanceAccountOperations.normalizeName(it.personName) == FinanceAccountOperations.normalizeName(person) && it.currencyCode == currencyCode && it.debtType == debtType &&
                (accountId == null || it.accountId == accountId)
        }
        require(selected.map { it.id }.distinct().size == selected.size)
        val byId = selected.associateBy { it.id }
        val selectedPayments = payments.filter { it.debtId in byId }
        require(selectedPayments.map { it.id }.distinct().size == selectedPayments.size)
        selected.forEach { debt ->
            require(debt.principalMinor > 0L && debt.createdAt in 0..generatedAt)
            val related = selectedPayments.filter { it.debtId == debt.id }
            require(related.all { it.amountMinor > 0 && it.createdAt in debt.createdAt..generatedAt })
            require(FinanceDebtPolicy.paidAmount(related) <= BigInteger.valueOf(debt.principalMinor))
        }
        data class Event(val at: Long, val order: Int, val id: Long, val ref: String, val description: String, val debit: BigInteger, val payment: BigInteger)
        val events = selected.map {
            Event(it.createdAt, 0, it.id, "عملية #${it.id}", it.description.replace(Regex("\\s+"), " ").trim().ifBlank { if (it.cashMovementRecorded) "قرض نقدي" else "دين دون حركة نقدية" }, BigInteger.valueOf(it.principalMinor), BigInteger.ZERO)
        } + selectedPayments.map {
            Event(it.createdAt, 1, it.id, "دفعة #${it.id} / عملية #${it.debtId}", if (debtType == "OWED_BY_ME") "سداد مرتبط بالسجل الأصلي" else "تحصيل مرتبط بالسجل الأصلي", BigInteger.ZERO, BigInteger.valueOf(it.amountMinor))
        }
        val orderedEvents = events.sortedWith(compareBy<Event> { it.at }.thenBy { it.order }.thenBy { it.id })
        var balance = BigInteger.ZERO
        var openingBalance = BigInteger.ZERO
        var periodDebt = BigInteger.ZERO
        var periodPaid = BigInteger.ZERO
        val lines = mutableListOf<FinanceStatementLine>()
        orderedEvents.forEach { event ->
            balance = balance.add(event.debit).subtract(event.payment)
            if (startInclusive != null && event.at < startInclusive) openingBalance = balance
            val inPeriod = (startInclusive == null || event.at >= startInclusive) &&
                (endExclusive == null || event.at < endExclusive)
            if (inPeriod) {
                periodDebt = periodDebt.add(event.debit)
                periodPaid = periodPaid.add(event.payment)
                lines += FinanceStatementLine(event.at, event.ref, event.description, event.debit, event.payment, balance)
            }
        }
        val totalDebt = selected.fold(BigInteger.ZERO) { sum, debt -> sum.add(BigInteger.valueOf(debt.principalMinor)) }
        val totalPaid = FinanceDebtPolicy.paidAmount(selectedPayments)
        val outstanding = totalDebt.subtract(totalPaid)
        return FinancePersonStatement(
            person, currencyCode, lines, totalDebt, totalPaid, outstanding, generatedAt, zone,
            startInclusive, endExclusive, openingBalance, periodDebt, periodPaid,
            if (startInclusive == null) outstanding else openingBalance.add(periodDebt).subtract(periodPaid),
            debtType
        )
    }
}
