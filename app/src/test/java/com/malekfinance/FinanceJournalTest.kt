package com.malekfinance

import java.math.BigInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceJournalTest {
    private fun row(id: Long = 1, amount: Long = 1250, currency: String = "YER", kind: String = "EXPENSE", at: Long = 10,
        note: String = "قهوة", category: String = "طعام") = FinanceTransaction(id = id, amountMinor = amount, currencyCode = currency,
            kind = kind, createdAt = at, note = note, category = category)

    @Test fun arabicAndPersianDecimalSearchUsesMajorUnitsNotRawMinorUnits() {
        val rows = listOf(row(), row(2, 125000))
        assertEquals(listOf(1L), FinanceJournal.filter(rows, FinanceJournalQuery(text = "١٢٫٥٠")).map { it.id })
        assertEquals(listOf(1L), FinanceJournal.filter(rows, FinanceJournalQuery(text = "۱۲.۵۰")).map { it.id })
        assertEquals(listOf(2L), FinanceJournal.filter(rows, FinanceJournalQuery(text = "١٬٢٥٠")).map { it.id })
    }
    @Test fun allFiltersAreConjunctiveAndDateWindowIsHalfOpen() {
        val rows = listOf(row(), row(2, at = 20), row(3, currency = "USD"), row(4, kind = "INCOME"), row(5, category = "نقل"), row(6, at = 9))
        val result = FinanceJournal.filter(rows, FinanceJournalQuery(text = "قهوة", kind = "EXPENSE", category = "طعام", currency = "YER", startInclusive = 10, endExclusive = 20))
        assertEquals(listOf(1L), result.map { it.id })
    }
    @Test fun tiedDatesSortDeterministicallyAndInputRemainsUnchanged() {
        val rows = listOf(row(1), row(3), row(2, at = 11))
        assertEquals(listOf(2L, 3L, 1L), FinanceJournal.filter(rows, FinanceJournalQuery()).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), FinanceJournal.filter(rows, FinanceJournalQuery(newestFirst = false)).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), rows.map { it.id })
    }
    @Test fun summariesKeepCurrenciesSeparateAndIgnoreCashNeutralKindsAndInvalidValues() {
        val rows = listOf(row(), row(2, amount = 5000, kind = "INCOME"), row(3, currency = "USD"), row(4, kind = "DEBT_RECEIVED"), row(5, kind = "SAVINGS_WITHDRAWAL"), row(6, amount = -100))
        val totals = FinanceJournal.totals(rows)
        assertEquals(listOf("USD", "YER"), totals.map { it.currency })
        assertEquals(BigInteger.valueOf(-1250), totals[0].net)
        assertEquals(BigInteger.valueOf(3750), totals[1].net)
        assertEquals(5, totals[1].count)
    }
    @Test fun aggregateDoesNotOverflowLong() {
        val total = FinanceJournal.totals(listOf(row(amount = Long.MAX_VALUE), row(2, amount = Long.MAX_VALUE))).single()
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.valueOf(2)), total.expense)
    }
    @Test fun categoryAndTextQueriesAreNotExecutableMarkupOrPatterns() {
        val rows = listOf(row(note = "<script>.*</script>"))
        assertEquals(1, FinanceJournal.filter(rows, FinanceJournalQuery(text = ".*")).size)
        assertTrue(FinanceJournal.filter(rows, FinanceJournalQuery(text = "[0-9]")).isEmpty())
    }
    @Test fun emptyAndInvertedRangesNeverInventRowsOrSummaries() {
        assertTrue(FinanceJournal.filter(listOf(row()), FinanceJournalQuery(startInclusive = 20, endExclusive = 10)).isEmpty())
        assertTrue(FinanceJournal.totals(emptyList()).isEmpty())
    }
}
