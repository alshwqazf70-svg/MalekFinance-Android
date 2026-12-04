package com.malekfinance

import java.math.BigInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancePersonStatementTest {
    private val now = 1_795_642_000_000L
    private fun debt(id: Long = 1, person: String = "عبده مهدي", currency: String = "YER", at: Long = now - 86400000, principal: Long = 100000) = FinanceDebt(
        id = id, personName = person, description = "شراء آجل: قات", debtType = "OWED_BY_ME", principalMinor = principal,
        currencyCode = currency, walletId = 1, cashMovementRecorded = false, createdAt = at
    )
    private fun payment(id: Long = 1, debtId: Long = 1, amount: Long = 50000, at: Long = now - 1000) = FinanceDebtPayment(id, debtId, id, amount, at)

    @Test fun statementKeepsEveryPurchaseDateAndPaymentAndCorrectTotals() {
        val statement = FinancePersonStatements.build("عبده مهدي", "YER", listOf(debt(2, at = now - 10000), debt()), listOf(payment()), now)
        assertEquals(3, statement.lines.size)
        assertEquals(now - 86400000, statement.lines.first().timestamp)
        assertEquals(BigInteger.valueOf(200000), statement.totalDebt)
        assertEquals(BigInteger.valueOf(50000), statement.totalPaid)
        assertEquals(BigInteger.valueOf(150000), statement.outstanding)
        assertTrue(statement.asText().contains("عبده مهدي"))
        assertTrue(statement.asText().contains("عملية #2"))
    }
    @Test fun neverMixesNamesCurrenciesOrAmountsOwedToMe() {
        val otherDirection = debt(5).copy(debtType = "OWED_TO_ME")
        val statement = FinancePersonStatements.build("عبده مهدي", "YER", listOf(debt(), debt(2, person = "عبده مهدي صالح"), debt(3, currency = "USD"), otherDirection), listOf(payment(debtId = 2)), now)
        assertEquals(1, statement.lines.size)
        assertEquals(BigInteger.valueOf(100000), statement.outstanding)
    }
    @Test
    fun statementSupportsAmountsOwedToTheUserAndNamesCollectionsCorrectly() {
        val owedToMe = debt().copy(debtType = "OWED_TO_ME")
        val collection = payment(amount = 30_000).copy(createdAt = now - 500)
        val statement = FinancePersonStatements.build(
            "عبده مهدي", "YER", listOf(owedToMe), listOf(collection), now,
            debtType = "OWED_TO_ME"
        )
        assertEquals(BigInteger.valueOf(70_000), statement.outstanding)
        assertEquals("OWED_TO_ME", statement.debtType)
        assertTrue(statement.asText().contains("مبالغ مستحقة لي على هذا الشخص"))
        assertTrue(statement.asText().contains("إجمالي التحصيل"))
        assertTrue(statement.asText().contains("المتبقي لي إجمالاً"))
        assertTrue(statement.asText().contains("تحصيل:"))
    }

    @Test fun onlyWhitespaceIsNormalizedInNames() {
        val statement = FinancePersonStatements.build("  عبده   مهدي ", "YER", listOf(debt()), emptyList(), now)
        assertEquals("عبده مهدي", statement.person)
        assertEquals(1, statement.lines.size)
    }
    @Test fun totalsUseBigIntegerAndPaidAccountsRemainInHistory() {
        val rows = listOf(debt(principal = Long.MAX_VALUE), debt(2, principal = Long.MAX_VALUE))
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.TWO), FinancePersonStatements.build("عبده مهدي", "YER", rows, emptyList(), now).totalDebt)
        val paid = FinancePersonStatements.build("عبده مهدي", "YER", listOf(debt()), listOf(payment(amount = 100000)), now)
        assertEquals(BigInteger.ZERO, paid.outstanding)
        assertEquals(2, paid.lines.size)
    }
    @Test fun sameTimestampPutsOriginalDebtBeforeItsRepayment() {
        val statement = FinancePersonStatements.build("عبده مهدي", "YER", listOf(debt(at = now)), listOf(payment(at = now)), now)
        assertEquals(BigInteger.valueOf(100000), statement.lines[0].balance)
        assertEquals(BigInteger.valueOf(50000), statement.lines[1].balance)
    }
    @Test fun statementDatesFollowCurrentDeviceTimezone() {
        val original = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
            assertTrue(FinancePersonStatements.dateTime(0).contains("1970-01-01 00:00:00"))
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("GMT+05:00"))
            assertTrue(FinancePersonStatements.dateTime(0).contains("1970-01-01 05:00:00"))
        } finally {
            java.util.TimeZone.setDefault(original)
        }
    }
    @Test fun fifoSettlementAllocatesPartialAndSkipsPaidRecords() {
        val rows = listOf(debt(2, at = now - 1000), debt())
        val plan = FinancePersonStatements.settlementPlan("عبده مهدي", "YER", rows, listOf(payment(amount = 80000, at = now)), 50000, now)
        assertEquals(listOf(1L to 20000L, 2L to 30000L), plan)
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsNameOnlySettlementAcrossIndependentAccountIdentities() {
        FinancePersonStatements.settlementPlan("عبده مهدي", "YER", listOf(debt().copy(accountId = 4), debt(2).copy(accountId = 5)), emptyList(), 50000, now)
    }
    @Test fun settlementForOneAccountKeepsOldestDebtFirst() {
        val plan = FinancePersonStatements.settlementPlan("عبده مهدي", "YER", listOf(debt().copy(accountId = 4), debt(2, at = now - 1000).copy(accountId = 4)), emptyList(), 150000, now)
        assertEquals(listOf(1L to 100000L, 2L to 50000L), plan)
    }
    @Test fun statementsAndSettlementStayInsideExactAccountWhenNamesAndCurrenciesMatch() {
        val personAccountDebt = debt().copy(accountId = 41)
        val businessAccountDebt = debt(2).copy(accountId = 42)
        val statement = FinancePersonStatements.build(
            "عبده مهدي", "YER", listOf(personAccountDebt, businessAccountDebt), emptyList(), now,
            accountId = 42
        )
        assertEquals(listOf("عملية #2"), statement.lines.map { it.reference })
        assertEquals(BigInteger.valueOf(100000), statement.outstanding)
        val plan = FinancePersonStatements.settlementPlan(
            "عبده مهدي", "YER", listOf(personAccountDebt, businessAccountDebt), emptyList(), 25000, now, 42
        )
        assertEquals(listOf(2L to 25000L), plan)
    }
    @Test fun caseVariantsWithinOneNormalizedAccountRemainInTheSameStatement() {
        val upper = debt(1, person = "Abdu").copy(accountId = 77)
        val lower = debt(2, person = "abdu", at = now - 1000).copy(accountId = 77)
        val statement = FinancePersonStatements.build("ABDU", "YER", listOf(upper, lower), emptyList(), now, accountId = 77)
        assertEquals(2, statement.lines.size)
        assertEquals(BigInteger.valueOf(200000), statement.outstanding)
        assertEquals(listOf(1L to 100000L, 2L to 25000L), FinancePersonStatements.settlementPlan(
            "AbDu", "YER", listOf(upper, lower), emptyList(), 125000, now, 77
        ))
    }
    @Test fun overpaymentPlanAllocatesOnlyOutstandingAndLeavesExcessForOppositeDebt() {
        val plan = FinancePersonStatements.settlementPlan("عبده مهدي", "YER", listOf(debt()), emptyList(), 120000, now)
        assertEquals(listOf(1L to 100000L), plan)
        val allocated = plan.fold(0L) { total, item -> total + item.second }
        assertEquals(20000L, 120000L - allocated)
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsCorruptPaymentBeforePurchaseInsteadOfSharingMisleadingReport() {
        FinancePersonStatements.build("عبده مهدي", "YER", listOf(debt(at = now)), listOf(payment(at = now - 1)), now)
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsCorruptExcessPayments() {
        FinancePersonStatements.build("عبده مهدي", "YER", listOf(debt()), listOf(payment(amount = 100001)), now)
    }
    @Test fun dateRangeKeepsOpeningBalanceAndOnlyInPeriodEvents() {
        val before = debt(at = now - 20_000, principal = 90_000)
        val inside = debt(id = 2, at = now - 10_000, principal = 40_000)
        val after = debt(id = 3, at = now - 100, principal = 70_000)
        val paidInside = payment(id = 8, debtId = 1, amount = 20_000, at = now - 15_000)
        val statement = FinancePersonStatements.build(
            "عبده مهدي", "YER", listOf(before, inside, after), listOf(paidInside), now,
            startInclusive = now - 12_000, endExclusive = now - 500
        )
        assertEquals(1, statement.lines.size)
        assertEquals("عملية #2", statement.lines.single().reference)
        assertEquals(BigInteger.valueOf(70_000), statement.openingBalance)
        assertEquals(BigInteger.valueOf(40_000), statement.periodDebt)
        assertEquals(BigInteger.ZERO, statement.periodPaid)
        assertEquals(BigInteger.valueOf(110_000), statement.closingBalance)
        assertEquals(BigInteger.valueOf(180_000), statement.outstanding)
        assertTrue(statement.asText().contains("الرصيد قبل بداية الفترة"))
        assertTrue(statement.asText().contains("الرصيد في نهاية الفترة"))
    }

    @Test fun dateRangeUsesStartInclusiveAndEndExclusiveBoundaries() {
        val atStart = debt(at = now - 10_000)
        val atEnd = debt(id = 2, at = now - 5_000)
        val statement = FinancePersonStatements.build(
            "عبده مهدي", "YER", listOf(atStart, atEnd), emptyList(), now,
            startInclusive = now - 10_000, endExclusive = now - 5_000
        )
        assertEquals(listOf("عملية #1"), statement.lines.map { it.reference })
        assertEquals(BigInteger.ZERO, statement.openingBalance)
        assertEquals(BigInteger.valueOf(100_000), statement.closingBalance)
    }

}
