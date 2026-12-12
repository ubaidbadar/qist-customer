package pk.qist.customer.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.*
import pk.qist.customer.ui.theme.Canvas
import pk.qist.customer.ui.theme.QistSpacing

@Composable
internal fun PaymentPage(title: String, onBack: () -> Unit, actions: @Composable ColumnScope.() -> Unit, feedback: @Composable () -> Unit = {}, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Canvas).systemBarsPadding().padding(QistSpacing.Screen)) {
        CustomerPageHeader(title, onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(QistSpacing.Section), content = body)
        feedback()
        Column(verticalArrangement = Arrangement.spacedBy(QistSpacing.Item), content = actions)
    }
}

/** Standard header for secondary account pages. */
@Composable
internal fun CustomerPageHeader(
    title: String,
    onBack: () -> Unit,
    action: @Composable () -> Unit = {},
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(QistSpacing.Item)) {
        CustomerBackButton(onBack)
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
        action()
    }
}
