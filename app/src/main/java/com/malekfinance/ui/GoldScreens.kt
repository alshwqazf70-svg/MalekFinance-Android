package com.malekfinance.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.malekfinance.*
import java.math.BigInteger

@Composable
internal fun GoldCurrencies(selected: String, onSelect: (String) -> Unit) {
    LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        items(listOf("YER","USD","SAR","AED")) { code -> GoldFilterChip(code,selected==code) { onSelect(code) } }
    }
}

private data class GoldActivity(val name: String, val event: FinanceAccountEvent)

@Composable
internal fun GoldHome(transactions: List<FinanceTransaction>,wallets: List<FinanceWallet>,transfers: List<FinanceTransfer>,accounts: List<FinanceAccount>,debts: List<FinanceDebt>,payments: List<FinanceDebtPayment>,hidden: Boolean,onPrivacy: () -> Unit,onAdd: () -> Unit,onAccounts: () -> Unit,onJournal: () -> Unit,modifier: Modifier=Modifier) {
    var currency by rememberSaveable { mutableStateOf("YER") }
    val now=rememberFinanceClock()
    val balance=remember(wallets,transactions,transfers,currency) { wallets.filter { it.currencyCode==currency }.fold(BigInteger.ZERO) { total,wallet -> total+FinanceLedger.calculateBalance(wallet,transactions,transfers) } }
    val position=remember(transactions,debts,payments,currency,now) { FinanceAccountStatement.position(debts,payments,currency,asOf=now,transactions=transactions) }
    val recent=remember(transactions,accounts,debts,payments,currency) {
        val txGroups=transactions.groupBy {it.accountId}; val debtGroups=debts.groupBy {it.accountId}; val paymentGroups=payments.groupBy {it.debtId}
        val linked=accounts.filter {it.currencyCode==currency}.flatMap {account ->
            val ownDebts=debtGroups[account.id].orEmpty()
            FinanceAccountStatement.events(account,txGroups[account.id].orEmpty(),ownDebts,ownDebts.flatMap {paymentGroups[it.id].orEmpty()}).map {GoldActivity(account.name,it)}
        }
        val unlinked=transactions.filter {it.accountId==null && it.currencyCode==currency}.map {tx -> GoldActivity("دون حساب",FinanceAccountEvent("unlinked:${tx.id}",tx.createdAt,tx.note,tx.amountMinor,tx.kind in setOf("INCOME","DEBT_RECEIVED","SAVINGS_WITHDRAWAL"),false,false))}
        (linked+unlinked).sortedWith(compareByDescending<GoldActivity> {it.event.timestamp}.thenBy {it.event.key}).take(5)
    }
    LazyColumn(modifier.fillMaxSize().testTag("gold-home"),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(17.dp)) {
        item { GoldCurrencies(currency) { currency=it } }
        item { GoldBalanceCard(balance,currency,hidden,onPrivacy=onPrivacy) }
        item { Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) { GoldDebtTile("مبالغ لك",position.owedToMe,currency,true,Modifier.weight(1f),hidden); GoldDebtTile("مبالغ عليك",position.owedByMe,currency,false,Modifier.weight(1f),hidden) } }
        item { Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            GoldGradientCard(Modifier.weight(1f),onClick=onAccounts) { GoldIcon(Icons.Default.Groups); Text("الحسابات",fontWeight=FontWeight.Bold); Text("أشخاص ومحلات",style=MaterialTheme.typography.bodySmall,color=FinanceColors.TextSecondary) }
            GoldGradientCard(Modifier.weight(1f).testTag("gold-service-add"),onClick=onAdd) { GoldIcon(Icons.Default.ShoppingCart); Text("إضافة عملية سريعة",fontWeight=FontWeight.Bold) }
        } }
        item { HorizontalDivider(color=GoldTokens.Edge); Row(verticalAlignment=Alignment.CenterVertically) { Text("آخر العمليات",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge); TextButton(onClick=onJournal) { Text("عرض الكل") } } }
        if(recent.isEmpty()) item { GoldGradientCard { Text("لا توجد عمليات بهذه العملة بعد"); Text("أضف عملية حقيقية لبدء سجلك المالي.",color=FinanceColors.TextSecondary) } }
        items(recent,key={it.event.key}) { activity ->
            val event=activity.event
            GoldTransactionItem(activity.name,event.description,FinancePersonStatements.dateTime(event.timestamp),goldAmount(BigInteger.valueOf(event.amountMinor),currency,hidden),event.credit)
        }
        item { GoldCurrencies(currency) { currency=it } }
    }
}

