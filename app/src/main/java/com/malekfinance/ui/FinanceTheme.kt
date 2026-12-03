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

/** Keep stored enum names compatible. Every appearance now belongs to the gold/black family. */
enum class FinanceAtmosphere(val label: String, val note: String, val primary: Color, val accent: Color, val light: Boolean = false) {
    GOLD("الذهب الملكي", "أسود عميق · ذهب معدني", Color(0xFFD6A43A), Color(0xFFFFE18A)),
    DAYLIGHT("الذهب الدافئ", "ذهبي فاتح على أسود", Color(0xFFE5B64E), Color(0xFFFFE9AC)),
    INK("ذهب منتصف الليل", "أسود عميق · ذهب هادئ", Color(0xFFC99B3A), Color(0xFFFFD15C)),
    CHAMPAGNE("الشامباني الذهبي", "ذهب شمباني · بني داكن", Color(0xFFE5C37B), Color(0xFFFFE7AF)),
    OCEAN("الذهب العتيق", "أسود · ذهب عتيق", Color(0xFFCD9B35), Color(0xFFFFD778)),
    JADE("الذهب اللامع", "بني أسود · ذهب مضيء", Color(0xFFE4AF39), Color(0xFFFFE18A)),
    PURPLE("الذهب الكلاسيكي", "خيار محفوظ متوافق مع الهوية الذهبية", Color(0xFFD6A43A), Color(0xFFFFE18A))
}
private val LocalAtmosphere = staticCompositionLocalOf { FinanceAtmosphere.GOLD }

object FinanceColors {
    val IsLight: Boolean @Composable get() = false
    val Background = Color(0xFF080705)
    val Surface = Color(0xFF17110A)
    val SurfaceElevated = Color(0xFF21170C)
    val Primary: Color @Composable get() = LocalAtmosphere.current.primary
    val PrimaryLight = Color(0xFFFFE18A)
    val PrimaryTint = Color(0xFF35250E)
    val TextPrimary = Color(0xFFFFF4DB)
    val TextSecondary = Color(0xFFC8B99A)
    val Income = Color(0xFF28C95A)
    val Expense = Color(0xFFF04444)
    val Warning = Color(0xFFFFD15C)
    val Accent: Color @Composable get() = LocalAtmosphere.current.accent
    val HeroStart = Color(0xFF34230D)
    val HeroEnd = Color(0xFF100C07)
    val Divider = Color(0xFF624519)
}

@Composable
fun FinanceTheme(atmosphere: FinanceAtmosphere = FinanceAtmosphere.PURPLE, content: @Composable () -> Unit) {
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
