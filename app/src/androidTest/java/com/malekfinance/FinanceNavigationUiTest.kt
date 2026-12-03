package com.malekfinance

import android.content.Context
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import kotlinx.coroutines.runBlocking
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.malekfinance.ui.FinanceApp
import com.malekfinance.ui.FinanceTheme
import org.junit.Assert.assertEquals
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class FinanceNavigationUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: FinanceDb
    private lateinit var restoration: androidx.compose.ui.test.junit4.StateRestorationTester

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, FinanceDb::class.java)
            .allowMainThreadQueries()
            .build()
        restoration = androidx.compose.ui.test.junit4.StateRestorationTester(composeRule)
        restoration.setContent {
            FinanceTheme {
                FinanceApp(db)
            }
        }
    }

    @After
    fun tearDown() {
        if (::db.isInitialized) db.close()
    }

    @Test
    fun voiceScreenOpensAndShowsManualFallback() {
        composeRule.onNodeWithText("إضافة عملية سريعة").performClick()
        composeRule.onNodeWithText("إضافة عملية").assertIsDisplayed()
        composeRule.onNodeWithText("إدخال يدوي").performScrollTo().performClick()
        composeRule.onNodeWithTag("voice-workspace").performScrollToNode(hasText("إدخال يدوي بديل"))
        composeRule.onNodeWithText("إدخال يدوي بديل").assertExists()
    }

    @Test
    fun homePrivacySurvivesTabNavigation() {
        composeRule.onNodeWithContentDescription("إخفاء مبالغ الرئيسية").performClick()
        composeRule.onNodeWithText("إضافة عملية سريعة").performClick()
        composeRule.onNodeWithContentDescription("رجوع").performClick()
        composeRule.onNodeWithContentDescription("إظهار مبالغ الرئيسية").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("إظهار مبالغ الرئيسية").performClick()
        composeRule.onNodeWithContentDescription("إخفاء مبالغ الرئيسية").assertIsDisplayed()
    }

    @Test
    fun systemVoiceOffersSpeechAndTypingWithoutModelImport() {
        composeRule.onNodeWithText("إضافة عملية سريعة").performClick()
        composeRule.onNodeWithContentDescription("ابدأ التحدث").assertExists()
        composeRule.onNodeWithText("كتابة عبارة").performScrollTo().performClick()
        composeRule.onNodeWithText("تثبيت نموذج عربي من ملف ZIP").assertDoesNotExist()
        composeRule.onNodeWithText("اكتب العملية أو السؤال").assertExists()
    }

    @Test
    fun moneyToolsDoNotStackUnrelatedForms() {
        composeRule.onNodeWithTag("gold-nav-المزيد").performClick()
        composeRule.onNodeWithText("المحافظ").performClick()
        composeRule.onNodeWithText("تبديل الأداة · المحافظ").performClick()
        composeRule.onNodeWithText("التحويلات").performClick()
        composeRule.onNodeWithText("تحويل بين محافظك").assertExists()
        composeRule.onNodeWithText("اسم التصنيف الجديد").assertDoesNotExist()
    }

    @Test
    fun reportsScreenExplainsThatWalletIsRequired() {
        composeRule.onNodeWithTag("gold-nav-التقارير").performClick()
        composeRule.onNodeWithText("عرض التفاصيل").performScrollTo().performClick()
        composeRule.onNodeWithText("التقارير حسب المحفظة").assertIsDisplayed()
        composeRule.onNodeWithText("لا توجد محافظ").assertExists()
    }

    @Test
    fun moneyScreenRemainsReachableFromBottomNavigation() {
        composeRule.onNodeWithTag("gold-nav-المزيد").performClick()
        composeRule.onNodeWithText("المحافظ").performClick()
        composeRule.onNodeWithText("محافظك وأرصدتك").assertExists()
    }

    @Test
    fun manualVoiceReviewSavePersistsTransactionToRoom() = runBlocking {
        val walletId = db.walletDao().insert(FinanceWallet(name = "اختبار", currencyCode = "YER"))
        composeRule.onNodeWithText("إضافة عملية سريعة").performClick()
        composeRule.onNodeWithText("إدخال يدوي").performScrollTo().performClick()
        composeRule.onNodeWithTag("voice-workspace").performScrollToNode(hasText("إدخال يدوي بديل"))
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("اختبار (YER)").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("مصروف").performScrollTo().performClick()
        composeRule.onNodeWithText("المبلغ بعملة YER").performScrollTo().performTextInput("12.50")
        composeRule.onNodeWithText("وصف العملية").performScrollTo().performTextInput("اختبار الحفظ")
        composeRule.onNodeWithText("تأكيد وحفظ العملية").performScrollTo().performClick()

        composeRule.waitUntil(5_000) {
            runBlocking { db.dao().forWallet(walletId).isNotEmpty() }
        }
        val saved = db.dao().forWallet(walletId).single()
        assertEquals(1_250L, saved.amountMinor)
        assertEquals("EXPENSE", saved.kind)
        assertEquals("اختبار الحفظ", saved.note)
    }

    @Test
    fun voiceReviewSaveUsesCategoryWhenDescriptionIsEmpty() = runBlocking {
        val walletId = db.walletDao().insert(FinanceWallet(name = "اختبار", currencyCode = "YER"))
        composeRule.onNodeWithText("إضافة عملية سريعة").performClick()
        composeRule.onNodeWithText("إدخال يدوي").performScrollTo().performClick()
        composeRule.onNodeWithTag("voice-workspace").performScrollToNode(hasText("إدخال يدوي بديل"))
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("اختبار (YER)").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("مصروف").performScrollTo().performClick()
        composeRule.onNodeWithText("المبلغ بعملة YER").performScrollTo().performTextInput("7.25")
        composeRule.onNodeWithText("تأكيد وحفظ العملية").performScrollTo().performClick()

        composeRule.waitUntil(5_000) {
            runBlocking { db.dao().forWallet(walletId).isNotEmpty() }
        }
        val saved = db.dao().forWallet(walletId).single()
        assertEquals(725L, saved.amountMinor)
        assertEquals("EXPENSE", saved.kind)
        assertEquals("عام", saved.note)
    }


    @Test fun recognizedCommandReviewDoesNotWriteUntilExplicitConfirmation() = runBlocking {
        val walletId = db.walletDao().insert(FinanceWallet(name = "اختبار صوت", currencyCode = "YER", openingBalanceMinor = 1_000_000))
        composeRule.onNodeWithText("إضافة عملية سريعة").performClick()
        composeRule.onNodeWithText("كتابة عبارة").performScrollTo().performClick()
        composeRule.onNodeWithTag("speech-command").performScrollTo().performTextInput("صرفت ألف وخمسمية ريال بنزين")
        composeRule.onNodeWithText("مراجعة العبارة").performScrollTo().performClick()
        composeRule.onNodeWithTag("voice-workspace").performScrollToNode(androidx.compose.ui.test.hasTestTag("manual-amount"))
        composeRule.onNodeWithTag("manual-amount").performScrollTo().assertTextContains("1500")
        assertEquals(0, db.dao().forWallet(walletId).size)
        composeRule.onNodeWithText("تأكيد وحفظ العملية").performScrollTo().performClick()
        composeRule.waitUntil(5_000) { runBlocking { db.dao().forWallet(walletId).isNotEmpty() } }
        val saved = db.dao().forWallet(walletId).single()
        assertEquals(150_000L, saved.amountMinor)
        assertEquals("EXPENSE", saved.kind)
        assertEquals("بنزين", saved.category)
    }

    @Test fun manuallyEnteredVoiceDraftSurvivesSavedStateRestoration() {
        composeRule.onNodeWithText("إضافة عملية سريعة").performClick()
        composeRule.onNodeWithText("إدخال يدوي").performScrollTo().performClick()
        composeRule.onNodeWithTag("voice-workspace").performScrollToNode(hasText("إدخال يدوي بديل"))
        composeRule.onNodeWithTag("manual-amount").performScrollTo().performTextInput("1500")
        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithTag("voice-workspace").performScrollToNode(androidx.compose.ui.test.hasTestTag("manual-amount"))
        composeRule.onNodeWithTag("manual-amount").performScrollTo().assertTextContains("1500")
    }
}
