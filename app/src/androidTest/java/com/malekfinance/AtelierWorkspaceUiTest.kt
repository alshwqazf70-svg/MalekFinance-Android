package com.malekfinance

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.malekfinance.ui.FinanceApp
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Compile in CI; execute only on a physical Android phone. */
class AtelierWorkspaceUiTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var db: FinanceDb
    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), FinanceDb::class.java)
            .allowMainThreadQueries().build()
        rule.setContent { FinanceApp(db) }
    }
    @After fun close() { db.close() }

    @Test fun allNineMoneyToolsHaveExplicitDestinations() {
        rule.onNodeWithTag("gold-nav-المزيد").performClick()
        rule.onNodeWithText("المزيد",useUnmergedTree=true).performClick()
        for (name in listOf("المحافظ", "التحويلات", "الميزانيات", "الديون", "الادخار", "الفواتير", "الدخل المتكرر", "المصروف المتكرر", "التصنيفات")) {
            rule.onNodeWithTag("gold-tools").performScrollToNode(hasTestTag("gold-tool-$name"))
            rule.onNodeWithTag("gold-tool-$name").assertExists()
        }
    }
    @Test fun vaultIsSeparateFromDefaultReportWorkspace() {
        rule.onNodeWithTag("gold-nav-التقارير").performClick()
        rule.onNodeWithText("عرض التفاصيل").performScrollTo().performClick()
        rule.onNodeWithTag("atlas-reports").performScrollToNode(hasText("التقارير حسب المحفظة"))
        rule.onNodeWithText("التقارير حسب المحفظة").assertExists()
        rule.onNodeWithText("كلمة مرور النسخة (8 أحرف على الأقل)").assertDoesNotExist()
        rule.onNodeWithTag("atlas-reports").performScrollToNode(hasText("الخزنة والنسخ"))
        rule.onNodeWithText("الخزنة والنسخ").performClick()
        rule.onNodeWithTag("atlas-reports").performScrollToNode(hasText("النسخ الاحتياطي المشفر"))
        rule.onNodeWithText("النسخ الاحتياطي المشفر").assertExists()
    }
    @Test fun journalHasExplicitCurrencyPeriodAndOrderingControls() {
        rule.onNodeWithTag("gold-home").performScrollToNode(hasText("عرض الكل"))
        rule.onNodeWithText("عرض الكل").performClick()
        rule.onNodeWithTag("atlas-journal").performScrollToNode(hasText("هذا الشهر"))
        rule.onNodeWithText("هذا الشهر").performClick()
        rule.onNodeWithText("كل العملات").assertExists()
        rule.onNodeWithText("الأحدث أولاً").performClick()
        rule.onNodeWithText("الأقدم أولاً").assertExists()
        rule.onNodeWithText("مسح جميع الفلاتر").performClick()
    }
}