@Composable
internal fun GoldTransactionItem(title: String,description: String,date: String,amount: String,credit: Boolean,warm: Boolean=false,modifier: Modifier=Modifier) {
    val text=if(warm) GoldTokens.Ink else FinanceColors.TextPrimary
    val secondary=if(warm) Color(0xFF766248) else FinanceColors.TextSecondary
    val color=if(credit) (if(warm) Color(0xFF157B37) else FinanceColors.Income) else (if(warm) Color(0xFFBE2929) else FinanceColors.Expense)
    Row(modifier.fillMaxWidth().padding(vertical=12.dp,horizontal=if(warm) 14.dp else 0.dp),horizontalArrangement=Arrangement.spacedBy(11.dp),verticalAlignment=Alignment.CenterVertically) {
        GoldIcon(if(credit) Icons.Default.CheckCircle else Icons.Default.ShoppingCart,tint=if(warm) color else GoldTokens.Gold)
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
            if(title.isNotBlank()) Text(title,color=text,fontWeight=FontWeight.Bold)
            Text(description,color=text,style=MaterialTheme.typography.bodyMedium)
            Text(date,color=secondary,style=MaterialTheme.typography.labelMedium)
        }
        Text(amount,Modifier.widthIn(max=118.dp),color=color,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun GoldServices(onWallets: () -> Unit,onAdd: () -> Unit,onReports: () -> Unit,onMore: () -> Unit,modifier: Modifier=Modifier) {
    LazyColumn(modifier.fillMaxSize().testTag("gold-services"),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        item { GoldWalletIllustration(Modifier.fillMaxWidth().height(235.dp)) }
        item { Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            GoldGradientCard(Modifier.weight(1f).testTag("gold-service-add"),onClick=onAdd) { GoldIcon(Icons.Default.AddCircle,tint=FinanceColors.Income); Text("إضافة عملية",style=MaterialTheme.typography.titleLarge); Text("بصوتك أو يدوياً",color=FinanceColors.TextSecondary) }
            GoldGradientCard(Modifier.weight(1f).testTag("gold-service-wallets"),onClick=onWallets) { GoldIcon(Icons.Default.AccountBalanceWallet); Text("المحافظ",style=MaterialTheme.typography.titleLarge); Text("أرصدة وحسابات",color=FinanceColors.TextSecondary) }
        } }
        item { Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            GoldGradientCard(Modifier.weight(1f).testTag("gold-service-more"),onClick=onMore) { GoldIcon(Icons.Default.Settings); Text("المزيد",style=MaterialTheme.typography.titleLarge); Text("إعدادات وأدوات",color=FinanceColors.TextSecondary) }
            GoldGradientCard(Modifier.weight(1f).testTag("gold-service-reports"),onClick=onReports) { GoldIcon(Icons.Default.BarChart); Text("التقارير",style=MaterialTheme.typography.titleLarge); Text("وتحليلات مفصلة",color=FinanceColors.TextSecondary) }
        } }
    }
}

/** Original vector-like illustration, all paths; not an emoji, bitmap screen or financial data. */
@Composable
internal fun GoldWalletIllustration(modifier: Modifier=Modifier) {
    Canvas(modifier.semantics { contentDescription="رسم توضيحي لمحفظة وعملات ذهبية ورسم صاعد" }) {
        val w=size.width; val h=size.height
        drawCircle(Brush.radialGradient(listOf(GoldTokens.Gold.copy(alpha=.2f),Color.Transparent),center=Offset(w*.5f,h*.58f),radius=w*.5f),w*.5f,Offset(w*.5f,h*.58f))
        val chart=Path().apply { moveTo(w*.17f,h*.45f); lineTo(w*.35f,h*.34f); lineTo(w*.48f,h*.41f); lineTo(w*.72f,h*.13f); lineTo(w*.83f,h*.13f) }
        drawPath(chart,GoldTokens.Gold,style=Stroke(5.dp.toPx(),cap=StrokeCap.Round))
        drawPath(Path().apply { moveTo(w*.76f,h*.06f); lineTo(w*.84f,h*.13f); lineTo(w*.77f,h*.22f) },GoldTokens.Bright,style=Stroke(4.dp.toPx(),cap=StrokeCap.Round))
        drawRoundRect(Brush.linearGradient(listOf(Color(0xFF805323),Color(0xFF24170C),Color(0xFF4C300F))),Offset(w*.22f,h*.36f),Size(w*.55f,h*.48f),CornerRadius(22.dp.toPx()))
        drawRoundRect(GoldTokens.Gold.copy(alpha=.7f),Offset(w*.24f,h*.39f),Size(w*.51f,h*.42f),CornerRadius(17.dp.toPx()),style=Stroke(1.dp.toPx()))
        drawRoundRect(Brush.linearGradient(listOf(Color(0xFF805018),Color(0xFF24170C))),Offset(w*.61f,h*.51f),Size(w*.2f,h*.18f),CornerRadius(9.dp.toPx()))
        drawCircle(GoldTokens.Bright,4.dp.toPx(),Offset(w*.67f,h*.60f))
        listOf(Triple(.18f,.80f,.08f),Triple(.35f,.85f,.075f),Triple(.81f,.82f,.07f),Triple(.75f,.35f,.06f)).forEach { (x,y,r) ->
            drawCircle(GoldTokens.Metal,w*r,Offset(w*x,h*y))
            drawCircle(GoldTokens.Edge,w*r*.8f,Offset(w*x,h*y),style=Stroke(1.5.dp.toPx()))
            drawLine(GoldTokens.Edge,Offset(w*x-w*r*.3f,h*y),Offset(w*x+w*r*.3f,h*y),2.dp.toPx())
        }
    }
}

