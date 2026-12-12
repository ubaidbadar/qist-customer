package pk.qist.customer.ui.notifications

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import pk.qist.customer.data.CustomerNotice
import pk.qist.customer.ui.components.ScreenBadge
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import pk.qist.customer.R
import pk.qist.customer.ui.components.CustomerBottomSheet
import pk.qist.customer.ui.components.AccountEmptyState
import pk.qist.customer.ui.components.CustomerPageHeader
import pk.qist.customer.ui.components.Pill
import pk.qist.customer.ui.localization.copy
import pk.qist.customer.ui.theme.Blue
import pk.qist.customer.ui.theme.BlueBackground
import pk.qist.customer.ui.theme.Canvas
import pk.qist.customer.ui.theme.QistShapes
import pk.qist.customer.ui.theme.QistSpacing

@Composable
internal fun NotificationPrompt(onAllow: () -> Unit, onDismiss: () -> Unit) {
    CustomerBottomSheet(onDismiss = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(QistSpacing.Section),
        ) {
            ScreenBadge(R.drawable.detail_bell, Blue, BlueBackground, 72, 32)
            Text(copy("Never miss a due date", "قسط کی تاریخ یاد رکھیں"), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(
                copy("Get due-date reminders, payment confirmations and phone-status updates. You can change this in Profile.", "قسط کی یاد دہانیاں، ادائیگی کی تصدیق اور فون کی حالت کی اطلاعات پائیں۔ اسے پروفائل میں بدل سکتے ہیں۔"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Pill(copy("Allow notifications", "اطلاعات کی اجازت دیں"), onAllow)
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(copy("Not now", "ابھی نہیں"))
            }
        }
    }
}

@Composable
internal fun NotificationInbox(notices: List<CustomerNotice>, error: String?, busy: Boolean,
    onBack: () -> Unit, onReadAll: () -> Unit, onOpen: (CustomerNotice) -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Canvas).systemBarsPadding().padding(QistSpacing.Screen),
        verticalArrangement = Arrangement.spacedBy(QistSpacing.Section),
    ) {
        CustomerPageHeader(
            copy("Notifications", "اطلاعات"),
            onBack,
            action = if (notices.isEmpty()) null else ({
                TextButton(onClick = onReadAll, enabled = !busy && notices.any { !it.read }) {
                    Text(copy("Mark all read", "سب پڑھ لیے"))
                }
            }),
        )
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
        if (notices.isEmpty()) BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            AccountEmptyState(R.drawable.detail_bell, copy("No notifications yet", "ابھی کوئی اطلاع نہیں"),
                copy("No notifications are available yet. Check Home and Payments for current account information.", "ابھی کوئی اطلاع دستیاب نہیں۔ موجودہ معلومات کے لیے ہوم اور ادائیگیاں دیکھیں۔"),
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight))
        } else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(QistSpacing.Item)) {
            items(notices, key = { it.id }, contentType = { "notification" }) { notice ->
                NoticeCard(notice, enabled = !busy, onOpen = onOpen)
            }
        }
    }
}

@Composable
private fun NoticeCard(notice: CustomerNotice, enabled: Boolean, onOpen: (CustomerNotice) -> Unit) {
    val icon = when {
        notice.kind.startsWith("payment") -> R.drawable.tab_payments
        notice.kind == "due" -> R.drawable.tab_plan
        else -> R.drawable.phone_outline
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = QistShapes.Card,
        color = Color.White,
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = enabled) { onOpen(notice) }.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(QistSpacing.Item),
        ) {
            ScreenBadge(icon, Blue, BlueBackground, 40, 20)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(notice.title, style = MaterialTheme.typography.titleMedium)
                Text(notice.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(notice.date, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!notice.read) Box(Modifier.size(9.dp).background(Blue, CircleShape))
            }
        }
    }
}
