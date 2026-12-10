package pk.qist.customer.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pk.qist.customer.ui.CustomerRoute
import pk.qist.customer.ui.CustomerState
import pk.qist.customer.ui.CustomerViewModel
import pk.qist.customer.ui.customerPhonePattern
import pk.qist.customer.ui.localization.copy

@Composable
internal fun PhoneSigninScreen(state: CustomerState, model: CustomerViewModel) {
    var phone by rememberSaveable { mutableStateOf(state.phone) }
    AuthScreen(
        copy("Enter your phone number", "اپنا فون نمبر درج کریں"),
        copy("Use the number your retailer registered.", "اپنے دکاندار کا رجسٹرڈ نمبر استعمال کریں۔"),
        copy("Continue", "جاری رکھیں"),
        model::back,
        { model.start(phone) },
        footer = copy("Not registered? Ask your retailer to add you.", "رجسٹرڈ نہیں؟ اپنے دکاندار سے رابطہ کریں۔"),
        busy = state.busy,
        enabled = phone.matches(customerPhonePattern) && !state.phoneNotRegistered,
    ) {
        PhoneField(phone, state.phoneNotRegistered) {
            if (!state.busy) { phone = normalizePhone(it); model.editPhone() }
        }
        AuthError(state.message)
    }
}

@Composable
internal fun PasswordSigninScreen(state: CustomerState, model: CustomerViewModel, accepted: Boolean) {
    val creating = state.route == CustomerRoute.SetPassword
    val resetting = creating && state.passwordAvailable
    var password by remember(creating) { mutableStateOf("") }
    AuthScreen(
        when {
            resetting -> copy("Create a new password", "نیا پاس ورڈ بنائیں")
            creating -> copy("Create your password", "اپنا پاس ورڈ بنائیں")
            else -> copy("Enter your password", "اپنا پاس ورڈ درج کریں")
        },
        if (creating) copy("Your number is verified. Choose a password with 8–128 characters.", "نمبر کی تصدیق ہو گئی۔ ۸ تا ۱۲۸ حروف کا پاس ورڈ بنائیں۔")
        else copy("Signing in as +92 ${state.phone}.", "+92 ${state.phone} کے طور پر لاگ ان ہو رہے ہیں۔"),
        if (creating) copy("Save and continue", "محفوظ کریں اور جاری رکھیں") else copy("Sign in", "لاگ ان کریں"),
        model::back,
        { if (creating) model.savePassword(password, accepted) else model.login(password, accepted) },
        busy = state.busy,
        enabled = password.length in 8..128,
    ) {
        PasswordField(password, creating, enabled = !state.busy) {
            if (!state.busy) password = it.take(128)
        }
        Spacer(Modifier.height(12.dp))
        TextButton(
            onClick = { model.requestWhatsApp(state.phone) },
            modifier = Modifier.align(Alignment.End),
            enabled = !state.busy,
        ) {
            Text(if (creating) copy("Verify again via WhatsApp", "واٹس ایپ سے دوبارہ تصدیق کریں")
                else copy("Forgot password?", "پاس ورڈ بھول گئے؟"))
        }
        AuthError(state.message)
    }
}

@Composable
internal fun CodeSigninScreen(state: CustomerState, model: CustomerViewModel) {
    var code by remember { mutableStateOf("") }
    LaunchedEffect(state.verifyBlockedUntil) {
        if (state.verifyBlockedUntil > android.os.SystemClock.elapsedRealtime()) code = ""
    }
    VerificationScreen(
        state.phone, code, state.busy, state.message, state.codeRejected,
        state.deadline, state.verifyBlockedUntil, model::back, { model.verify(code) },
        { code = it; model.editCode() },
        { code = ""; model.requestCode() },
    )
}
