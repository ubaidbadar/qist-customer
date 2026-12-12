package pk.qist.customer

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pk.qist.customer.data.CustomerNotice
import pk.qist.customer.ui.layout.CustomerLayout
import pk.qist.customer.ui.layout.LocalCustomerLayout
import pk.qist.customer.ui.notifications.NotificationInbox
import pk.qist.customer.ui.theme.QistSpacing
import pk.qist.customer.ui.theme.QistTheme

@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, qualifiers = "w390dp-h900dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NotificationHeaderLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun compactHeaderKeepsItsActionAndListClearOfTheTitle() {
        var readAllCalls = 0
        compose.setContent {
            QistTheme {
                CompositionLocalProvider(LocalCustomerLayout provides CustomerLayout(stackDetails = true)) {
                    NotificationInbox(
                        notices = listOf(CustomerNotice("notice", "plan", "payment", "Payment received", "View your receipt", "12 Dec 2026", false)),
                        error = null,
                        busy = false,
                        onBack = {},
                        onReadAll = { readAllCalls++ },
                        onOpen = {},
                    )
                }
            }
        }

        val title = compose.onNodeWithText("Notifications").assertIsDisplayed().getUnclippedBoundsInRoot()
        val action = compose.onNodeWithText("Mark all read").assertIsDisplayed()
        val actionBounds = action.getUnclippedBoundsInRoot()
        val firstNotice = compose.onNodeWithText("Payment received").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(actionBounds.top >= title.bottom)
        assertTrue(firstNotice.top - actionBounds.bottom >= QistSpacing.Section - 1.dp)
        action.performClick()
        compose.runOnIdle { assertEquals(1, readAllCalls) }
    }
}
