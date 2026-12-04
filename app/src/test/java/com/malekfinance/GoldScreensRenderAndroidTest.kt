package com.malekfinance

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.core.view.drawToBitmap
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.malekfinance.ui.FinanceApp
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/** Actual Compose/Android rendering on JVM, NOT a physical-device screenshot or speech test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ar-rYE-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class GoldScreensRenderAndroidTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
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
        // PixelCopy requires a real Window redraw signal; off-screen native View drawing is
        // the appropriate Robolectric capture path. This is not a phone/window screenshot.
        lateinit var image: Bitmap
        compose.runOnIdle { image=compose.activity.window.decorView.drawToBitmap() }
        val colors=mutableSetOf<Int>()
        for(y in 0 until image.height step 9) for(x in 0 until image.width step 9) colors += image.getPixel(x,y)
        org.junit.Assert.assertTrue("Rendered screen must contain real non-uniform UI pixels",colors.size>20)
        val folder=File("build/outputs/gold-screenshots/robolectric-411dp").apply {mkdirs()}
        File(folder,"$name.png").outputStream().use {image.compress(Bitmap.CompressFormat.PNG,100,it)}
        val preview=Bitmap.createScaledBitmap(image,300,(image.height*300f/image.width).toInt(),true)
        val review=File("build/outputs/gold-screenshots/review-300px").apply {mkdirs()}
        File(review,"$name.jpg").outputStream().use {preview.compress(Bitmap.CompressFormat.JPEG,50,it)}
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
        compose.onNodeWithContentDescription("رجوع").performClick()
        compose.onNodeWithTag("gold-home").assertIsDisplayed()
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

    @Test(timeout=120000)
    @Config(qualifiers="ar-rYE-w320dp-h640dp-hdpi")
    fun narrowScreenKeepsAccountNamesAndFourDestinationsReachable() {
        runBlocking {db.accountDao().insert(FinanceAccount(name="شركة المواد الغذائية والتوريدات التجارية",normalizedName="شركة المواد الغذائية والتوريدات التجارية",currencyCode="YER",accountType="ENTITY"))}
        compose.setContent {CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {FinanceApp(db)}}
        compose.onNodeWithTag("gold-nav-الحسابات").performClick()
        compose.waitUntil(10000) {compose.onAllNodesWithTag("gold-account-1").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("gold-accounts").performScrollToNode(hasText("شركة المواد الغذائية والتوريدات التجارية"))
        compose.onNodeWithText("شركة المواد الغذائية والتوريدات التجارية").assertIsDisplayed()
        capture("08-narrow-accounts-320dp")
        compose.onNodeWithTag("gold-nav-المزيد").performClick()
        compose.onNodeWithTag("gold-services").performScrollToNode(hasText("المحافظ"))
        compose.onNodeWithText("المحافظ").assertIsDisplayed()
        capture("09-narrow-services-320dp")
    }

    @Test(timeout=120000) fun correctingCashExpenseNeedsConfirmationAndFixesAccount() {
        val ids=runBlocking {
            val account=db.accountDao().insert(FinanceAccount(name="حساب تصحيح اختبار",normalizedName="حساب تصحيح اختبار",currencyCode="YER"))
            val tx=db.dao().insert(FinanceTransaction(amountMinor=150000,kind="EXPENSE",note="مشتريات غير مسددة للاختبار",walletId=1,currencyCode="YER",accountId=account,createdAt=1000))
            account to tx
        }
        compose.setContent {CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {FinanceApp(db)}}
        compose.onNodeWithTag("gold-nav-الحسابات").performClick()
        compose.onNodeWithTag("gold-accounts").performScrollToNode(hasTestTag("gold-account-${ids.first}"))
        compose.onNodeWithTag("gold-account-${ids.first}").performClick()
        compose.onNodeWithTag("gold-account-statement").performScrollToNode(hasTestTag("correct-credit-${ids.second}"))
        compose.onNodeWithTag("correct-credit-${ids.second}").performClick()
        org.junit.Assert.assertNotNull(runBlocking {db.dao().findById(ids.second)})
        compose.onNodeWithText("إلغاء",substring=false).performClick()
        org.junit.Assert.assertNotNull(runBlocking {db.dao().findById(ids.second)})
        compose.onNodeWithTag("correct-credit-${ids.second}").performClick()
        compose.onNodeWithTag("confirm-credit-correction").performClick()
        compose.waitUntil(10000) {runBlocking {db.dao().findById(ids.second)==null}}
        val position=runBlocking {FinanceAccountStatement.position(db.debtDao().observeAll().first(),emptyList(),"YER",ids.first)}
        org.junit.Assert.assertEquals(java.math.BigInteger.valueOf(150000),position.owedByMe)
    }

    @Test(timeout=120000) fun manualAccountPurchaseRequiresPaymentChoiceAndCreditDoesNotDeductWallet() {
        compose.setContent {CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {FinanceApp(db)}}
        compose.onNodeWithTag("gold-nav-الحسابات").performClick()
        compose.waitUntil(10000) {compose.onAllNodesWithTag("gold-account-1").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("gold-account-1").performClick()
        compose.onNodeWithText("إضافة يدوية",substring=false).performClick()
        val workspace=compose.onNodeWithTag("voice-workspace")
        workspace.performScrollToNode(hasText("مصروف",substring=false))
        compose.onNodeWithText("مصروف",substring=false).performClick()
        workspace.performScrollToNode(hasTestTag("manual-amount"))
        compose.onNodeWithTag("manual-amount").performTextInput("1500")
        workspace.performScrollToNode(hasTestTag("manual-description"))
        compose.onNodeWithTag("manual-description").performTextInput("شراء غير مسدد للاختبار")
        workspace.performScrollToNode(hasTestTag("confirm-reviewed-transaction"))
        compose.onNodeWithTag("confirm-reviewed-transaction").performClick()
        org.junit.Assert.assertEquals(1,runBlocking {db.dao().forWallet(1).size})
        workspace.performScrollToNode(hasTestTag("purchase-unpaid-credit"))
        compose.onNodeWithTag("purchase-unpaid-credit").performClick()
        workspace.performScrollToNode(hasTestTag("confirm-reviewed-transaction"))
        compose.onNodeWithTag("confirm-reviewed-transaction").performClick()
        compose.waitUntil(10000) {runBlocking {db.debtDao().observeAll().first().any {it.description.contains("شراء غير مسدد للاختبار")}}}
        org.junit.Assert.assertEquals(1,runBlocking {db.dao().forWallet(1).size})
    }
}
