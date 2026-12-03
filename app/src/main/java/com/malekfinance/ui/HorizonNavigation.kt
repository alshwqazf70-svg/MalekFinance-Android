package com.malekfinance.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.malekfinance.BuildConfig

@Composable
internal fun HorizonBuildBadge(onClick: () -> Unit) {
    Text("MK Finance ${BuildConfig.VERSION_NAME} · ${BuildConfig.SOURCE_REVISION}",
        modifier = Modifier.clickable(onClickLabel = "معلومات الإصدار", onClick = onClick).padding(vertical = 2.dp),
        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        style = MaterialTheme.typography.labelSmall, color = FinanceColors.Primary)
}

@Composable
internal fun HorizonBuildDialog(onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val signer = remember(context) { horizonInstalledSigner(context) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("هذه نسختك الفعلية") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("MK Finance — إدارة أموالك", style = MaterialTheme.typography.titleLarge)
            Text("الإصدار: ${BuildConfig.VERSION_NAME}\nرقم التحديث: ${BuildConfig.VERSION_CODE}\nمصدر البناء: ${BuildConfig.SOURCE_REVISION}\nالنوع: ${if (BuildConfig.DEBUG) "اختباري Debug" else "Release"}")
            Text("بصمة التوقيع العامة SHA-256:\n$signer", style = MaterialTheme.typography.labelSmall)
            Text("ابحث عن هذه الهوية بعد التثبيت. اختلافها يعني أن التطبيق المفتوح ليس البناء المقصود؛ لا تحذف التطبيق ولا تمسح بياناته لمعالجة اختلاف التوقيع.", color = FinanceColors.TextSecondary)
            Text("تغيير المظهر لا يغيّر سجلاتك. خدمة الصوت المثبتة مستقلة؛ هذا الرقم لا يثبت عملها دون اتصال.", style = MaterialTheme.typography.bodySmall)
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("فهمت") } })
}

@Composable
internal fun HorizonDestinationFinder(onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("إلى أين نذهب؟") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("ابحث عن أداة أو قسم") },
                singleLine = true, leadingIcon = { Icon(Icons.Default.Search, null) }, modifier = Modifier.fillMaxWidth())
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val destinations = listOf("الرئيسية", "العمليات", "المساعد", "التقارير", "الخزنة") + atelierTools.map { it.title }
                val matches = destinations.filter { it.contains(query.trim()) }
                if (matches.isEmpty()) Text("لا وجهة مطابقة؛ جرّب المحافظ أو الفواتير.", color = FinanceColors.TextSecondary)
                matches.forEach { title ->
                    Surface(onClick = { onSelect(title); onDismiss() }, shape = RoundedCornerShape(16.dp),
                        color = FinanceColors.SurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                        Text(title, Modifier.padding(16.dp), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } })
}

@Suppress("DEPRECATION")
@Composable
internal fun HorizonSystemBars(light: Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    SideEffect {
        var owner: android.content.Context = context
        while (owner is android.content.ContextWrapper && owner !is android.app.Activity) owner = owner.baseContext
        (owner as? android.app.Activity)?.window?.let { window ->
            val color = if (light) android.graphics.Color.rgb(246, 245, 239) else android.graphics.Color.rgb(13, 13, 18)
            window.statusBarColor = color
            window.navigationBarColor = color
            androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
        }
    }
}

/** Public certificate identity only; no private keys or financial records are accessed. */
@Suppress("DEPRECATION")
private fun horizonInstalledSigner(context: android.content.Context): String = runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName,
        if (android.os.Build.VERSION.SDK_INT >= 28) android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
        else android.content.pm.PackageManager.GET_SIGNATURES)
    val certificate = if (android.os.Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners?.firstOrNull()
        else info.signatures?.firstOrNull()
    requireNotNull(certificate)
    java.security.MessageDigest.getInstance("SHA-256").digest(certificate.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 255) }
}.getOrDefault("غير متاحة من النظام")
