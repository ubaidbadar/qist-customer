package pk.qist.customer.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import pk.qist.customer.R
import pk.qist.customer.ui.CustomerState
import pk.qist.customer.ui.CustomerViewModel
import pk.qist.customer.ui.localization.copy
import pk.qist.customer.ui.theme.Blue
import pk.qist.customer.ui.theme.InputBorder
import pk.qist.customer.ui.theme.QistShapes
import pk.qist.customer.ui.theme.QistSpacing

/** Keep the new device-verification logic, but render it in the existing AuthScreen. */
@Composable
internal fun PhoneVerificationProgress(name: String?, stage: Int, onBack: () -> Unit, onCode: () -> Unit) {
    AuthScreen(
        title = if (name.isNullOrBlank()) copy("Welcome back", "واپس خوش آمدید")
            else copy("Welcome back, $name", "واپس خوش آمدید، $name"),
        subtitle = copy("Confirming this phone with Qist Locker.",
            "Qist Locker سے اس فون کی تصدیق ہو رہی ہے۔"),
        action = copy("Use a code instead", "اس کی بجائے کوڈ استعمال کریں"),
        onBack = onBack,
        onAction = onCode,
    ) {
        val steps = listOf(
            copy("Qist Locker found on this phone", "اس فون پر Qist Locker موجود ہے"),
            copy("Phone matches your plan", "فون آپ کے منصوبے سے ملتا ہے"),
            copy("Signing you in", "آپ کو لاگ ان کر رہے ہیں"),
        )
        steps.forEachIndexed { index, label ->
            Surface(
                shape = QistShapes.Card, color = Color.White,
                border = BorderStroke(1.dp, InputBorder),
                modifier = Modifier.fillMaxWidth().padding(bottom = QistSpacing.Item),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    when {
                        stage > index -> Icon(painterResource(R.drawable.detail_check), null,
                            tint = Blue, modifier = Modifier.size(28.dp))
                        stage == index -> CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                        else -> Icon(painterResource(R.drawable.detail_clock), null,
                            tint = InputBorder, modifier = Modifier.size(28.dp))
                    }
                    Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** Reuses the existing authentication shell, card shape, spacing, button and typography. */
@Composable
internal fun NumberMatchSigninScreen(state: CustomerState, model: CustomerViewModel) {
    val number = state.matchNumber
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(number, lifecycle) {
        if (number == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                model.pollNumberMatch()
                delay(5_000)
            }
        }
    }
    AuthScreen(
        title = copy("Approve your sign-in", "اپنے لاگ ان کی تصدیق کریں"),
        subtitle = copy("On any of your registered Qist phones, approve this request and choose the number below.",
            "اپنے کسی بھی رجسٹرڈ قسط والے فون پر درخواست منظور کریں اور نیچے دیا گیا نمبر منتخب کریں۔"),
        action = if (number == null) copy("Back", "واپس") else copy("Cancel request", "درخواست منسوخ کریں"),
        onBack = model::back,
        onAction = model::back,
        busy = state.busy,
        bottomContent = {
            if (state.passwordAvailable) {
                Spacer(Modifier.height(12.dp))
                AuthSecondaryAction(copy("Use password instead", "اس کی بجائے پاس ورڈ استعمال کریں"),
                    R.drawable.phone_outline, { model.usePassword(state.phone) }, enabled = !state.busy)
            }
        },
    ) {
        if (number != null) {
            Surface(
                shape = QistShapes.Card, color = Color.White,
                border = BorderStroke(1.dp, InputBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(number, style = MaterialTheme.typography.displayLarge)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                        Text(copy("Waiting for approval", "تصدیق کا انتظار ہے"), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(copy("The request expires after three minutes.", "درخواست تین منٹ بعد ختم ہو جائے گی۔"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        AuthError(state.message)
    }
}
