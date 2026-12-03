package com.malekfinance.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigInteger

internal object GoldTokens {
    val Edge = Color(0xFF805018)
    val Bright = Color(0xFFFFE18A)
    val Gold = Color(0xFFD6A43A)
    val Cream = Color(0xFFFFF4DB)
    val Ink = Color(0xFF24180D)
    val Radius = 20.dp
    val Metal get() = Brush.linearGradient(listOf(Color(0xFF805018), Bright, Gold, Color(0xFFAA7220)))
    val Card get() = Brush.linearGradient(listOf(Color(0xFF30200D), Color(0xFF17110A), Color(0xFF100C07)))
}

@Composable
internal fun GoldFinanceTheme(content: @Composable () -> Unit) = FinanceTheme(FinanceAtmosphere.GOLD, content)

@Composable
internal fun GoldFinanceBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFF030303), FinanceColors.Background, Color(0xFF100B05)))), content = content)
}

/** Concentric translucent strokes provide a bounded glow without blur layers or animation. */
@Composable
internal fun GoldGradientCard(modifier: Modifier = Modifier, prominent: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(GoldTokens.Radius)
    val glow = if (prominent) Modifier.drawBehind {
        for (i in 1..5) drawRoundRect(GoldTokens.Gold.copy(alpha = .045f), topLeft = Offset(-i.dp.toPx(), -i.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width + 2*i.dp.toPx(), size.height + 2*i.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(22.dp.toPx()), style = Stroke(2.dp.toPx()))
    } else Modifier
    Column(modifier.fillMaxWidth().shadow(if(prominent) 10.dp else 5.dp,shape,clip=false).then(glow).clip(shape).background(GoldTokens.Card)
        .border(if (prominent) 1.3.dp else .7.dp, if (prominent) GoldTokens.Metal else Brush.linearGradient(listOf(GoldTokens.Edge, GoldTokens.Gold.copy(alpha=.35f), GoldTokens.Edge)), shape)
        .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
internal fun GoldGlowButton(text: String, icon: ImageVector = Icons.Default.Add, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, enabled = enabled, modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = GoldTokens.Ink, disabledContainerColor = FinanceColors.SurfaceElevated, disabledContentColor = FinanceColors.TextSecondary)) {
        Row(Modifier.fillMaxWidth().background(if(enabled) GoldTokens.Metal else Brush.linearGradient(listOf(FinanceColors.SurfaceElevated,FinanceColors.Surface))).padding(horizontal=16.dp, vertical=14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(23.dp)); Spacer(Modifier.width(9.dp)); Text(text, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun GoldFilterChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(modifier.semantics { this.selected = selected }.heightIn(min=48.dp).clip(shape).background(if(selected) GoldTokens.Metal else Brush.linearGradient(listOf(FinanceColors.SurfaceElevated,FinanceColors.Surface)))
        .border(.7.dp, if(selected) GoldTokens.Bright else GoldTokens.Edge,shape).clickable(onClick=onClick).padding(horizontal=17.dp,vertical=12.dp), contentAlignment=Alignment.Center) {
        Text(label,color=if(selected) GoldTokens.Ink else FinanceColors.TextSecondary,style=MaterialTheme.typography.labelLarge,fontWeight=if(selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
internal fun GoldIcon(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = GoldTokens.Gold) {
    Box(modifier.size(46.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFF584017),Color(0xFF17110A)))).border(.7.dp,GoldTokens.Edge,CircleShape),contentAlignment=Alignment.Center) {
        Icon(icon,null,Modifier.size(26.dp),tint=tint)
    }
}

@Composable
internal fun GoldLotus(modifier: Modifier = Modifier) {
    Canvas(modifier.size(42.dp).semantics { contentDescription = "شعار زهرة MK Finance" }) {
        val w=size.width; val h=size.height
        val center=Offset(w/2,h*.78f)
        listOf(-65f,-32f,0f,32f,65f).forEach { angle ->
            val path=Path().apply { moveTo(center.x,center.y); cubicTo(w*.22f,h*.5f,w*.4f,h*.1f,w*.5f,h*.05f); cubicTo(w*.65f,h*.3f,w*.8f,h*.58f,center.x,center.y); close() }
            withTransform({ rotate(angle,center) }) { drawPath(path,GoldTokens.Metal) }
        }
        drawArc(GoldTokens.Bright,0f,180f,false,Offset(w*.17f,h*.61f),androidx.compose.ui.geometry.Size(w*.66f,h*.3f),style=Stroke(1.6.dp.toPx()))
    }
}

@Composable
internal fun GoldScreenHeader(title: String? = null, onBack: (() -> Unit)? = null, onNotifications: (() -> Unit)? = null, trailing: ImageVector? = null) {
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides
        if(title==null) androidx.compose.ui.unit.LayoutDirection.Ltr else androidx.compose.ui.unit.LayoutDirection.Rtl) {
    Row(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=10.dp).heightIn(min=54.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        if (title == null) {
            // Explicit LTR brand row keeps the lotus to the physical left, as specified.
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                Row(Modifier.weight(1f),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    GoldLotus()
                    Column { Text("MK Finance",color=GoldTokens.Cream,fontSize=22.sp,fontWeight=FontWeight.Bold); Text("إدارة مالية سهلة وذكية",color=FinanceColors.TextSecondary,style=MaterialTheme.typography.bodySmall) }
                }
            }
            IconButton(onClick={onNotifications?.invoke()}) { Icon(Icons.Default.Notifications,"الإشعارات والمتابعة",tint=GoldTokens.Gold) }
        } else {
            Box(Modifier.size(48.dp),contentAlignment=Alignment.Center) { if(trailing!=null) Icon(trailing,null,tint=GoldTokens.Gold,modifier=Modifier.size(28.dp)) }
            Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
            if(onBack!=null) IconButton(onClick=onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack,"رجوع",tint=GoldTokens.Gold) }
        }
    }
    }
}

@Composable
internal fun GoldFinanceBottomBar(selected: String, onSelect: (String) -> Unit) {
    Column(Modifier.background(Color(0xFF030303)).navigationBarsPadding()) {
        HorizontalDivider(color=GoldTokens.Edge,thickness=.7.dp)
        Row(Modifier.fillMaxWidth().heightIn(min=64.dp)) {
            listOf("المزيد" to Icons.Default.Settings,"التقارير" to Icons.Default.BarChart,"الحسابات" to Icons.Default.Groups,"الرئيسية" to Icons.Default.Home).forEach { (label,icon) ->
                val active=label==selected
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if(active) Brush.radialGradient(listOf(Color(0xFF38270C),Color.Transparent)) else Brush.linearGradient(listOf(Color.Transparent,Color.Transparent)))
                    .clickable { onSelect(label) }.padding(vertical=8.dp).testTag("gold-nav-$label"),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    Icon(icon,label,Modifier.size(24.dp),tint=if(active) GoldTokens.Bright else GoldTokens.Gold.copy(alpha=.65f))
                    Text(label,color=if(active) GoldTokens.Bright else FinanceColors.TextSecondary,style=MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
internal fun GoldBalanceCard(balance: BigInteger, currency: String, hidden: Boolean, title: String = "رصيد المحافظ", onPrivacy: (() -> Unit)? = null) {
    GoldGradientCard(prominent=true, modifier=Modifier.testTag("gold-wallet-balance")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
            GoldIcon(Icons.Default.AccountBalanceWallet)
            Text(title, Modifier.weight(1f).padding(horizontal=10.dp), color=FinanceColors.TextSecondary)
            if(onPrivacy!=null) IconButton(onClick=onPrivacy) {
                Icon(if(hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    if(hidden) "إظهار مبالغ الرئيسية" else "إخفاء مبالغ الرئيسية",tint=GoldTokens.Gold)
            }
        }
        GoldBalanceValue(balance,currency,hidden=hidden,large=true,
            color=if(balance.signum()<0) FinanceColors.Expense else GoldTokens.Cream)
        Text("مجموع محافظ العملة المختارة · مستقل عن مستحقات الحسابات",color=FinanceColors.TextSecondary,style=MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun GoldDebtTile(title: String, amount: BigInteger, currency: String, owedToUser: Boolean,
                         modifier: Modifier = Modifier, hidden: Boolean = false) {
    val color=if(owedToUser) FinanceColors.Income else FinanceColors.Expense
    Column(modifier.clip(RoundedCornerShape(17.dp)).background(Brush.linearGradient(listOf(color.copy(alpha=.15f),FinanceColors.Surface))).border(.7.dp,color.copy(alpha=.45f),RoundedCornerShape(17.dp)).padding(13.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            Icon(if(owedToUser) Icons.Default.NorthEast else Icons.Default.SouthEast,null,tint=color,modifier=Modifier.size(21.dp))
            Text(title,color=FinanceColors.TextSecondary,style=MaterialTheme.typography.bodyMedium)
        }
        GoldBalanceValue(amount,currency,hidden=hidden,color=color)
    }
}

/** Shared gradient backing for retained forms. Their inputs and callbacks stay untouched. */
@Composable
internal fun GoldFormCard(modifier: Modifier = Modifier,shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(GoldTokens.Radius),
    @Suppress("UNUSED_PARAMETER") colors: CardColors = CardDefaults.cardColors(),
    border: androidx.compose.foundation.BorderStroke? = null,content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(),shape=shape,color=Color.Transparent,border=border ?: androidx.compose.foundation.BorderStroke(.7.dp,GoldTokens.Edge)) {
        Column(Modifier.background(GoldTokens.Card),content=content)
    }
}

/** Existing form actions keep their callbacks/semantics, with the same metallic treatment. */
@Composable
internal fun GoldFormButton(onClick: () -> Unit,modifier: Modifier=Modifier,enabled: Boolean=true,
    shape: androidx.compose.ui.graphics.Shape=RoundedCornerShape(14.dp),
    @Suppress("UNUSED_PARAMETER") colors: ButtonColors=ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues=ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit) {
    Button(onClick,modifier=modifier.heightIn(min=48.dp).clip(shape).background(if(enabled) GoldTokens.Metal else GoldTokens.Card),enabled=enabled,shape=shape,
        colors=ButtonDefaults.buttonColors(containerColor=Color.Transparent,contentColor=GoldTokens.Ink,disabledContainerColor=Color.Transparent,disabledContentColor=FinanceColors.TextSecondary),contentPadding=contentPadding,content=content)
}
