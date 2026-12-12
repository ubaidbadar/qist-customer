package pk.qist.customer.ui.dashboard

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import pk.qist.customer.ui.CustomerTab
import pk.qist.customer.ui.components.DetailRowFrame
import pk.qist.customer.ui.components.Panel
import pk.qist.customer.ui.components.SkeletonBar
import pk.qist.customer.ui.components.SkeletonBlock
import pk.qist.customer.ui.components.SkeletonTypographyLine
import pk.qist.customer.ui.components.panelSection
import pk.qist.customer.ui.localization.copy
import pk.qist.customer.ui.localization.LocalUrdu
import pk.qist.customer.ui.localization.paymentMethodLabel
import pk.qist.customer.ui.payments.paymentHeader
import pk.qist.customer.ui.phones.PlanStatusBadge
import pk.qist.customer.ui.plan.PlanChangeAction
import pk.qist.customer.ui.plan.PlanFactFrame
import pk.qist.customer.ui.plan.PlanPageHeader
import pk.qist.customer.ui.plan.planLength
import pk.qist.customer.ui.plan.PlanSummaryFrame
import pk.qist.customer.ui.theme.QistSpacing

/** Static placeholders keep the approved card geometry and respect reduced-motion preferences. */
@Composable
internal fun CustomerLoading(tab: CustomerTab, onTab: (CustomerTab) -> Unit) {
    val label = copy("Loading your account", "آپ کا اکاؤنٹ لوڈ ہو رہا ہے")
    CustomerScaffold(tab, onTab) { padding ->
        if (tab == CustomerTab.Payments) {
            Box(Modifier.fillMaxSize().padding(padding).clearAndSetSemantics {
                contentDescription = label; liveRegion = LiveRegionMode.Polite
            }) {
                PaymentsSkeleton()
            }
        } else {
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).clearAndSetSemantics {
                contentDescription = label; liveRegion = LiveRegionMode.Polite
            }) {
                when (tab) {
                    CustomerTab.Home -> HomeSkeleton()
                    CustomerTab.Plan -> PlanSkeleton()
                    else -> Column(Modifier.padding(QistSpacing.Screen), verticalArrangement = Arrangement.spacedBy(QistSpacing.Section)) {
                        SkeletonLine(0.42f, 28)
                        Panel {
                            SkeletonLine(0.45f, 18); Spacer(Modifier.height(16.dp)); SkeletonLine(0.7f, 34)
                            Spacer(Modifier.height(18.dp)); SkeletonLine(0.85f, 16)
                            Spacer(Modifier.height(20.dp)); SkeletonLine(1f, 16)
                        }
                        Panel { SkeletonLine(0.7f, 18); Spacer(Modifier.height(12.dp)); SkeletonLine(0.45f, 14) }
                        Panel {
                            repeat(3) { index ->
                                if (index > 0) Spacer(Modifier.height(20.dp))
                                SkeletonLine(0.8f, 18); Spacer(Modifier.height(8.dp)); SkeletonLine(0.55f, 14)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Use the same lazy sections and card frames as PaymentHistory so the loading
 * state occupies the correct positions without duplicate or fictitious payments.
 */
@Composable
internal fun PaymentsSkeleton() {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(QistSpacing.Screen)) {
        paymentHeader(null,
            paid = {
                SkeletonTypographyLine(70.dp, 13.dp, MaterialTheme.typography.bodyMedium, copy("Total paid", "کل ادا شدہ"))
                SkeletonTypographyLine(120.dp, 21.dp, MaterialTheme.typography.titleLarge)
            },
            remaining = {
                SkeletonTypographyLine(80.dp, 13.dp, MaterialTheme.typography.bodyMedium, copy("Remaining", "باقی"))
                SkeletonTypographyLine(90.dp, 21.dp, MaterialTheme.typography.titleLarge)
            },
        )
        panelSection("payments-loading", listOf(0, 1), { it.toString() }, title = {
            Text(copy("History", "ادائیگیوں کی تفصیل"), style = MaterialTheme.typography.titleLarge)
        }) {
            Box(Modifier.testTag("payments-history-row")) {
                PaymentsSkeletonRow()
            }
        }
    }
}

@Composable
private fun PaymentsSkeletonRow() {
    DetailRowFrame(
        badge = { SkeletonBlock(Modifier.size(36.dp)) },
        label = {
            SkeletonTypographyLine(110.dp, 14.dp, MaterialTheme.typography.titleMedium,
                copy("Installment 1", "قسط 1"))
            val method = paymentMethodLabel("cash", LocalUrdu.current)
            SkeletonTypographyLine(120.dp, 12.dp, MaterialTheme.typography.bodyMedium,
                "01 Nov 2026 · $method")
        },
        value = { SkeletonTypographyLine(95.dp, 14.dp, MaterialTheme.typography.titleMedium) },
        trailing = { SkeletonBlock(Modifier.size(18.dp)) },
    )
}

@Composable
internal fun HomeSkeleton() {
    HomeFrame(headerContent = {
        Column(Modifier.weight(1f)) {
            SkeletonTypographyLine(110.dp, 12.dp, MaterialTheme.typography.bodyLarge,
                copy("Assalam o Alaikum", "السلام علیکم"), onNavy = true)
            SkeletonTypographyLine(180.dp, 22.dp, MaterialTheme.typography.titleLarge,
                copy("Customer", "صارف"), onNavy = true)
        }
        SkeletonBlock(Modifier.size(48.dp), onNavy = true)
    }) {
        HomeInstallmentFrame(
            label = { SkeletonTypographyLine(110.dp, 14.dp, MaterialTheme.typography.titleMedium) },
            amount = { SkeletonTypographyLine(200.dp, 34.dp, MaterialTheme.typography.headlineLarge) },
            description = {
                SkeletonTypographyLine(170.dp, 14.dp, MaterialTheme.typography.bodyLarge,
                    copy("You have paid every installment. Thank you!", "آپ نے تمام اقساط ادا کر دی ہیں۔ شکریہ!"))
            },
            progress = { SkeletonBlock(Modifier.fillMaxWidth().height(8.dp)) },
            count = { SkeletonTypographyLine(150.dp, 12.dp, MaterialTheme.typography.bodyLarge) },
            action = { SkeletonBlock(Modifier.fillMaxWidth().height(54.dp)) },
        )
        HomePhoneFrame(
            icon = { SkeletonBlock(Modifier.size(44.dp)) },
            label = {
                SkeletonTypographyLine(150.dp, 14.dp, MaterialTheme.typography.titleMedium, "Vivo Y01")
                SkeletonTypographyLine(90.dp, 12.dp, MaterialTheme.typography.bodyMedium,
                    copy("1 phones · Tap to switch", "1 فون · بدلنے کے لیے ٹیپ کریں"))
            },
            status = {
                Box(contentAlignment = Alignment.Center) {
                    // Reserve exactly the completed badge's size.
                    Box(Modifier.alpha(0f)) { PlanStatusBadge("completed", null) }
                    SkeletonBlock(Modifier.matchParentSize())
                }
            },
            chevron = { SkeletonBlock(Modifier.size(18.dp)) },
        )
        HomePaymentsFrame(
            title = {
                SkeletonTypographyLine(150.dp, 18.dp, MaterialTheme.typography.titleLarge,
                    copy("Recent payments", "حالیہ ادائیگیاں"))
            },
            action = {
                SkeletonTypographyLine(44.dp, 12.dp, MaterialTheme.typography.labelLarge,
                    copy("View all", "تمام دیکھیں"))
            },
        ) {
            repeat(2) {
                RecentPaymentFrame(
                    label = {
                        SkeletonTypographyLine(110.dp, 14.dp, MaterialTheme.typography.titleMedium)
                        SkeletonTypographyLine(90.dp, 12.dp, MaterialTheme.typography.bodyLarge)
                    },
                    amount = { SkeletonTypographyLine(70.dp, 14.dp, MaterialTheme.typography.titleMedium) },
                )
            }
        }
    }
}

@Composable
internal fun PlanSkeleton() {
    Column(Modifier.fillMaxWidth().padding(QistSpacing.Screen), verticalArrangement = Arrangement.spacedBy(QistSpacing.Section)) {
        PlanPageHeader(loading = true)
        PlanSummaryFrame(header = {
            SkeletonBlock(Modifier.size(44.dp))
            Column(Modifier.weight(1f)) {
                SkeletonTypographyLine(130.dp, 16.dp, MaterialTheme.typography.titleMedium)
                SkeletonTypographyLine(90.dp, 12.dp, MaterialTheme.typography.bodyMedium)
            }
            PlanChangeAction(onClick = {}, placeholder = true)
        }) {
            repeat(4) { index ->
                PlanFactFrame(
                    label = { SkeletonTypographyLine(90.dp, 13.dp, MaterialTheme.typography.bodyLarge) },
                    value = {
                        // The length includes a frequency and can wrap in the half-width value column.
                        val reserve = if (index == 3) planLength(12, "monthly") else "0"
                        SkeletonTypographyLine(80.dp, 14.dp, MaterialTheme.typography.titleMedium, reserve)
                    },
                )
            }
        }
        Panel {
            SkeletonBar(100.dp, 16.dp)
            Spacer(Modifier.height(24.dp))
            repeat(4) { index ->
                if (index > 0) Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    SkeletonBlock(Modifier.size(36.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkeletonBar(110.dp, 14.dp)
                        SkeletonBar(80.dp, 12.dp)
                    }
                    SkeletonBlock(Modifier.width(70.dp).height(14.dp))
                }
            }
        }
    }
}

@Composable
private fun SkeletonLine(fraction: Float, height: Int) {
    SkeletonBlock(Modifier.fillMaxWidth(fraction).height(height.dp))
}
