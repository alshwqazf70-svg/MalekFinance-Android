package com.malekfinance.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.app.DatePickerDialog
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.malekfinance.*
import kotlinx.coroutines.launch

@Composable
internal fun GoldAccountsScreen(db: FinanceDb,accounts: List<FinanceAccount>,transactions: List<FinanceTransaction>,debts: List<FinanceDebt>,payments: List<FinanceDebtPayment>,onManage: () -> Unit,onAddTransaction: (Long, Boolean) -> Unit,initialSelectedAccountId: Long? = null,modifier: Modifier=Modifier) {
    var selectedId by rememberSaveable { mutableStateOf(initialSelectedAccountId) }
    LaunchedEffect(initialSelectedAccountId) { if (initialSelectedAccountId != null) selectedId = initialSelectedAccountId }
    var filter by rememberSaveable { mutableStateOf("الكل") }
    var query by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }; var currency by rememberSaveable { mutableStateOf("YER") }; var type by rememberSaveable { mutableStateOf("PERSON") }
    var busy by remember { mutableStateOf(false) }; var error by remember { mutableStateOf("") }
    var pendingDeleteAccount by remember { mutableStateOf<FinanceAccount?>(null) }
    var deleteTargetId by remember { mutableStateOf<Long?>(null) }
    var deleteStatus by remember { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    val selected=accounts.firstOrNull { it.id==selectedId }

    val pendingAccount = pendingDeleteAccount
    if (pendingAccount != null) {
        val linkedTransactions = transactions.count { it.accountId == pendingAccount.id }
        val linkedDebts = debts.count { it.accountId == pendingAccount.id }
        val targets = accounts.filter { it.id != pendingAccount.id && it.currencyCode == pendingAccount.currencyCode }
        AlertDialog(
            onDismissRequest = { if (!busy) { pendingDeleteAccount = null; deleteTargetId = null } },
            title = { Text("حذف الحساب") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("العمليات المرتبطة: $linkedTransactions · الديون: $linkedDebts")
                    if (linkedTransactions + linkedDebts > 0) {
                        Text("لن نحذف السجلات المالية. اختر حساباً آخر بنفس العملة لنقل كامل السجل إليه أولاً:")
                        targets.forEach { target ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = deleteTargetId == target.id, onClick = { deleteTargetId = target.id }, enabled = !busy)
                                Text(target.name + " · " + FinanceExportData.accountType(target))
                            }
                        }
                        if (targets.isEmpty()) Text("لا يوجد حساب آخر بنفس العملة. أنشئ حساباً بديلاً أولاً.", color = FinanceColors.Expense)
                    } else Text("هذا الحساب فارغ. سيتم حذفه نهائياً.")
                    if (deleteStatus.isNotBlank()) Text(deleteStatus, color = FinanceColors.Expense)
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && (linkedTransactions + linkedDebts == 0 || deleteTargetId != null), onClick = {
                    busy = true
                    scope.launch {
                        try {
                            FinanceAccountOperations.delete(db, pendingAccount.id, deleteTargetId)
                            if (selectedId == pendingAccount.id) selectedId = null
                            pendingDeleteAccount = null
                            deleteTargetId = null
                            deleteStatus = ""
                        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                        catch (failure: Exception) { deleteStatus = failure.message ?: "تعذر حذف الحساب." }
                        finally { busy = false }
                    }
                }) { Text(if (busy) "جارٍ الحذف…" else "نقل السجل وحذف الحساب") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { pendingDeleteAccount = null; deleteTargetId = null }) { Text("إلغاء") } }
        )
    }
    BackHandler(selectedId!=null) { selectedId=null }
    if(creating) AlertDialog(onDismissRequest={if(!busy) creating=false},title={Text("إنشاء حساب مستقل")},text={
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(name,{name=it.take(120)},label={Text("اسم الحساب")},enabled=!busy,modifier=Modifier.fillMaxWidth())
            Text("نوع الحساب")
            LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) { items(listOf("PERSON" to "شخص","BUSINESS" to "محل","ENTITY" to "مورد / جهة")) { (code,label) -> GoldFilterChip(label,type==code) { if(!busy) type=code } } }
            GoldCurrencies(currency) { if(!busy) currency=it }
            if(error.isNotBlank()) Text(error,color=FinanceColors.Expense)
        }
    },confirmButton={TextButton(enabled=!busy && name.isNotBlank(),onClick={busy=true;scope.launch {
        try { selectedId=FinanceAccountOperations.getOrCreate(db,name,currency,type); name=""; creating=false; error="" }
        catch(cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch(_: Exception) { error="تعذر إنشاء الحساب؛ راجع الاسم والعملة." }
        finally {busy=false}
    }}) {Text(if(busy) "جارٍ الحفظ…" else "إنشاء الحساب")}},dismissButton={TextButton(enabled=!busy,onClick={creating=false}) {Text("إلغاء")}})
    if(selected!=null) {
        GoldAccountDetail(db,selected,transactions,debts,payments,onBack={selectedId=null},onManage=onManage,onDeleteAccount={ pendingDeleteAccount = selected; deleteTargetId = null; deleteStatus = "" },onAddTransaction={manual -> onAddTransaction(selected.id,manual)},modifier=modifier)
        return
    }
    val matching=remember(accounts,filter,query) { accounts.filter { account ->
        account.name.contains(query.trim(),true) && when(filter) { "أشخاص" -> account.accountType=="PERSON"; "محلات" -> account.accountType=="BUSINESS"; "موردون" -> account.accountType=="ENTITY"; else -> true }
    } }
    LazyColumn(modifier.fillMaxSize().testTag("gold-accounts"),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick={searchOpen=!searchOpen}) {Icon(Icons.Default.Search,"البحث في الحسابات",tint=GoldTokens.Gold)}
                Text("الحسابات",Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                IconButton(onClick={creating=true}) {Icon(Icons.Default.Add,"إضافة حساب",tint=GoldTokens.Bright)}
            }
        }
        if(searchOpen) item { OutlinedTextField(query,{query=it},label={Text("ابحث باسم الشخص أو المحل أو المورد")},modifier=Modifier.fillMaxWidth(),singleLine=true) }
        item { LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp)) { items(listOf("الكل","أشخاص","محلات","موردون")) { label -> GoldFilterChip(label,filter==label) { filter=label } } } }
        if(filter=="موردون") item { Text("يشمل الموردين والجهات المسجلة بنوع «أخرى / جهة»؛ لا نغيّر تصنيف بياناتك القديمة.",style=MaterialTheme.typography.bodySmall,color=FinanceColors.TextSecondary) }
        if(matching.isEmpty()) item { GoldGradientCard { Text("لا توجد حسابات مطابقة"); Text("أضف حساباً أو غيّر البحث والفئة.",color=FinanceColors.TextSecondary) } }
        items(matching,key={it.id}) { account ->
            val position=remember(account,transactions,debts,payments) { FinanceAccountStatement.position(debts,payments,account.currencyCode,account.id,transactions=transactions) }
            val count=remember(account,transactions,debts,payments) { FinanceAccountStatement.events(account,transactions,debts,payments).size }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GoldAccountItem(account,position,count) { selectedId=account.id }
                TextButton(onClick = { pendingDeleteAccount = account; deleteTargetId = null; deleteStatus = "" }, modifier = Modifier.align(Alignment.End).testTag("delete-account-${account.id}")) {
                    Icon(Icons.Default.Delete, contentDescription = null)
                    Spacer(Modifier.width(5.dp))
                    Text("حذف الحساب")
                }
            }
        }
    }
}

