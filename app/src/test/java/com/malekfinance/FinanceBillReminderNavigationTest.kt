package com.malekfinance

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.malekfinance.ui.FinanceApp
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/** JVM navigation simulation; notification delivery still needs a physical phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ar-rYE-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class FinanceBillReminderNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private lateinit var db: FinanceDb
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FinanceDb::class.java).allowMainThreadQueries().build()
    }
    @After fun close() { if (::db.isInitialized) db.close() }

    @Test(timeout = 120_000) fun billRequestOpensBillManagement() {
        compose.setContent { FinanceApp(db, 123L to 1L) }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("atlas-money").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("atlas-money").performScrollToNode(hasTestTag("bill-management"))
        compose.onNodeWithTag("bill-management").assertExists()
    }
}