@Composable
internal fun GoldDonutChart(mine: BigInteger,theirs: BigInteger,net: BigInteger,currency: String,modifier: Modifier=Modifier) {
    val total=mine+theirs
    val fraction=atelierRatio(mine,total)
    BoxWithConstraints(modifier.fillMaxWidth().heightIn(min=205.dp),contentAlignment=Alignment.Center) {
        val diameter=minOf(maxWidth,218.dp)
        Canvas(Modifier.size(diameter).semantics { contentDescription="مبالغ لك ${goldMoney(mine,currency)}، مبالغ عليك ${goldMoney(theirs,currency)}" }) {
            val stroke=25.dp.toPx(); val inset=stroke/2
            drawArc(Color(0xFF382B18),-90f,360f,false,Offset(inset,inset),Size(size.width-stroke,size.height-stroke),style=Stroke(stroke))
            if(total.signum()>0) {
                if(mine.signum()>0) drawArc(FinanceColors.Income,-90f,360f*fraction,false,Offset(inset,inset),Size(size.width-stroke,size.height-stroke),style=Stroke(stroke))
                if(theirs.signum()>0) drawArc(FinanceColors.Expense,-90f+360f*fraction,360f*(1-fraction),false,Offset(inset,inset),Size(size.width-stroke,size.height-stroke),style=Stroke(stroke))
            }
        }
        Column(Modifier.width(diameter * .66f),horizontalAlignment=Alignment.CenterHorizontally) { Text("صافي الرصيد",color=FinanceColors.TextSecondary,style=MaterialTheme.typography.labelLarge); Text(goldNumber(net),color=GoldTokens.Cream,fontSize=if(diameter<170.dp) 17.sp else 21.sp,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium.copy(textDirection=androidx.compose.ui.text.style.TextDirection.Ltr)); Text(goldCurrency(currency),color=FinanceColors.TextSecondary,style=MaterialTheme.typography.labelMedium) }
    }
}

