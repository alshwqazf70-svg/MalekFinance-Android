package com.malekfinance.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import com.malekfinance.R
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AtlasTypeface = FontFamily(
    Font(R.font.tajawal_regular, FontWeight.Normal),
    Font(R.font.tajawal_medium, FontWeight.Medium),
    Font(R.font.tajawal_bold, FontWeight.SemiBold),
    Font(R.font.tajawal_bold, FontWeight.Bold)
)

enum class FinanceAtmosphere(val label: String, val note: String, val primary: Color, val accent: Color, val light: Boolean = false) {
    DAYLIGHT("أفق النهار", "عاج ناعم · بترول عميق · ليموني", Color(0xFF086B58), Color(0xFF34784C), true),
    INK("أفق الليل", "حبر بحري · ضوء ليموني", Color(0xFFD6F58A), Color(0xFF67DBCB)),
    CHAMPAGNE("الشامباني", "دفء الذهب · عمق الحبر", Color(0xFFF0D39A), Color(0xFF77E2C3)),
    OCEAN("المحيط", "أزرق جليدي · صفاء بحري", Color(0xFFA1D9FA), Color(0xFF8AE4D1)),
    JADE("حديقة اليشم", "زمرد هادئ · ضوء دافئ", Color(0xFF9CE5B7), Color(0xFFF0D39A))
}
private val LocalAtmosphere = staticCompositionLocalOf { FinanceAtmosphere.DAYLIGHT }

object FinanceColors {
    val IsLight: Boolean @Composable get() = LocalAtmosphere.current.light
    val Background: Color @Composable get() = if (IsLight) Color(0xFFF6F5EF) else Color(0xFF081D22)
    val Surface: Color @Composable get() = if (IsLight) Color(0xFFFFFFFF) else Color(0xFF102D33)
    val SurfaceElevated: Color @Composable get() = if (IsLight) Color(0xFFEBEFE6) else Color(0xFF1A3B42)
    val Primary: Color @Composable get() = LocalAtmosphere.current.primary
    val PrimaryLight: Color @Composable get() = LocalAtmosphere.current.primary
    val PrimaryTint: Color @Composable get() = LocalAtmosphere.current.primary.copy(alpha = if (IsLight) .09f else .13f)
    val TextPrimary: Color @Composable get() = if (IsLight) Color(0xFF133A35) else Color(0xFFF4F5E9)
    val TextSecondary: Color @Composable get() = if (IsLight) Color(0xFF536B63) else Color(0xFFADC4C7)
    val Income: Color @Composable get() = if (IsLight) Color(0xFF087052) else Color(0xFF73D9B2)
    val Expense: Color @Composable get() = if (IsLight) Color(0xFFB34638) else Color(0xFFFFA399)
    val Warning: Color @Composable get() = if (IsLight) Color(0xFF845A12) else Color(0xFFE9C879)
    val Accent: Color @Composable get() = LocalAtmosphere.current.accent
    val HeroStart = Color(0xFF073F3C)
    val HeroEnd = Color(0xFF10292F)
    val Divider: Color @Composable get() = if (IsLight) Color(0xFFDCE4D9) else Color(0xFF315159)
}

@Composable
fun FinanceTheme(atmosphere: FinanceAtmosphere = FinanceAtmosphere.DAYLIGHT, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAtmosphere provides atmosphere) {
    MaterialTheme(
        colorScheme = (if (atmosphere.light) lightColorScheme() else darkColorScheme()).copy(
            primary = FinanceColors.Primary,
            onPrimary = FinanceColors.Background,
            primaryContainer = FinanceColors.PrimaryTint,
            onPrimaryContainer = FinanceColors.PrimaryLight,
            secondary = FinanceColors.Accent,
            onSecondary = FinanceColors.Background,
            secondaryContainer = FinanceColors.PrimaryTint,
            onSecondaryContainer = FinanceColors.Accent,
            tertiary = FinanceColors.PrimaryLight,
            onTertiary = FinanceColors.Background,
            tertiaryContainer = FinanceColors.PrimaryTint,
            onTertiaryContainer = FinanceColors.PrimaryLight,
            background = FinanceColors.Background,
            onBackground = FinanceColors.TextPrimary,
            surface = FinanceColors.Surface,
            onSurface = FinanceColors.TextPrimary,
            surfaceVariant = FinanceColors.SurfaceElevated,
            onSurfaceVariant = FinanceColors.TextSecondary,
            surfaceContainer = FinanceColors.Surface,
            surfaceContainerLow = FinanceColors.Surface,
            surfaceContainerLowest = FinanceColors.Background,
            surfaceContainerHigh = FinanceColors.SurfaceElevated,
            surfaceContainerHighest = FinanceColors.SurfaceElevated,
            outline = FinanceColors.TextSecondary,
            outlineVariant = FinanceColors.Divider,
            inverseSurface = FinanceColors.TextPrimary,
            inverseOnSurface = FinanceColors.Background,
            inversePrimary = FinanceColors.PrimaryTint,
            error = FinanceColors.Expense,
            onError = FinanceColors.Background,
            errorContainer = FinanceColors.PrimaryTint,
            onErrorContainer = FinanceColors.Expense
        ),
        typography = Typography(
            displayLarge = TextStyle(fontFamily = AtlasTypeface, fontWeight = FontWeight.Bold, fontSize = 52.sp, lineHeight = 64.sp),
            displayMedium = TextStyle(fontFamily = AtlasTypeface, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 56.sp),
            displaySmall = TextStyle(fontFamily = AtlasTypeface, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 48.sp),
            headlineSmall = TextStyle(fontFamily = AtlasTypeface, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 34.sp),
            titleSmall = TextStyle(fontFamily = AtlasTypeface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 24.sp),
            headlineLarge = TextStyle(fontFamily = AtlasTypeface, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 44.sp),
            headlineMedium = TextStyle(fontFamily = AtlasTypeface, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 38.sp),
            titleLarge = TextStyle(fontFamily = AtlasTypeface, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 32.sp),
            titleMedium = TextStyle(fontFamily = AtlasTypeface, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 27.sp),
            bodyLarge = TextStyle(fontFamily = AtlasTypeface, fontSize = 16.sp, lineHeight = 28.sp),
            bodyMedium = TextStyle(fontFamily = AtlasTypeface, fontSize = 14.sp, lineHeight = 24.sp),
            bodySmall = TextStyle(fontFamily = AtlasTypeface, fontSize = 12.sp, lineHeight = 21.sp),
            labelLarge = TextStyle(fontFamily = AtlasTypeface, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 22.sp),
            labelMedium = TextStyle(fontFamily = AtlasTypeface, fontSize = 12.sp, lineHeight = 20.sp),
            labelSmall = TextStyle(fontFamily = AtlasTypeface, fontSize = 11.sp, lineHeight = 18.sp)
        ),
        shapes = androidx.compose.material3.Shapes(
            small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
            medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
            large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)
        ),
        content = content
    )
    }
}