@Composable
internal fun GoldAccountItem(account: FinanceAccount,position: FinanceAccountPosition,count: Int,onClick: () -> Unit) {
    GoldGradientCard(onClick=onClick,modifier=Modifier.testTag("gold-account-${account.id}")) {
        Row(horizontalArrangement=Arrangement.spacedBy(13.dp),verticalAlignment=Alignment.CenterVertically) {
            GoldIcon(when(account.accountType) {"PERSON" -> Icons.Default.Person; "BUSINESS" -> Icons.Default.Storefront; else -> Icons.Default.Business})
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(account.name,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                Text(FinanceExportData.accountType(account)+" · $count عملية",color=FinanceColors.TextSecondary,style=MaterialTheme.typography.bodyMedium)

            }
            Icon(Icons.Default.ChevronLeft,null,tint=GoldTokens.Gold)
        }
        HorizontalDivider(color=GoldTokens.Edge.copy(alpha=.5f))
        Text(goldPositionLabel(position.net),color=FinanceColors.TextSecondary,style=MaterialTheme.typography.labelLarge)
        GoldBalanceValue(position.net,account.currencyCode,
            color=when(position.net.signum()) { -1 -> FinanceColors.Expense; 1 -> FinanceColors.Income; else -> GoldTokens.Cream })
        if(position.owedToMe.signum()>0 && position.owedByMe.signum()>0) {
            Text("لك ${goldMoney(position.owedToMe,account.currencyCode)} · عليك ${goldMoney(position.owedByMe,account.currencyCode)}",
                color=FinanceColors.TextSecondary,style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun GoldAccountDetail(db: FinanceDb,account: FinanceAccount,transactions: List<FinanceTransaction>,debts: List<FinanceDebt>,payments: List<FinanceDebtPayment>,onBack: () -> Unit,onManage: () -> Unit,onDeleteAccount: () -> Unit,onAddTransaction: (Boolean) -> Unit,modifier: Modifier) {
    val context = LocalContext.current
    val exportScope = rememberCoroutineScope()
    var exportBusy by remember { mutableStateOf(false) }
    var accountStartDay by rememberSaveable(account.id) { mutableStateOf<Long?>(null) }
    var accountEndDay by rememberSaveable(account.id) { mutableStateOf<Long?>(null) }
    var selectedEventKeys by rememberSaveable(account.id) { mutableStateOf(setOf<String>()) }
    val events = remember(account,transactions,debts,payments) { FinanceAccountStatement.events(account,transactions,debts,payments) }
    fun chooseAccountDate(initial: Long?, onPicked: (Long) -> Unit) {
        val now = System.currentTimeMillis()
        val calendar = FinanceTime.calendar(initial ?: now)
        DatePickerDialog(context, { _, year, month, day ->
            val picked = FinanceTime.calendar(now).apply {
                set(java.util.Calendar.YEAR, year); set(java.util.Calendar.MONTH, month); set(java.util.Calendar.DAY_OF_MONTH, day)
                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
            onPicked(picked)
        }, calendar.get(java.util.Calendar.YEAR), calendar.get(java.util.Calendar.MONTH), calendar.get(java.util.Calendar.DAY_OF_MONTH)).show()
    }
    fun accountDateLabel(day: Long?): String = day?.let {
        java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale("ar")).apply { timeZone = FinanceTime.timeZone() }.format(java.util.Date(it))
    } ?: "اختر التاريخ"
    fun exportFile(pdf: Boolean, exportEvents: List<FinanceAccountEvent>) {
        if(exportBusy) return
        exportBusy=true
        exportScope.launch {
            try {
                val file=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    if(pdf) FinanceAccountExportFiles.createPdf(context,account,exportEvents,events)
                    else FinanceAccountExportFiles.createExcel(context,account,exportEvents,events)
                }
                val mime=if(pdf) "application/pdf" else "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                val send=FinanceAccountExportFiles.shareIntent(context,file,mime,"كشف حساب ${account.name} — MK Finance")
                context.startActivity(Intent.createChooser(send,if(pdf) "إرسال كشف PDF" else "إرسال ملف Excel"))
            } catch(cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch(_: Exception) {
                android.widget.Toast.makeText(context,"تعذر إنشاء الملف أو مشاركته؛ حاول مجدداً.",android.widget.Toast.LENGTH_LONG).show()
            } finally { exportBusy=false }
        }
    }
    var correction by remember(account.id) { mutableStateOf<FinanceTransaction?>(null) }
    var correcting by remember { mutableStateOf(false) }
    var correctionStatus by remember(account.id) { mutableStateOf("") }
    var pendingDeleteTransaction by remember { mutableStateOf<FinanceTransaction?>(null) }
    var deletingTransaction by remember { mutableStateOf(false) }
    var deleteTransactionStatus by remember { mutableStateOf("") }
    val pending=correction

    val pendingDelete = pendingDeleteTransaction
    if (pendingDelete != null) AlertDialog(
        onDismissRequest = { if (!deletingTransaction) pendingDeleteTransaction = null },
        title = { Text("تأكيد حذف العملية") },
        text = { Text("حذف «${pendingDelete.note}» بقيمة ${goldMoney(java.math.BigInteger.valueOf(pendingDelete.amountMinor), account.currencyCode)}؟ سيُعاد احتساب كشف الحساب ورصيد المحفظة. لا يمكن التراجع عن الحذف.") },
        confirmButton = {
            TextButton(enabled = !deletingTransaction, onClick = {
                deletingTransaction = true
                exportScope.launch {
                    try {
                        FinanceTransactionOperations.delete(db, pendingDelete)
                        deleteTransactionStatus = "تم حذف العملية وإعادة احتساب الأرصدة."
                    } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                    catch (_: Exception) { deleteTransactionStatus = "تعذر الحذف؛ قد تكون العملية مرتبطة بدين أو سداد أو تغيرت منذ فتح الكشف." }
                    finally { deletingTransaction = false; pendingDeleteTransaction = null }
                }
            }) { Text(if (deletingTransaction) "جارٍ الحذف…" else "تأكيد الحذف") }
        },
        dismissButton = { TextButton(enabled = !deletingTransaction, onClick = { pendingDeleteTransaction = null }) { Text("إلغاء") } }
    )
    if(pending!=null) AlertDialog(
        onDismissRequest={if(!correcting) correction=null},
        title={Text("تصحيح شراء غير مسدد")},
        text={Text("${pending.note}\n${goldMoney(java.math.BigInteger.valueOf(pending.amountMinor),account.currencyCode)}\nسيُلغى تصنيف المصروف النقدي وتُعكس خصمته من المحفظة، ويُسجّل بدلاً منه شراء آجل على حساب ${account.name} بنفس المبلغ والتاريخ. لا تستخدم هذا الخيار إن كنت دفعت نقداً أو سجلت الدين مسبقاً.")},
        confirmButton={TextButton(enabled=!correcting,onClick={
            correcting=true
            exportScope.launch {
                try {
                    FinanceCreditPurchaseOperations.convertExpense(db,pending)
                    correction=null
                    correctionStatus="تم تصحيح العملية إلى شراء آجل غير مسدد، دون دين مكرر أو خصم نقدي."
                } catch(cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch(_: Exception) { correctionStatus="تعذر التصحيح؛ ربما تغير السجل أو كان مرتبطاً بسداد أو عملية أخرى. لم يُحفظ أي جزء من التصحيح."; correction=null }
                finally { correcting=false }
            }
        },modifier=Modifier.testTag("confirm-credit-correction")) {Text(if(correcting) "جارٍ التصحيح…" else "تأكيد: لم أسدد هذه المشتريات")}},
        dismissButton={TextButton(enabled=!correcting,onClick={correction=null}) {Text("إلغاء")}})
    var filter by rememberSaveable(account.id) { mutableStateOf("جميع العمليات") }
    val position=remember(account,transactions,debts,payments) { FinanceAccountStatement.position(debts,payments,account.currencyCode,account.id,transactions=transactions) }
    val matching=events.filter { when(filter) {"مشتريات" -> it.purchase; "مدفوعات" -> it.payment; else -> true} }
    val accountEndExclusive = accountEndDay?.let { FinanceTime.calendar(it).apply { add(java.util.Calendar.DAY_OF_MONTH, 1) }.timeInMillis }
    val filteredEvents = matching.filter { event ->
        (accountStartDay == null || event.timestamp >= accountStartDay!!) &&
            (accountEndExclusive == null || event.timestamp < accountEndExclusive)
    }
    val selectedEvents = filteredEvents.filter { it.key in selectedEventKeys }
    LaunchedEffect(filteredEvents.map { it.key }) {
        val visibleKeys = filteredEvents.map { it.key }.toSet()
        selectedEventKeys = selectedEventKeys.intersect(visibleKeys)
    }
    LazyColumn(modifier.fillMaxSize().testTag("gold-account-statement"),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(13.dp)) {
        item { GoldScreenHeader("كشف حساب ${account.name}",onBack,trailing=Icons.Default.Storefront) }
        if(correctionStatus.isNotBlank()) item {Text(correctionStatus,color=GoldTokens.Bright)}
        if(deleteTransactionStatus.isNotBlank()) item { Text(deleteTransactionStatus, color = GoldTokens.Bright) }
        item { GoldGradientCard(prominent=true) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                GoldIcon(if(account.accountType=="PERSON") Icons.Default.Person else Icons.Default.Storefront)
                Column(Modifier.weight(1f)) {Text(account.name,fontWeight=FontWeight.Bold);Text(goldPositionLabel(position.net),color=FinanceColors.TextSecondary)}
            }
            GoldBalanceValue(position.net,account.currencyCode,large=true,
                color=if(position.net.signum()<0) FinanceColors.Expense else GoldTokens.Bright)
        } }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                GoldGlowButton("إضافة بالصوت", Icons.Default.Mic, onClick = { onAddTransaction(false) }, modifier = Modifier.weight(1f))
                GoldGlowButton("إضافة يدوية", Icons.Default.Edit, onClick = { onAddTransaction(true) }, modifier = Modifier.weight(1f))
            }
        }
        item { LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {items(listOf("جميع العمليات","مشتريات","مدفوعات")) {label -> GoldFilterChip(label,filter==label) {filter=label}}} }
        item {
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("تحديد الفترة الزمنية",color=GoldTokens.Gold,fontWeight=FontWeight.Bold)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick={chooseAccountDate(accountStartDay) { accountStartDay=it }},modifier=Modifier.weight(1f)) {
                        Text("من: ${accountDateLabel(accountStartDay)}")
                    }
                    OutlinedButton(onClick={chooseAccountDate(accountEndDay ?: accountStartDay) { accountEndDay=it }},modifier=Modifier.weight(1f)) {
                        Text("إلى: ${accountDateLabel(accountEndDay)}")
                    }
                }
                if(accountStartDay!=null && accountEndDay!=null && accountEndDay!! < accountStartDay!!) {
                    Text("تاريخ النهاية يجب أن يكون بعد تاريخ البداية.",color=FinanceColors.Expense,style=MaterialTheme.typography.bodySmall)
                }
                if(accountStartDay!=null || accountEndDay!=null) {
                    TextButton(onClick={accountStartDay=null;accountEndDay=null;selectedEventKeys=emptySet()}) { Text("مسح الفترة المحددة") }
                }
            }
        }
        if(filteredEvents.isNotEmpty()) item {
            GoldGradientCard {
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        Text("تحديد عمليات هذا الحساب",fontWeight=FontWeight.Bold)
                        Text("${selectedEvents.size} / ${filteredEvents.size}",color=GoldTokens.Bright)
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick={
                            selectedEventKeys=if(selectedEvents.size==filteredEvents.size) selectedEventKeys-filteredEvents.map { it.key }.toSet()
                            else selectedEventKeys+filteredEvents.map { it.key }
                        }) { Text(if(selectedEvents.size==filteredEvents.size) "إلغاء تحديد الكل" else "تحديد الكل") }
                        TextButton(onClick={selectedEventKeys=emptySet()},enabled=selectedEvents.isNotEmpty()) { Text("مسح التحديد") }
                    }
                    if(selectedEvents.isNotEmpty()) {
                        val total=selectedEvents.fold(java.math.BigInteger.ZERO) { sum,event -> sum+java.math.BigInteger.valueOf(event.amountMinor) }
                        Text("تم تحديد ${selectedEvents.size} عملية · ${goldMoney(total,account.currencyCode)}",color=FinanceColors.TextSecondary)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            GoldGlowButton("مشاركة",Icons.Default.Share,onClick={
                                val report=FinanceAccountShareReport.build(account,selectedEvents,balanceContext=events)
                                val send=Intent(Intent.ACTION_SEND).apply {
                                    type="text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT,"العمليات المحددة من حساب ${account.name}")
                                    putExtra(Intent.EXTRA_TEXT,report)
                                }
                                context.startActivity(Intent.createChooser(send,"إرسال العمليات المحددة"))
                            },modifier=Modifier.weight(1f))
                            GoldGlowButton("PDF",Icons.Default.PictureAsPdf,enabled=!exportBusy,onClick={exportFile(true,selectedEvents)},modifier=Modifier.weight(1f))
                            GoldGlowButton("Excel",Icons.Default.TableChart,enabled=!exportBusy,onClick={exportFile(false,selectedEvents)},modifier=Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        if(filteredEvents.isEmpty()) item { GoldGradientCard { Text("لا توجد حركات مطابقة لهذا الحساب أو الفترة المحددة") } }
        items(filteredEvents,key={it.key}) { event ->
            Row(verticalAlignment=Alignment.CenterVertically) {
                Checkbox(checked=event.key in selectedEventKeys,onCheckedChange={checked ->
                    selectedEventKeys=if(checked) selectedEventKeys+event.key else selectedEventKeys-event.key
                })
                Text("تحديد للإرسال",color=FinanceColors.TextSecondary,style=MaterialTheme.typography.labelMedium)
            }
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GoldTokens.Cream)) {
                GoldTransactionItem("",event.description,FinancePersonStatements.dateTime(event.timestamp),goldMoney(java.math.BigInteger.valueOf(event.amountMinor),account.currencyCode),event.credit,warm=true)
            }
            val originalTransaction = transactions.firstOrNull {
                "transaction:${it.id}" == event.key && it.accountId == account.id && it.currencyCode == account.currencyCode
            }
            if (originalTransaction != null && FinanceTransactionOperations.isOrdinary(originalTransaction)) {
                TextButton(
                    enabled = !deletingTransaction && !correcting,
                    onClick = { pendingDeleteTransaction = originalTransaction },
                    modifier = Modifier.testTag("delete-account-transaction-${originalTransaction.id}")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null)
                    Spacer(Modifier.width(5.dp))
                    Text("حذف العملية")
                }
            }
            if(event.cashMovement && !event.credit) {
                Text("مصروف نقدي مسدد · لا يدخل في المستحقات",color=FinanceColors.TextSecondary,style=MaterialTheme.typography.labelMedium)
                if(originalTransaction!=null && FinanceCreditPurchaseOperations.canConvert(originalTransaction)) {
                    TextButton(enabled=!correcting,onClick={correction=originalTransaction},modifier=Modifier.testTag("correct-credit-${originalTransaction.id}")) {
                        Text("تصحيح: أخذتها على الحساب ولم أسددها")
                    }
                }
            }
        }
        item { GoldGradientCard {
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                GoldDebtTile("المتبقي لك",position.owedToMe,account.currencyCode,true,Modifier.weight(1f))
                GoldDebtTile("المتبقي عليك",position.owedByMe,account.currencyCode,false,Modifier.weight(1f))
            }
            HorizontalDivider(color=GoldTokens.Edge)
            Text("الصافي: ${goldMoney(position.net,account.currencyCode)}",fontWeight=FontWeight.Bold)
            Text("المجاميع هي المستحقات المتبقية بعد الدفعات. العمليات النقدية المسددة لا تنشئ ديناً جديداً.",color=FinanceColors.TextSecondary,style=MaterialTheme.typography.bodySmall)
        } }
        item {
            if(exportBusy) Text("جارٍ إعداد الكشف…",color=GoldTokens.Bright)
            Text("تصدير كشف الحساب", color = GoldTokens.Gold, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GoldGlowButton("مشاركة", Icons.Default.Share, onClick = {
                    runCatching {
                        val report = FinanceAccountShareReport.build(account, events)
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "كشف حساب ${account.name} — MK Finance")
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        context.startActivity(Intent.createChooser(send, "إرسال كشف حساب ${account.name}"))
                    }.onFailure {
                        android.widget.Toast.makeText(context, "تعذر مشاركة كشف الحساب: ${it.localizedMessage.orEmpty()}", android.widget.Toast.LENGTH_LONG).show()
                    }
                }, modifier = Modifier.weight(1f))
                GoldGlowButton("PDF", Icons.Default.PictureAsPdf, enabled=!exportBusy,
                    onClick={exportFile(true,events)}, modifier=Modifier.weight(1f))
                GoldGlowButton("Excel", Icons.Default.TableChart, enabled=!exportBusy,
                    onClick={exportFile(false,events)}, modifier=Modifier.weight(1f))
            }
        }
        item { GoldGlowButton("إدارة الحساب وتصحيح الروابط",Icons.Default.ManageAccounts,onClick=onManage) }
        item { GoldGlowButton("حذف هذا الحساب",Icons.Default.Delete,onClick=onDeleteAccount) }
    }
}