@Composable
internal fun GoldReports(transactions: List<FinanceTransaction>,wallets: List<FinanceWallet>,transfers: List<FinanceTransfer>,debts: List<FinanceDebt>,payments: List<FinanceDebtPayment>,onDetails: (String,Long,Long) -> Unit,modifier: Modifier=Modifier) {
    var currency by rememberSaveable { mutableStateOf("YER") }
    var period by rememberSaveable { mutableStateOf("هذا الشهر") }
    var from by rememberSaveable { mutableStateOf("") }; var to by rememberSaveable { mutableStateOf("") }
    var appliedFrom by rememberSaveable { mutableStateOf<Long?>(null) }; var appliedTo by rememberSaveable { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf("") }
    val now=rememberFinanceClock()
    val range=if(period=="مخصص" && appliedFrom!=null && appliedTo!=null) appliedFrom!! to appliedTo!! else FinanceReportAnalytics.periodWindow(if(period=="هذا العام") FinanceReportRange.YEARLY else FinanceReportRange.MONTHLY,now)
    val rows=remember(transactions,currency,range) { FinanceJournal.filter(transactions,FinanceJournalQuery(currency=currency,startInclusive=range.first,endExclusive=range.second)) }
    val totals=FinanceJournal.totals(rows).firstOrNull()
    val balance=remember(wallets,transactions,transfers,currency,range.second) {
        val historicalRows=transactions.filter {it.createdAt<range.second}
        val historicalTransfers=transfers.filter {it.createdAt<range.second}
        wallets.filter {it.currencyCode==currency}.fold(BigInteger.ZERO) {sum,wallet -> sum+FinanceLedger.calculateBalance(wallet,historicalRows,historicalTransfers)}
    }
    val pos=FinanceAccountStatement.position(debts,payments,currency,asOf=minOf(now,range.second-1),transactions=transactions)
    LazyColumn(modifier.fillMaxSize().testTag("gold-reports"),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(17.dp)) {
        item { LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) { items(listOf("هذا الشهر","هذا العام","مخصص")) { label -> GoldFilterChip(label,period==label) { period=label } } } }
        if(period=="مخصص") item { GoldGradientCard {
            OutlinedTextField(from,{from=it},label={Text("من YYYY-MM-DD")},modifier=Modifier.fillMaxWidth())
            OutlinedTextField(to,{to=it},label={Text("إلى YYYY-MM-DD")},modifier=Modifier.fillMaxWidth())
            GoldGlowButton("تطبيق الفترة",Icons.Default.DateRange) {
                val start=FinanceBillPolicy.parseLocalDate(from); val end=FinanceBillPolicy.parseLocalDate(to)
                if(start==null || end==null || end<start) error="أدخل فترة صحيحة" else { appliedFrom=start; appliedTo=FinanceTime.calendar(end).apply { add(java.util.Calendar.DAY_OF_YEAR,1) }.timeInMillis; error="" }
            }
            if(error.isNotBlank()) Text(error,color=FinanceColors.Expense)
            if(appliedFrom==null) Text("تُعرض بيانات هذا الشهر حتى تطبيق فترة صحيحة.",color=FinanceColors.TextSecondary)
        } }
        item { GoldGradientCard(prominent=true) {
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    Text("● مبالغ لك",color=FinanceColors.Income,fontWeight=FontWeight.Bold)
                    Text(goldMoney(pos.owedToMe,currency),style=MaterialTheme.typography.titleMedium)
                    Text("● مبالغ عليك",color=FinanceColors.Expense,fontWeight=FontWeight.Bold)
                    Text(goldMoney(pos.owedByMe,currency),style=MaterialTheme.typography.titleMedium)
                }
                GoldDonutChart(pos.owedToMe,pos.owedByMe,balance,currency,Modifier.weight(1.2f))
            }
            Text("الحلقة: المستحقات المتبقية حتى نهاية الفترة أو الآن. المركز: رصيد محافظ العملة، وهو مستقل عن المستحقات.",color=FinanceColors.TextSecondary,style=MaterialTheme.typography.bodySmall)
        } }
        item { Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            GoldGradientCard(Modifier.weight(1f)) { GoldIcon(Icons.Default.TrendingUp); Text("الدخل"); Text(goldMoney(totals?.income ?: BigInteger.ZERO,currency),style=MaterialTheme.typography.titleLarge) }
            GoldGradientCard(Modifier.weight(1f)) { GoldIcon(Icons.Default.ShoppingBag); Text("المصروفات"); Text(goldMoney(totals?.expense ?: BigInteger.ZERO,currency),style=MaterialTheme.typography.titleLarge) }
        } }
        item { GoldGlowButton("عرض التفاصيل",Icons.Default.Description,onClick={onDetails(currency,range.first,range.second)}) }
        item { GoldCurrencies(currency) { currency=it } }
    }
}

@Composable
internal fun GoldToolsMenu(onTool: (String) -> Unit,onJournal: () -> Unit,onPlanning: () -> Unit,onBackup: () -> Unit,onAppearance: () -> Unit,onBuild: () -> Unit,modifier: Modifier=Modifier) {
    LazyColumn(modifier.fillMaxSize().testTag("gold-tools"),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        items(atelierTools,key={it.title}) { tool -> GoldGradientCard(modifier=Modifier.testTag("gold-tool-${tool.title}"),onClick={onTool(tool.title)}) { Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {GoldIcon(tool.icon);Column {Text(tool.title,fontWeight=FontWeight.Bold);Text(tool.subtitle,color=FinanceColors.TextSecondary)}} } }
        item { GoldGlowButton("سجل العمليات والبحث",Icons.Default.ReceiptLong,onClick=onJournal) }
        item { GoldGlowButton("المتابعة والتخطيط",Icons.Default.EventNote,onClick=onPlanning) }
        item { GoldGlowButton("النسخ الاحتياطي والاستعادة",Icons.Default.Lock,onClick=onBackup) }
        item { GoldGlowButton("إعدادات المظهر",Icons.Default.Palette,onClick=onAppearance) }
        item { GoldGlowButton("معلومات الإصدار",Icons.Default.Info,onClick=onBuild) }
    }
}
