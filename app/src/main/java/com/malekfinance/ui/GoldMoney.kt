package com.malekfinance.ui

import java.math.BigDecimal
import java.math.BigInteger
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Presentation only: preserve exact minor units and isolate signs/digits inside Arabic text. */
internal fun goldNumber(minor: BigInteger): String =
    DecimalFormat("#,##0.##",DecimalFormatSymbols(Locale.ROOT)).format(BigDecimal(minor,2))
internal fun goldCurrency(code: String): String = when(code) {
    "YER" -> "ر.ي"; "SAR" -> "ر.س"; "AED" -> "د.إ"; "USD" -> "$"; else -> code
}
internal fun goldMoney(minor: BigInteger,code: String): String = "\u2066${goldNumber(minor)} ${goldCurrency(code)}\u2069"
internal fun goldAmount(minor: BigInteger,code: String,hidden: Boolean): String = if(hidden) "••••••" else goldMoney(minor,code)

internal fun goldCurrencyName(code: String): String = when (code) {
    "YER" -> "ريال يمني · YER"
    "SAR" -> "ريال سعودي · SAR"
    "AED" -> "درهم إماراتي · AED"
    "USD" -> "دولار أمريكي · USD"
    else -> code
}

internal fun goldPositionLabel(net: BigInteger): String = when (net.signum()) {
    1 -> "صافي المستحق لك"
    -1 -> "صافي المستحق عليك"
    else -> "الحساب متوازن"
}
