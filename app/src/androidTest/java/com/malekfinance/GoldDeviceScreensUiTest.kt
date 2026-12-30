package com.malekfinance

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.activity.ComponentActivity
import androidx.core.view.drawToBitmap
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.malekfinance.ui.FinanceApp
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Execute ONLY on a physical phone. Isolated test DB; never writes production data. */
class GoldDeviceScreensUiTest {
    @get:Rule val compose=createComposeRule()
    private lateinit var db: FinanceDb
    @Before fun setup(): Unit = runBlocking {
        db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),FinanceDb::class.java).allowMainThreadQueries().build()
        // Isolated test-only fixtures; never opened against the user's persistent database.
        val wallet=db.walletDao().insert(FinanceWallet(name="النقد",currencyCode="YER",openingBalanceMinor=12_500_000))
        val account=db.accountDao().insert(FinanceAccount(name="البقالة",normalizedName="البقالة",currencyCode="YER",accountType="BUSINESS"))
        val person=db.accountDao().insert(FinanceAccount(name="أحمد",normalizedName="أحمد",currencyCode="YER",accountType="PERSON"))
        val now=System.currentTimeMillis()
        val debt=db.debtDao().insert(FinanceDebt(personName="البقالة",description="شراء مواد غذائية بالدين",debtType="OWED_BY_ME",principalMinor=500_000,currencyCode="YER",walletId=wallet,accountId=account,cashMovementRecorded=false,createdAt=now-86400000))
        val tx=db.dao().insert(FinanceTransaction(amountMinor=200_000,kind="EXPENSE",note="سداد دين",category="سداد دين",walletId=wallet,currencyCode="YER",accountId=account,debtId=debt,createdAt=now-1000))
        db.debtPaymentDao().insert(FinanceDebtPayment(debtId=debt,transactionId=tx,amountMinor=200_000,createdAt=now-1000))
        db.debtDao().insert(FinanceDebt(personName="أحمد",description="سلفة مستحقة لي",debtType="OWED_TO_ME",principalMinor=850_000,currencyCode="YER",walletId=wallet,accountId=person,cashMovementRecorded=false,createdAt=now-86400000))
        db.categoryDao().insert(FinanceCategory(name="عام",kind="BOTH"))
        Unit
    }
    @After fun close() {if(::db.isInitialized) db.close()}
    private fun capture(name: String) {
        compose.waitForIdle()
        val image=compose.onRoot().captureToImage().asAndroidBitmap()
        val folder=File(ApplicationProvider.getApplicationContext<android.content.Context>().getExternalFilesDir(null),"gold-device-screenshots").apply {mkdirs()}
        File(folder,"$name.png").outputStream().use {image.compress(Bitmap.CompressFormat.PNG,100,it)}

    }
    @Test(timeout=180000) fun sixScreensRenderAndNavigationManualReviewRemainFunctional() {
        compose.setContent {CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {FinanceApp(db)}}
        compose.onNodeWithTag("gold-home").assertIsDisplayed()
        compose.waitUntil(10000) {compose.onAllNodesWithText("البقالة",substring=true).fetchSemanticsNodes().isNotEmpty()}
        capture("01-home")
        compose.onNodeWithTag("gold-nav-الحسابات").performClick()
        compose.waitUntil(10000) {compose.onAllNodesWithTag("gold-account-1").fetchSemanticsNodes().isNotEmpty()}
        capture("02-accounts")
        compose.onNodeWithTag("gold-account-1").performClick()
        compose.onNodeWithTag("gold-account-statement").assertIsDisplayed();capture("04-account-statement")
        compose.onNodeWithTag("gold-nav-التقارير").performClick()
        compose.onNodeWithTag("gold-reports").assertIsDisplayed();capture("05-reports")
        compose.onNodeWithTag("gold-nav-المزيد").performClick()
        compose.onNodeWithTag("gold-services").assertIsDisplayed();capture("06-services")
        compose.onNodeWithText("إضافة عملية",substring=false).performClick()
        compose.onNodeWithTag("horizon-microphone").assertIsDisplayed();capture("03-add-voice")
        compose.onNodeWithText("إدخال يدوي",substring=false).performScrollTo().performClick()
        compose.onNodeWithTag("voice-workspace").performScrollToNode(hasTestTag("manual-amount"))
        compose.onNodeWithTag("manual-amount").performTextInput("12.50")
        // No automatic mutation while editing. Existing fixture is the single persisted transaction.
        org.junit.Assert.assertEquals(1,runBlocking {db.dao().forWallet(1).size})
        capture("07-manual-review")
    }
    @Test fun longPressCreditPurchaseEntersUnifiedSelection() {
        compose.setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { FinanceApp(db) } }
        compose.onNodeWithTag("gold-nav-الحسابات").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("gold-account-1").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("gold-account-1").performClick()
        compose.onNodeWithTag("gold-account-statement").performScrollToNode(hasTestTag("account-transaction-row-debt:1"))
        compose.onNodeWithTag("account-transaction-row-debt:1").performTouchInput { longClick() }
        compose.onNodeWithTag("account-selection-count").assertTextContains("1 / 2 محدد")
        compose.onNodeWithContentDescription("حذف العمليات المحددة").assertExists()
        compose.onNodeWithContentDescription("مشاركة المحدد").assertExists()
        compose.onNodeWithContentDescription("حذف العمليات المحددة").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("تأكيد حذف العمليات المحددة").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("يشمل الحذف 1 سجل دين و1 دفعة و1 حركة محفظة مرتبطة.").assertExists()
        compose.onNodeWithText("إلغاء", substring = false).performClick()
        org.junit.Assert.assertNotNull(runBlocking { db.debtDao().findById(1) })
        org.junit.Assert.assertEquals(1, runBlocking { db.debtPaymentDao().forDebt(1).size })
        compose.onNodeWithContentDescription("حذف العمليات المحددة").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("تأكيد حذف 1 عملية").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("تأكيد حذف 1 عملية").performClick()
        compose.waitUntil(10_000) { runBlocking { db.debtDao().findById(1) == null } }
        org.junit.Assert.assertTrue(runBlocking { db.debtPaymentDao().forDebt(1).isEmpty() })
        org.junit.Assert.assertTrue(runBlocking { db.dao().forWallet(1).isEmpty() })
        org.junit.Assert.assertNotNull(runBlocking { db.debtDao().findById(2) })
    }

}
