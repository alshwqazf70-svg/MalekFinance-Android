package com.malekfinance

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.malekfinance.ui.FinanceApp
import com.malekfinance.voice.VoiceCommandType
import com.malekfinance.voice.VoiceTransactionParser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/** Exercises real review UI and Room; commands never touch the system recognizer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ar-rYE-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class VoiceDraftNoAutoSaveTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private lateinit var db: FinanceDb
    private var wallet = 0L
    private var goal = 0L
    private var bill = 0L
    private var debt = 0L

    @Before fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FinanceDb::class.java).allowMainThreadQueries().build()
        wallet = db.walletDao().insert(FinanceWallet(name = "نقد", openingBalanceMinor = 1_000_000))
        db.walletDao().insert(FinanceWallet(name = "بنك", openingBalanceMinor = 0))
        val account = db.accountDao().insert(FinanceAccount(name = "احمد", normalizedName = "احمد", currencyCode = "YER"))
        debt = db.debtDao().insert(FinanceDebt(personName = "احمد", description = "دين اختبار", debtType = "OWED_BY_ME",
            principalMinor = 50_000, currencyCode = "YER", walletId = wallet, accountId = account, cashMovementRecorded = false))
        goal = db.savingsGoalDao().insert(FinanceSavingsGoal(name = "هدف اختبار", targetMinor = 100_000, currencyCode = "YER", walletId = wallet))
        bill = db.billDao().insert(FinanceBill(title = "كهرباء اختبار", categoryName = "عام", amountMinor = 10_000,
            currencyCode = "YER", walletId = wallet, frequency = "MONTHLY", anchorDay = 1, anchorMonth = 0,
            nextDueAt = System.currentTimeMillis() - 86_400_000))
    }
    @After fun close() { if (::db.isInitialized) db.close() }

    @Test(timeout = 180_000) fun reviewingEveryFinancialDraftDoesNotMutateTheLedger() = runBlocking {
        compose.setContent { FinanceApp(db) }
        compose.onNodeWithTag("gold-home").performScrollToNode(hasTestTag("gold-service-add"))
        compose.onNodeWithTag("gold-service-add").performClick()
        compose.onNodeWithText("كتابة عبارة").performScrollTo().performClick()
        val commands = listOf(
            "صرفت 50 ريال بنزين" to VoiceCommandType.TRANSACTION,
            "حول 100 من نقد إلى بنك" to VoiceCommandType.TRANSFER_DRAFT,
            "استلفت من احمد 500" to VoiceCommandType.DEBT_CREATE_DRAFT,
            "سدد دين احمد 20" to VoiceCommandType.DEBT_PAYMENT_DRAFT,
            "أضف للادخار هدف اختبار 100" to VoiceCommandType.SAVINGS_CONTRIBUTION_DRAFT,
            "اسحب من الادخار هدف اختبار 25" to VoiceCommandType.SAVINGS_WITHDRAWAL_DRAFT,
            "ادفع فاتورة كهرباء اختبار" to VoiceCommandType.BILL_PAYMENT_DRAFT
        )
        commands.forEach { (text, expected) ->
            assertEquals(expected, VoiceTransactionParser.parse(text).command)
            compose.onNodeWithTag("voice-workspace").performScrollToNode(hasTestTag("horizon-assistant"))
            compose.onNodeWithTag("speech-command").performScrollTo().performTextClearance()
            compose.onNodeWithTag("speech-command").performTextInput(text)
            compose.onNodeWithText("مراجعة العبارة").performScrollTo().performClick()
            compose.waitForIdle()
            assertTrue(db.dao().observe().first().isEmpty())
            assertTrue(db.transferDao().forWallet(wallet).isEmpty())
            assertEquals(listOf(debt), db.debtDao().observeAll().first().map { it.id })
            assertTrue(db.debtPaymentDao().forDebt(debt).isEmpty())
            assertTrue(db.savingsEntryDao().forGoal(goal).isEmpty())
            assertTrue(db.billPaymentDao().forBill(bill).isEmpty())
        }
    }
}
