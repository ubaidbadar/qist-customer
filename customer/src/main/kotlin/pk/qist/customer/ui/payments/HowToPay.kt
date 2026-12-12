package pk.qist.customer.ui.payments

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.*
import pk.qist.customer.R
import pk.qist.customer.data.DashboardSample
import pk.qist.customer.ui.components.*
import pk.qist.customer.ui.localization.copy
import pk.qist.customer.ui.theme.*

private enum class PaymentOverlay { Methods, Call, WhatsApp }

@Composable
internal fun HowToPay(data: DashboardSample, onBack: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    var overlay by rememberSaveable { mutableStateOf<PaymentOverlay?>(null) }
    PaymentPage(copy("How to pay", "ادائیگی کیسے کریں"), onBack, feedback = { CustomerSnackbarHost(snackbar) }, actions = {
        Pill(copy("Call ${data.retailer}", "${data.retailer} کو کال کریں"), { overlay = PaymentOverlay.Call }, icon = R.drawable.payment_call)
        SecondaryAction(copy("Send payment proof on WhatsApp", "واٹس ایپ پر ادائیگی کا ثبوت بھیجیں"), { overlay = PaymentOverlay.WhatsApp }, icon = R.drawable.payment_chat)
    }) {
        Surface(color = Navy, contentColor = Color.White, shape = QistShapes.Card) {
            FlowRow(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column {
                    Text(copy("Amount due", "واجب الادا رقم"), color = Muted)
                    Text(copy("Rs. ${data.amount}", "روپے ${data.amount}"), style = MaterialTheme.typography.headlineLarge)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(copy("Due date", "آخری تاریخ"), color = Muted, style = MaterialTheme.typography.bodyMedium)
                    Text(if (data.completed) "—" else data.dueDate, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(copy("Pay ${data.retailer} using any of these", "${data.retailer} کو ان طریقوں سے ادا کریں"), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            IconButton(onClick = { overlay = PaymentOverlay.Methods }) {
                Icon(painterResource(R.drawable.tab_payments), copy("View payment methods", "ادائیگی کے طریقے دیکھیں"), tint = Blue)
            }
        }
        PaymentMethods(data, snackbar)
    }
    when (overlay) {
        PaymentOverlay.Methods -> PaymentMethodsSheet(data) { overlay = null }
        PaymentOverlay.Call, PaymentOverlay.WhatsApp ->
            RetailerContactDialog(data.retailerPhone, whatsApp = overlay == PaymentOverlay.WhatsApp) { overlay = null }
        null -> Unit
    }
}
