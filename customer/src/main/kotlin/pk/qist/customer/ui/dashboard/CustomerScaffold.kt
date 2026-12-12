package pk.qist.customer.ui.dashboard

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import pk.qist.customer.R
import pk.qist.customer.ui.CustomerTab
import pk.qist.customer.ui.localization.copy
import pk.qist.customer.ui.theme.*

@Composable
private fun tabTitle(tab: CustomerTab): String = when (tab) {
    CustomerTab.Home -> copy("Home", "گھر")
    CustomerTab.Payments -> copy("Payments", "ادائیگیاں")
    CustomerTab.Plan -> copy("Plan", "منصوبہ")
    CustomerTab.Profile -> copy("Profile", "پروفائل")
}

@Composable
internal fun CustomerScaffold(tab: CustomerTab, onTab: (CustomerTab) -> Unit, offline: Boolean = false, content: @Composable (PaddingValues) -> Unit) {
    val home = tab == CustomerTab.Home
    val window = LocalActivity.current?.window
    DisposableEffect(window, home, offline) {
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.isAppearanceLightStatusBars = !home || offline
        onDispose { controller?.isAppearanceLightStatusBars = true }
    }
    Scaffold(containerColor = Canvas,
        topBar = {
            Column {
                Spacer(Modifier.fillMaxWidth().background(if (offline) DueBackground else if (home) Navy else Canvas).statusBarsPadding())
                if (offline) Surface(color = DueBackground) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.state_offline), null, Modifier.size(18.dp), tint = DueAmber)
                        Text(copy("You are offline. Showing saved data.", "آپ آف لائن ہیں۔ محفوظ ڈیٹا دکھایا جا رہا ہے۔"),
                            Modifier.weight(1f), color = DueAmber, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                CustomerTab.entries.forEach { item ->
                    NavigationBarItem(selected = tab == item, onClick = { onTab(item) },
                        icon = { Icon(painterResource(item.icon), null, Modifier.size(24.dp)) },
                        label = { Text(tabTitle(item), maxLines = 2, style = MaterialTheme.typography.labelMedium) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Blue, selectedTextColor = Blue,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant, indicatorColor = Color.Transparent))
                }
            }
        }, content = content)
}

private val CustomerTab.icon: Int
    get() = when (this) {
        CustomerTab.Home -> R.drawable.tab_home
        CustomerTab.Payments -> R.drawable.tab_payments
        CustomerTab.Plan -> R.drawable.tab_plan
        CustomerTab.Profile -> R.drawable.tab_profile
    }
