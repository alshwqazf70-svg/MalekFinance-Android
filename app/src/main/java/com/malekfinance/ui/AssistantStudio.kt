package com.malekfinance.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.malekfinance.FinanceAssistantStudio

/** UI-only layer: receives the original microphone action and parser callback. */
@Composable
internal fun AssistantStudio(
    command: String, onChange: (String) -> Unit, enabled: Boolean, awaiting: Boolean,
    available: Boolean, message: String, lastRoute: String, onSpeak: () -> Unit, onReview: () -> Unit
) {
    var mode by rememberSaveable { mutableStateOf("اكتب") }
    var group by rememberSaveable { mutableStateOf("سجّل") }
    var session by remember { mutableStateOf(emptyList<String>()) }
    var showService by rememberSaveable { mutableStateOf(false) }
    val preview = remember(command) { FinanceAssistantStudio.preview(command) }
    val glow = FinanceColors.Primary
    Column(Modifier.fillMaxWidth().testTag("horizon-assistant"), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("MK FINANCE / المساعد الصوتي", color = FinanceColors.Primary, style = MaterialTheme.typography.labelSmall)
            Text("مساحةٌ تفهمك.", style = MaterialTheme.typography.displaySmall, color = FinanceColors.TextPrimary)
            Text("قلها بطريقتك. نفهمها معك. وأنت صاحب القرار.", color = FinanceColors.TextSecondary)
        }
        Surface(shape = RoundedCornerShape(32.dp), color = FinanceColors.HeroStart) {
            Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(FinanceColors.HeroStart, FinanceColors.HeroEnd))).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("مساعدك المالي الصوتي", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Surface(shape = CircleShape, color = glow.copy(alpha = .12f), border = BorderStroke(1.dp, glow.copy(alpha = .3f))) {
                    Box(Modifier.padding(12.dp)) {
                        FilledIconButton(onClick = onSpeak, enabled = enabled,
                            modifier = Modifier.size(88.dp).testTag("horizon-microphone"),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = glow, contentColor = FinanceColors.Background)) {
                            Icon(if (awaiting) Icons.Default.HourglassTop else Icons.Default.Mic, "ابدأ التحدث", Modifier.size(38.dp))
                        }
                    }
                }
                TextButton(onClick = onSpeak, enabled = enabled) { Text(if (awaiting) "بانتظار خدمة الهاتف" else "ابدأ التحدث", color = glow, fontWeight = FontWeight.Bold) }
                Text("01  عبّر     ·     02  راجع     ·     03  أكّد", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                Text("لا حفظ مالي تلقائي، في أي خطوة.", color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("اكتب", "مكتبة الأوامر", "الجلسة").forEach { value ->
                FilterChip(selected = mode == value, onClick = { mode = value }, modifier = Modifier.weight(1f), label = { Text(value) }, enabled = enabled)
            }
        }
        if (mode == "مكتبة الأوامر") {
            AtelierCard {
                AtelierHeading("WORDS THAT WORK", "ابدأ بفكرة", Icons.Default.AutoAwesome)
                Text("اختيار المثال يملأ المحرر فقط. لا يُرسل ولا يُحفظ شيء.", style = MaterialTheme.typography.bodySmall, color = FinanceColors.TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("سجّل", "اسأل", "خطّط", "راجع")) { value ->
                        FilterChip(selected = group == value, onClick = { group = value }, label = { Text(value) })
                    }
                }
                FinanceAssistantStudio.examples.filter { it.group == group }.forEach { example ->
                    Surface(onClick = { onChange(example.phrase); mode = "اكتب" }, enabled = enabled,
                        shape = RoundedCornerShape(18.dp), color = FinanceColors.SurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(example.title, color = FinanceColors.Primary, fontWeight = FontWeight.Bold)
                            Text(example.phrase, color = FinanceColors.TextPrimary)
                        }
                    }
                }
            }
        }
        if (mode == "الجلسة") {
            AtelierCard {
                AtelierHeading("THIS SESSION ONLY", "ارجع لعبارتك", Icons.Default.History)
                Text("عبارات راجعتها بالكتابة في هذه الجلسة فقط؛ ليست سجلات محفوظة ولا إثبات تنفيذ. تُمحى عند مغادرة المساعد، ولا تُكتب على القرص.",
                    color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                if (session.isEmpty()) AtelierEmpty("بداية هادئة", "ستظهر هنا العبارات التي تضغط مراجعتها. التعرف عبر الهاتف لا يُضاف لهذا السجل.")
                session.forEach { phrase ->
                    OutlinedButton(onClick = { onChange(phrase); mode = "اكتب" }, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text(phrase) }
                }
                if (session.isNotEmpty()) TextButton(onClick = { session = emptyList() }) { Text("مسح سجل الجلسة") }
            }
        }
        if (mode == "اكتب") {
            AtelierCard {
                Text("أو اصنعها بالكلمات", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(value = command, onValueChange = onChange, enabled = enabled,
                    modifier = Modifier.fillMaxWidth().testTag("speech-command"), label = { Text("اكتب العملية أو السؤال") },
                    placeholder = { Text("صرفت ١٥٠٠ ريال بنزين…") }, minLines = 3, shape = RoundedCornerShape(20.dp))
                if (command.isNotBlank()) {
                    TextButton(onClick = { onChange("") }, enabled = enabled) { Icon(Icons.Default.Close, null); Text("مسح المحرر") }
                }
                if (preview != null) {
                    Surface(shape = RoundedCornerShape(18.dp), color = FinanceColors.PrimaryTint) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("فهم أولي · لم يُنفّذ", color = FinanceColors.Primary, style = MaterialTheme.typography.labelSmall)
                            Text(preview.title, color = FinanceColors.TextPrimary, fontWeight = FontWeight.Bold)
                            Text(preview.detail, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Button(onClick = { session = FinanceAssistantStudio.rememberPhrase(session, command); onReview() },
                    enabled = enabled && command.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(18.dp)) {
                    Icon(Icons.Default.ArrowBack, null); Spacer(Modifier.width(10.dp)); Text("مراجعة العبارة")
                }
                Text("تظهر الإجابة أو مسودة العملية أسفل هذه المساحة. راجع العملة والمحفظة قبل التأكيد.", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        Surface(shape = RoundedCornerShape(20.dp), color = FinanceColors.SurfaceElevated) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.VerifiedUser, null, tint = FinanceColors.Primary, modifier = Modifier.size(20.dp))
                    Text(if (available) "متصل بواجهة التعرف على الهاتف" else "الصوت غير متاح · الكتابة تعمل", color = FinanceColors.TextPrimary, style = MaterialTheme.typography.labelLarge)
                }
                Text(message, color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { showService = !showService }) { Text(if (showService) "إخفاء تفاصيل الخدمة" else "عن الصوت والخصوصية") }
                if (showService) {
                    Text("التعرف بواسطة خدمة الهاتف المثبتة. حاجتها للشبكة وإتاحة العمل دون اتصال تعتمد على الخدمة وإعداداتها. لا نضمّن نموذجاً ولا نعد بنجاح دون اتصال.",
                        color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    if (lastRoute.isNotEmpty()) Text("المسار: $lastRoute", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
