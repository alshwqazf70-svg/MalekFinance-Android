package com.malekfinance.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.malekfinance.FinanceAssistantStudio

/** Presentation only. The microphone receives the protected controller's original action. */
@Composable
internal fun AssistantStudio(command: String,onChange: (String) -> Unit,enabled: Boolean,awaiting: Boolean,available: Boolean,message: String,lastRoute: String,onSpeak: () -> Unit,onReview: () -> Unit,onManual: () -> Unit = {}) {
    var mode by rememberSaveable { mutableStateOf("بالصوت") }
    var extra by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("سجّل") }
    var session by remember { mutableStateOf(emptyList<String>()) }
    val preview=remember(command) { FinanceAssistantStudio.preview(command) }
    Column(Modifier.fillMaxWidth().testTag("horizon-assistant"),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            GoldFilterChip("بالصوت",mode=="بالصوت",Modifier.weight(1f)) {mode="بالصوت"}
            GoldFilterChip("يدوياً",mode=="يدوياً",Modifier.weight(1f)) {mode="يدوياً";onManual()}
        }
        if(mode=="بالصوت") {
            GoldVoiceMicrophone(enabled,awaiting,onSpeak)
            Text(if(awaiting) "بانتظار خدمة الهاتف…" else "اضغط للتحدث",Modifier.align(Alignment.CenterHorizontally),color=GoldTokens.Bright,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            GoldGradientCard {
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) { Icon(Icons.Default.Lightbulb,null,tint=GoldTokens.Gold);Text("مثال: اشتريت من البقالة مواد غذائية بمبلغ 5000 على الحساب",color=FinanceColors.TextPrimary) }
            }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) { HorizontalDivider(Modifier.weight(1f),color=GoldTokens.Edge);Text("أو",color=FinanceColors.TextSecondary);HorizontalDivider(Modifier.weight(1f),color=GoldTokens.Edge) }
            GoldGlowButton("إدخال يدوي",Icons.Default.Keyboard,enabled=enabled) {mode="يدوياً";onManual()}
        } else {
            GoldGradientCard { Text("الإدخال اليدوي",style=MaterialTheme.typography.titleLarge);Text("أكمل حقول العملية أدناه وحدد الحساب والمحفظة والتصنيف، ثم راجع قبل الحفظ.",color=FinanceColors.TextSecondary) }
        }
        // Optional written commands, library and session remain available, outside the primary layout.
        LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {items(listOf("كتابة عبارة","مكتبة الأوامر","الجلسة","تفاصيل الصوت")) {value -> GoldFilterChip(value,extra==value) {extra=if(extra==value) "" else value}}}
        if(extra=="مكتبة الأوامر") GoldGradientCard {
            Text("مكتبة الأوامر",fontWeight=FontWeight.Bold)
            LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {items(listOf("سجّل","اسأل","خطّط","راجع")) {value -> GoldFilterChip(value,group==value) {group=value}}}
            FinanceAssistantStudio.examples.filter {it.group==group}.forEach {example ->
                TextButton(enabled=enabled,onClick={onChange(example.phrase);extra="كتابة عبارة"}) {Text(example.title+" — "+example.phrase)}
            }
        }
        if(extra=="الجلسة") GoldGradientCard {
            Text("عبارات راجعتها في هذه الجلسة فقط، وليست سجلات محفوظة.",color=FinanceColors.TextSecondary)
            if(session.isEmpty()) Text("لا توجد عبارات مراجعة بعد")
            session.forEach {phrase -> TextButton(onClick={onChange(phrase);extra="كتابة عبارة"}) {Text(phrase)}}
            TextButton(onClick={session=emptyList()}) {Text("مسح سجل الجلسة")}
        }
        if(extra=="كتابة عبارة") GoldGradientCard {
            OutlinedTextField(command,onChange,enabled=enabled,label={Text("اكتب العملية أو السؤال")},modifier=Modifier.fillMaxWidth().testTag("speech-command"),minLines=2)
            if(preview!=null) {Text("فهم أولي · لم يُنفّذ",color=GoldTokens.Gold);Text(preview.title);Text(preview.detail,color=FinanceColors.TextSecondary)}
            GoldGlowButton("مراجعة العبارة",Icons.Default.FactCheck,enabled=enabled && command.isNotBlank()) {session=FinanceAssistantStudio.rememberPhrase(session,command);onReview()}
            TextButton(onClick={onChange("")},enabled=enabled) {Text("مسح المحرر")}
        }
        if(extra=="تفاصيل الصوت" || !available || awaiting) GoldGradientCard {
            Text(message,color=FinanceColors.TextSecondary)
            Text("التعرف بخدمة الهاتف المثبتة. توفر العمل دون شبكة يعتمد على الخدمة وإعداداتها؛ لا نضمّن نموذجاً ولا نعد بنجاحه دون اتصال.",color=FinanceColors.TextSecondary,style=MaterialTheme.typography.bodySmall)
            if(lastRoute.isNotBlank()) Text(lastRoute,color=GoldTokens.Gold)
        }
        Text("راجع وعدّل قبل التأكيد. لا تُحفظ أي حركة تلقائياً.",color=FinanceColors.TextSecondary,style=MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun GoldVoiceMicrophone(enabled: Boolean,awaiting: Boolean,onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(205.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center) {
        GoldVoiceWave(Modifier.weight(1f),false)
        Box(Modifier.size(172.dp).background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(GoldTokens.Gold.copy(alpha=.32f),Color.Transparent))),contentAlignment=Alignment.Center) {
            Box(Modifier.size(142.dp).border(1.dp,GoldTokens.Edge,CircleShape).padding(9.dp).border(1.dp,GoldTokens.Gold,CircleShape).padding(6.dp)) {
                FilledIconButton(onClick,enabled=enabled,modifier=Modifier.fillMaxSize().clip(CircleShape).background(GoldTokens.Metal).testTag("horizon-microphone"),colors=IconButtonDefaults.filledIconButtonColors(containerColor=Color.Transparent,contentColor=GoldTokens.Cream,disabledContainerColor=FinanceColors.SurfaceElevated)) {
                    Icon(if(awaiting) Icons.Default.HourglassTop else Icons.Default.Mic,"ابدأ التحدث",Modifier.size(54.dp))
                }
            }
        }
        GoldVoiceWave(Modifier.weight(1f),true)
    }
}

@Composable
private fun GoldVoiceWave(modifier: Modifier,reverse: Boolean) {
    Canvas(modifier.height(80.dp)) {
        val heights=listOf(.16f,.35f,.65f,.95f,.6f,.32f)
        heights.forEachIndexed {i,value -> val x=size.width*(i+1)/(heights.size+1);val h=size.height*(if(reverse) heights[heights.lastIndex-i] else value);drawLine(GoldTokens.Gold.copy(alpha=.75f),Offset(x,(size.height-h)/2),Offset(x,(size.height+h)/2),2.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round)}
    }
}
