package com.malekfinance

import com.malekfinance.ui.goldNumber
import com.malekfinance.ui.goldMoney
import com.malekfinance.ui.goldPositionLabel
import com.malekfinance.ui.goldCurrencyName
import com.malekfinance.ui.goldAmount
import java.math.BigInteger
import org.junit.Assert.assertEquals
import org.junit.Test

class GoldMoneyPresentationTest {
    @Test fun exactGroupingDoesNotRoundMinorUnits() {
        assertEquals("123,000",goldNumber(BigInteger.valueOf(12300000)))
        assertEquals("9,223,372,036,854,775,807.07",goldNumber(BigInteger("922337203685477580707")))
        assertEquals("-0.01",goldNumber(BigInteger.valueOf(-1)))
    }
    @Test fun financialSignsAreIsolatedFromRtlText() {
        assertEquals("\u2066-3,000 ر.ي\u2069",goldMoney(BigInteger.valueOf(-300000),"YER"))
        assertEquals("\u206610 ر.س\u2069",goldMoney(BigInteger.valueOf(1000),"SAR"))
    }
    @Test fun privacyDoesNotLeakCurrencyOrDigits() {
        assertEquals("••••••",goldAmount(BigInteger.valueOf(12345),"USD",true))
    }
    @Test fun balanceDirectionAndCurrencyAreExplicitWithoutChangingValues() {
        assertEquals("صافي المستحق عليك",goldPositionLabel(BigInteger.valueOf(-1)))
        assertEquals("صافي المستحق لك",goldPositionLabel(BigInteger.ONE))
        assertEquals("الحساب متوازن",goldPositionLabel(BigInteger.ZERO))
        assertEquals("ريال يمني · YER",goldCurrencyName("YER"))
        assertEquals("EUR",goldCurrencyName("EUR"))
    }
}
