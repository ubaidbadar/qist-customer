package pk.qist.customer

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import pk.qist.customer.ui.payments.HowToPay
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pk.qist.customer.data.DashboardSample
import pk.qist.customer.ui.dashboard.PlanSkeleton
import pk.qist.customer.ui.plan.PlanDetails
import pk.qist.customer.ui.theme.QistTheme

/** The plan skeleton must occupy the same card and fact-row bounds as real content. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, qualifiers = "w390dp-h900dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlanSkeletonLayoutTest {
    @get:Rule val compose = createComposeRule()

    private val data = DashboardSample(
        name = "Customer", phone = "", model = "Test device", amount = "7,500",
        dueDate = "15 Nov 2026", days = 5, paid = 1, total = 6,
        retailer = "Test shop", advance = 10000, installment = 7500,
        schedule = emptyList(), payments = emptyList(), totalPrice = 55000,
        paidTotal = 17500, remaining = 37500, frequency = "monthly",
        status = "active", lockState = null, retailerPhone = "", retailerAddress = "",
        paymentMethods = emptyList(), contractId = "test-contract", contracts = emptyList(),
        nextCursor = null,
    )

    @Test fun summaryCardAndRowsKeepTheirBoundsWhenPlanLoads() {
        var loading by mutableStateOf(true)
        var openedDocuments = false
        compose.setContent { QistTheme {
            if (loading) PlanSkeleton() else PlanDetails(data, null, onDocuments = { openedDocuments = true }) {}
        } }

        val before = compose.onNodeWithTag("plan-summary-card").getUnclippedBoundsInRoot()
        val beforeRows = (0 until 4).map {
            compose.onAllNodesWithTag("plan-fact-row")[it].getUnclippedBoundsInRoot()
        }

        compose.onNodeWithText("Documents").assertDoesNotExist()
        compose.runOnIdle { loading = false }

        compose.onNodeWithText("Documents").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(true, openedDocuments) }
        val after = compose.onNodeWithTag("plan-summary-card").getUnclippedBoundsInRoot()
        val afterRows = (0 until 4).map {
            compose.onAllNodesWithTag("plan-fact-row")[it].getUnclippedBoundsInRoot()
        }
        assertEquals(before.top, after.top)
        assertEquals(before.bottom - before.top, after.bottom - after.top)
        beforeRows.zip(afterRows).forEach { (skeleton, loaded) ->
            assertEquals(skeleton.top, loaded.top)
            assertEquals(skeleton.bottom - skeleton.top, loaded.bottom - loaded.top)
        }
    }

    @Test fun paymentProofDialogRestoresTheWhatsAppAction() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            QistTheme { HowToPay(data.copy(retailerPhone = "03001234567")) {} }
        }
        compose.onNodeWithText("Send payment proof on WhatsApp").performClick()
        compose.onNodeWithText("WhatsApp").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("WhatsApp").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Contact retailer").assertDoesNotExist()
    }
}
