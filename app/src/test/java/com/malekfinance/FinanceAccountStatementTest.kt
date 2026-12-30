package com.malekfinance

import java.math.BigInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceAccountStatementTest {
    private val account=FinanceAccount(1,"البقالة","البقالة","YER","BUSINESS")
    private fun debt(id: Long=1,accountId: Long=1,direction: String="OWED_BY_ME",amount: Long=500000,currency: String="YER")=FinanceDebt(id,"البقالة","شراء آجل: مواد غذائية",direction,amount,currency,1,accountId,false,100)
    private fun payment(id: Long=1,debtId: Long=1,txId: Long=10,amount: Long=200000,at: Long=200)=FinanceDebtPayment(id,debtId,txId,amount,at)
    @Test fun groceryPartialRepaymentUsesExistingDebtPolicy() {
        val pos=FinanceAccountStatement.position(listOf(debt()),listOf(payment()),"YER",1)
        assertEquals(BigInteger.valueOf(300000),pos.owedByMe)
        assertEquals(BigInteger.valueOf(-300000),pos.net)
    }
    @Test fun fullyPaidDebtRemainsInTimelineButHasNoOutstandingBalance() {
        val payments=listOf(payment(amount=500000))
        assertEquals(BigInteger.ZERO,FinanceAccountStatement.position(listOf(debt()),payments,"YER",1).net)
        assertEquals(2,FinanceAccountStatement.events(account,emptyList(),listOf(debt()),payments).size)
    }
    @Test fun sameNamesNeverMixAccountIdsOrCurrenciesOrDirections() {
        val debts=listOf(debt(),debt(2,accountId=2),debt(3,currency="USD"),debt(4,direction="OWED_TO_ME",amount=100000))
        val pos=FinanceAccountStatement.position(debts,emptyList(),"YER",1)
        assertEquals(BigInteger.valueOf(500000),pos.owedByMe)
        assertEquals(BigInteger.valueOf(100000),pos.owedToMe)
        assertEquals(2,FinanceAccountStatement.events(account,emptyList(),debts,emptyList()).size)
    }
    @Test fun paymentTransactionAndCashPrincipalAreNotDoubleCounted() {
        val transactions=listOf(FinanceTransaction(id=10,amountMinor=200000,kind="EXPENSE",note="سداد",accountId=1,debtId=1,createdAt=200),FinanceTransaction(id=11,amountMinor=500000,kind="DEBT_RECEIVED",note="قرض",accountId=1,debtId=1,createdAt=100))
        val events=FinanceAccountStatement.events(account,transactions,listOf(debt()),listOf(payment()))
        assertEquals(2,events.size)
        assertTrue(events.first().payment)
        assertTrue(events.first().credit)
        assertTrue(events.last().purchase)
    }
    @Test fun orphanedExplicitLoanTransactionsAreIncludedInAccountPositionAndTimeline() {
        val legacyLoan = FinanceTransaction(
            id = 21, amountMinor = 125000, kind = "DEBT_RECEIVED",
            note = "استلام قرض من: مالك", accountId = 1, createdAt = 250
        )
        val ordinaryPurchase = FinanceTransaction(
            id = 22, amountMinor = 100000, kind = "EXPENSE",
            note = "شراء ماء", accountId = 1, createdAt = 260
        )
        val position = FinanceAccountStatement.position(
            emptyList(), emptyList(), "YER", 1, transactions = listOf(legacyLoan, ordinaryPurchase)
        )
        assertEquals(BigInteger.valueOf(125000), position.owedByMe)
        assertEquals(BigInteger.ZERO, position.owedToMe)
        val events = FinanceAccountStatement.events(account, listOf(legacyLoan, ordinaryPurchase), emptyList(), emptyList())
        val loanEvent = events.first { it.description.contains("قرض") }
        val purchaseEvent = events.first { it.description.contains("ماء") }
        assertTrue(!loanEvent.cashMovement)
        assertTrue(!loanEvent.credit)
        assertTrue(purchaseEvent.cashMovement)
    }

    @Test fun orphanedIssuedLoanIsCountedAsAmountOwedToMe() {
        val legacyLoan = FinanceTransaction(
            id = 23, amountMinor = 75000, kind = "DEBT_ISSUED",
            note = "إقراض سلفة إلى: سامي", accountId = 1, createdAt = 250
        )
        val position = FinanceAccountStatement.position(
            emptyList(), emptyList(), "YER", 1, transactions = listOf(legacyLoan)
        )
        assertEquals(BigInteger.valueOf(75000), position.owedToMe)
        assertEquals(BigInteger.ZERO, position.owedByMe)
    }

    @Test fun legacyUnlinkedCashPrincipalIsNotCountedTwiceWhenDebtRowExists() {
        val recordedDebt = debt().copy(cashMovementRecorded = true, createdAt = 250)
        val origin = FinanceTransaction(
            id = 24, amountMinor = 500000, kind = "DEBT_RECEIVED",
            note = "استلام قرض من: البقالة", accountId = 1, createdAt = 250
        )
        val position = FinanceAccountStatement.position(
            listOf(recordedDebt), emptyList(), "YER", 1, transactions = listOf(origin)
        )
        assertEquals(BigInteger.valueOf(500000), position.owedByMe)
        val events = FinanceAccountStatement.events(account, listOf(origin), listOf(recordedDebt), emptyList())
        assertEquals(1, events.size)
        assertEquals("debt:1", events.single().key)
    }

    @Test fun ordinaryCashPurchaseDoesNotInventUnpaidDebt() {
        val tx=FinanceTransaction(id=8,amountMinor=10000,kind="EXPENSE",note="شراء نقدي",accountId=1,createdAt=300)
        assertEquals(1,FinanceAccountStatement.events(account,listOf(tx),emptyList(),emptyList()).size)
        assertEquals(BigInteger.ZERO,FinanceAccountStatement.position(emptyList(),emptyList(),"YER",1).net)
    }
    @Test fun asOfReportExcludesLaterPaymentsAndLaterDebt() {
        val debts=listOf(debt(),debt(2).copy(createdAt=300))
        val pos=FinanceAccountStatement.position(debts,listOf(payment(at=200)),"YER",1,150)
        assertEquals(BigInteger.valueOf(500000),pos.owedByMe)
    }
    @Test fun accountTimelineRejectsOtherAccountsEvenWithIdenticalDisplayName() {
        val tx=FinanceTransaction(id=8,amountMinor=10000,kind="EXPENSE",note="شراء",accountId=2,createdAt=300)
        assertTrue(FinanceAccountStatement.events(account,listOf(tx),listOf(debt(2,accountId=2)),listOf(payment(debtId=2))).isEmpty())
    }
    @Test fun balancesDoNotOverflowLongAndCollectionsHaveCorrectDirection() {
        val debts=listOf(debt(direction="OWED_TO_ME",amount=Long.MAX_VALUE),debt(2,direction="OWED_TO_ME",amount=Long.MAX_VALUE))
        val pos=FinanceAccountStatement.position(debts,listOf(payment(amount=100)),"YER",1)
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE)*BigInteger.valueOf(2)-BigInteger.valueOf(100),pos.net)
        val event=FinanceAccountStatement.events(account,emptyList(),debts,listOf(payment(amount=100))).first()
        assertTrue(event.payment); assertTrue(!event.credit)
    }

    @Test fun sharedReportDoesNotTreatSettledCashExpenseAsUnpaidDebt() {
        val tx=FinanceTransaction(id=8,amountMinor=10000,kind="EXPENSE",note="شراء نقدي",accountId=1,createdAt=300)
        val events=FinanceAccountStatement.events(account,listOf(tx),emptyList(),emptyList())
        val report=FinanceAccountShareReport.build(account,events,generatedAt=400)
        assertTrue(report.contains("مصروف نقدي مسجل"))
        assertTrue(report.contains("إجمالي المصروف النقدي المسجل: 100.00 YER"))
        assertTrue(report.contains("إجمالي الحركات التي أضافت مستحقاً عليّ: 0.00 YER"))
        assertTrue(report.contains("رصيد المستحقات بعد الحركة: 0.00 YER"))
    }
    @Test fun sharedReportKeepsDebtAndRepaymentBalanceSeparateFromCashMovements() {
        val tx=FinanceTransaction(id=8,amountMinor=10000,kind="EXPENSE",note="شراء نقدي",accountId=1,createdAt=150)
        val events=FinanceAccountStatement.events(account,listOf(tx),listOf(debt()),listOf(payment()))
        val report=FinanceAccountShareReport.build(account,events,generatedAt=400)
        assertTrue(report.contains("إجمالي المصروف النقدي المسجل: 100.00 YER"))
        assertTrue(report.contains("إجمالي الحركات التي أضافت مستحقاً عليّ: 5000.00 YER"))
        assertTrue(report.contains("صافي المستحقات الحالي بعد السداد: -3000.00 YER"))
    }

    @Test fun sharedReportPrintsDateAndTimeAsSeparateFieldsForEveryTransaction() {
        val events=FinanceAccountStatement.events(account,emptyList(),listOf(debt()),emptyList())
        val report=FinanceAccountShareReport.build(account,events,generatedAt=400)
        assertTrue(report.contains("كشف حساب تفصيلي — MK Finance"))
        assertTrue(report.contains("العملية رقم: 1"))
        assertTrue(report.contains("اليوم:"))
        assertTrue(report.contains("التاريخ:"))
        assertTrue(report.contains("الوقت:"))
        assertTrue(report.contains("نوع العملية:"))
        assertTrue(report.contains("الوصف والتفاصيل:"))
        assertTrue(report.contains("المبلغ: 5000.00 YER"))
        assertTrue(report.contains("رصيد المستحقات بعد الحركة:"))
        assertTrue(report.contains("الملخص النهائي"))
    }

    @Test fun accountExcelExportIsValidRtlWorkbookWithIndependentOperationColumns() {
        val events = listOf(
            FinanceAccountEvent("debt:2", 200, "شراء آجل: مواد غذائية", 500000, false, true, false, 2),
            FinanceAccountEvent("payment:3", 300, "سداد دين", 200000, true, false, true, 2),
            FinanceAccountEvent("transaction:4", 400, "شراء نقدي", 12345, false, false, false, cashMovement = true)
        )
        val output = java.io.ByteArrayOutputStream()
        FinanceAccountExportFiles.writeExcel(output, account, events)
        val entries = linkedMapOf<String, String>()
        java.util.zip.ZipInputStream(output.toByteArray().inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("xl/workbook.xml"))
        val sheet = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("rightToLeft=\"1\""))
        assertTrue(sheet.contains("رقم العملية"))
        assertTrue(sheet.contains("اليوم"))
        assertTrue(sheet.contains("التاريخ"))
        assertTrue(sheet.contains("الوقت"))
        assertTrue(sheet.contains("نوع العملية"))
        assertTrue(sheet.contains("الوصف والتفاصيل"))
        assertTrue(sheet.contains("شراء آجل: مواد غذائية"))
        assertTrue(sheet.contains("سداد دين"))
        assertTrue(sheet.contains("شراء نقدي"))
        assertTrue(sheet.contains("الملخص النهائي"))
        val styles = entries.getValue("xl/styles.xml")
        assertTrue(styles.contains("<fills count=\"3\">"))
        assertTrue(styles.contains("<borders count=\"2\">"))
        assertTrue(styles.contains("style=\"thin\""))
        assertTrue(styles.contains("fillId=\"2\""))
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(sheet.byteInputStream())
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(styles.byteInputStream())
    }

    @Test fun accountExcelExportPreservesLargeMoneyAmountsWithoutExcelRounding() {
        val events = listOf(FinanceAccountEvent("large", 100, "رصيد كبير", Long.MAX_VALUE, true, false, false))
        val output = java.io.ByteArrayOutputStream()
        FinanceAccountExportFiles.writeExcel(output, account, events)
        var sheet = ""
        java.util.zip.ZipInputStream(output.toByteArray().inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "xl/worksheets/sheet1.xml") sheet = zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        assertTrue(sheet.contains("92233720368547758.07"))
    }


    @Test fun accountExcelHasLandscapePrintSettingsFrozenHeaderAndRepeatedPrintTitles() {
        val account=FinanceAccount(1,"البقالة","البقالة","YER","BUSINESS")
        val output=java.io.ByteArrayOutputStream()
        FinanceAccountExportFiles.writeExcel(output,account,listOf(
            FinanceAccountEvent("debt:1",1700000000000,"شراء",500000,false,true,false)))
        val entries=mutableMapOf<String,String>()
        java.util.zip.ZipInputStream(output.toByteArray().inputStream()).use { zip ->
            while(true) { val entry=zip.nextEntry ?: break; entries[entry.name]=zip.readBytes().toString(Charsets.UTF_8) }
        }
        val sheet=entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("orientation=\"landscape\""))
        assertTrue(sheet.contains("fitToWidth=\"1\" fitToHeight=\"0\""))
        assertTrue(sheet.contains("state=\"frozen\""))
        assertTrue(sheet.contains("<autoFilter ref=\"A8:H9\""))
        assertTrue(entries.getValue("xl/workbook.xml").contains("_xlnm.Print_Titles"))
        entries.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }.values.forEach {
            javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it.byteInputStream())
        }
    }

    @Test fun overpaymentAppearsAsOneFullRepaymentAndNetCreditInAccountTimeline() {
        val original = debt(amount = 100000)
        val excess = FinanceDebt(
            id = 2, personName = "البقالة", description = "مبلغ زائد بعد تسوية الدين #1",
            debtType = "OWED_TO_ME", principalMinor = 20000, currencyCode = "YER",
            walletId = 1, accountId = 1, cashMovementRecorded = true, createdAt = 200
        )
        val events = FinanceAccountStatement.events(
            account, emptyList(), listOf(original, excess), listOf(payment(amount = 100000))
        )
        assertEquals("Only the original debt and one full payment are visible", 2, events.size)
        val paymentEvent = events.single { it.payment }
        assertEquals(120000L, paymentEvent.amountMinor)
        assertEquals("سداد دين", paymentEvent.description)
        val position = FinanceAccountStatement.position(
            listOf(original, excess), listOf(payment(amount = 100000)), "YER", 1
        )
        assertEquals(BigInteger.valueOf(20000), position.owedToMe)
        assertEquals(BigInteger.ZERO, position.owedByMe)
        assertEquals(BigInteger.valueOf(20000), position.net)
    }

    @Test fun collectionOverpaymentAppearsAsOneFullCollectionAndNetPayableInAccountTimeline() {
        val original = debt(direction = "OWED_TO_ME", amount = 100000)
        val excess = FinanceDebt(
            id = 2, personName = "البقالة", description = "مبلغ زائد بعد تسوية الدين #1",
            debtType = "OWED_BY_ME", principalMinor = 20000, currencyCode = "YER",
            walletId = 1, accountId = 1, cashMovementRecorded = true, createdAt = 200
        )
        val events = FinanceAccountStatement.events(
            account, emptyList(), listOf(original, excess), listOf(payment(amount = 100000))
        )
        assertEquals("Only the original receivable and one full collection are visible", 2, events.size)
        val paymentEvent = events.single { it.payment }
        assertEquals(120000L, paymentEvent.amountMinor)
        assertEquals("تحصيل دين", paymentEvent.description)
        val position = FinanceAccountStatement.position(
            listOf(original, excess), listOf(payment(amount = 100000)), "YER", 1
        )
        assertEquals(BigInteger.ZERO, position.owedToMe)
        assertEquals(BigInteger.valueOf(20000), position.owedByMe)
        assertEquals(BigInteger.valueOf(-20000), position.net)
    }

    @Test fun orphanedOrInconsistentExcessIsNeverHiddenOrAddedToPayment() {
        val original = debt(amount = 100000)
        val counterpart = FinanceDebt(
            id = 2, personName = "البقالة", description = "مبلغ زائد بعد تسوية الدين #1",
            debtType = "OWED_TO_ME", principalMinor = 20000, currencyCode = "YER",
            walletId = 1, accountId = 1, cashMovementRecorded = true, createdAt = 200
        )
        val orphan = FinanceAccountStatement.events(account, emptyList(), listOf(counterpart), emptyList())
        assertEquals(listOf("debt:2"), orphan.map { it.key })
        listOf(counterpart.copy(createdAt = 201), counterpart.copy(debtType = "OWED_BY_ME"),
            counterpart.copy(walletId = 2), counterpart.copy(cashMovementRecorded = false)).forEach { invalid ->
            val events = FinanceAccountStatement.events(account, emptyList(), listOf(original, invalid), listOf(payment(amount = 100000)))
            assertEquals(3, events.size)
            assertTrue(events.any { it.key == "debt:2" })
            assertEquals(100000L, events.single { it.payment }.amountMinor)
        }
    }

    @Test fun ambiguousOrOverflowingExcessRemainsVisible() {
        val original = debt(amount = 100000)
        val counterpart = FinanceDebt(
            id = 2, personName = "البقالة", description = "مبلغ زائد بعد تسوية الدين #1",
            debtType = "OWED_TO_ME", principalMinor = 20000, currencyCode = "YER",
            walletId = 1, accountId = 1, cashMovementRecorded = true, createdAt = 200
        )
        val duplicated = FinanceAccountStatement.events(account, emptyList(), listOf(original, counterpart, counterpart.copy(id = 3)), listOf(payment(amount = 100000)))
        assertEquals(4, duplicated.size)
        assertEquals(100000L, duplicated.single { it.payment }.amountMinor)
        assertTrue(duplicated.any { it.key == "debt:2" } && duplicated.any { it.key == "debt:3" })
        val overflowing = FinanceAccountStatement.events(account, emptyList(), listOf(original, counterpart), listOf(payment(amount = Long.MAX_VALUE)))
        assertEquals(3, overflowing.size)
        assertEquals(Long.MAX_VALUE, overflowing.single { it.payment }.amountMinor)
        assertTrue(overflowing.any { it.key == "debt:2" })
    }

    @Test fun selectedAccountShareUsesFullHistoryForRunningAndCurrentBalances() {
        val firstDebt = FinanceAccountEvent("debt:1", 100, "دين أول", 500000, false, false, false)
        val firstPayment = FinanceAccountEvent("payment:1", 200, "سداد جزئي", 200000, true, false, true)
        val selectedDebt = FinanceAccountEvent("debt:2", 300, "دين ثانٍ", 100000, false, false, false)
        val allEvents = listOf(firstDebt, firstPayment, selectedDebt)
        val report = FinanceAccountShareReport.build(
            account, listOf(selectedDebt), generatedAt = 400, balanceContext = allEvents
        )
        assertTrue(report.contains("عدد العمليات: 1"))
        assertTrue(report.contains("رصيد المستحقات بعد الحركة: -4000.00 YER"))
        assertTrue(report.contains("صافي المستحقات الحالي بعد السداد: -4000.00 YER"))
    }

    @Test fun selectedAccountExcelUsesFullHistoryForActualRunningBalance() {
        val firstDebt = FinanceAccountEvent("debt:1", 100, "دين أول", 500000, false, false, false)
        val firstPayment = FinanceAccountEvent("payment:1", 200, "سداد جزئي", 200000, true, false, true)
        val selectedDebt = FinanceAccountEvent("debt:2", 300, "دين ثانٍ", 100000, false, false, false)
        val output = java.io.ByteArrayOutputStream()
        FinanceAccountExportFiles.writeExcel(output, account, listOf(selectedDebt), listOf(firstDebt, firstPayment, selectedDebt))
        var sheet = ""
        java.util.zip.ZipInputStream(output.toByteArray().inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "xl/worksheets/sheet1.xml") sheet = zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        assertTrue(sheet.contains("دين ثانٍ"))
        assertTrue(sheet.contains("-4000.00"))
        assertTrue(sheet.contains("صافي المستحقات الحالي بعد السداد"))
    }


    @Test fun accountExcelReviewWorkbookIsWrittenAsARealXlsxArtifact() {
        val events = (1..8).map { index ->
            FinanceAccountEvent(
                key = "review:$index",
                timestamp = 1700000000000L + index * 86400000L,
                description = when (index) {
                    2 -> "شراء مواد غذائية وزيوت وسكر وأرز مع تفاصيل إضافية لاختبار التفاف النص داخل الخلية"
                    4 -> "سداد جزئي من المبلغ المستحق"
                    6 -> "مصروف نقدي — أجور نقل وتحميل"
                    else -> "عملية تجريبية رقم $index"
                },
                amountMinor = 125000L * index,
                cashMovement = index == 6 || index == 8,
                credit = index % 2 == 0,
                purchase = false,
                payment = index == 4,
                debtId = null
            )
        }
        val folder = java.io.File("build/outputs/account-export-review").apply { mkdirs() }
        val workbook = java.io.File(folder, "account-statement-review.xlsx")
        workbook.outputStream().use { FinanceAccountExportFiles.writeExcel(it, account, events) }
        assertTrue("Review workbook was not created", workbook.isFile && workbook.length() > 0)
        val entries = linkedMapOf<String, String>()
        java.util.zip.ZipInputStream(workbook.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name.endsWith(".xml") || entry.name.endsWith(".rels")) {
                    entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                }
            }
        }
        assertTrue(entries.containsKey("xl/worksheets/sheet1.xml"))
        val reviewSheet = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(reviewSheet.contains("شراء مواد غذائية"))
        assertTrue(reviewSheet.contains("الملخص النهائي — كشف من السجلات المدخلة للمراجعة بين الطرفين"))
        assertTrue(!reviewSheet.contains("كشف من السجلات المدخلة في التطبيق للمراجعة"))
        assertTrue(reviewSheet.contains("""rightToLeft="1""""))
        entries.values.forEach {
            javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it.byteInputStream())
        }
    }

    @Test fun accountExcelEscapesXmlAndDropsForbiddenControlsAndLoneSurrogates() {
        val unsafeDescription = buildString {
            append("عربي & <تفاصيل> 😀 ")
            append(0.toChar())
            append(11.toChar())
            append(0xFFFE.toChar())
            append(0xD800.toChar())
            append(" نهاية")
        }
        val event = FinanceAccountEvent(
            key = "xml", timestamp = 1700000000000L,
            description = unsafeDescription,
            amountMinor = 12345, cashMovement = false, credit = true, purchase = false,
            payment = false
        )
        val output = java.io.ByteArrayOutputStream()
        FinanceAccountExportFiles.writeExcel(output, account, listOf(event))
        val entries = mutableMapOf<String, String>()
        java.util.zip.ZipInputStream(output.toByteArray().inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name.endsWith(".xml") || entry.name.endsWith(".rels")) {
                    entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                }
            }
        }
        val sheet = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("عربي &amp; &lt;تفاصيل&gt; 😀"))
        assertTrue(sheet.contains("نهاية"))
        assertTrue(!sheet.contains(0.toChar()) && !sheet.contains(11.toChar()) && !sheet.contains(0xFFFE.toChar()))
        entries.values.forEach {
            javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it.byteInputStream())
        }
    }
}
