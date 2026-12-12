package pk.qist.customer

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pk.qist.customer.data.DashboardSample
import pk.qist.customer.data.PaymentSample
import pk.qist.customer.data.PlanChoice
import pk.qist.customer.ui.dashboard.HomeOverview
import pk.qist.customer.ui.dashboard.HomeSkeleton
import pk.qist.customer.ui.theme.QistTheme

/** Regression coverage for the loading-to-content jump on the Home screen. */
@RunWith(AndroidJUnit4::class)
class HomeSkeletonLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun headerAndInstallmentCardStayAnchoredWhenDataAppears() {
        var loading by mutableStateOf(true)
        var openedPayments = false
        val data = DashboardSample(
            name = "Rana Umar", phone = "", model = "Phone", amount = "7,500",
            dueDate = "15 Nov 2026", days = 5, paid = 1, total = 4,
            retailer = "Retailer", advance = 0, installment = 7500,
            schedule = emptyList(), payments = emptyList(), totalPrice = 30000,
            paidTotal = 7500, remaining = 22500, frequency = "monthly",
            status = "active", lockState = null, retailerPhone = "", retailerAddress = "",
            paymentMethods = emptyList(), contractId = "test-contract", contracts = emptyList(),
            nextCursor = null,
        )
        compose.setContent {
            QistTheme {
                if (loading) HomeSkeleton()
                else HomeOverview(data, null, false, {}, { openedPayments = true }, {}, {}, {})
            }
        }

        val beforeCard = compose.onNodeWithTag("home-first-card").getUnclippedBoundsInRoot()
        val beforeHeader = compose.onNodeWithTag("home-navy-header").getUnclippedBoundsInRoot()
        compose.runOnIdle { loading = false }
        val afterCard = compose.onNodeWithTag("home-first-card").getUnclippedBoundsInRoot()
        val afterHeader = compose.onNodeWithTag("home-navy-header").getUnclippedBoundsInRoot()

        assertEquals(beforeHeader.bottom - beforeHeader.top, afterHeader.bottom - afterHeader.top)
        assertEquals(beforeCard.top, afterCard.top)
        assertEquals(beforeCard.left, afterCard.left)
        assertEquals(beforeCard.bottom - beforeCard.top, afterCard.bottom - afterCard.top)

        // The title must start at the shared panel inset, not below an oversized action.
        val paymentsCard = compose.onNodeWithTag("home-payments-card").getUnclippedBoundsInRoot()
        val paymentsTitle = compose.onNodeWithText("Recent payments").getUnclippedBoundsInRoot()
        assertEquals(paymentsTitle.left - paymentsCard.left, paymentsTitle.top - paymentsCard.top)
        compose.onNodeWithText("No payments recorded yet.").assertExists()
        compose.onNodeWithText("View all").performScrollTo().assertHasClickAction().performClick()
        compose.runOnIdle { org.junit.Assert.assertTrue(openedPayments) }
    }

    @Test fun completedPlanUsesTheSameFirstCardHeightAsSkeleton() {
        var loading by mutableStateOf(true)
        val data = DashboardSample(
            name = "Customer", phone = "", model = "Vivo Y01", amount = "0",
            dueDate = "—", days = 0, paid = 6, total = 6,
            retailer = "Retailer", advance = 10000, installment = 10000,
            schedule = emptyList(), payments = emptyList(), totalPrice = 70000,
            paidTotal = 70000, remaining = 0, frequency = "monthly",
            status = "completed", lockState = null, retailerPhone = "", retailerAddress = "",
            paymentMethods = emptyList(), contractId = "completed-contract", contracts = emptyList(),
            nextCursor = null,
        )
        compose.setContent { QistTheme {
            if (loading) HomeSkeleton()
            else HomeOverview(data, null, false, {}, {}, {}, {}, {})
        } }
        val before = compose.onNodeWithTag("home-first-card").getUnclippedBoundsInRoot()
        compose.runOnIdle { loading = false }
        val after = compose.onNodeWithTag("home-first-card").getUnclippedBoundsInRoot()
        assertEquals(before.top, after.top)
        assertEquals(before.bottom - before.top, after.bottom - after.top)
    }


    @Test fun completedPlanKeepsThePhoneAndRecentPaymentCardsAligned() {
        var loading by mutableStateOf(true)
        val payments = listOf(
            PaymentSample("one", 5, "17 Nov 2026", "20,000", "cash", 1,
                "", "installment", "", listOf(5, 6)),
            PaymentSample("two", 4, "17 Nov 2026", "10,000", "cash", 2,
                "", "installment", "", listOf(4)),
        )
        val data = DashboardSample(
            name = "Ubaid Badar", phone = "", model = "Vivo Y01", amount = "0",
            dueDate = "—", days = 0, paid = 6, total = 6,
            retailer = "Retailer", advance = 0, installment = 10000,
            schedule = emptyList(), payments = payments, totalPrice = 60000,
            paidTotal = 60000, remaining = 0, frequency = "monthly",
            status = "completed", lockState = null, retailerPhone = "", retailerAddress = "",
            paymentMethods = emptyList(), contractId = "test-contract",
            contracts = listOf(PlanChoice("test-contract", "Vivo Y01", "Retailer", "completed",
                "—", "0", 0, 6, "17 Nov 2026")),
            nextCursor = null,
        )
        compose.setContent { QistTheme {
            if (loading) HomeSkeleton() else HomeOverview(data, null, false, {}, {}, {}, {}, {})
        } }

        val tags = listOf("home-first-card", "home-phone-card", "home-payments-card")
        val before = tags.map { compose.onNodeWithTag(it).getUnclippedBoundsInRoot() }
        compose.runOnIdle { loading = false }
        val after = tags.map { compose.onNodeWithTag(it).getUnclippedBoundsInRoot() }

        before.zip(after).forEach { (skeleton, content) ->
            assertEquals(skeleton.top, content.top)
            assertEquals(skeleton.left, content.left)
            assertEquals(skeleton.bottom - skeleton.top, content.bottom - content.top)
        }
    }

}
