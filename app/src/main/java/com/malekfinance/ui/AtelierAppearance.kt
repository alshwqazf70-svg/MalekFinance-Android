package com.malekfinance.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun AtelierAppearanceDialog(current: FinanceAtmosphere, onSelect: (FinanceAtmosphere) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text("مساحتك، بذوقك") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("الهوية البنفسجية الداكنة هي المظهر الافتراضي، ويمكنك اختيار لوحة أخرى متى رغبت. يتغير المظهر فقط؛ لا تتغير بياناتك أو إعدادات الصوت.", style = MaterialTheme.typography.bodySmall)
                FinanceAtmosphere.values().forEach { atmosphere ->
                    Surface(onClick = { onSelect(atmosphere) }, color = if (current == atmosphere) FinanceColors.PrimaryTint else FinanceColors.SurfaceElevated,
                        shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RadioButton(selected = current == atmosphere, onClick = null)
                            Column(Modifier.weight(1f)) {
                                Text(atmosphere.label)
                                Text(atmosphere.note, style = MaterialTheme.typography.bodySmall, color = FinanceColors.TextSecondary)
                            }
                            Box(Modifier.size(22.dp).background(when (atmosphere) { FinanceAtmosphere.PURPLE -> androidx.compose.ui.graphics.Color(0xFF0D0D12); FinanceAtmosphere.DAYLIGHT -> androidx.compose.ui.graphics.Color(0xFFF6F5EF); else -> androidx.compose.ui.graphics.Color(0xFF081D22) }, CircleShape))
                            Box(Modifier.size(12.dp).background(atmosphere.accent, CircleShape))
                        }
                    }
                }
                Text("يُحفظ اختيارك على هذا الهاتف. إخفاء مبالغ الرئيسية ليس قفلاً للتطبيق.", style = MaterialTheme.typography.bodySmall, color = FinanceColors.TextSecondary)
            }
        }, confirmButton = { TextButton(onClick = onDismiss) { Text("تم") } })
}
