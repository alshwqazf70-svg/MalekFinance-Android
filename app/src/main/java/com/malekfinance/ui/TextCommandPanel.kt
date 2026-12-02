package com.malekfinance.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.withResumed
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.malekfinance.voice.SpeechCapabilities
import com.malekfinance.voice.SpeechOutcome
import com.malekfinance.voice.SpeechRoute
import com.malekfinance.voice.SpeechRoutePolicy
import com.malekfinance.voice.VoiceRecognitionIntentFactory

/** Uses the phone's recognition activity only; results create drafts, never ledger entries. */
@Composable
internal fun TextCommandPanel(
    enabled: Boolean,
    onCommand: (String) -> Unit,
    capabilityProbe: (Context) -> SpeechCapabilities = VoiceRecognitionIntentFactory::capabilities
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentEnabled by rememberUpdatedState(enabled)
    val currentCommand by rememberUpdatedState(onCommand)
    var command by rememberSaveable { mutableStateOf("") }
    // Keep the request alive while the external recognition activity is in front.
    var awaitingActivityResult by rememberSaveable { mutableStateOf(false) }
    var pendingPermission by rememberSaveable { mutableStateOf(false) }
    var queuedStart by rememberSaveable { mutableStateOf(false) }
    var lastRoute by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable {
        mutableStateOf("اضغط ابدأ التحدث لفتح واجهة التعرف عبر خدمة الهاتف، أو اكتب العبارة.")
    }
    var capabilities by remember { mutableStateOf(capabilityProbe(context)) }

    fun receive(text: String) {
        if (!currentEnabled) return
        command = text
        currentCommand(text) // Existing parser -> editable draft, not save.
    }

    val activityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val outcome = VoiceRecognitionIntentFactory.decode(
            awaitingActivityResult && currentEnabled,
            result.resultCode,
            result.data
        )
        awaitingActivityResult = false // Consume before parsing; ignore repeated/late results.
        if (outcome != SpeechOutcome.Ignored) message = VoiceRecognitionIntentFactory.message(outcome)
        if (outcome is SpeechOutcome.Transcript) receive(outcome.text)
    }

    fun start() {
        if (!currentEnabled || awaitingActivityResult) return
        val available = capabilityProbe(context)
        capabilities = available
        if (SpeechRoutePolicy.select(available) == SpeechRoute.UNAVAILABLE) {
            message = "لا توجد واجهة للتعرف الصوتي على هذا الهاتف. تحقق من خدمة Google/النظام أو استخدم الكتابة."
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            message = "إذن الميكروفون غير متاح. اسمح به من إعدادات التطبيق أو استخدم الكتابة."
            return
        }
        lastRoute = "واجهة الهاتف • ar-YE"
        awaitingActivityResult = true
        message = "بانتظار نتيجة خدمة التعرف… يمكنك إلغاء التسجيل من واجهة الهاتف."
        try {
            activityLauncher.launch(VoiceRecognitionIntentFactory.create())
        } catch (_: ActivityNotFoundException) {
            awaitingActivityResult = false
            message = "لا يوجد تطبيق يفتح واجهة التعرف. تحقق من تفعيل خدمة Google/النظام أو استخدم الكتابة."
        } catch (_: SecurityException) {
            awaitingActivityResult = false
            message = "رفض النظام تشغيل واجهة الصوت. تحقق من أذونات التطبيق وخدمة الهاتف."
        } catch (_: Exception) {
            awaitingActivityResult = false
            message = "تعذر فتح واجهة التعرف على الهاتف. أعد المحاولة أو استخدم الكتابة."
        }
    }

    // Permission callbacks may arrive before RESUMED. Queue rather than losing the tap.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val requested = pendingPermission
        pendingPermission = false
        if (requested && granted && currentEnabled) queuedStart = true
        else if (requested) message = "إذن الميكروفون مرفوض. يمكنك الكتابة أو السماح به من إعدادات التطبيق."
    }

    LaunchedEffect(queuedStart, enabled) {
        if (queuedStart && enabled) lifecycle.withResumed {
            if (queuedStart) {
                queuedStart = false
                start()
            }
        }
    }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) capabilities = capabilityProbe(context)
            // ON_STOP is expected while the external recognition activity is visible.
            // Never clear awaitingActivityResult here; its callback must still be accepted.
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(enabled) {
        if (!enabled) {
            pendingPermission = false
            queuedStart = false
            awaitingActivityResult = false
        }
    }

    val busy = awaitingActivityResult || pendingPermission || queuedStart
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = FinanceColors.Surface,
        border = BorderStroke(1.dp, FinanceColors.Divider)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("مساعدك المالي الصوتي", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("التعرف عبر خدمة الهاتف والإنترنت", color = FinanceColors.Accent)
            Text(
                "يستخدم التطبيق واجهة التعرف التابعة للهاتف فقط، ولا يطلب تشغيل محرك أو نموذج محلي دون اتصال. تأكد من اتصال الإنترنت في خدمة التعرف المثبتة على هاتفك.",
                color = FinanceColors.TextSecondary
            )
            if (lastRoute.isNotEmpty()) {
                Text("المسار: $lastRoute", color = FinanceColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            if (!capabilities.activityAvailable) {
                Text("خدمة التعرف غير متاحة حالياً؛ يمكنك استخدام الإدخال الكتابي.", color = FinanceColors.TextSecondary)
            }
            Text(message, color = FinanceColors.TextSecondary)
            OutlinedButton(
                enabled = enabled && !busy,
                onClick = {
                    val available = capabilityProbe(context)
                    capabilities = available
                    if (SpeechRoutePolicy.select(available) == SpeechRoute.UNAVAILABLE) {
                        start()
                    } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        queuedStart = true
                    } else {
                        pendingPermission = true
                        try {
                            permission.launch(Manifest.permission.RECORD_AUDIO)
                        } catch (_: Exception) {
                            pendingPermission = false
                            message = "تعذر طلب إذن الميكروفون. استخدم إعدادات التطبيق أو الكتابة."
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (awaitingActivityResult) "بانتظار خدمة الهاتف" else "ابدأ التحدث") }
            OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                enabled = enabled && !busy,
                modifier = Modifier.fillMaxWidth().testTag("speech-command"),
                label = { Text("اكتب العملية أو السؤال") },
                placeholder = { Text("مثال: صرفت ألف وخمسمية ريال بنزين") },
                minLines = 2
            )
            Button(
                onClick = { currentCommand(command.trim()) },
                enabled = enabled && !busy && command.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("مراجعة العبارة") }
            Text(
                "يُحلل الكلام إلى مسودة قابلة للتعديل. لا تُحفظ أي عملية إلا بعد تأكيدك.",
                color = FinanceColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
