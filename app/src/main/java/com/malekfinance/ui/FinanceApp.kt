package com.malekfinance.ui

import android.content.Intent
import android.app.DatePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.malekfinance.FinanceExportOptions
import com.malekfinance.FinanceTransactionSort
import com.malekfinance.FinanceJournal
import com.malekfinance.FinanceJournalQuery
import com.malekfinance.FinanceDb
import com.malekfinance.FinanceTransaction
import com.malekfinance.FinanceWallet
import com.malekfinance.FinanceTransfer
import com.malekfinance.FinanceReportAnalytics
import com.malekfinance.FinanceReportRange
import com.malekfinance.FinanceReportExporter
import com.malekfinance.FinanceBackupManager
import com.malekfinance.voice.VoiceTransactionParser
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import com.malekfinance.voice.VoiceCommandType
import com.malekfinance.voice.VoiceQueryEngine
import androidx.room.withTransaction

private enum class FinanceSection(val title: String) {
    HOME("الرئيسية"), ACCOUNTS("الحسابات"), REPORTS("التقارير"), MONEY("المزيد"),
    TRANSACTIONS("العمليات"), VOICE("إضافة عملية"), TOOLS("الأدوات"), DIRECTORY("إعدادات وأدوات"), REPORT_DETAILS("تفاصيل التقرير"), PLANNING("المتابعة والتخطيط")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceApp(db: FinanceDb, billRequest: Pair<Long, Long>? = null) {
    var section by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(FinanceSection.HOME) }
    var homeAmountsHidden by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var requestedAccountId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Long?>(null) }
    var requestedManualEntry by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val transactions by db.dao().observe().collectAsStateWithLifecycle(initialValue = emptyList())
    val wallets by db.walletDao().observe().collectAsStateWithLifecycle(initialValue = emptyList())
    val transfers by db.transferDao().observe().collectAsStateWithLifecycle(initialValue = emptyList())
    val categories by db.categoryDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val budgets by db.budgetDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val debts by db.debtDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val accounts by db.accountDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val debtPayments by db.debtPaymentDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val savingsGoals by db.savingsGoalDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val savingsEntries by db.savingsEntryDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val recurringIncomeRules by db.recurringIncomeRuleDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val recurringIncomeEntries by db.recurringIncomeEntryDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val recurringExpenseRules by db.recurringExpenseRuleDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val recurringExpenseEntries by db.recurringExpenseEntryDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val bills by db.billDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val billPayments by db.billPaymentDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val appearanceContext = LocalContext.current
    val appearancePreferences = remember(appearanceContext) { appearanceContext.getSharedPreferences("atlas_appearance", android.content.Context.MODE_PRIVATE) }
    var atmosphereName by rememberSaveable { mutableStateOf(appearancePreferences.getString("gold_atmosphere", FinanceAtmosphere.GOLD.name).orEmpty()) }
    val atmosphere = FinanceAtmosphere.values().firstOrNull { it.name == atmosphereName } ?: FinanceAtmosphere.GOLD
    var showBuildInfo by rememberSaveable { mutableStateOf(false) }
    var showAppearance by rememberSaveable { mutableStateOf(false) }
    var requestedVault by rememberSaveable { mutableStateOf(false) }
    var requestedMoneyTool by rememberSaveable { mutableStateOf("المحافظ") }
    var detailCurrency by rememberSaveable { mutableStateOf<String?>(null) }
    var detailStart by rememberSaveable { mutableStateOf<Long?>(null) }
    var detailEnd by rememberSaveable { mutableStateOf<Long?>(null) }
    var returnRoot by rememberSaveable { mutableStateOf(FinanceSection.HOME) }
    val roots = listOf(FinanceSection.HOME,FinanceSection.ACCOUNTS,FinanceSection.REPORTS,FinanceSection.MONEY)
    fun open(target: FinanceSection) { if(section in roots) returnRoot=section; section=target }
    fun tool(title: String) { requestedMoneyTool=title; open(FinanceSection.TOOLS) }
    fun openVoice(accountId: Long? = null, manual: Boolean = false) {
        requestedAccountId = accountId
        requestedManualEntry = manual
        open(FinanceSection.VOICE)
    }
    fun back() { section=if(section in roots) FinanceSection.HOME else returnRoot }
    LaunchedEffect(billRequest) {
        if (billRequest != null && billRequest.first > 0L) {
            requestedMoneyTool = "الفواتير"
            returnRoot = FinanceSection.HOME
            section = FinanceSection.TOOLS
        }
    }
    androidx.activity.compose.BackHandler(section !in roots) { back() }
    FinanceTheme(atmosphere) {
        HorizonSystemBars(false)
        CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl) {
            if(showBuildInfo) HorizonBuildDialog { showBuildInfo=false }
            if(showAppearance) AtelierAppearanceDialog(atmosphere,onSelect={atmosphereName=it.name;appearancePreferences.edit().putString("gold_atmosphere",it.name).apply()},onDismiss={showAppearance=false})
            GoldFinanceBackground(Modifier.fillMaxSize()) {
                Scaffold(containerColor=androidx.compose.ui.graphics.Color.Transparent, contentColor=FinanceColors.TextPrimary,
                    topBar={ Column(Modifier.statusBarsPadding()) {
                        when(section) {
                            FinanceSection.HOME,FinanceSection.MONEY -> GoldScreenHeader(onNotifications={tool("الفواتير")})
                            FinanceSection.ACCOUNTS -> Unit
                            else -> GoldScreenHeader(if(section==FinanceSection.TOOLS) requestedMoneyTool else section.title,onBack={back()},trailing=if(section==FinanceSection.REPORTS || section==FinanceSection.REPORT_DETAILS) Icons.Default.BarChart else null)
                        }
                    } },
                    bottomBar={if(section!=FinanceSection.VOICE) GoldFinanceBottomBar((if(section in roots) section else returnRoot).title) { label ->
                        section=roots.first {it.title==label}; returnRoot=section
                    }}
                ) { padding ->
                    val page=Modifier.padding(padding)
                    when(section) {
                        FinanceSection.HOME -> GoldHome(transactions,wallets,transfers,accounts,debts,debtPayments,homeAmountsHidden,{homeAmountsHidden=!homeAmountsHidden},{openVoice()},{section=FinanceSection.ACCOUNTS},{open(FinanceSection.TRANSACTIONS)},page)
                        FinanceSection.ACCOUNTS -> GoldAccountsScreen(db,accounts,transactions,debts,debtPayments,onManage={tool("الحسابات")},onAddTransaction={accountId,manual -> openVoice(accountId,manual)},initialSelectedAccountId=requestedAccountId,modifier=page)
                        FinanceSection.REPORTS -> GoldReports(transactions,wallets,transfers,debts,debtPayments,onDetails={currency,start,end -> detailCurrency=currency;detailStart=start;detailEnd=end;requestedVault=false;open(FinanceSection.REPORT_DETAILS)},modifier=page)
                        FinanceSection.MONEY -> GoldServices(onWallets={tool("المحافظ")},onAdd={openVoice()},onReports={section=FinanceSection.REPORTS},onMore={open(FinanceSection.DIRECTORY)},modifier=page)
                        FinanceSection.VOICE -> VoiceLandingScreen(db,wallets,categories.filter {it.isActive},initialAccountId=requestedAccountId,startManualEntry=requestedManualEntry,modifier=page)
                        FinanceSection.TRANSACTIONS -> TransactionListScreen(db,transactions,categories.filter {it.isActive},accounts,page)
                        FinanceSection.REPORT_DETAILS -> ReportsLandingScreen(db,transactions,wallets,accounts,page,initialVault=requestedVault,initialCurrency=detailCurrency,initialStart=detailStart,initialEnd=detailEnd)
                        FinanceSection.TOOLS -> MoneyLandingScreen(db,wallets,transactions,transfers,categories,budgets,debts,debtPayments,savingsGoals,savingsEntries,recurringIncomeRules,recurringIncomeEntries,recurringExpenseRules,recurringExpenseEntries,bills,billPayments,accounts,page,initialTool=requestedMoneyTool)
                        FinanceSection.DIRECTORY -> GoldToolsMenu(onTool=::tool,onJournal={open(FinanceSection.TRANSACTIONS)},onPlanning={open(FinanceSection.PLANNING)},onBackup={requestedVault=true;open(FinanceSection.REPORT_DETAILS)},onAppearance={showAppearance=true},onBuild={showBuildInfo=true},modifier=page)
                        FinanceSection.PLANNING -> PremiumDashboard(transactions,wallets,transfers,page,hidden=homeAmountsHidden,onHiddenChange={homeAmountsHidden=it},onVoice={openVoice()},onTransactions={open(FinanceSection.TRANSACTIONS)},onReports={section=FinanceSection.REPORTS},onMoney={tool("المحافظ")},bills=bills,incomes=recurringIncomeRules,expenses=recurringExpenseRules,budgets=budgets,goals=savingsGoals,savings=savingsEntries,debts=debts,payments=debtPayments,onTool=::tool)
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionListScreen(db: FinanceDb, rows: List<FinanceTransaction>, activeCategories: List<com.malekfinance.FinanceCategory>, accounts: List<com.malekfinance.FinanceAccount>, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var search by rememberSaveable { mutableStateOf("") }
    var kindFilter by rememberSaveable { mutableStateOf("ALL") }
    var categoryFilter by rememberSaveable { mutableStateOf("الكل") }
    var journalCurrency by rememberSaveable { mutableStateOf("الكل") }
    var journalPeriod by rememberSaveable { mutableStateOf("الكل") }
    var customStartDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var customEndDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedTransactionIds by rememberSaveable { mutableStateOf(setOf<Long>()) }
    val context = LocalContext.current
    var journalSort by rememberSaveable { mutableStateOf(FinanceTransactionSort.NEWEST) }
    var journalAccount by rememberSaveable { mutableStateOf<Long?>(null) }
    var journalSummary by rememberSaveable { mutableStateOf(false) }
    val journalNow = rememberFinanceClock()
    fun chooseJournalDate(initial: Long?, onPicked: (Long) -> Unit) {
        val calendar = com.malekfinance.FinanceTime.calendar(initial ?: journalNow)
        DatePickerDialog(context, { _, year, month, day ->
            val picked = com.malekfinance.FinanceTime.calendar(journalNow).apply {
                set(java.util.Calendar.YEAR, year); set(java.util.Calendar.MONTH, month); set(java.util.Calendar.DAY_OF_MONTH, day)
                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
            onPicked(picked)
            journalPeriod = "فترة مخصصة"
        }, calendar.get(java.util.Calendar.YEAR), calendar.get(java.util.Calendar.MONTH), calendar.get(java.util.Calendar.DAY_OF_MONTH)).show()
    }
    fun journalDateLabel(day: Long?): String = day?.let {
        java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale("ar")).apply { timeZone = com.malekfinance.FinanceTime.timeZone() }.format(java.util.Date(it))
    } ?: "اختر التاريخ"
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editAmount by rememberSaveable { mutableStateOf("") }
    var editNote by rememberSaveable { mutableStateOf("") }
    var editCategory by rememberSaveable { mutableStateOf("") }
    var editKind by rememberSaveable { mutableStateOf("EXPENSE") }
    var editAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val pendingDelete = rows.firstOrNull { it.id == pendingDeleteId }
    if (pendingDelete != null) AlertDialog(
        onDismissRequest = { if (!deleting) pendingDeleteId = null },
        title = { Text("تأكيد حذف العملية") },
        text = { Text("حذف «${pendingDelete.note}» بقيمة ${formatCurrencyMoney(pendingDelete.amountMinor, pendingDelete.currencyCode)}؟ سيتغير رصيد المحفظة. لا يمكن التراجع عن الحذف من هذه الشاشة.") },
        confirmButton = { TextButton(enabled = !deleting, onClick = {
            deleting = true
            scope.launch {
                try {
                    com.malekfinance.FinanceTransactionOperations.delete(db, pendingDelete)
                    status = "تم حذف العملية."
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    status = "تعذر الحذف؛ ربما تغيرت العملية أو أصبحت مرتبطة بسجل آخر."
                } finally {
                    deleting = false
                    pendingDeleteId = null
                }
            }
        }) { Text(if (deleting) "جارٍ الحذف…" else "تأكيد الحذف") } },
        dismissButton = { TextButton(enabled = !deleting, onClick = { pendingDeleteId = null }) { Text("إلغاء") } }
    )

    val categories = rows.map { it.category }.distinct().sorted()
    val journalStart = when (journalPeriod) {
        "اليوم" -> com.malekfinance.FinanceTime.calendar(journalNow).apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        "هذا الشهر" -> com.malekfinance.FinanceBudgetPolicy.monthWindow(journalNow).startMillis
        "فترة مخصصة" -> customStartDay
        else -> null
    }
    val journalEndExclusive = when (journalPeriod) {
        "فترة مخصصة" -> customEndDay?.let { com.malekfinance.FinanceTime.calendar(it).apply { add(java.util.Calendar.DAY_OF_MONTH, 1) }.timeInMillis }
        "الكل" -> null
        else -> journalNow + 1
    }
    val filteredRows = remember(rows, kindFilter, categoryFilter, search, journalCurrency, journalStart, journalEndExclusive, journalSort, journalAccount, journalNow, journalPeriod, customStartDay, customEndDay) {
        com.malekfinance.FinanceJournal.filter(rows, com.malekfinance.FinanceJournalQuery(
            text = search, kind = kindFilter.takeUnless { it == "ALL" }, category = categoryFilter.takeUnless { it == "الكل" },
            currency = journalCurrency.takeUnless { it == "الكل" }, startInclusive = journalStart,
            endExclusive = journalEndExclusive, sort = journalSort, accountId = journalAccount?.takeIf { it > 0 }, unlinkedOnly = journalAccount == -1L))
    }
    val selectedRows = filteredRows.filter { it.id in selectedTransactionIds }
    LaunchedEffect(filteredRows.map { it.id }) {
        val visibleIds = filteredRows.map { it.id }.toSet()
        selectedTransactionIds = selectedTransactionIds.intersect(visibleIds)
    }

    LazyColumn(modifier.fillMaxSize().testTag("atlas-journal"), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            AtelierChapter("02 / THE JOURNAL", "كل حركة، لها حكاية", "سجل واضح. بحث أدق. وكل قرار يبقى بيدك.", Icons.Default.ReceiptLong)
        }
        item {
            AtelierFacts("نتائج البحث" to "${filteredRows.size}", "كل السجلات" to "${rows.size}", "العملات" to "${filteredRows.map { it.currencyCode }.distinct().size}")
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("الكل", "اليوم", "هذا الشهر")) { value ->
                    FilterChip(selected = journalPeriod == value, onClick = { journalPeriod = value }, label = { Text(value) })
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { chooseJournalDate(customStartDay) { customStartDay = it } }, modifier = Modifier.weight(1f)) {
                    Text("من: ${journalDateLabel(customStartDay)}")
                }
                OutlinedButton(onClick = { chooseJournalDate(customEndDay ?: customStartDay) { customEndDay = it } }, modifier = Modifier.weight(1f)) {
                    Text("إلى: ${journalDateLabel(customEndDay)}")
                }
            }
            if (journalPeriod == "فترة مخصصة" && customStartDay != null && customEndDay != null && customEndDay!! < customStartDay!!) {
                Text("تاريخ النهاية يجب أن يكون بعد تاريخ البداية.", color = FinanceColors.Expense, style = MaterialTheme.typography.bodySmall)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("الكل") + rows.map { it.currencyCode }.distinct().sorted()) { value ->
                    FilterChip(selected = journalCurrency == value, onClick = { journalCurrency = value }, label = { Text(if (value == "الكل") "كل العملات" else value) })
                }
            }
            FinanceAccountFilter(accounts, journalAccount) { journalAccount = it }
            FinanceSortControls(journalSort) { journalSort = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { journalSummary = !journalSummary }) { Text(if (journalSummary) "إغلاق الحصيلة" else "حصيلة النتائج") }
            }
            if (search.isNotBlank() || kindFilter != "ALL" || categoryFilter != "الكل" || journalCurrency != "الكل" || journalPeriod != "الكل" || journalAccount != null || customStartDay != null || customEndDay != null) {
                TextButton(onClick = { search = ""; kindFilter = "ALL"; categoryFilter = "الكل"; journalCurrency = "الكل"; journalPeriod = "الكل"; journalAccount = null; customStartDay = null; customEndDay = null }) {
                    Icon(Icons.Default.Close, null); Text("مسح جميع الفلاتر")
                }
            }
        }
        if (journalSummary) item { AtelierJournalTotals(filteredRows) }
        if (filteredRows.isNotEmpty()) item {
            GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("تحديد العمليات للإرسال", fontWeight = FontWeight.Bold)
                        Text("${selectedRows.size} / ${filteredRows.size}", color = FinanceColors.PrimaryLight)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            selectedTransactionIds = if (selectedRows.size == filteredRows.size) selectedTransactionIds - filteredRows.map { it.id }.toSet()
                            else selectedTransactionIds + filteredRows.map { it.id }
                        }) { Text(if (selectedRows.size == filteredRows.size) "إلغاء تحديد النتائج" else "تحديد كل النتائج") }
                        TextButton(onClick = { selectedTransactionIds = emptySet() }, enabled = selectedRows.isNotEmpty()) { Text("مسح التحديد") }
                    }
                    if (selectedRows.isNotEmpty()) {
                        val totals = selectedRows.groupBy { it.currencyCode }.entries.joinToString(" · ") { (currency, items) ->
                            val total = items.fold(java.math.BigInteger.ZERO) { acc, row -> acc + java.math.BigInteger.valueOf(row.amountMinor) }
                            formatCurrencyMoney(total, currency)
                        }
                        Text("المحدد: ${selectedRows.size} عملية · $totals", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        GoldFormButton(onClick = {
                            val report = buildString {
                                appendLine("العمليات المحددة — MK Finance")
                                appendLine("عدد العمليات: ${selectedRows.size}")
                                appendLine("════════════════════════")
                                selectedRows.forEachIndexed { index, row ->
                                    appendLine("${index + 1}. ${row.note}")
                                    appendLine("التاريخ: " + java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale("ar")).apply { timeZone = com.malekfinance.FinanceTime.timeZone() }.format(java.util.Date(row.createdAt)))
                                    appendLine("النوع: ${com.malekfinance.FinanceTransactionLabels.arabic(row.kind)} · التصنيف: ${row.category}")
                                    appendLine("المبلغ: ${formatCurrencyMoney(row.amountMinor, row.currencyCode)}")
                                    val accountName = row.accountId?.let { id -> accounts.firstOrNull { it.id == id }?.name } ?: "بدون حساب"
                                    appendLine("الحساب: $accountName")
                                    if (index != selectedRows.lastIndex) appendLine("────────────────────────")
                                }
                            }
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "العمليات المحددة — MK Finance")
                                putExtra(Intent.EXTRA_TEXT, report)
                            }
                            context.startActivity(Intent.createChooser(send, "إرسال العمليات المحددة"))
                        }, modifier = Modifier.fillMaxWidth()) { Text("مشاركة العمليات المحددة") }
                    }
                }
            }
        }
        item {
            Text("ابحث بالوصف أو التصنيف أو المبلغ", color = FinanceColors.TextSecondary)
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("بحث في العمليات") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true
            )
        }
        item {
            FinanceKindFilter(rows.map { it.kind }, kindFilter.takeUnless { it == "ALL" }) { kindFilter = it ?: "ALL" }
        }
        if (categories.isNotEmpty()) {
            item {
                Text("التصنيف", color = FinanceColors.TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(selected = categoryFilter == "الكل", onClick = { categoryFilter = "الكل" }, label = { Text("الكل") })
                    }
                    items(categories) { value ->
                        FilterChip(selected = categoryFilter == value, onClick = { categoryFilter = value }, label = { Text(value) })
                    }
                }
            }
        }
        if (status != null) item { Text(status!!, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall) }
        if (filteredRows.isEmpty()) {
            item {
                SectionCard(
                    if (rows.isEmpty()) "لا توجد عمليات بعد" else "لا توجد نتائج مطابقة",
                    if (rows.isEmpty()) "أضف أول دخل أو مصروف من الرئيسية." else "غيّر عبارة البحث أو الفلاتر لعرض عمليات أخرى."
                )
            }
        } else {
            items(filteredRows, key = { it.id }) { row ->
                GoldFormCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface)
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Checkbox(checked = row.id in selectedTransactionIds, onCheckedChange = { checked ->
                                selectedTransactionIds = if (checked) selectedTransactionIds + row.id else selectedTransactionIds - row.id
                            })
                            Text("تحديد للإرسال", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
                        }
                        if (editingId == row.id) {
                            Text("تعديل العملية", fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = editKind == "EXPENSE", onClick = { editKind = "EXPENSE" }, label = { Text("مصروف") })
                                FilterChip(selected = editKind == "INCOME", onClick = { editKind = "INCOME" }, label = { Text("دخل") })
                            }
                            OutlinedTextField(
                                value = editAmount,
                                onValueChange = { editAmount = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("المبلغ بعملة ${row.currencyCode}") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = editNote,
                                onValueChange = { editNote = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("الوصف") },
                                singleLine = true
                            )
                            Text("الحساب المرتبط (اختياري)", color = FinanceColors.TextSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item { FilterChip(selected = editAccountId == null, onClick = { editAccountId = null }, label = { Text("بدون حساب") }) }
                                items(accounts.filter { it.currencyCode == row.currencyCode }, key = { it.id }) { account ->
                                    FilterChip(selected = editAccountId == account.id, onClick = { editAccountId = account.id }, label = { Text("${account.name} · ${com.malekfinance.FinanceExportData.accountType(account)} · ${account.currencyCode} #${account.id}") })
                                }
                            }
                            Text("التصنيف", color = FinanceColors.TextSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(activeCategories.filter { com.malekfinance.FinanceCategoryPolicy.isCompatible(it.kind, editKind) }, key = { it.id }) { item ->
                                    FilterChip(
                                        selected = editCategory == item.name,
                                        onClick = { editCategory = item.name },
                                        label = { Text(item.name) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GoldFormButton(onClick = {
                                    val normalized = normalizeFinanceAmount(editAmount).replace('٫', '.').replace(',', '.').trim()
                                    val amountMinor = runCatching {
                                        normalized.toBigDecimalOrNull()?.movePointRight(2)?.longValueExact()
                                    }.getOrNull()
                                    when {
                                        amountMinor == null || amountMinor <= 0L -> status = "أدخل مبلغاً صحيحاً أكبر من صفر."
                                        editNote.isBlank() -> status = "لا يمكن حفظ وصف فارغ."
                                        editCategory.isBlank() -> status = "اختر تصنيفاً للعملية."
                                        activeCategories.none { it.name == editCategory && com.malekfinance.FinanceCategoryPolicy.isCompatible(it.kind, editKind) } -> status = "اختر تصنيفاً يناسب نوع العملية."
                                        else -> scope.launch {
                                            runCatching {
                                                com.malekfinance.FinanceTransactionOperations.update(db, row, amountMinor, editKind, editNote, editCategory.trim(), editAccountId)
                                            }.onSuccess {
                                                editingId = null
                                                status = "تم تحديث العملية."
                                            }.onFailure {
                                                status = "تعذر تحديث العملية. حاول مرة أخرى."
                                            }
                                        }
                                    }
                                }) { Text("حفظ التعديل") }
                                TextButton(onClick = { editingId = null }) { Text("إلغاء") }
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(java.text.SimpleDateFormat("EEEE، d MMM yyyy · HH:mm", java.util.Locale("ar")).format(row.createdAt),
                                        color = FinanceColors.Primary, style = MaterialTheme.typography.labelSmall)
                                    Text(row.note, fontWeight = FontWeight.SemiBold)
                                    val linkedAccountName = row.accountId?.let { id -> accounts.firstOrNull { it.id == id }?.name }
                                    Text(row.category + " • " + when (row.kind) { "INCOME" -> "دخل"; "EXPENSE" -> "مصروف"; "DEBT_RECEIVED" -> "استلام قرض"; "DEBT_ISSUED" -> "إقراض سلفة"; "SAVINGS_CONTRIBUTION" -> "مساهمة ادخار"; "SAVINGS_WITHDRAWAL" -> "سحب ادخار"; else -> "عملية" } + (linkedAccountName?.let { " • حساب: $it" } ?: ""), color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        (if (row.kind == "INCOME" || row.kind == "DEBT_RECEIVED" || row.kind == "SAVINGS_WITHDRAWAL") "+" else "−") + formatCurrencyMoney(row.amountMinor, row.currencyCode),
                                        color = if (row.kind == "INCOME" || row.kind == "DEBT_RECEIVED" || row.kind == "SAVINGS_WITHDRAWAL") FinanceColors.Income else FinanceColors.Expense,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (row.debtId == null && row.savingsGoalId == null && row.recurringIncomeRuleId == null && row.recurringExpenseRuleId == null && row.billId == null) {
                                    Column {
                                        TextButton(onClick = {
                                            editingId = row.id
                                            editAmount = java.math.BigDecimal.valueOf(row.amountMinor, 2).stripTrailingZeros().toPlainString()
                                            editNote = row.note
                                            editCategory = row.category
                                            editKind = row.kind
                                            status = null
                                        }) { Text("تعديل", color = FinanceColors.PrimaryLight) }
                                        TextButton(onClick = { pendingDeleteId = row.id }, enabled = !deleting) { Text("حذف", color = FinanceColors.Expense) }
                                    }
                                } else {
                                    Text(
                                        when { row.debtId != null -> "مرتبطة بدين؛ تُدار من قسم الديون"; row.savingsGoalId != null -> "مرتبطة بهدف ادخار؛ تُدار من قسم الادخار"; row.billId != null -> "فاتورة مدفوعة؛ تُدار من قسم الفواتير"; row.recurringExpenseRuleId != null -> "مصروف دوري؛ يُدار من قسم المصروفات المتكررة"; else -> "دخل دوري؛ يُدار من قسم الرواتب" },
                                        color = FinanceColors.TextSecondary,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceLandingScreen(db: FinanceDb, wallets: List<FinanceWallet>, activeCategories: List<com.malekfinance.FinanceCategory>, initialAccountId: Long? = null, startManualEntry: Boolean = false, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var transcript by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("عام") }
    var kind by rememberSaveable { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("اكتب العملية، ثم راجع كل التفاصيل قبل الحفظ.") }
    var hasDraft by rememberSaveable { mutableStateOf(false) }
    var isSavingDraft by remember { mutableStateOf(false) }
    var draftCreatedAt by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var hasTransferDraft by rememberSaveable { mutableStateOf(false) }
    var transferAmountText by rememberSaveable { mutableStateOf("") }
    var transferNote by rememberSaveable { mutableStateOf("") }
    var transferFromWalletId by rememberSaveable { mutableStateOf<Long?>(null) }
    var transferToWalletId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isTransferSaving by remember { mutableStateOf(false) }
    var hasDebtDraft by rememberSaveable { mutableStateOf(false) }
    var debtPersonDraft by rememberSaveable { mutableStateOf("") }
    var debtDescriptionDraft by rememberSaveable { mutableStateOf("") }
    var debtAmountDraft by rememberSaveable { mutableStateOf("") }
    var debtTypeDraft by rememberSaveable { mutableStateOf("OWED_BY_ME") }
    var debtWalletDraftId by rememberSaveable { mutableStateOf<Long?>(null) }
    var debtRecordCashMovement by rememberSaveable { mutableStateOf(true) }
    var debtIsCreditPurchase by rememberSaveable { mutableStateOf(false) }
    var debtCreditConfirmed by rememberSaveable { mutableStateOf(true) }
    var debtCreatedAt by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var isDebtSaving by remember { mutableStateOf(false) }
    var hasDebtPaymentDraft by rememberSaveable { mutableStateOf(false) }
    var debtPaymentDirection by rememberSaveable { mutableStateOf("OWED_BY_ME") }
    var debtPaymentAmountDraft by rememberSaveable { mutableStateOf("") }
    var debtPaymentDebtId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isDebtPaymentSaving by remember { mutableStateOf(false) }
    var hasSavingsDraft by rememberSaveable { mutableStateOf(false) }
    var savingsAmountDraft by rememberSaveable { mutableStateOf("") }
    var savingsGoalDraftId by rememberSaveable { mutableStateOf<Long?>(null) }
    var savingsDraftType by rememberSaveable { mutableStateOf("CONTRIBUTION") }
    var isSavingsSaving by remember { mutableStateOf(false) }
    var hasBillDraft by rememberSaveable { mutableStateOf(false) }
    var billDraftId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isBillSaving by remember { mutableStateOf(false) }
    val voiceDebts by db.debtDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val voiceAccounts by db.accountDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val voiceDebtPayments by db.debtPaymentDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val voiceBills by db.billDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val voiceSavingsGoals by db.savingsGoalDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val voiceSavingsEntries by db.savingsEntryDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val voiceNow = rememberFinanceClock()
    val initialAccount = voiceAccounts.firstOrNull { it.id == initialAccountId }
    var selectedWalletId by rememberSaveable { mutableStateOf<Long?>(wallets.firstOrNull { it.currencyCode == initialAccount?.currencyCode }?.id) }
    var selectedAccountId by rememberSaveable { mutableStateOf<Long?>(initialAccountId) }
    // Account-linked expenses require an explicit settlement choice; never guess that a
    // purchase is cash just because the recognizer returned an ordinary expense draft.
    var purchaseOnCredit by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var manualDebtPerson by rememberSaveable { mutableStateOf("") }
    var manualDebtType by rememberSaveable { mutableStateOf("OWED_BY_ME") }
    var manualDebtRecordCashMovement by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(selectedAccountId,kind) { purchaseOnCredit=null }
    val selectedWallet = wallets.firstOrNull { it.id == selectedWalletId } ?: wallets.firstOrNull()
    val compatibleCategories = activeCategories.filter {
        kind == null || kind == "DEBT" || com.malekfinance.FinanceCategoryPolicy.isCompatible(it.kind, kind!!)
    }

    LaunchedEffect(activeCategories, kind) {
        if (activeCategories.isNotEmpty() && activeCategories.none {
                it.name == category && (kind == null || kind == "DEBT" || com.malekfinance.FinanceCategoryPolicy.isCompatible(it.kind, kind!!))
            }) {
            category = activeCategories.firstOrNull {
                it.name == "عام" && (kind == null || kind == "DEBT" || com.malekfinance.FinanceCategoryPolicy.isCompatible(it.kind, kind!!))
            }?.name ?: activeCategories.firstOrNull {
                kind == null || kind == "DEBT" || com.malekfinance.FinanceCategoryPolicy.isCompatible(it.kind, kind!!)
            }?.name ?: "عام"
        }
    }

    LaunchedEffect(wallets) {
        if (selectedWalletId == null && wallets.isNotEmpty()) selectedWalletId = wallets.first().id
    }

    fun clearDebtPaymentDraft() {
        hasDebtPaymentDraft = false
        debtPaymentAmountDraft = ""
        debtPaymentDebtId = null
    }

    // A new mutation replaces the previous draft; read-only queries and amount
    // correction intentionally preserve it. Keep the reset shared by every route.
    fun clearDraftSelection() {
        purchaseOnCredit=null
        hasDraft = false
        hasTransferDraft = false
        hasDebtDraft = false
        clearDebtPaymentDraft()
        hasSavingsDraft = false
        hasBillDraft = false
        billDraftId = null
    }

    fun processRecognizedText(spoken: String) {
        if (isSavingDraft || isTransferSaving || isDebtSaving || isDebtPaymentSaving || isSavingsSaving || isBillSaving) return
        val parsed = VoiceTransactionParser.parse(spoken)
        if (parsed.command in setOf(
            VoiceCommandType.TRANSACTION, VoiceCommandType.CANCEL_DRAFT,
            VoiceCommandType.TRANSFER_DRAFT, VoiceCommandType.DEBT_CREATE_DRAFT,
            VoiceCommandType.DEBT_PAYMENT_DRAFT, VoiceCommandType.BILL_PAYMENT_DRAFT,
            VoiceCommandType.SAVINGS_CONTRIBUTION_DRAFT, VoiceCommandType.SAVINGS_WITHDRAWAL_DRAFT
        )) clearDraftSelection()
        transcript = spoken
        if (parsed.command == VoiceCommandType.CANCEL_DRAFT) {
            transcript = ""
            amount = ""
            description = ""
            kind = null
            category = "عام"
            hasDraft = false
            hasTransferDraft = false
            hasDebtDraft = false
            clearDebtPaymentDraft()
            hasSavingsDraft = false
            savingsAmountDraft = ""
            savingsGoalDraftId = null
            transferFromWalletId = null
            transferToWalletId = null
            debtWalletDraftId = null
            debtPersonDraft = ""
            debtDescriptionDraft = ""
            debtAmountDraft = ""
            transferAmountText = ""
            transferNote = ""
            status = "تم إلغاء المسودة بأمرك الصوتي دون حفظ أي عملية."
        } else if (parsed.command == VoiceCommandType.CORRECT_AMOUNT) {
            val corrected = parsed.amount?.let { raw ->
                runCatching {
                    normalizeFinanceAmount(raw).replace('٫', '.').replace(',', '.').toBigDecimalOrNull()
                }.getOrNull()
            }
            if (corrected == null || corrected <= java.math.BigDecimal.ZERO) {
                status = "لم أتعرف على مبلغ تصحيح صحيح أكبر من صفر."
            } else {
                val normalizedCorrection = corrected.stripTrailingZeros().toPlainString()
                when {
                    hasDraft -> amount = normalizedCorrection
                    hasTransferDraft -> transferAmountText = normalizedCorrection
                    hasDebtDraft -> debtAmountDraft = normalizedCorrection
                    hasDebtPaymentDraft -> debtPaymentAmountDraft = normalizedCorrection
                    hasSavingsDraft -> savingsAmountDraft = normalizedCorrection
                    hasBillDraft -> status = "مبلغ الفاتورة محفوظ في سجلها. عدّل الفاتورة من قسم الفواتير قبل الدفع."
                    else -> status = "لا توجد مسودة حالية لتصحيح مبلغها. ابدأ بإدخال عملية أولاً."
                }
                if (!hasBillDraft && (hasDraft || hasTransferDraft || hasDebtDraft || hasDebtPaymentDraft || hasSavingsDraft)) {
                    status = "تم تحديث مبلغ المسودة إلى " + normalizedCorrection + ". راجع بقية التفاصيل قبل التأكيد."
                }
            }
        } else if (parsed.command == VoiceCommandType.DEBT_PAYMENT_DRAFT) {
            hasDraft = false
            hasTransferDraft = false
            hasDebtDraft = false
            hasSavingsDraft = false
            clearDebtPaymentDraft()
            hasBillDraft = false
            amount = ""
            description = ""
            kind = null
            hasDebtPaymentDraft = true
            debtPaymentDirection = parsed.debtPaymentDirection.orEmpty()
            debtPaymentAmountDraft = parsed.amount.orEmpty()
            debtPaymentDebtId = voiceDebts.firstOrNull { debt ->
                debt.debtType == debtPaymentDirection && (selectedAccountId == null || debt.accountId == selectedAccountId) &&
                    spoken.contains(debt.personName, ignoreCase = true) &&
                    com.malekfinance.FinanceDebtPolicy.outstanding(debt.principalMinor, voiceDebtPayments.filter { it.debtId == debt.id }).signum() > 0
            }?.id ?: voiceDebts.firstOrNull { debt ->
                selectedAccountId != null && debt.accountId == selectedAccountId && debt.debtType == debtPaymentDirection &&
                    com.malekfinance.FinanceDebtPolicy.outstanding(debt.principalMinor, voiceDebtPayments.filter { it.debtId == debt.id }).signum() > 0
            }?.id
            status = "اختر الدين الصحيح وراجع مبلغ الدفعة. لن يتم السداد أو التحصيل إلا بعد التأكيد."
        } else if (parsed.command == VoiceCommandType.BILL_PAYMENT_DRAFT) {
            hasDraft = false
            hasTransferDraft = false
            hasDebtDraft = false
            hasSavingsDraft = false
            amount = ""
            clearDebtPaymentDraft()
            description = ""
            kind = null
            hasBillDraft = true
            billDraftId = voiceBills.firstOrNull {
                it.isActive && com.malekfinance.FinanceBillPolicy.isDue(it.nextDueAt, System.currentTimeMillis()) &&
                    spoken.contains(it.title, ignoreCase = true)
            }?.id
            status = "اختر الفاتورة وراجع المبلغ وموعد الاستحقاق. لن يتم تسجيل الدفع إلا بعد التأكيد."
        } else if (parsed.command == VoiceCommandType.SAVINGS_CONTRIBUTION_DRAFT ||
            parsed.command == VoiceCommandType.SAVINGS_WITHDRAWAL_DRAFT) {
            hasDraft = false
            hasTransferDraft = false
            hasDebtDraft = false
            transferAmountText = ""
            clearDebtPaymentDraft()
            transferNote = ""
            transferFromWalletId = null
            transferToWalletId = null
            debtPersonDraft = ""
            debtDescriptionDraft = ""
            debtAmountDraft = ""
            debtWalletDraftId = null
            amount = ""
            description = ""
            kind = null
            hasSavingsDraft = true
            savingsDraftType = if (parsed.command == VoiceCommandType.SAVINGS_CONTRIBUTION_DRAFT) "CONTRIBUTION" else "WITHDRAWAL"
            savingsAmountDraft = parsed.amount.orEmpty()
            savingsGoalDraftId = voiceSavingsGoals.firstOrNull { spoken.contains(it.name, ignoreCase = true) }?.id
            status = "راجع هدف الادخار والمبلغ. لن يتم تسجيل المساهمة أو السحب إلا بعد التأكيد."
        } else if (parsed.command == VoiceCommandType.DEBT_CREATE_DRAFT) {
            hasDraft = false
            hasTransferDraft = false
            hasSavingsDraft = false
            clearDebtPaymentDraft()
            savingsAmountDraft = ""
            savingsGoalDraftId = null
            transferAmountText = ""
            transferNote = ""
            transferFromWalletId = null
            transferToWalletId = null
            amount = ""
            description = ""
            kind = null
            hasDebtDraft = true
            debtPersonDraft = parsed.debtPersonName.orEmpty()
            debtDescriptionDraft = if (parsed.isCreditPurchase && parsed.description == "شراء آجل: قات") "شراء آجل: مشتريات" else parsed.description
            debtAmountDraft = parsed.amount.orEmpty()
            debtTypeDraft = parsed.debtType ?: "OWED_BY_ME"
            debtWalletDraftId = selectedWallet?.id
            debtIsCreditPurchase = parsed.isCreditPurchase
            debtCreditConfirmed = !parsed.requiresDebtClarification
            debtRecordCashMovement = !parsed.isCreditPurchase
            debtCreatedAt = com.malekfinance.FinanceTime.calendar().apply { add(java.util.Calendar.DAY_OF_YEAR, parsed.relativeDayOffset ?: 0) }.timeInMillis
            status = if (parsed.isCreditPurchase) "راجع الاسم الكامل والمبلغ واليوم والوقت. هذه مسودة شراء بالدين دون حركة نقدية؛ الوقت الافتراضي وقت إدخال العبارة." else "راجع اسم الشخص واتجاه الدين والمبلغ والمحفظة. لن يُسجّل الدين إلا بعد التأكيد."
        } else if (parsed.command == VoiceCommandType.TRANSFER_DRAFT) {
            hasDraft = false
            clearDebtPaymentDraft()
            amount = ""
            description = ""
            kind = null
            hasDebtDraft = false
            hasSavingsDraft = false
            savingsAmountDraft = ""
            savingsGoalDraftId = null
            debtPersonDraft = ""
            debtDescriptionDraft = ""
            debtAmountDraft = ""
            hasTransferDraft = true
            transferAmountText = parsed.amount.orEmpty()
            transferNote = spoken
            val parties = com.malekfinance.FinanceVoiceDraftPolicy.transferParties(spoken, wallets)
            transferFromWalletId = parties.first
            transferToWalletId = parties.second
            status = "راجع محفظة المصدر والوجهة والمبلغ. لن يتم التحويل إلا بعد ضغط زر التأكيد."
        } else if (parsed.command != VoiceCommandType.TRANSACTION) {
            // Read-only voice queries must not silently discard an unconfirmed draft.
            scope.launch {
                val wallet = selectedWallet
                if (wallet == null) {
                    status = "أنشئ محفظة أولاً حتى أستطيع قراءة بياناتك المالية."
                } else {
                    runCatching {
                        val walletTransactions = db.dao().forWallet(wallet.id)
                        val transfers = db.transferDao().forWallet(wallet.id)
                        when (parsed.command) {
                            VoiceCommandType.BALANCE_QUERY -> {
                                val balance = com.malekfinance.FinanceLedger.calculateBalance(wallet, walletTransactions, transfers)
                                "رصيد " + wallet.name + ": " + com.malekfinance.FinanceMoney.format(balance, wallet.currencyCode)
                            }
                            VoiceCommandType.SPENDING_QUERY -> {
                                val result = VoiceQueryEngine.calculate(
                                    walletTransactions, "EXPENSE", wallet.id, wallet.currencyCode,
                                    parsed.queryPeriod, category = parsed.category.takeIf { it != "عام" }
                                )
                                "مصروفات " + (parsed.category.takeIf { it != "عام" }?.let { "تصنيف " + it + " في " } ?: "في ") +
                                    wallet.name + " خلال الفترة المطلوبة: " + VoiceQueryEngine.formatAmount(result)
                            }
                            VoiceCommandType.INCOME_QUERY -> {
                                val result = VoiceQueryEngine.calculate(
                                    walletTransactions, "INCOME", wallet.id, wallet.currencyCode,
                                    parsed.queryPeriod, category = parsed.category.takeIf { it != "عام" }
                                )
                                "الدخل " + (parsed.category.takeIf { it != "عام" }?.let { "من تصنيف " + it + " في " } ?: "في ") +
                                    wallet.name + " خلال الفترة المطلوبة: " + VoiceQueryEngine.formatAmount(result)
                            }
                            VoiceCommandType.SUMMARY_QUERY -> {
                                val income = VoiceQueryEngine.calculate(walletTransactions, "INCOME", wallet.id, wallet.currencyCode, parsed.queryPeriod)
                                val expense = VoiceQueryEngine.calculate(walletTransactions, "EXPENSE", wallet.id, wallet.currencyCode, parsed.queryPeriod)
                                "ملخص " + wallet.name + ": الدخل " + VoiceQueryEngine.formatAmount(income) + "، المصروف " + VoiceQueryEngine.formatAmount(expense)
                            }
                            VoiceCommandType.RECENT_TRANSACTIONS_QUERY -> {
                                val transactionItems = walletTransactions.map { item ->
                                    item.createdAt to run {
                                        val kindLabel = when (item.kind) {
                                            "INCOME" -> "دخل"
                                            "EXPENSE" -> "مصروف"
                                            "DEBT_ISSUED" -> "إقراض"
                                            "DEBT_RECEIVED" -> "قرض مستلم"
                                            "SAVINGS_CONTRIBUTION" -> "ادخار"
                                            "SAVINGS_WITHDRAWAL" -> "سحب من الادخار"
                                            else -> item.kind
                                        }
                                        kindLabel + " " + java.math.BigDecimal.valueOf(item.amountMinor, 2).toPlainString() +
                                            " " + item.currencyCode + " — " + item.note
                                    }
                                }
                                val transferItems = transfers.map { transfer ->
                                    transfer.createdAt to run {
                                        val outgoing = transfer.fromWalletId == wallet.id
                                        val otherWalletId = if (outgoing) transfer.toWalletId else transfer.fromWalletId
                                        val otherWalletName = wallets.firstOrNull { it.id == otherWalletId }?.name ?: "محفظة أخرى"
                                        (if (outgoing) "تحويل صادر إلى " else "تحويل وارد من ") + otherWalletName +
                                            " بمبلغ " + java.math.BigDecimal.valueOf(transfer.amountMinor, 2).toPlainString() +
                                            " " + transfer.currencyCode
                                    }
                                }
                                val recent = (transactionItems + transferItems).sortedByDescending { it.first }.take(5)
                                if (recent.isEmpty()) "لا توجد عمليات مسجلة في " + wallet.name + "."
                                else "آخر العمليات في " + wallet.name + ": " + recent.joinToString("؛ ") { it.second }
                            }
                            VoiceCommandType.DEBT_OWED_BY_ME_QUERY, VoiceCommandType.DEBT_OWED_TO_ME_QUERY -> {
                                val debtType = if (parsed.command == VoiceCommandType.DEBT_OWED_BY_ME_QUERY) "OWED_BY_ME" else "OWED_TO_ME"
                                val allDebts = db.debtDao().observeAll().first()
                                val allPayments = db.debtPaymentDao().observeAll().first()
                                val outstanding = allDebts.filter {
                                    it.walletId == wallet.id && it.currencyCode == wallet.currencyCode && it.debtType == debtType &&
                                        (parsed.debtPersonName == null || it.personName.contains(parsed.debtPersonName, ignoreCase = true))
                                }.fold(java.math.BigInteger.ZERO) { sum, debt ->
                                    sum.add(com.malekfinance.FinanceDebtPolicy.outstanding(
                                        debt.principalMinor, allPayments.filter { it.debtId == debt.id }
                                    ))
                                }
                                val amountText = java.math.BigDecimal(outstanding, 2).toPlainString() + " " + wallet.currencyCode
                                if (debtType == "OWED_BY_ME") "المتبقي عليك من الديون" + (parsed.debtPersonName?.let { " لـ " + it } ?: "") + " في " + wallet.name + ": " + amountText
                                else "المبالغ المستحقة لك" + (parsed.debtPersonName?.let { " لدى " + it } ?: "") + " في " + wallet.name + ": " + amountText
                            }
                            VoiceCommandType.SAVINGS_BALANCE_QUERY -> {
                                val goals = db.savingsGoalDao().observeAll().first()
                                val entries = db.savingsEntryDao().observeAll().first()
                                val saved = goals.filter { it.walletId == wallet.id && it.currencyCode == wallet.currencyCode }
                                    .fold(java.math.BigInteger.ZERO) { sum, goal ->
                                        sum.add(com.malekfinance.FinanceSavingsPolicy.balance(entries.filter { it.goalId == goal.id }).max(java.math.BigInteger.ZERO))
                                    }
                                "إجمالي مدخراتك في " + wallet.name + ": " + java.math.BigDecimal(saved, 2).toPlainString() + " " + wallet.currencyCode
                            }
                            VoiceCommandType.UPCOMING_BILLS_QUERY -> {
                                val bills = db.billDao().observeAll().first()
                                    .filter { it.isActive && it.walletId == wallet.id && it.currencyCode == wallet.currencyCode }
                                    .sortedBy { it.nextDueAt }
                                    .take(5)
                                if (bills.isEmpty()) "لا توجد فواتير نشطة في " + wallet.name + "."
                                else "الفواتير القادمة في " + wallet.name + ": " + bills.joinToString("؛ ") {
                                    it.title + "، " + java.math.BigDecimal.valueOf(it.amountMinor, 2).toPlainString() + " " +
                                        it.currencyCode + "، الاستحقاق " + com.malekfinance.FinanceBillPolicy.formatLocalDate(it.nextDueAt)
                                }
                            }
                            VoiceCommandType.BUDGET_STATUS_QUERY -> {
                                val window = com.malekfinance.FinanceBudgetPolicy.monthWindow(System.currentTimeMillis())
                                val budgets = db.budgetDao().observeAll().first()
                                    .filter { it.currencyCode == wallet.currencyCode && it.periodKey == window.periodKey }
                                val allTransactions = db.dao().observe().first()
                                if (budgets.isEmpty()) "لا توجد ميزانيات شهرية نشطة بعملة " + wallet.currencyCode + "."
                                else budgets.joinToString("؛ ") { budget ->
                                    val spent = com.malekfinance.FinanceBudgetPolicy.calculateSpent(
                                        budget, allTransactions, window.startMillis, window.endExclusiveMillis
                                    )
                                    val remaining = java.math.BigInteger.valueOf(budget.limitMinor).subtract(spent)
                                    budget.categoryName + ": صُرف " + java.math.BigDecimal(spent, 2).toPlainString() +
                                        "، المتبقي " + java.math.BigDecimal(remaining, 2).toPlainString() + " " + wallet.currencyCode
                                }
                            }
                            VoiceCommandType.TRANSACTION, VoiceCommandType.CANCEL_DRAFT, VoiceCommandType.CORRECT_AMOUNT, VoiceCommandType.TRANSFER_DRAFT, VoiceCommandType.DEBT_CREATE_DRAFT, VoiceCommandType.DEBT_PAYMENT_DRAFT, VoiceCommandType.SAVINGS_CONTRIBUTION_DRAFT, VoiceCommandType.SAVINGS_WITHDRAWAL_DRAFT, VoiceCommandType.BILL_PAYMENT_DRAFT -> ""
                        }
                    }.onSuccess { status = it }
                        .onFailure { status = "تعذر قراءة الملخص المالي من قاعدة البيانات. حاول مرة أخرى." }
                }
            }
        } else {
            // A newly parsed transaction replaces any older, unconfirmed special draft.
            clearDebtPaymentDraft()
            hasTransferDraft = false
            hasDebtDraft = false
            hasDebtPaymentDraft = false
            debtPaymentAmountDraft = ""
            debtPaymentDebtId = null
            hasSavingsDraft = false
            savingsAmountDraft = ""
            savingsGoalDraftId = null
            transferAmountText = ""
            transferNote = ""
            transferFromWalletId = null
            transferToWalletId = null
            debtPersonDraft = ""
            debtDescriptionDraft = ""
            debtAmountDraft = ""
            debtWalletDraftId = null
            amount = parsed.amount.orEmpty()
            description = parsed.description
            kind = parsed.kind
            draftCreatedAt = parsed.relativeDayOffset?.let { offset ->
                com.malekfinance.FinanceTime.calendar().apply { add(java.util.Calendar.DAY_OF_YEAR, offset) }.timeInMillis
            } ?: System.currentTimeMillis()
            category = activeCategories.firstOrNull {
                it.name == parsed.category && (parsed.kind == null || com.malekfinance.FinanceCategoryPolicy.isCompatible(it.kind, parsed.kind))
            }?.name ?: activeCategories.firstOrNull {
                it.name == "عام" && (parsed.kind == null || com.malekfinance.FinanceCategoryPolicy.isCompatible(it.kind, parsed.kind))
            }?.name ?: activeCategories.firstOrNull {
                parsed.kind == null || com.malekfinance.FinanceCategoryPolicy.isCompatible(it.kind, parsed.kind)
            }?.name ?: "عام"
            hasDraft = true
            status = when {
                parsed.amount == null && parsed.kind == null -> "لم أتعرف على المبلغ أو نوع العملية. أكمل البيانات وحدد صرف أو دخل أو دين."
                parsed.amount == null -> "حدد المبلغ قبل الحفظ."
                parsed.kind == null -> "لم يتضح هل هي عملية صرف أم دخل. اختر النوع بنفسك."
                else -> "راجع المبلغ والنوع والوصف والتصنيف. لن تُحفظ العملية قبل تأكيدك."
            }
        }
    }

    fun cancelVoiceDraft() {
        if (isSavingDraft || isTransferSaving || isDebtSaving || isDebtPaymentSaving || isSavingsSaving || isBillSaving) return
        clearDraftSelection()
        transcript = ""
        amount = ""
        description = ""
        kind = null
        category = "عام"
        manualDebtPerson = ""
        manualDebtType = "OWED_BY_ME"
        manualDebtRecordCashMovement = false
        draftCreatedAt = System.currentTimeMillis()
        hasDraft = false
        hasTransferDraft = false
        hasDebtDraft = false
        clearDebtPaymentDraft()
        hasSavingsDraft = false
        savingsAmountDraft = ""
        savingsGoalDraftId = null
        hasBillDraft = false
        billDraftId = null
        transferAmountText = ""
        transferNote = ""
        debtPersonDraft = ""
        debtDescriptionDraft = ""
        debtAmountDraft = ""
        debtWalletDraftId = null
        transferFromWalletId = null
        transferToWalletId = null
        debtRecordCashMovement = true
        status = "تم إلغاء المسودة دون حفظ أي عملية."
    }

    fun saveReviewedDraft() {
        if (isSavingDraft || hasTransferDraft || hasDebtDraft || hasDebtPaymentDraft || hasSavingsDraft || hasBillDraft) return
        val normalized = normalizeFinanceAmount(amount).replace('٫', '.').replace(',', '.').trim()
        val minor = runCatching { normalized.toBigDecimalOrNull()?.movePointRight(2)?.longValueExact() }.getOrNull()
        val selectedKind = kind
        if (minor == null || minor <= 0L) {
            status = "أدخل مبلغاً صحيحاً أكبر من صفر."
            return
        }
        if (selectedKind == null) {
            status = "اختر نوع العملية: دخل أو مصروف."
            return
        }
        val resolvedCategory = if (selectedKind == "DEBT") "دين" else activeCategories.firstOrNull {
            it.name == category && com.malekfinance.FinanceCategoryPolicy.isCompatible(it.kind, selectedKind)
        }?.name ?: activeCategories.firstOrNull {
            it.name == "عام" && com.malekfinance.FinanceCategoryPolicy.isCompatible(it.kind, selectedKind)
        }?.name ?: activeCategories.firstOrNull {
            com.malekfinance.FinanceCategoryPolicy.isCompatible(it.kind, selectedKind)
        }?.name ?: "عام"
        val wallet = selectedWallet
        if (wallet == null) {
            status = "أنشئ محفظة أولاً من قسم مالي."
            return
        }
        val linkedAccount = voiceAccounts.firstOrNull { it.id == selectedAccountId }
        if (selectedAccountId != null && linkedAccount == null) {
            status = "انتظر تحميل الحساب المحدد أو اختر حساباً صالحاً؛ لن تُحفظ العملية دون رابط الحساب."
            return
        }
        if (linkedAccount != null && linkedAccount.currencyCode != wallet.currencyCode) {
            status = "اختر محفظة بعملة ${linkedAccount.currencyCode} حتى تُسجّل العملية في حساب ${linkedAccount.name}."
            return
        }
        val resolvedDescription = description.trim().ifBlank {
            transcript.trim().ifBlank { resolvedCategory }
        }
        val saveTimestamp = draftCreatedAt
        if (selectedKind == "DEBT") {
            val person = linkedAccount?.name ?: manualDebtPerson.trim()
            if (person.isBlank()) {
                status = "اكتب اسم الشخص أو الجهة المرتبطة بالدين أو اختر حساباً موجوداً."
                return
            }
            val selectedDebtType = manualDebtType
            val shouldRecordCashMovement = manualDebtRecordCashMovement
            isSavingDraft = true
            scope.launch {
                runCatching {
                    com.malekfinance.FinanceDebtOperations.create(
                        db = db,
                        personName = person,
                        description = resolvedDescription,
                        debtType = selectedDebtType,
                        principalMinor = minor,
                        walletId = wallet.id,
                        recordCashMovement = shouldRecordCashMovement,
                        createdAt = saveTimestamp,
                        accountType = linkedAccount?.accountType
                    )
                }.onSuccess {
                    transcript = ""
                    amount = ""
                    description = ""
                    kind = null
                    category = "عام"
                    manualDebtPerson = ""
                    manualDebtType = "OWED_BY_ME"
                    manualDebtRecordCashMovement = false
                    draftCreatedAt = System.currentTimeMillis()
                    hasDraft = false
                    status = if (shouldRecordCashMovement) "تم تسجيل الدين وتحديث رصيد المحفظة وفق اتجاهه." else "تم تسجيل الدين كمستحق دون حركة نقدية في المحفظة."
                    purchaseOnCredit = null
                }.onFailure {
                    status = if (it is com.malekfinance.InsufficientWalletFundsException) {
                        "رصيد المحفظة لا يكفي لإقراض هذا المبلغ."
                    } else {
                        "تعذر تسجيل الدين؛ لم يتم حفظ أي جزء من العملية."
                    }
                }
                isSavingDraft = false
            }
            return
        }
        if (selectedKind == "EXPENSE" && linkedAccount != null && purchaseOnCredit == null) {
            status = "هل دفعت نقداً أم اشتريت على الحساب؟ اختر طريقة السداد قبل التأكيد."
            return
        }
        if (selectedKind == "EXPENSE" && purchaseOnCredit == true && linkedAccount == null) {
            status = "اختر حساب البائع أو أنشئه من الحسابات أولاً حتى يُسجل المستحق على هويته الصحيحة."
            return
        }
        val saveOnCredit = selectedKind == "EXPENSE" && purchaseOnCredit == true
        isSavingDraft = true
        scope.launch {
            runCatching {
                if (saveOnCredit) {
                    com.malekfinance.FinanceCreditPurchaseOperations.create(db,linkedAccount!!.id,wallet.id,minor,
                        resolvedDescription,resolvedCategory,saveTimestamp)
                } else db.dao().insert(
                    FinanceTransaction(
                        amountMinor = minor,
                        kind = selectedKind,
                        note = resolvedDescription,
                        category = resolvedCategory,
                        walletId = wallet.id,
                        currencyCode = wallet.currencyCode,
                        accountId = linkedAccount?.id,
                        createdAt = saveTimestamp
                    )
                )
            }.onSuccess {
                transcript = ""
                amount = ""
                description = ""
                kind = null
                category = "عام"
                draftCreatedAt = System.currentTimeMillis()
                hasDraft = false
                if (saveOnCredit) {
                    status = "تم تسجيل الشراء على الحساب؛ لم تُخصم أموال من المحفظة."
                } else status = "تم حفظ العملية في ${wallet.name}."
                purchaseOnCredit=null
            }.onFailure {
                status = "تعذر حفظ العملية. بيانات المسودة ما زالت موجودة؛ حاول مجدداً."
            }
            isSavingDraft = false
        }
    }

    fun confirmVoiceTransfer() {
        if (isTransferSaving) return
        val source = wallets.firstOrNull { it.id == transferFromWalletId }
        val destination = wallets.firstOrNull { it.id == transferToWalletId }
        val minor = runCatching {
            normalizeFinanceAmount(transferAmountText).replace('٫', '.').replace(',', '.').toBigDecimalOrNull()
                ?.movePointRight(2)?.longValueExact()
        }.getOrNull()
        if (source == null || destination == null) {
            status = "اختر محفظة مصدر ومحفظة وجهة قبل التأكيد."
            return
        }
        if (source.id == destination.id) {
            status = "يجب أن تكون محفظة الوجهة مختلفة عن محفظة المصدر."
            return
        }
        if (minor == null || minor <= 0L) {
            status = "أدخل مبلغ تحويل صحيحاً أكبر من صفر."
            return
        }
        isTransferSaving = true
        scope.launch {
            runCatching {
                com.malekfinance.FinanceTransferOperations.transfer(
                    db, source.id, destination.id, minor, transferNote
                )
            }.onSuccess {
                hasTransferDraft = false
                transferAmountText = ""
                transferNote = ""
                transferFromWalletId = null
                transferToWalletId = null
                transcript = ""
                amount = ""
                description = ""
                kind = null
                hasDraft = false
                status = "تم التحويل بنجاح من " + source.name + " إلى " + destination.name + "."
            }.onFailure {
                status = if (it is com.malekfinance.InsufficientWalletFundsException) {
                    "الرصيد المتاح في محفظة المصدر غير كافٍ لهذا التحويل."
                } else {
                    "تعذر تنفيذ التحويل: تحقق من العملة والمبلغ والمحفظتين."
                }
            }
            isTransferSaving = false
        }
    }

    fun confirmVoiceDebt() {
        if (isDebtSaving || (debtIsCreditPurchase && !debtCreditConfirmed)) return
        val wallet = wallets.firstOrNull { it.id == debtWalletDraftId }
        val requestedAccount = voiceAccounts.firstOrNull { it.id == selectedAccountId }
        if (requestedAccount != null && wallet?.currencyCode != requestedAccount.currencyCode) {
            status = "اختر محفظة بعملة ${requestedAccount.currencyCode} حتى يُربط الدين بحساب ${requestedAccount.name}."
            return
        }
        val linkedAccount = requestedAccount
        val person = linkedAccount?.name ?: debtPersonDraft.trim()
        val minor = runCatching {
            normalizeFinanceAmount(debtAmountDraft).replace('٫', '.').replace(',', '.').toBigDecimalOrNull()
                ?.movePointRight(2)?.longValueExact()
        }.getOrNull()
        when {
            person.isBlank() -> status = "اكتب اسم الشخص أو الجهة المرتبطة بالدين."
            wallet == null -> status = "اختر محفظة لتحديد عملة الدين."
            minor == null || minor <= 0L -> status = "أدخل مبلغ الدين صحيحاً وأكبر من صفر."
            else -> {
                isDebtSaving = true
                scope.launch {
                    runCatching {
                        com.malekfinance.FinanceDebtOperations.create(
                            db = db,
                            personName = person,
                            description = debtDescriptionDraft,
                            debtType = if (debtIsCreditPurchase) "OWED_BY_ME" else debtTypeDraft,
                            principalMinor = minor,
                            walletId = wallet.id,
                            recordCashMovement = if (debtIsCreditPurchase) false else debtRecordCashMovement,
                            createdAt = debtCreatedAt,
                            accountType = linkedAccount?.accountType ?: if (debtIsCreditPurchase) "BUSINESS" else "PERSON"
                        )
                    }.onSuccess {
                        hasDebtDraft = false
                        debtPersonDraft = ""
                        debtDescriptionDraft = ""
                        debtAmountDraft = ""
                        debtWalletDraftId = null
                        transcript = ""
                        status = if (debtRecordCashMovement) {
                            "تم تسجيل الدين وحركة المحفظة معاً."
                        } else {
                            "تم تسجيل الدين دون تعديل رصيد المحفظة."
                        }
                    }.onFailure {
                        status = if (it is com.malekfinance.InsufficientWalletFundsException) {
                            "رصيد المحفظة لا يكفي لإقراض هذا المبلغ."
                        } else {
                            "تعذر تسجيل الدين؛ لم يتم حفظ أي جزء من العملية."
                        }
                    }
                    isDebtSaving = false
                }
            }
        }
    }

    fun confirmVoiceDebtPayment() {
        if (isDebtPaymentSaving) return
        val debt = voiceDebts.firstOrNull { it.id == debtPaymentDebtId && it.debtType == debtPaymentDirection }
        val minor = runCatching {
            normalizeFinanceAmount(debtPaymentAmountDraft).replace('٫', '.').replace(',', '.').toBigDecimalOrNull()
                ?.movePointRight(2)?.longValueExact()
        }.getOrNull()
        val outstanding = debt?.let {
            com.malekfinance.FinanceDebtPolicy.outstanding(
                it.principalMinor, voiceDebtPayments.filter { payment -> payment.debtId == it.id }
            )
        }
        when {
            debt == null -> status = "اختر ديناً قائماً من القائمة قبل التأكيد."
            minor == null || minor <= 0L -> status = "أدخل مبلغ دفعة صحيحاً أكبر من صفر."
            outstanding == null || outstanding.signum() <= 0 -> status = "هذا الدين مسدد بالكامل؛ سجّل المبلغ الجديد كدين مستقل."
            else -> {
                isDebtPaymentSaving = true
                scope.launch {
                    runCatching { com.malekfinance.FinanceDebtPaymentOperations.applyPayment(db, debt.id, minor) }
                        .onSuccess {
                            hasDebtPaymentDraft = false
                            debtPaymentAmountDraft = ""
                            debtPaymentDebtId = null
                            transcript = ""
                            val excess = java.math.BigInteger.valueOf(minor).subtract(outstanding).max(java.math.BigInteger.ZERO)
                            status = if (excess.signum() > 0) {
                                "تمت تسوية الدين، وسُجل الفرق (${formatCurrencyMoney(excess, debt.currencyCode)}) كرصيد جديد بالاتجاه المعاكس."
                            } else if (debtPaymentDirection == "OWED_BY_ME") {
                                "تم تسجيل سداد الدفعة وربطها بالمحفظة والدين."
                            } else {
                                "تم تسجيل تحصيل الدفعة وربطها بالمحفظة والدين."
                            }
                        }
                        .onFailure {
                            status = if (it is com.malekfinance.InsufficientWalletFundsException) "رصيد المحفظة لا يكفي لإتمام سداد الدين." else "تعذر تسجيل الدفعة؛ لم يُحفظ أي جزء منها. تحقق من المتبقي وحاول مجدداً."
                        }
                    isDebtPaymentSaving = false
                }
            }
        }
    }

    fun confirmVoiceSavings() {
        if (isSavingsSaving) return
        val goal = voiceSavingsGoals.firstOrNull { it.id == savingsGoalDraftId }
        val minor = runCatching {
            normalizeFinanceAmount(savingsAmountDraft).replace('٫', '.').replace(',', '.').toBigDecimalOrNull()
                ?.movePointRight(2)?.longValueExact()
        }.getOrNull()
        if (goal == null) {
            status = "اختر هدف الادخار المرتبط بهذه العملية."
            return
        }
        if (minor == null || minor <= 0L) {
            status = "أدخل مبلغاً صحيحاً أكبر من صفر."
            return
        }
        isSavingsSaving = true
        scope.launch {
            runCatching {
                if (savingsDraftType == "CONTRIBUTION") {
                    com.malekfinance.FinanceSavingsOperations.contribute(db, goal.id, minor)
                } else {
                    com.malekfinance.FinanceSavingsOperations.withdraw(db, goal.id, minor)
                }
            }.onSuccess {
                hasSavingsDraft = false
                savingsAmountDraft = ""
                savingsGoalDraftId = null
                transcript = ""
                status = if (savingsDraftType == "CONTRIBUTION") {
                    "تمت إضافة المساهمة إلى هدف " + goal.name + " وتحديث المحفظة."
                } else {
                    "تم تسجيل السحب من هدف " + goal.name + " وإعادة المبلغ للمحفظة."
                }
            }.onFailure {
                status = when {
                    it is com.malekfinance.InsufficientWalletFundsException -> "رصيد المحفظة لا يكفي لهذه المساهمة."
                    savingsDraftType == "CONTRIBUTION" -> "المساهمة تتجاوز المتبقي من الهدف أو تعذر حفظها."
                    else -> "السحب يتجاوز رصيد الادخار المتاح أو تعذر حفظه."
                }
            }
            isSavingsSaving = false
        }
    }

    fun confirmVoiceBillPayment() {
        if (isBillSaving) return
        val bill = voiceBills.firstOrNull { it.id == billDraftId }
        if (bill == null) {
            status = "اختر فاتورة نشطة قبل التأكيد."
            return
        }
        if (!bill.isActive) {
            status = "هذه الفاتورة غير نشطة."
            return
        }
        if (!com.malekfinance.FinanceBillPolicy.isDue(bill.nextDueAt, System.currentTimeMillis())) {
            status = "لم يحِن موعد استحقاق هذه الفاتورة بعد."
            return
        }
        isBillSaving = true
        scope.launch {
            runCatching { com.malekfinance.FinanceBillOperations.pay(db, bill.id) }
                .onSuccess {
                    hasBillDraft = false
                    billDraftId = null
                    transcript = ""
                    status = "تم تأكيد دفع فاتورة " + bill.title + " وتسجيل المصروف."
                }
                .onFailure {
                    status = if (it is com.malekfinance.InsufficientWalletFundsException) {
                        "رصيد المحفظة لا يكفي لدفع هذه الفاتورة."
                    } else {
                        "تعذر الدفع؛ ربما سُددت هذه الدورة بالفعل أو حدث خطأ. لم يتم اعتماد دفع جزئي."
                    }
                }
            isBillSaving = false
        }
    }

    // HORIZON_PRESENTATION: original parsing, validation and save callbacks above are unchanged.
    var manualRequested by rememberSaveable { mutableStateOf(startManualEntry) }
    LaunchedEffect(initialAccountId, startManualEntry) {
        selectedAccountId = initialAccountId
        manualRequested = startManualEntry
    }
    LaunchedEffect(initialAccountId, voiceAccounts, wallets) {
        val account = voiceAccounts.firstOrNull { it.id == initialAccountId }
        if (account != null) wallets.firstOrNull { it.currencyCode == account.currencyCode }?.let { selectedWalletId = it.id }
    }
    val assistantListState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(transcript, status) {
        if (transcript.isNotBlank()) assistantListState.animateScrollToItem(0)
    }
    LazyColumn(modifier.testTag("voice-workspace").fillMaxSize(), state = assistantListState, contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (initialAccountId != null) item(key = "account-entry-context") {
            val linked = voiceAccounts.firstOrNull { it.id == initialAccountId }
            GoldGradientCard {
                Text("إضافة عملية إلى حساب", color = GoldTokens.Gold, style = MaterialTheme.typography.labelLarge)
                Text(linked?.name ?: "الحساب المحدد", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                Text("ستُربط العملية بهذا الحساب تلقائياً ولن تختلط بسجلات الحسابات الأخرى.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (transcript.isNotBlank()) item(key = "horizon-result") {
            AtelierCard(Modifier.testTag("horizon-assistant-result")) {
                Text("نتيجة المراجعة · لا حفظ تلقائي", color = FinanceColors.Primary, style = MaterialTheme.typography.labelLarge)
                Text(status, color = FinanceColors.TextPrimary, style = MaterialTheme.typography.bodyLarge)
                if (hasDraft || hasTransferDraft || hasDebtDraft || hasDebtPaymentDraft || hasSavingsDraft || hasBillDraft) {
                    Text("الخطوة التالية: راجع حقول المسودة أدناه ثم اضغط تأكيدها بنفسك.", color = FinanceColors.TextSecondary)
                }
            }
        }
        item(key = "horizon-composer") {
            TextCommandPanel(
                enabled = !isSavingDraft && !isTransferSaving && !isDebtSaving && !isDebtPaymentSaving && !isSavingsSaving && !isBillSaving,
                onManual = { manualRequested = true },
                onCommand = ::processRecognizedText
            )
        }
        if (transcript.isNotBlank()) {
            item {
                SectionCard("العبارة المدخلة", transcript, "مسودة للمراجعة فقط")
            }
        }
        if (hasBillDraft) {
            item {
                VoiceBillDraftCard(
                    bills = voiceBills, wallets = wallets, now = voiceNow,
                    selectedId = billDraftId, onSelect = { billDraftId = it },
                    busy = isBillSaving, status = status,
                    onConfirm = ::confirmVoiceBillPayment, onCancel = ::cancelVoiceDraft
                )
            }
        }
        if (hasSavingsDraft) {
            item {
                VoiceSavingsDraftCard(
                    goals = voiceSavingsGoals, entries = voiceSavingsEntries, wallets = wallets,
                    selectedId = savingsGoalDraftId, onSelect = { savingsGoalDraftId = it },
                    withdrawal = savingsDraftType == "WITHDRAWAL",
                    amount = savingsAmountDraft, onAmountChange = { savingsAmountDraft = it },
                    busy = isSavingsSaving, status = status,
                    onConfirm = ::confirmVoiceSavings, onCancel = ::cancelVoiceDraft
                )
            }
        }
        if (hasDebtPaymentDraft) {
            item {
                val eligibleDebts = voiceDebts.filter { debt ->
                    debt.debtType == debtPaymentDirection && com.malekfinance.FinanceDebtPolicy.outstanding(
                        debt.principalMinor, voiceDebtPayments.filter { it.debtId == debt.id }
                    ).signum() > 0
                }
                GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(when (debtPaymentDirection) {
                            "OWED_BY_ME" -> "مراجعة سداد الدين صوتياً"
                            "OWED_TO_ME" -> "مراجعة تحصيل الدين صوتياً"
                            else -> "حدد اتجاه الدفعة قبل التأكيد"
                        }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("OWED_BY_ME" to "سداد عليّ", "OWED_TO_ME" to "تحصيل لي").forEach { (direction, label) ->
                                FilterChip(selected = debtPaymentDirection == direction, enabled = !isDebtPaymentSaving,
                                    onClick = { debtPaymentDirection = direction; debtPaymentDebtId = null }, label = { Text(label) })
                            }
                        }
                        OutlinedTextField(value = debtPaymentAmountDraft, onValueChange = { debtPaymentAmountDraft = it }, modifier = Modifier.fillMaxWidth(), label = { Text("مبلغ الدفعة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, enabled = !isDebtPaymentSaving)
                        Text("اختر الدين المرتبط بالدفعة", color = FinanceColors.TextSecondary)
                        LazyColumn(modifier = Modifier.heightIn(max = 190.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(eligibleDebts, key = { it.id }) { debt ->
                                val outstanding = com.malekfinance.FinanceDebtPolicy.outstanding(debt.principalMinor, voiceDebtPayments.filter { it.debtId == debt.id })
                                FilterChip(selected = debtPaymentDebtId == debt.id, onClick = { debtPaymentDebtId = debt.id }, enabled = !isDebtPaymentSaving, label = { Text(debt.personName + " · المتبقي " + formatCurrencyMoney(outstanding, debt.currencyCode)) })
                            }
                        }
                        if (eligibleDebts.isEmpty()) Text("لا توجد ديون مفتوحة من النوع المطلوب. سجّل الدين أولاً.", color = FinanceColors.TextSecondary)
                        Text(status, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        GoldFormButton(onClick = ::confirmVoiceDebtPayment, modifier = Modifier.fillMaxWidth(), enabled = !isDebtPaymentSaving && eligibleDebts.isNotEmpty(), colors = ButtonDefaults.buttonColors(containerColor = FinanceColors.Primary)) { Text(if (isDebtPaymentSaving) "جارٍ تسجيل الدفعة..." else "مراجعة وتأكيد الدفعة") }
                        TextButton(onClick = ::cancelVoiceDraft, modifier = Modifier.fillMaxWidth(), enabled = !isDebtPaymentSaving) { Text("إلغاء الدفعة") }
                    }
                }
            }
        }
        if (hasDebtDraft) {
            item {
                GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(if (debtIsCreditPurchase) "مراجعة شراء بالدين" else "مراجعة الدين الصوتي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = debtPersonDraft,
                            onValueChange = { debtPersonDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("اسم الشخص أو الجهة") },
                            singleLine = true,
                            enabled = !isDebtSaving
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = debtTypeDraft == "OWED_BY_ME",
                                onClick = { debtTypeDraft = "OWED_BY_ME" },
                                enabled = !isDebtSaving && !debtIsCreditPurchase,
                                label = { Text("أنا مدين") }
                            )
                            FilterChip(
                                selected = debtTypeDraft == "OWED_TO_ME",
                                onClick = { debtTypeDraft = "OWED_TO_ME" },
                                enabled = !isDebtSaving && !debtIsCreditPurchase,
                                label = { Text("لي عنده") }
                            )
                        }
                        OutlinedTextField(
                            value = debtAmountDraft,
                            onValueChange = { debtAmountDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("المبلغ الأصلي للدين") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            enabled = !isDebtSaving
                        )
                        OutlinedTextField(
                            value = debtDescriptionDraft,
                            onValueChange = { debtDescriptionDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("وصف الدين (اختياري)") },
                            singleLine = true,
                            enabled = !isDebtSaving
                        )
                        Text("محفظة الدين", color = FinanceColors.TextSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(wallets, key = { it.id }) { item ->
                                FilterChip(
                                    selected = debtWalletDraftId == item.id,
                                    onClick = { debtWalletDraftId = item.id },
                                    enabled = !isDebtSaving,
                                    label = { Text(item.name + " · " + item.currencyCode) }
                                )
                            }
                        }
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Checkbox(
                                checked = debtRecordCashMovement,
                                onCheckedChange = { debtRecordCashMovement = it },
                                enabled = !isDebtSaving && !debtIsCreditPurchase
                            )
                            Text("تحديث رصيد المحفظة بأصل الدين", style = MaterialTheme.typography.bodySmall)
                        }
                        Text("اليوم والتاريخ والوقت: " + com.malekfinance.FinancePersonStatements.dateTime(debtCreatedAt), color = FinanceColors.Accent, style = MaterialTheme.typography.bodySmall)
                        TextButton(enabled = !isDebtSaving, onClick = {
                            val cal = com.malekfinance.FinanceTime.calendar().apply { timeInMillis = debtCreatedAt }
                            android.app.DatePickerDialog(context, { _, year, month, day ->
                                cal.set(year, month, day)
                                android.app.TimePickerDialog(context, { _, hour, minute ->
                                    cal.set(java.util.Calendar.HOUR_OF_DAY, hour)
                                    cal.set(java.util.Calendar.MINUTE, minute)
                                    cal.set(java.util.Calendar.SECOND, 0)
                                    cal.set(java.util.Calendar.MILLISECOND, 0)
                                    debtCreatedAt = cal.timeInMillis
                                }, cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE), true).show()
                            }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH), cal.get(java.util.Calendar.DAY_OF_MONTH)).show()
                        }) { Text("تعديل يوم ووقت العملية") }
                        if (debtIsCreditPurchase) {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Checkbox(checked = debtCreditConfirmed, onCheckedChange = { debtCreditConfirmed = it }, enabled = !isDebtSaving)
                                Text("أؤكد أنه شراء بالدين من هذا الشخص، وليس دفعاً نقدياً أو استلام قرض.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text(status, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        GoldFormButton(
                            onClick = ::confirmVoiceDebt,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isDebtSaving && (!debtIsCreditPurchase || debtCreditConfirmed),
                            colors = ButtonDefaults.buttonColors(containerColor = FinanceColors.Primary)
                        ) { Text(if (isDebtSaving) "جارٍ تسجيل الدين..." else "مراجعة وتأكيد تسجيل الدين") }
                        TextButton(
                            onClick = ::cancelVoiceDraft,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isDebtSaving
                        ) { Text("إلغاء تسجيل الدين") }
                    }
                }
            }
        }
        if (hasTransferDraft) {
            item {
                GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("مراجعة التحويل الصوتي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("من المحفظة", color = FinanceColors.TextSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(wallets, key = { it.id }) { item ->
                                FilterChip(
                                    selected = transferFromWalletId == item.id,
                                    onClick = { transferFromWalletId = item.id },
                                    enabled = !isTransferSaving,
                                    label = { Text(item.name + " · " + item.currencyCode) }
                                )
                            }
                        }
                        Text("إلى المحفظة", color = FinanceColors.TextSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(wallets, key = { it.id }) { item ->
                                FilterChip(
                                    selected = transferToWalletId == item.id,
                                    onClick = { transferToWalletId = item.id },
                                    enabled = !isTransferSaving,
                                    label = { Text(item.name + " · " + item.currencyCode) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = transferAmountText,
                            onValueChange = { transferAmountText = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("مبلغ التحويل") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            enabled = !isTransferSaving
                        )
                        OutlinedTextField(
                            value = transferNote,
                            onValueChange = { transferNote = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("ملاحظة التحويل") },
                            singleLine = true,
                            enabled = !isTransferSaving
                        )
                        Text(status, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        GoldFormButton(
                            onClick = ::confirmVoiceTransfer,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isTransferSaving,
                            colors = ButtonDefaults.buttonColors(containerColor = FinanceColors.Primary)
                        ) { Text(if (isTransferSaving) "جارٍ تنفيذ التحويل..." else "مراجعة وتأكيد التحويل") }
                        TextButton(
                            onClick = ::cancelVoiceDraft,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isTransferSaving
                        ) { Text("إلغاء التحويل") }
                    }
                }
            }
        }
        if ((manualRequested || hasDraft) && !hasTransferDraft && !hasDebtDraft && !hasDebtPaymentDraft && !hasSavingsDraft && !hasBillDraft) item {
            GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (hasDraft) "راجع وعدّل قبل الحفظ" else "إدخال يدوي بديل", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("نوع العملية", color = FinanceColors.TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = kind == "EXPENSE", onClick = { kind = "EXPENSE" }, label = { Text("صرف") })
                        FilterChip(selected = kind == "INCOME", onClick = { kind = "INCOME" }, label = { Text("دخل") })
                        FilterChip(selected = kind == "DEBT", onClick = { kind = "DEBT"; purchaseOnCredit = null }, label = { Text("دين") })
                    }
                    if(kind=="DEBT") {
                        Text("اتجاه الدين", color = FinanceColors.TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = manualDebtType == "OWED_BY_ME", onClick = { manualDebtType = "OWED_BY_ME" }, label = { Text("أنا مدين") })
                            FilterChip(selected = manualDebtType == "OWED_TO_ME", onClick = { manualDebtType = "OWED_TO_ME" }, label = { Text("لي عنده") })
                        }
                        if (initialAccountId == null) {
                            OutlinedTextField(
                                value = manualDebtPerson,
                                onValueChange = { manualDebtPerson = it.take(120) },
                                modifier = Modifier.fillMaxWidth().testTag("manual-debt-person"),
                                label = { Text("اسم الشخص أو الجهة") },
                                singleLine = true
                            )
                        }
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Checkbox(checked = manualDebtRecordCashMovement, onCheckedChange = { manualDebtRecordCashMovement = it })
                            Text(
                                if (manualDebtType == "OWED_BY_ME") "استلمت مبلغ الدين نقداً في المحفظة" else "أعطيت الشخص المبلغ نقداً من المحفظة",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text("اترك الخيار غير محدد إذا كان شراءً آجلاً أو ديناً سابقاً لا يغيّر المحفظة الآن.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    if(kind=="EXPENSE") {
                        Text("طريقة السداد — ربط اسم الحساب لا يحدد هل دفعت أم لا",color=FinanceColors.TextSecondary)
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected=purchaseOnCredit==false,onClick={purchaseOnCredit=false},
                                modifier=Modifier.testTag("purchase-paid-cash"),label={Text("دفعت نقداً")})
                            FilterChip(selected=purchaseOnCredit==true,onClick={purchaseOnCredit=true},
                                modifier=Modifier.testTag("purchase-unpaid-credit"),label={Text("على الحساب · لم أسدد")})
                        }
                        if(purchaseOnCredit==true) Text("سيُسجّل مستحق عليك للبائع دون خصم من المحفظة. السداد يُسجّل لاحقاً كدفعة مستقلة.",color=FinanceColors.Primary)
                        else if(purchaseOnCredit==false) Text("سيُخصم المبلغ من المحفظة، ولن يُنشأ دين على الحساب.",color=FinanceColors.TextSecondary)
                    }
                    Text("المحفظة التي ستُسجّل فيها العملية", color = FinanceColors.TextSecondary)
                    if (wallets.isEmpty()) {
                        Text("لا توجد محفظة. أنشئ محفظة من قسم «مالي» أولاً.", color = FinanceColors.Expense)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(wallets, key = { it.id }) { wallet ->
                                FilterChip(
                                    selected = selectedWallet?.id == wallet.id,
                                    onClick = { selectedWalletId = wallet.id },
                                    label = { Text("${wallet.name} (${wallet.currencyCode})") }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        modifier = Modifier.fillMaxWidth().testTag("manual-amount"),
                        label = { Text("المبلغ بعملة ${selectedWallet?.currencyCode ?: "YER"}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        modifier = Modifier.fillMaxWidth().testTag("manual-description"),
                        label = { Text("وصف العملية") },
                        singleLine = true
                    )
                    if (initialAccountId != null) {
                        val linked = voiceAccounts.firstOrNull { it.id == initialAccountId }
                        Text("سيتم ربط العملية تلقائياً بحساب: ${linked?.name ?: "الحساب المحدد"}", color = FinanceColors.Primary, fontWeight = FontWeight.SemiBold)
                    } else {
                        Text("الحساب المرتبط بالعملية (اختياري)", color = FinanceColors.TextSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item { FilterChip(selected = selectedAccountId == null, onClick = { selectedAccountId = null }, label = { Text("بدون حساب") }) }
                            items(voiceAccounts.filter { it.currencyCode == selectedWallet?.currencyCode }, key = { it.id }) { account ->
                                FilterChip(selected = selectedAccountId == account.id, onClick = { selectedAccountId = account.id }, label = { Text("${account.name} · ${com.malekfinance.FinanceExportData.accountType(account)} · ${account.currencyCode} #${account.id}") })
                            }
                        }
                    }
                    if (kind != "DEBT") {
                        Text("التصنيف", color = FinanceColors.TextSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(compatibleCategories, key = { it.id }) { item ->
                                FilterChip(
                                    selected = category == item.name,
                                    onClick = { category = item.name },
                                    label = { Text(item.name) }
                                )
                            }
                        }
                    }
                    Text(status, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    GoldFormButton(
                        onClick = ::saveReviewedDraft,
                        modifier = Modifier.fillMaxWidth().testTag("confirm-reviewed-transaction"),
                        enabled = !isSavingDraft,
                        colors = ButtonDefaults.buttonColors(containerColor = FinanceColors.Primary)
                    ) {
                        Text(if (isSavingDraft) "جارٍ حفظ العملية..." else "تأكيد وحفظ العملية")
                    }
                    if (hasDraft) {
                        TextButton(
                            onClick = ::cancelVoiceDraft,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isSavingDraft
                        ) { Text("إلغاء المسودة دون حفظ") }
                    }
                }
            }
        }
    }
}

private fun normalizeFinanceAmount(value: String): String {
    val arabic = "٠١٢٣٤٥٦٧٨٩"
    val persian = "۰۱۲۳۴۵۶۷۸۹"
    return buildString {
        value.forEach { ch ->
            val a = arabic.indexOf(ch)
            val p = persian.indexOf(ch)
            append(if (a >= 0) a else if (p >= 0) p else ch)
        }
    }
}

@Composable
private fun DebtManagementSection(
    db: FinanceDb,
    wallets: List<FinanceWallet>,
    debts: List<com.malekfinance.FinanceDebt>,
    debtPayments: List<com.malekfinance.FinanceDebtPayment>
) {
    var debtWorkspace by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var person by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var principal by rememberSaveable { mutableStateOf("") }
    var debtType by rememberSaveable { mutableStateOf("OWED_BY_ME") }
    var recordCashMovement by rememberSaveable { mutableStateOf(true) }
    var walletId by rememberSaveable { mutableStateOf<Long?>(null) }
    var paymentInputs by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(wallets) {
        if (walletId == null || wallets.none { it.id == walletId }) walletId = wallets.firstOrNull()?.id
    }

    GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AtelierChapter("10 / PEOPLE & TRUST", "الوضوح يحفظ الودّ", "حسابات بأسماء أصحابها، ومبالغ بعملاتها، وقصة واضحة لكل تسوية.", Icons.Default.ReceiptLong)
            AtelierFacts("الأشخاص" to "${debts.map { com.malekfinance.FinancePersonStatements.normalizePerson(it.personName) }.distinct().size}", "سجلات الدين" to "${debts.size}", "دفعات مسجلة" to "${debtPayments.size}")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !debtWorkspace, onClick = { debtWorkspace = false }, label = { Text("دفتر الأشخاص") })
                FilterChip(selected = debtWorkspace, onClick = { debtWorkspace = true }, label = { Text("قرض أو سلفة") })
            }
            if (!debtWorkspace) { PersonCreditSection(db, wallets, debts) } else {
            HorizontalDivider(color = FinanceColors.Divider)
            Text("الديون والسلف", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("سجّل الدين أولاً، ثم أضف السداد أو التحصيل على دفعات. كل دفعة تُسجّل كعملية دخل أو مصروف مرتبطة بالدين، حتى يبقى رصيد المحفظة صحيحاً.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = person, onValueChange = { person = it }, modifier = Modifier.fillMaxWidth(), label = { Text("اسم الشخص أو الجهة") }, singleLine = true)
            OutlinedTextField(value = description, onValueChange = { description = it }, modifier = Modifier.fillMaxWidth(), label = { Text("وصف الدين أو السلفة (اختياري)") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = debtType == "OWED_BY_ME", onClick = { debtType = "OWED_BY_ME" }, label = { Text("أنا مدين") })
                FilterChip(selected = debtType == "OWED_TO_ME", onClick = { debtType = "OWED_TO_ME" }, label = { Text("لي عنده") })
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = recordCashMovement, onCheckedChange = { recordCashMovement = it })
                Text("تحديث رصيد المحفظة بأصل الدين (ألغِ التحديد إذا كان ديناً قديماً مسجلاً سابقاً)", style = MaterialTheme.typography.bodySmall)
            }
            Text("محفظة وعملة الدين", color = FinanceColors.TextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(wallets, key = { it.id }) { wallet ->
                    FilterChip(selected = walletId == wallet.id, onClick = { walletId = wallet.id }, label = { Text(wallet.name + " (" + wallet.currencyCode + ")") })
                }
            }
            OutlinedTextField(
                value = principal,
                onValueChange = { principal = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("المبلغ الأصلي (" + (wallets.firstOrNull { it.id == walletId }?.currencyCode ?: "YER") + ")") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true
            )
            GoldFormButton(
                onClick = {
                    val cleanName = person.trim()
                    val cleanDescription = description.trim()
                    val selectedDebtType = debtType
                    val shouldRecordCashMovement = recordCashMovement
                    val normalized = normalizeFinanceAmount(principal).replace('٫', '.').replace(',', '.').trim()
                    val amountMinor = runCatching { normalized.toBigDecimalOrNull()?.movePointRight(2)?.longValueExact() }.getOrNull()
                    val wallet = wallets.firstOrNull { it.id == walletId }
                    when {
                        cleanName.isBlank() -> status = "اكتب اسم الشخص أو الجهة."
                        amountMinor == null || amountMinor <= 0L -> status = "أدخل مبلغاً أصلياً صحيحاً أكبر من صفر."
                        wallet == null -> status = "أنشئ محفظة أولاً لتحديد عملة الدين."
                        else -> scope.launch {
                            if (busy) return@launch
                            busy = true
                            try {
                                com.malekfinance.FinanceDebtOperations.create(
                                    db = db,
                                    personName = cleanName,
                                    description = cleanDescription,
                                    debtType = selectedDebtType,
                                    principalMinor = amountMinor,
                                    walletId = wallet.id,
                                    recordCashMovement = shouldRecordCashMovement
                                )
                                person = ""
                                description = ""
                                principal = ""
                                status = if (shouldRecordCashMovement) "تم تسجيل أصل الدين وحركة المحفظة معاً." else "تم تسجيل الدين السابق دون تعديل رصيد المحفظة."
                            } catch (_: com.malekfinance.InsufficientWalletFundsException) {
                                status = "رصيد المحفظة لا يكفي لإقراض هذا المبلغ."
                            } catch (_: Exception) {
                                status = "تعذر تسجيل الدين؛ لم يتم حفظ أي جزء من العملية."
                            } finally {
                                busy = false
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy && wallets.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = FinanceColors.Primary)
            ) { Text("تسجيل الدين أو السلفة") }

            HorizontalDivider(color = FinanceColors.Divider)
            if (debts.isEmpty()) {
                Text("لا توجد ديون مسجلة حالياً.", color = FinanceColors.TextSecondary)
            } else {
                debts.forEach { debt ->
                    val rows = debtPayments.filter { it.debtId == debt.id }
                    val outstanding = com.malekfinance.FinanceDebtPolicy.outstanding(debt.principalMinor, rows)
                    val paid = com.malekfinance.FinanceDebtPolicy.paidAmount(rows)
                    val iOwe = debt.debtType == "OWED_BY_ME"
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(debt.personName, fontWeight = FontWeight.Bold)
                            Text(if (iOwe) "أنا مدين" else "لي عنده", color = FinanceColors.PrimaryLight, style = MaterialTheme.typography.labelMedium)
                        }
                        Text("تاريخ العملية: " + com.malekfinance.FinancePersonStatements.dateTime(debt.createdAt), color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        if (debt.description.isNotBlank()) Text(debt.description, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        Text("الأصل: " + formatCurrencyMoney(debt.principalMinor, debt.currencyCode) + " • المدفوع: " + formatCurrencyMoney(paid, debt.currencyCode), color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        Text(
                            if (outstanding.signum() == 0) "تمت التسوية بالكامل" else "المتبقي: " + formatCurrencyMoney(outstanding, debt.currencyCode),
                            color = if (outstanding.signum() == 0) FinanceColors.Income else FinanceColors.PrimaryLight,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (outstanding.signum() > 0) {
                            OutlinedTextField(
                                value = paymentInputs[debt.id].orEmpty(),
                                onValueChange = { value -> paymentInputs = paymentInputs + (debt.id to value) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(if (iOwe) "مبلغ السداد" else "مبلغ التحصيل") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true
                            )
                            Text(
                                "يمكن إدخال مبلغ أكبر من المتبقي؛ سيُسدد الدين أولاً ويُسجل الفرق تلقائياً كدين جديد بالاتجاه المعاكس.",
                                color = FinanceColors.TextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            GoldFormButton(
                                onClick = {
                                    val normalized = normalizeFinanceAmount(paymentInputs[debt.id].orEmpty()).replace('٫', '.').replace(',', '.').trim()
                                    val amountMinor = runCatching { normalized.toBigDecimalOrNull()?.movePointRight(2)?.longValueExact() }.getOrNull()
                                    when {
                                        amountMinor == null || amountMinor <= 0L -> status = "أدخل مبلغ دفعة صحيحاً أكبر من صفر."
                                        outstanding.signum() <= 0 -> status = "هذا الدين مسدد بالكامل؛ سجّل المبلغ الجديد كدين مستقل."
                                        else -> scope.launch {
                                            if (busy) return@launch
                                            busy = true
                                            try {
                                                com.malekfinance.FinanceDebtPaymentOperations.applyPayment(db, debt.id, amountMinor)
                                                paymentInputs = paymentInputs - debt.id
                                                val excess = java.math.BigInteger.valueOf(amountMinor).subtract(outstanding).max(java.math.BigInteger.ZERO)
                                                status = if (excess.signum() > 0) {
                                                    "تمت تسوية الدين، وسُجل الفرق (${formatCurrencyMoney(excess, debt.currencyCode)}) كرصيد جديد بالاتجاه المعاكس."
                                                } else {
                                                    "تم تسجيل الدفعة وربطها بالعملية المالية."
                                                }
                                            } catch (_: com.malekfinance.InsufficientWalletFundsException) {
                                                status = "رصيد المحفظة لا يكفي لإتمام السداد."
                                            } catch (_: Exception) {
                                                status = "تعذر تسجيل الدفعة؛ لم يُحفظ أي جزء منها. تحقق من المتبقي وحاول مجدداً."
                                            } finally {
                                                busy = false
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !busy,
                                colors = ButtonDefaults.buttonColors(containerColor = FinanceColors.Primary)
                            ) { Text(if (iOwe) "تسجيل السداد" else "تسجيل التحصيل") }
                        }
                        HorizontalDivider(color = FinanceColors.Divider)
                    }
                }
            }
            status?.let { Text(it, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
private fun ReportsLandingScreen(
    db: FinanceDb,
    transactions: List<FinanceTransaction>,
    wallets: List<FinanceWallet>,
    accounts: List<com.malekfinance.FinanceAccount>,
    modifier: Modifier = Modifier,
    initialVault: Boolean = false,
    initialCurrency: String? = null, initialStart: Long? = null, initialEnd: Long? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reportVault by rememberSaveable(initialVault) { mutableStateOf(initialVault) }
    var exportStatus by remember { mutableStateOf("") }
    var reportBusy by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") }
    var backupPasswordConfirm by remember { mutableStateOf("") }
    var backupBusy by remember { mutableStateOf(false) }
    var showRestoreConfirmation by remember { mutableStateOf(false) }
    var customStartText by rememberSaveable { mutableStateOf(initialStart?.let { com.malekfinance.FinanceBillPolicy.formatLocalDate(it) }.orEmpty()) }
    var customEndText by rememberSaveable { mutableStateOf(initialEnd?.let { com.malekfinance.FinanceBillPolicy.formatLocalDate(it - 1) }.orEmpty()) }
    var customStartMillis by rememberSaveable { mutableStateOf(initialStart) }
    var customEndExclusive by rememberSaveable { mutableStateOf(initialEnd) }
    var customRangeStatus by remember { mutableStateOf("") }
    var selectedWalletId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedRange by remember { mutableStateOf(FinanceReportRange.MONTHLY) }
    var reportCategoryQuery by rememberSaveable { mutableStateOf("") }
    var reportSort by rememberSaveable { mutableStateOf(FinanceTransactionSort.NEWEST) }
    var reportAccount by rememberSaveable { mutableStateOf<Long?>(null) }
    var reportKind by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingExport by remember { mutableStateOf<PendingFinanceExport?>(null) }
    val reportNow = rememberFinanceClock()
    val reportWindow = if (customStartMillis != null && customEndExclusive != null) {
        customStartMillis!! to customEndExclusive!!
    } else FinanceReportAnalytics.periodWindow(selectedRange, reportNow)
    LaunchedEffect(wallets) {
        if (selectedWalletId == null && wallets.isNotEmpty()) selectedWalletId = (wallets.firstOrNull {it.currencyCode == initialCurrency} ?: wallets.first()).id
    }
    val wallet = wallets.firstOrNull { it.id == selectedWalletId } ?: wallets.firstOrNull()
    val matchingRows = remember(wallet, transactions, reportWindow, reportCategoryQuery, reportSort, reportAccount, reportKind) {
        if (wallet == null) emptyList() else FinanceJournal.filter(transactions, FinanceJournalQuery(
            text = reportCategoryQuery, walletId = wallet.id, currency = wallet.currencyCode,
            startInclusive = reportWindow.first, endExclusive = reportWindow.second,
            sort = reportSort, accountId = reportAccount?.takeIf { it > 0 }, unlinkedOnly = reportAccount == -1L,
            kind = reportKind))
    }
    fun prepareExport() {
        val selected = wallet ?: return
        pendingExport = PendingFinanceExport(selected, matchingRows.toList(), FinanceExportOptions(
            sort = reportSort, accounts = accounts.toList(), startInclusive = reportWindow.first, endExclusive = reportWindow.second,
            scopeDescription = "البحث: ${reportCategoryQuery.ifBlank { "الكل" }} · النوع: ${reportKind?.let { com.malekfinance.FinanceTransactionLabels.arabic(it) } ?: "الكل"} · الحساب: ${if (reportAccount == -1L) "دون حساب" else reportAccount?.let { id -> accounts.firstOrNull { it.id == id }?.let { "${it.name} #${it.id}" } ?: "#$id" } ?: "الكل"}"
        ))
    }
    fun exportReport(uri: android.net.Uri?, format: String) {
        val snapshot = pendingExport ?: run {
            if (uri != null) exportStatus = "تغيرت جلسة الشاشة؛ أعد اختيار التصدير لحفظ معاينة واضحة."
            return
        }
        pendingExport = null
        if (uri == null || reportBusy) return
        val selected = snapshot.wallet
        val rows = snapshot.rows
        reportBusy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        when (format) {
                            "CSV" -> FinanceReportExporter.writeCsv(output, selected, rows, options = snapshot.options)
                            "Excel" -> FinanceReportExporter.writeXlsx(output, selected, rows, options = snapshot.options)
                            "PDF" -> FinanceReportExporter.writePdf(output, selected, rows, options = snapshot.options)
                        }
                    } ?: error("Unable to open output")
                }
                exportStatus = "تم تصدير ${rows.size} عملية إلى $format بنفس ترتيب المعاينة والفلاتر المختارة."
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                exportStatus = "تعذر تصدير $format؛ قد يكون الملف الناتج غير مكتمل."
            } finally { reportBusy = false }
        }
    }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { exportReport(it, "CSV") }
    val xlsxLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { exportReport(it, "Excel") }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { exportReport(it, "PDF") }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null && backupPassword.length >= 8 && backupPassword == backupPasswordConfirm && !backupBusy) {
            backupBusy = true
            val password = backupPassword.toCharArray()
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { FinanceBackupManager.export(db, it, password) }
                            ?: error("Unable to open backup destination")
                    }
                }.also { password.fill('\u0000') }
                    .onSuccess { exportStatus = "تم إنشاء نسخة احتياطية مشفرة." }
                    .onFailure { exportStatus = "تعذر إنشاء النسخة الاحتياطية: " + (it.message ?: "خطأ غير معروف") }
                backupPassword = ""
                backupPasswordConfirm = ""
                backupBusy = false
            }
        } else if (backupPassword.length < 8) exportStatus = "اجعل كلمة المرور 8 أحرف على الأقل."
        else if (backupPassword != backupPasswordConfirm) exportStatus = "كلمتا المرور غير متطابقتين."
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && backupPassword.length >= 8 && !backupBusy) {
            backupBusy = true
            val password = backupPassword.toCharArray()
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val stream = context.contentResolver.openInputStream(uri) ?: error("Unable to open backup")
                        FinanceBackupManager.restore(db, stream, password)
                    }
                }.also { password.fill('\u0000') }
                    .onSuccess { exportStatus = "تمت استعادة النسخة الاحتياطية. أُعيد تحميل بيانات الحساب." }
                    .onFailure { exportStatus = "فشلت الاستعادة ولم تُعتمد بيانات جزئية: " + (it.message ?: "تحقق من الملف وكلمة المرور") }
                backupPassword = ""
                backupPasswordConfirm = ""
                backupBusy = false
            }
        } else if (backupPassword.length < 8) exportStatus = "أدخل كلمة مرور النسخة الاحتياطية أولاً."
    }
    val timeline = wallet?.let {
        FinanceReportAnalytics.timeline(transactions, it.id, it.currencyCode, selectedRange, reportNow)
    }.orEmpty()
    val current = wallet?.let {
        FinanceReportAnalytics.customRange(matchingRows, it.id, it.currencyCode, reportWindow.first, reportWindow.second)
    }
    val categories = wallet?.let {
        FinanceReportAnalytics.customCategoryBreakdown(matchingRows, it.id, it.currencyCode, reportWindow.first, reportWindow.second)
    }.orEmpty()
    val maximum = timeline.flatMap { listOf(it.incomeMinor, it.expenseMinor) }
        .maxOrNull()?.coerceAtLeast(java.math.BigInteger.ONE) ?: java.math.BigInteger.ONE
    val customResult = if (wallet != null && customStartMillis != null && customEndExclusive != null) {
        FinanceReportAnalytics.customRange(matchingRows, wallet.id, wallet.currencyCode, customStartMillis!!, customEndExclusive!!)
    } else null
    val customCategories = if (wallet != null && customStartMillis != null && customEndExclusive != null) {
        FinanceReportAnalytics.customCategoryBreakdown(matchingRows, wallet.id, wallet.currencyCode, customStartMillis!!, customEndExclusive!!)
    } else emptyList()

    LazyColumn(modifier.fillMaxSize().testTag("atlas-reports"), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            AtelierChapter("04 / THE OBSERVATORY", "الصورة، بكل أبعادها", "من الأرقام إلى الفهم. تقارير لمحفظتك، وخزنة مستقلة لحماية نسختك.", Icons.Default.Insights)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(selected = !reportVault, onClick = { reportVault = false }, label = { Text("مرصد التقارير") }, leadingIcon = { Icon(Icons.Default.Insights, null) })
                FilterChip(selected = reportVault, onClick = { reportVault = true }, label = { Text("الخزنة والنسخ") }, leadingIcon = { Icon(Icons.Default.Lock, null) })
            }
        }
        if (reportVault) {
        item {
            AtelierCard {
                Text("النسخ الاحتياطي المشفر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = backupPassword,
                    onValueChange = { backupPassword = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text("كلمة مرور النسخة (8 أحرف على الأقل)") }
                )
                OutlinedTextField(
                    value = backupPasswordConfirm,
                    onValueChange = { backupPasswordConfirm = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text("تأكيد كلمة المرور عند إنشاء نسخة") }
                )
                if (backupPassword.isNotBlank() && backupPassword != backupPasswordConfirm) {
                    Text("كلمتا المرور غير متطابقتين.", color = FinanceColors.Warning)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GoldFormButton(onClick = { backupLauncher.launch("malek-finance-backup.mfb") }, enabled = !backupBusy && backupPassword.length >= 8 && backupPassword == backupPasswordConfirm) {
                        Text(if (backupBusy) "جارٍ العمل..." else "إنشاء نسخة")
                    }
                    OutlinedButton(onClick = { showRestoreConfirmation = true }, enabled = !backupBusy && backupPassword.length >= 8) {
                        Text("استعادة نسخة")
                    }
                }
                Text("النسخة مشفرة محلياً بكلمة مرور تختارها. لا تحفظ كلمة المرور في التطبيق؛ ستحتاجها عند الاستعادة.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                if (showRestoreConfirmation) {
                    AlertDialog(
                        onDismissRequest = { showRestoreConfirmation = false },
                        title = { Text("استبدال البيانات الحالية؟") },
                        text = { Text("ستستبدل الاستعادة بيانات التطبيق الحالية بالكامل. أنشئ نسخة احتياطية من بياناتك الحالية قبل المتابعة.") },
                        confirmButton = {
                            TextButton(onClick = {
                                showRestoreConfirmation = false
                                restoreLauncher.launch(arrayOf("application/octet-stream", "application/x-malek-finance-backup", "*/*"))
                            }) { Text("متابعة الاستعادة") }
                        },
                        dismissButton = { TextButton(onClick = { showRestoreConfirmation = false }) { Text("إلغاء") } }
                    )
                }
        }
        }
        } else {
        item {
            AtelierCard {
                Text("التقارير حسب المحفظة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("لا نخلط العملات المختلفة؛ اختر المحفظة لعرض أرقامها وحدها.", color = FinanceColors.TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(wallets, key = { it.id }) { item ->
                        FilterChip(selected = wallet?.id == item.id, onClick = { selectedWalletId = item.id; reportAccount = null }, label = { Text(item.name + " · " + item.currencyCode) })
                    }
                }
        }
        }
        if (wallet == null) {
            item { SectionCard("لا توجد محافظ", "أنشئ محفظة أولاً لبدء التقارير.") }
        } else {
            item {
            AtelierCard {
                    Text("الفترة الزمنية", color = FinanceColors.TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            FinanceReportRange.DAILY to "يومي",
                            FinanceReportRange.WEEKLY to "أسبوعي",
                            FinanceReportRange.MONTHLY to "شهري",
                            FinanceReportRange.YEARLY to "سنوي"
                        ).forEach { (range, label) ->
                            FilterChip(
                                selected = customStartMillis == null && customEndExclusive == null && selectedRange == range,
                                onClick = {
                                    selectedRange = range
                                    customStartMillis = null
                                    customEndExclusive = null
                                    customStartText = ""
                                    customEndText = ""
                                    customRangeStatus = ""
                                },
                                label = { Text(label) }
                            )
                        }
                    }
            }
        }
            item {
                GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ملخص النتائج المطابقة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("الدخل: " + reportMoney(current?.incomeMinor ?: java.math.BigInteger.ZERO, wallet.currencyCode), color = FinanceColors.Income)
                        Text("المصروف: " + reportMoney(current?.expenseMinor ?: java.math.BigInteger.ZERO, wallet.currencyCode), color = FinanceColors.Expense)
                        Text("الصافي: " + reportMoney((current?.incomeMinor ?: java.math.BigInteger.ZERO).subtract(current?.expenseMinor ?: java.math.BigInteger.ZERO), wallet.currencyCode), fontWeight = FontWeight.Bold)
                    }
                }
            }
            item {
            AtelierCard {
                    Text("السياق التاريخي للمحفظة · دون فلتر البحث", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        timeline.forEach { bucket ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(bucket.label, style = MaterialTheme.typography.labelMedium, color = FinanceColors.TextSecondary)
                                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("دخل", modifier = Modifier.width(36.dp), color = FinanceColors.Income, style = MaterialTheme.typography.labelSmall)
                                    Box(Modifier.weight(1f).height(9.dp).background(FinanceColors.SurfaceElevated, RoundedCornerShape(8.dp))) {
                                        Box(Modifier.fillMaxWidth(atelierRatio(bucket.incomeMinor, maximum)).fillMaxHeight().background(FinanceColors.Income, RoundedCornerShape(8.dp)))
                                    }
                                    Text("مصروف", modifier = Modifier.width(48.dp), color = FinanceColors.Expense, style = MaterialTheme.typography.labelSmall)
                                    Box(Modifier.weight(1f).height(9.dp).background(FinanceColors.SurfaceElevated, RoundedCornerShape(8.dp))) {
                                        Box(Modifier.fillMaxWidth(atelierRatio(bucket.expenseMinor, maximum)).fillMaxHeight().background(FinanceColors.Expense, RoundedCornerShape(8.dp)))
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(reportMoney(bucket.incomeMinor, wallet.currencyCode), color = FinanceColors.Income, style = MaterialTheme.typography.labelSmall)
                                    Text(reportMoney(bucket.expenseMinor, wallet.currencyCode), color = FinanceColors.Expense, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
            }
        }
            item {
            AtelierCard {
                    Text("مقارنة فترة مخصصة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = customStartText,
                        onValueChange = { customStartText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("من تاريخ YYYY-MM-DD") }
                    )
                    OutlinedTextField(
                        value = customEndText,
                        onValueChange = { customEndText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("إلى تاريخ YYYY-MM-DD") }
                    )
                    GoldFormButton(onClick = {
                        val start = com.malekfinance.FinanceBillPolicy.parseLocalDate(customStartText)
                        val end = com.malekfinance.FinanceBillPolicy.parseLocalDate(customEndText)
                        if (start == null || end == null || end < start) {
                            customRangeStatus = "أدخل تاريخي بداية ونهاية صحيحين، وتأكد أن النهاية ليست قبل البداية."
                            customStartMillis = null
                            customEndExclusive = null
                        } else {
                            val startDay = com.malekfinance.FinanceTime.calendar().apply {
                                timeInMillis = start
                                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                                set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
                            }
                            val endDay = com.malekfinance.FinanceTime.calendar().apply {
                                timeInMillis = end
                                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                                set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
                                add(java.util.Calendar.DAY_OF_YEAR, 1)
                            }
                            customStartMillis = startDay.timeInMillis
                            customEndExclusive = endDay.timeInMillis
                            customRangeStatus = "تم تحديث نتائج الفترة المخصصة."
                        }
                    }, enabled = wallet != null) { Text("عرض الفترة المخصصة") }
                    if (customStartMillis != null && customEndExclusive != null) {
                        TextButton(onClick = {
                            customStartMillis = null
                            customEndExclusive = null
                            customStartText = ""
                            customEndText = ""
                            customRangeStatus = "تم إلغاء الفترة المخصصة والعودة إلى الفترة السريعة المختارة."
                        }) { Text("إلغاء الفترة المخصصة") }
                    }
                    if (customRangeStatus.isNotBlank()) Text(customRangeStatus, color = FinanceColors.TextSecondary)
                    if (customResult != null && wallet != null) {
                        Text("الدخل: " + reportMoney(customResult.incomeMinor, wallet.currencyCode), color = FinanceColors.Income)
                        Text("المصروف: " + reportMoney(customResult.expenseMinor, wallet.currencyCode), color = FinanceColors.Expense)
                        customCategories.forEach { item ->
                            Text(item.category + ": " + reportMoney(item.amountMinor, wallet.currencyCode), color = FinanceColors.TextSecondary)
                        }
                    }
            }
        }
            item {
            AtelierCard {
                    Text("البحث في العمليات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = reportCategoryQuery,
                        onValueChange = { reportCategoryQuery = it.take(100) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("التصنيف أو السلعة، مثل البقالة أو الخبز") },
                        supportingText = { Text("يبحث في اسم التصنيف ووصف العملية، ضمن المحفظة والفترة المحددتين.") }
                    )
                    FinanceAccountFilter(accounts.filter { it.currencyCode == wallet.currencyCode }, reportAccount) { reportAccount = it }
                    FinanceKindFilter(transactions.filter { it.walletId == wallet.id }.map { it.kind }, reportKind) { reportKind = it }
                    FinanceSortControls(reportSort) { reportSort = it }
                    TextButton(onClick = { reportCategoryQuery = ""; reportAccount = null; reportKind = null }) { Text("مسح فلاتر البحث والحساب والنوع") }
                    Text("المعاينة والتصدير بنفس الترتيب. Excel: جدول قابل للتصفية + ملخص مستقل. PDF: كشف بأعمدة وعناوين متكررة.", style = MaterialTheme.typography.bodySmall)
                    Text("عدد العمليات المطابقة: " + matchingRows.size, color = FinanceColors.TextSecondary)
                    if (matchingRows.isEmpty()) {
                        Text("لا توجد عمليات مطابقة. جرّب كلمة أخرى أو امسح البحث.", color = FinanceColors.TextSecondary)
                    } else {
                        matchingRows.take(100).forEach { row ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                                Text(row.category + " — " + row.note, fontWeight = FontWeight.Medium)
                                Text(com.malekfinance.FinanceExportData.accountLabel(row, accounts) + " · #${row.id}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    com.malekfinance.FinancePersonStatements.dateTime(row.createdAt) +
                                        " · " + com.malekfinance.FinanceTransactionLabels.arabic(row.kind) + " · " +
                                        reportMoney(java.math.BigInteger.valueOf(row.amountMinor), row.currencyCode),
                                    color = FinanceColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            HorizontalDivider(color = FinanceColors.SurfaceElevated)
                        }
                        if (matchingRows.size > 100) {
                            Text("تُعرض أول 100 عملية على الشاشة، ويشمل التصدير كل النتائج المطابقة.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text(
                        "ملفات CSV وExcel وPDF ستستخدم البحث والفترة والترتيب الحالي.",
                        color = FinanceColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
            }
        }
            item {
            AtelierCard {
                    Text("توزيع المصروفات حسب التصنيف", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (categories.isEmpty()) Text("لا توجد مصروفات في هذه الفترة.", color = FinanceColors.TextSecondary)
                    else {
                        val total = categories.fold(java.math.BigInteger.ZERO) { sum, item -> sum.add(item.amountMinor) }
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            categories.forEach { item ->
                                val fraction = atelierRatio(item.amountMinor, total)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.category)
                                    Text(reportMoney(item.amountMinor, wallet.currencyCode), color = FinanceColors.TextSecondary)
                                }
                                Box(Modifier.fillMaxWidth().height(8.dp).background(FinanceColors.SurfaceElevated, RoundedCornerShape(8.dp))) {
                                    Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(FinanceColors.Primary, RoundedCornerShape(8.dp)))
                                }
                            }
                        }
                    }
            }
        }
        }
        item {
            AtelierCard {
                Text("تصدير التقارير", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { prepareExport(); csvLauncher.launch("malek-finance-report.csv") }, enabled = wallet != null && !reportBusy && !backupBusy && pendingExport == null) { Text("CSV") }
                    TextButton(onClick = { prepareExport(); xlsxLauncher.launch("malek-finance-report.xlsx") }, enabled = wallet != null && !reportBusy && !backupBusy && pendingExport == null) { Text("Excel") }
                    TextButton(onClick = { prepareExport(); pdfLauncher.launch("malek-finance-report.pdf") }, enabled = wallet != null && !reportBusy && !backupBusy && pendingExport == null) { Text("PDF") }
                }
        }
        }
        }
        if (exportStatus.isNotBlank()) item {
            AtelierCard {     Text(exportStatus, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

private fun reportMoney(minor: java.math.BigInteger, currency: String): String =
    com.malekfinance.FinanceMoney.format(minor, currency)

@Composable
private fun MoneyLandingScreen(
    db: FinanceDb,
    wallets: List<FinanceWallet>,
    transactions: List<FinanceTransaction>,
    transfers: List<FinanceTransfer>,
    categories: List<com.malekfinance.FinanceCategory>,
    budgets: List<com.malekfinance.FinanceBudget>,
    debts: List<com.malekfinance.FinanceDebt>,
    debtPayments: List<com.malekfinance.FinanceDebtPayment>,
    savingsGoals: List<com.malekfinance.FinanceSavingsGoal>,
    savingsEntries: List<com.malekfinance.FinanceSavingsEntry>,
    recurringIncomeRules: List<com.malekfinance.FinanceRecurringIncomeRule>,
    recurringIncomeEntries: List<com.malekfinance.FinanceRecurringIncomeEntry>,
    recurringExpenseRules: List<com.malekfinance.FinanceRecurringExpenseRule>,
    recurringExpenseEntries: List<com.malekfinance.FinanceRecurringExpenseEntry>,
    bills: List<com.malekfinance.FinanceBill>,
    billPayments: List<com.malekfinance.FinanceBillPayment>,
    accounts: List<com.malekfinance.FinanceAccount>,
    modifier: Modifier = Modifier,
    initialTool: String = "المحافظ"
) {
    var directoryOpen by rememberSaveable(initialTool) { mutableStateOf(false) }
    var tool by androidx.compose.runtime.saveable.rememberSaveable(initialTool) { mutableStateOf(initialTool) }
    val scope = rememberCoroutineScope()
    var walletName by rememberSaveable { mutableStateOf("") }
    var openingBalance by rememberSaveable { mutableStateOf("0") }
    var walletCurrency by rememberSaveable { mutableStateOf("YER") }
    var walletType by rememberSaveable { mutableStateOf("CASH") }
    var fromWalletId by rememberSaveable { mutableStateOf<Long?>(null) }
    var toWalletId by rememberSaveable { mutableStateOf<Long?>(null) }
    var transferAmount by rememberSaveable { mutableStateOf("") }
    var transferNote by rememberSaveable { mutableStateOf("تحويل داخلي") }
    var status by remember { mutableStateOf<String?>(null) }
    var isCreatingWallet by remember { mutableStateOf(false) }
    var isCreatingCategory by remember { mutableStateOf(false) }
    var categoryName by rememberSaveable { mutableStateOf("") }
    var categoryKind by rememberSaveable { mutableStateOf("EXPENSE") }
    var isTransferring by remember { mutableStateOf(false) }
    var budgetCategoryName by rememberSaveable { mutableStateOf("") }
    var budgetCurrency by rememberSaveable { mutableStateOf("YER") }
    var budgetLimit by rememberSaveable { mutableStateOf("") }
    var editingBudgetId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isCreatingBudget by remember { mutableStateOf(false) }
    val budgetNow = rememberFinanceClock()
    val budgetMonth = com.malekfinance.FinanceBudgetPolicy.monthWindow(budgetNow)
    LaunchedEffect(budgetMonth.periodKey) { editingBudgetId = null }
    val budgetCategories = categories.filter { it.isActive && (it.kind == "EXPENSE" || it.kind == "BOTH") }

    LaunchedEffect(budgetCategories) {
        if (budgetCategories.none { it.name == budgetCategoryName }) {
            budgetCategoryName = budgetCategories.firstOrNull()?.name.orEmpty()
        }
    }

    LaunchedEffect(wallets) {
        if (fromWalletId == null && wallets.isNotEmpty()) fromWalletId = wallets.first().id
        if (toWalletId == null && wallets.size > 1) toWalletId = wallets.first { it.id != fromWalletId }.id
    }
    val fromWallet = wallets.firstOrNull { it.id == fromWalletId } ?: wallets.firstOrNull()
    val toWallet = wallets.firstOrNull { it.id == toWalletId && it.id != fromWallet?.id }
        ?: wallets.firstOrNull { it.id != fromWallet?.id }

    LazyColumn(modifier.fillMaxSize().testTag("atlas-money"), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            AtelierChapter("05 / YOUR MONEY STUDIO", "مساحةٌ لكل طموح", "تسع أدوات مترابطة. اختر وجهتك، واجعل التفاصيل تعمل لأجلك.", Icons.Default.AccountBalanceWallet)
        }
        item {
            TextButton(onClick = { directoryOpen = !directoryOpen }) { Text(if (directoryOpen) "طي دليل الأدوات" else "تبديل الأداة · $tool") }
            if (directoryOpen) AtelierToolDirectory(tool) { tool = it; status = null; directoryOpen = false }
        }
        item {
            val selectedTool = atelierTools.first { it.title == tool }
            AtelierHeading("YOUR WORKSPACE", if (tool == "المحافظ") "محافظك وأرصدتك" else tool, selectedTool.icon)
        }
        if (tool == "المحافظ" && wallets.isEmpty()) {
            item { SectionCard("لم تُنشأ محفظة بعد", "ابدأ بإنشاء محفظتك الرئيسية لتسجيل الدخل والمصروفات.") }
        } else if (tool == "المحافظ") {
            items(wallets, key = { it.id }) { wallet ->
                val balance = com.malekfinance.FinanceLedger.calculateBalance(wallet, transactions, transfers)
                AtelierWalletCard(wallet, balance, transactions.count { it.walletId == wallet.id && it.currencyCode == wallet.currencyCode })
            }
        }
        if (tool == "التصنيفات") item {
            GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AtelierHeading("DESIGNED BY YOU", "إدارة التصنيفات", Icons.Default.Tune)
                    AtelierFacts("تصنيفات نشطة" to "${categories.count { it.isActive }}", "مؤرشفة" to "${categories.count { !it.isActive }}")
                    Text("أنشئ تصنيفاتك الخاصة أو أعد تفعيل المؤرشف منها. أرشفة التصنيف لا تغيّر العمليات القديمة.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = categoryName,
                        onValueChange = { categoryName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("اسم التصنيف الجديد") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = categoryKind == "EXPENSE", onClick = { categoryKind = "EXPENSE" }, label = { Text("مصروف") })
                        FilterChip(selected = categoryKind == "INCOME", onClick = { categoryKind = "INCOME" }, label = { Text("دخل") })
                        FilterChip(selected = categoryKind == "BOTH", onClick = { categoryKind = "BOTH" }, label = { Text("كلاهما") })
                    }
                    GoldFormButton(
                        onClick = {
                            val name = com.malekfinance.FinanceCategoryPolicy.normalizedName(categoryName)
                            when {
                                name == null && categoryName.isBlank() -> status = "اكتب اسم التصنيف."
                                name == null -> status = "اسم التصنيف طويل؛ الحد الأقصى 32 حرفاً."
                                com.malekfinance.FinanceCategoryPolicy.nameAlreadyExists(categories.map { it.name }, name) -> status = "هذا التصنيف موجود بالفعل؛ يمكنك إعادة تفعيله من القائمة."
                                else -> scope.launch {
                                    if (isCreatingCategory) return@launch
                                    isCreatingCategory = true
                                    try {
                                        db.categoryDao().insert(com.malekfinance.FinanceCategory(name = name, kind = categoryKind))
                                        categoryName = ""
                                        status = "تمت إضافة التصنيف."
                                    } catch (_: Exception) {
                                        status = "تعذر إضافة التصنيف. تحقق من الاسم وحاول مجدداً."
                                    } finally {
                                        isCreatingCategory = false
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isCreatingCategory,
                        colors = ButtonDefaults.buttonColors(containerColor = FinanceColors.Primary)
                    ) { Text(if (isCreatingCategory) "جارٍ إضافة التصنيف..." else "إضافة التصنيف") }
                    categories.forEach { item ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    when (item.kind) { "INCOME" -> "تصنيف دخل"; "BOTH" -> "دخل ومصروف"; else -> "تصنيف مصروف" } +
                                        if (item.isActive) " • نشط" else " • مؤرشف",
                                    color = FinanceColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    runCatching {
                                        if (item.isActive) db.categoryDao().archive(item.id)
                                        else db.categoryDao().restore(item.id)
                                    }.onSuccess {
                                        status = if (item.isActive) "تمت أرشفة التصنيف؛ العمليات السابقة محفوظة." else "تمت إعادة تفعيل التصنيف."
                                    }.onFailure {
                                        status = "تعذر تحديث حالة التصنيف."
                                    }
                                }
                            }) {
                                Text(if (item.isActive) "أرشفة" else "تفعيل", color = if (item.isActive) FinanceColors.Expense else FinanceColors.PrimaryLight)
                            }
                        }
                    }
                }
            }
        }
        if (tool == "المحافظ") item {
            GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("إنشاء محفظة جديدة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = walletName, onValueChange = { walletName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("اسم المحفظة") }, singleLine = true)
                    OutlinedTextField(
                        value = openingBalance,
                        onValueChange = { openingBalance = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("الرصيد الافتتاحي ($walletCurrency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Text("العملة", color = FinanceColors.TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("YER", "USD", "SAR", "AED").forEach { code ->
                            FilterChip(selected = walletCurrency == code, onClick = { walletCurrency = code }, label = { Text(code) })
                        }
                    }
                    Text("نوع المحفظة", color = FinanceColors.TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASH" to "نقدية", "BANK" to "بنكية", "E_WALLET" to "إلكترونية").forEach { (code, label) ->
                            FilterChip(selected = walletType == code, onClick = { walletType = code }, label = { Text(label) })
                        }
                    }
                    GoldFormButton(
                        onClick = {
                            val name = walletName.trim()
                            val normalized = normalizeFinanceAmount(openingBalance).replace('٫', '.').replace(',', '.').trim()
                            val openingMinor = runCatching { normalized.toBigDecimalOrNull()?.movePointRight(2)?.longValueExact() }.getOrNull()
                            when {
                                name.isBlank() -> status = "اكتب اسماً للمحفظة."
                                wallets.any { it.name.equals(name, ignoreCase = true) } -> status = "يوجد بالفعل محفظة بهذا الاسم."
                                openingMinor == null -> status = "أدخل رصيداً افتتاحياً صحيحاً."
                                else -> scope.launch {
                                    if (isCreatingWallet) return@launch
                                    isCreatingWallet = true
                                    try {
                                        db.walletDao().insert(FinanceWallet(name = name, currencyCode = walletCurrency, openingBalanceMinor = openingMinor, walletType = walletType))
                                        walletName = ""
                                        openingBalance = "0"
                                        status = "تم إنشاء المحفظة بنجاح."
                                    } catch (_: Exception) {
                                        status = "تعذر إنشاء المحفظة. حاول مرة أخرى."
                                    } finally {
                                        isCreatingWallet = false
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isCreatingWallet,
                        colors = ButtonDefaults.buttonColors(containerColor = FinanceColors.Primary)
                    ) { Text(if (isCreatingWallet) "جارٍ إنشاء المحفظة..." else "إنشاء المحفظة") }
                }
            }
        }
        if (tool == "التحويلات") item {
            GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("تحويل بين محافظك", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("التحويل الداخلي لا يُسجّل دخلاً أو مصروفاً. التحويل الحالي متاح بين محافظ العملة نفسها فقط.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    Text("من المحفظة", color = FinanceColors.TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(wallets, key = { it.id }) { wallet ->
                            FilterChip(selected = fromWallet?.id == wallet.id, onClick = { fromWalletId = wallet.id }, label = { Text(wallet.name) })
                        }
                    }
                    Text("إلى المحفظة", color = FinanceColors.TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(wallets.filter { it.id != fromWallet?.id }, key = { it.id }) { wallet ->
                            FilterChip(selected = toWallet?.id == wallet.id, onClick = { toWalletId = wallet.id }, label = { Text(wallet.name) })
                        }
                    }
                    OutlinedTextField(value = transferAmount, onValueChange = { transferAmount = it }, modifier = Modifier.fillMaxWidth(), label = { Text("المبلغ (" + (fromWallet?.currencyCode ?: "—") + ")") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = transferNote, onValueChange = { transferNote = it }, modifier = Modifier.fillMaxWidth(), label = { Text("ملاحظة التحويل") }, singleLine = true)
                    if (fromWallet != null && toWallet != null && fromWallet.currencyCode != toWallet.currencyCode) {
                        Text("لا يمكن تحويل " + fromWallet.currencyCode + " إلى " + toWallet.currencyCode + " قبل تحديد سعر صرف موثوق.", color = FinanceColors.Expense, style = MaterialTheme.typography.bodySmall)
                    }
                    GoldFormButton(
                        onClick = {
                            val normalized = normalizeFinanceAmount(transferAmount).replace('٫', '.').replace(',', '.').trim()
                            val amountMinor = runCatching { normalized.toBigDecimalOrNull()?.movePointRight(2)?.longValueExact() }.getOrNull()
                            when {
                                fromWallet == null || toWallet == null -> status = "أنشئ محفظتين على الأقل لإجراء التحويل."
                                fromWallet.id == toWallet.id -> status = "اختر محفظتين مختلفتين."
                                fromWallet.currencyCode != toWallet.currencyCode -> status = "التحويل بين عملتين مختلفتين يحتاج سعر صرف واضحاً."
                                amountMinor == null || amountMinor <= 0L -> status = "أدخل مبلغ تحويل صحيحاً أكبر من صفر."
                                !com.malekfinance.FinanceLedger.hasSufficientFunds(fromWallet, amountMinor ?: 0L, transactions, transfers) -> status = "رصيد المحفظة المصدر لا يكفي لإتمام التحويل."
                                else -> scope.launch {
                                    if (isTransferring) return@launch
                                    isTransferring = true
                                    try {
                                        com.malekfinance.FinanceTransferOperations.transfer(
                                            db = db,
                                            fromWalletId = fromWallet.id,
                                            toWalletId = toWallet.id,
                                            amountMinor = amountMinor ?: 0L,
                                            note = transferNote
                                        )
                                        transferAmount = ""
                                        status = "تم تسجيل التحويل الداخلي وتحديث رصيدي المحفظتين."
                                    } catch (_: com.malekfinance.InsufficientWalletFundsException) {
                                        status = "رصيد المحفظة المصدر لا يكفي لإتمام التحويل."
                                    } catch (_: Exception) {
                                        status = "تعذر تسجيل التحويل. لم يتم تعديل أي رصيد."
                                    } finally {
                                        isTransferring = false
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isTransferring,
                        colors = ButtonDefaults.buttonColors(containerColor = FinanceColors.Primary)
                    ) { Text(if (isTransferring) "جارٍ تنفيذ التحويل..." else "تأكيد التحويل") }
                }
            }
        }
        if (status != null) item { Text(status!!, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall) }
        if (tool == "الحسابات") item { FinanceAccountsSection(db, accounts, transactions, debts, debtPayments) }
        if (tool == "الديون") item { DebtManagementSection(db, wallets, debts, debtPayments) }
        if (tool == "الميزانيات") item {
            GoldFormCard(colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AtelierHeading("SPEND WITH INTENT", "الميزانيات الشهرية", Icons.Default.Tune)
                    AtelierFacts("ميزانيات الشهر" to "${budgets.count { it.periodKey == budgetMonth.periodKey }}", "تصنيفات متاحة" to "${budgetCategories.size}")
                    Text("حدد سقفاً لكل تصنيف وعملة. الإنفاق يُحسب من المصروفات المسجلة خلال الشهر الحالي فقط.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    if (budgetCategories.isEmpty()) {
                        Text("أضف تصنيف مصروف نشطاً أولاً.", color = FinanceColors.TextSecondary)
                    } else {
                        Text("التصنيف", color = FinanceColors.TextSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(budgetCategories, key = { it.id }) { category ->
                                FilterChip(
                                    selected = budgetCategoryName == category.name,
                                    onClick = { budgetCategoryName = category.name },
                                    enabled = editingBudgetId == null,
                                    label = { Text(category.name) }
                                )
                            }
                        }
                        Text("العملة", color = FinanceColors.TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("YER", "USD", "SAR", "AED").forEach { code ->
                                FilterChip(selected = budgetCurrency == code, onClick = { budgetCurrency = code }, enabled = editingBudgetId == null, label = { Text(code) })
                            }
                        }
                        OutlinedTextField(
                            value = budgetLimit,
                            onValueChange = { budgetLimit = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("حد الميزانية ($budgetCurrency) لهذا الشهر") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        GoldFormButton(
                            onClick = {
                                val normalized = normalizeFinanceAmount(budgetLimit).replace('٫', '.').replace(',', '.').trim()
                                val limitMinor = runCatching { normalized.toBigDecimalOrNull()?.movePointRight(2)?.longValueExact() }.getOrNull()
                                val editingBudget = editingBudgetId?.let { id -> budgets.firstOrNull { it.id == id } }
                                val selectedCategory = editingBudget?.categoryName ?: budgetCategoryName.ifBlank { budgetCategories.first().name }
                                val selectedCurrency = editingBudget?.currencyCode ?: budgetCurrency
                                when {
                                    limitMinor == null || limitMinor <= 0L -> status = "أدخل حداً صحيحاً للميزانية أكبر من صفر."
                                    editingBudgetId != null && editingBudget == null -> {
                                        editingBudgetId = null
                                        budgetLimit = ""
                                        status = "لم تعد الميزانية المحددة موجودة؛ حدّث القائمة وحاول مجدداً."
                                    }
                                    editingBudget == null && budgetCategories.none { it.name == selectedCategory } -> status = "اختر تصنيف مصروف نشطاً."
                                    editingBudget == null && budgets.any { it.categoryName == selectedCategory && it.currencyCode == selectedCurrency && it.periodKey == budgetMonth.periodKey } -> status = "توجد ميزانية لهذا التصنيف والعملة في الشهر الحالي."
                                    else -> scope.launch {
                                        if (isCreatingBudget) return@launch
                                        isCreatingBudget = true
                                        try {
                                            check(com.malekfinance.FinanceBudgetPolicy.monthWindow(System.currentTimeMillis()).periodKey == budgetMonth.periodKey) { "Month changed; refresh the screen" }
                                            if (editingBudget != null) {
                                                val latest = budgets.firstOrNull { it.id == editingBudget.id } ?: error("Budget not found")
                                                val changed = db.budgetDao().update(latest.copy(limitMinor = limitMinor))
                                                check(changed == 1) { "Budget was not updated" }
                                                editingBudgetId = null
                                                status = "تم تحديث حد الميزانية دون تغيير تصنيفها أو عملتها أو شهرها."
                                            } else {
                                                db.budgetDao().insert(com.malekfinance.FinanceBudget(
                                                    categoryName = selectedCategory,
                                                    currencyCode = selectedCurrency,
                                                    periodKey = budgetMonth.periodKey,
                                                    limitMinor = limitMinor
                                                ))
                                                budgetCategoryName = selectedCategory
                                                status = "تم إنشاء الميزانية الشهرية."
                                            }
                                            budgetLimit = ""
                                        } catch (_: Exception) {
                                            status = "تعذر حفظ الميزانية؛ لم يتم تغيير بياناتها."
                                        } finally {
                                            isCreatingBudget = false
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isCreatingBudget && budgetCategories.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = FinanceColors.Primary)
                        ) { Text(if (isCreatingBudget) "جارٍ الحفظ..." else if (editingBudgetId != null) "حفظ تعديل الميزانية" else "إضافة ميزانية لهذا الشهر") }
                        if (editingBudgetId != null) {
                            TextButton(
                                onClick = {
                                    editingBudgetId = null
                                    budgetLimit = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("إلغاء تعديل الميزانية", color = FinanceColors.TextSecondary) }
                        }
                    }
                    val currentBudgets = budgets.filter { it.periodKey == budgetMonth.periodKey }
                    if (currentBudgets.isEmpty()) {
                        Text("لم تُحدد ميزانيات لهذا الشهر بعد.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    } else {
                        currentBudgets.forEach { budget ->
                            val spent = com.malekfinance.FinanceBudgetPolicy.calculateSpent(budget, transactions, budgetMonth.startMillis, budgetMonth.endExclusiveMillis)
                            val percent = com.malekfinance.FinanceBudgetPolicy.usagePercent(spent, budget.limitMinor)
                            val alert = com.malekfinance.FinanceBudgetPolicy.alertLevel(spent, budget.limitMinor)
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(budget.categoryName, fontWeight = FontWeight.SemiBold)
                                    Text("$percent%", color = if (alert == "OVER_LIMIT") FinanceColors.Expense else if (alert == "NEAR_LIMIT") FinanceColors.PrimaryLight else FinanceColors.TextSecondary)
                                }
                                HorizonBudgetPace(budget.limitMinor, spent, budget.currencyCode, budgetNow)
                                LinearProgressIndicator(
                                    progress = { atelierRatio(spent, java.math.BigInteger.valueOf(budget.limitMinor)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = if (alert == "OVER_LIMIT") FinanceColors.Expense else FinanceColors.Primary
                                )
                                Text(
                                    formatCurrencyMoney(spent, budget.currencyCode) + " من " + formatCurrencyMoney(budget.limitMinor, budget.currencyCode) +
                                        when (alert) {
                                            "OVER_LIMIT" -> " • تجاوزت الميزانية"
                                            "NEAR_LIMIT" -> " • اقتربت من الحد (80% أو أكثر)"
                                            else -> ""
                                        },
                                    color = if (alert == "OVER_LIMIT") FinanceColors.Expense else FinanceColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = {
                                        editingBudgetId = budget.id
                                        budgetCategoryName = budget.categoryName
                                        budgetCurrency = budget.currencyCode
                                        budgetLimit = java.math.BigDecimal.valueOf(budget.limitMinor, 2).stripTrailingZeros().toPlainString()
                                    }) { Text("تعديل الحد", color = FinanceColors.PrimaryLight) }
                                    TextButton(onClick = {
                                        scope.launch {
                                            runCatching { db.budgetDao().delete(budget.id) }
                                                .onSuccess {
                                                    if (editingBudgetId == budget.id) {
                                                        editingBudgetId = null
                                                        budgetLimit = ""
                                                    }
                                                    status = "تم حذف الميزانية."
                                                }
                                                .onFailure { status = "تعذر حذف الميزانية." }
                                        }
                                    }) { Text("حذف الميزانية") }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (tool == "الادخار") item { SavingsManagementSection(db, wallets, savingsGoals, savingsEntries) }
        if (tool == "الدخل المتكرر") item { RecurringIncomeSection(db, wallets, recurringIncomeRules, recurringIncomeEntries) }
        if (tool == "المصروف المتكرر") item { RecurringExpenseSection(db, wallets, budgetCategories, recurringExpenseRules, recurringExpenseEntries) }
        if (tool == "الفواتير") item { BillManagementSection(db, wallets, categories, bills, billPayments) }
    }
}


private fun formatCurrencyMoney(minor: Long, currencyCode: String): String =
    formatCurrencyMoney(java.math.BigInteger.valueOf(minor), currencyCode)

private fun formatCurrencyMoney(minor: java.math.BigInteger, currencyCode: String): String {
    val amount = java.math.BigDecimal(minor, 2)
    val formatted = java.text.NumberFormat.getNumberInstance(java.util.Locale("ar")).format(amount)
    val suffix = when (currencyCode) {
        "YER" -> "ر.ي"
        "USD" -> "$"
        "SAR" -> "ر.س"
        "AED" -> "د.إ"
        else -> currencyCode
    }
    return "$formatted $suffix"
}

private fun walletTypeLabel(type: String): String = when (type) {
    "BANK" -> "بنكية"
    "E_WALLET" -> "إلكترونية"
    else -> "نقدية"
}

@Composable
private fun SectionCard(title: String, subtitle: String, trailing: String? = null) {
    GoldFormCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = FinanceColors.Surface)
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            if (trailing != null) Text(trailing, color = FinanceColors.PrimaryLight, fontWeight = FontWeight.Bold)
        }
    }
}
