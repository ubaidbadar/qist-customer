package pk.qist.customer.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import pk.qist.customer.ui.components.CustomerBottomSheet
import pk.qist.customer.ui.components.rememberCustomerForm
import pk.qist.customer.ui.components.rememberRestorableTextForm
import pk.qist.customer.ui.components.rememberCustomerOverlay
import pk.qist.customer.ui.components.CustomerOverlay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.*
import androidx.compose.runtime.*
import pk.qist.customer.R
import pk.qist.customer.platform.PhoneNumberHint
import pk.qist.customer.platform.AndroidLockerAuthenticator
import pk.qist.customer.ui.CustomerRoute
import pk.qist.customer.ui.CustomerState
import pk.qist.customer.ui.CustomerViewModel
import pk.qist.customer.ui.customerPhonePattern
import pk.qist.customer.ui.customerVerificationCodePattern
import pk.qist.customer.ui.localization.copy

/** Text entry invalidates only this screen; secrets are never saved with instance state. */
@Composable
internal fun PhoneSigninScreen(state: CustomerState, model: CustomerViewModel) {
    val form = rememberRestorableTextForm(state.phone) { it.matches(customerPhonePattern) }
    val phone = form.value
    val methods = rememberCustomerOverlay()
    var lockerReviewError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current.applicationContext
    val unavailableReviewMessage = copy(
        "Qist Lock review is unavailable. Use the sign-in notification or update Qist Lock.",
        "Qist Lock کی تصدیق دستیاب نہیں۔ اطلاع استعمال کریں یا Qist Lock اپ ڈیٹ کریں۔",
    )
    LaunchedEffect(model) { model.checkLockerAvailability() }
    val footer = if (state.lockerAvailable == true) {
        copy("Qist Lock found on this phone. Not registered? Ask your retailer to add you.",
            "Qist Lock اس فون پر موجود ہے۔ رجسٹرڈ نہیں؟ اپنے دکاندار سے رابطہ کریں۔")
    } else {
        copy("Not registered? Ask your retailer to add you.", "رجسٹرڈ نہیں؟ اپنے دکاندار سے رابطہ کریں۔")
    }
    AuthScreen(
        copy("Enter your phone number", "اپنا فون نمبر درج کریں"),
        copy("Use the number your retailer registered.", "اپنے دکاندار کا رجسٹرڈ نمبر استعمال کریں۔"),
        copy("Continue", "جاری رکھیں"),
        model::back,
        { form.submit(state.busy || state.phoneNotRegistered, model::start) },
        footer = footer,
        bottomContent = {
            Spacer(Modifier.height(12.dp))
            AuthDivider()
            Spacer(Modifier.height(12.dp))
            AuthSecondaryAction(
                label = copy("Other sign-in methods", "لاگ ان کے دوسرے طریقے"),
                icon = R.drawable.detail_bell,
                onClick = methods::open,
                enabled = !state.busy && form.isValid,
            )
            if (state.lockerAvailable == true) {
                Spacer(Modifier.height(12.dp))
                AuthSecondaryAction(
                    label = copy("Sign in with Qist Lock app", "Qist Lock ایپ سے لاگ ان کریں"),
                    icon = R.drawable.phone_outline,
                    onClick = { model.askLockerSignin(phone) },
                    enabled = !state.busy,
                )
                TextButton(
                    onClick = {
                        lockerReviewError = if (AndroidLockerAuthenticator(context).openReview()) null else unavailableReviewMessage
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.busy,
                ) {
                    Text(copy("Review sign-in requests on this phone", "اس فون پر سائن ان درخواستیں دیکھیں"))
                }
                AuthError(lockerReviewError)
            }
        },
        busy = state.busy,
        enabled = form.isValid && !state.phoneNotRegistered,
    ) {
        PhoneField(phone, state.phoneNotRegistered) {
            if (!state.busy) { form.update(normalizePhone(it)); model.editPhone() }
        }
        PhoneNumberHint(phone.isEmpty(), !state.busy, showAction = false) {
            form.update(it)
            model.editPhone()
        }
        AuthError(state.message)
    }
    CustomerOverlay(methods) { close -> SigninMethodsSheet(state, phone, model, true, close) }
}

@Composable
internal fun PasswordSigninScreen(state: CustomerState, model: CustomerViewModel, accepted: Boolean) {
    val creating = state.route == CustomerRoute.SetPassword
    val form = rememberCustomerForm("", identity = creating) { it.length in 8..128 }
    val password = form.value
    val methods = rememberCustomerOverlay()
    LaunchedEffect(model) { model.checkLockerAvailability() }
    AuthScreen(
        if (creating) copy("Create your password", "اپنا پاس ورڈ بنائیں") else copy("Enter your password", "اپنا پاس ورڈ درج کریں"),
        if (creating) copy("Your number is verified. Choose a password with 8–128 characters.", "نمبر کی تصدیق ہو گئی۔ ۸ تا ۱۲۸ حروف کا پاس ورڈ بنائیں۔")
        else copy("Signing in as +92 ${state.phone}.", "+92 ${state.phone} کے طور پر لاگ ان ہو رہے ہیں۔"),
        if (creating) copy("Save and continue", "محفوظ کریں اور جاری رکھیں") else copy("Sign in", "لاگ ان کریں"),
        model::back,
        { form.submit(state.busy) { if (creating) model.savePassword(it, accepted) else model.login(it, accepted) } },
        bottomContent = {
            if (!creating) {
                Spacer(Modifier.height(12.dp))
                AuthDivider()
                Spacer(Modifier.height(12.dp))
                AuthSecondaryAction(
                    label = copy("Other sign-in methods", "لاگ ان کے دوسرے طریقے"),
                    icon = R.drawable.detail_bell,
                    onClick = methods::open,
                    enabled = !state.busy,
                )
            }
        },
        busy = state.busy,
        enabled = form.isValid,
    ) {
        PasswordField(password, creating, enabled = !state.busy) {
            if (!state.busy) form.update(it.take(128))
        }
        if (!creating) {
            Spacer(Modifier.height(24.dp))
            TextButton(
                onClick = methods::open,
                modifier = Modifier.align(Alignment.End),
                enabled = !state.busy,
            ) {
                Text(copy("Sign in another way", "دوسرے طریقے سے لاگ ان کریں"))
            }
        } else {
            TextButton(onClick = {
                if (state.whatsappVerification && state.whatsappAvailable) model.requestWhatsApp(state.phone)
                else model.requestApproval(state.phone)
            }, enabled = !state.busy) {
                Text(copy("Verify again", "دوبارہ تصدیق کریں"))
            }
        }
        AuthError(state.message)
    }
    CustomerOverlay(methods) { close -> SigninMethodsSheet(state, state.phone, model, false, close) }
}

@Composable
private fun SigninMethodsSheet(state: CustomerState, phone: String, model: CustomerViewModel, includePassword: Boolean, onDismiss: () -> Unit) {
    CustomerBottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(copy("Choose how to sign in", "لاگ ان کا طریقہ منتخب کریں"), style = MaterialTheme.typography.headlineSmall)
            if (state.lockerAvailable == true && !includePassword) {
                AuthSecondaryAction(copy("Sign in with Qist Lock app", "Qist Lock ایپ سے لاگ ان کریں"),
                    R.drawable.phone_outline, onClick = { onDismiss(); model.askLockerSignin(phone) })
            }
            if (state.whatsappAvailable) {
                AuthSecondaryAction(copy("Continue with WhatsApp", "واٹس ایپ سے جاری رکھیں"),
                    R.drawable.detail_bell, onClick = { onDismiss(); model.requestWhatsApp(phone) })
            }
            AuthSecondaryAction(copy("Approve on another Qist phone", "دوسرے قسط والے فون پر تصدیق کریں"),
                R.drawable.phone_outline, onClick = { onDismiss(); model.requestNumberMatch(phone) })
            if (includePassword) {
                AuthSecondaryAction(copy("Use password", "پاس ورڈ استعمال کریں"),
                    R.drawable.phone_outline, onClick = { onDismiss(); model.start(phone) })
            }
            AuthSecondaryAction(copy("Get code in Qist Lock app", "Qist Lock ایپ میں کوڈ حاصل کریں"),
                R.drawable.detail_bell, onClick = { onDismiss(); model.requestApproval(phone) })
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
internal fun CodeSigninScreen(state: CustomerState, model: CustomerViewModel) {
    val form = rememberCustomerForm("") { it.matches(customerVerificationCodePattern) }
    val code = form.value
    var clipboardError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    LaunchedEffect(state.verifyBlockedUntil) {
        if (state.verifyBlockedUntil > android.os.SystemClock.elapsedRealtime()) form.update("")
    }
    VerificationScreen(
        state.phone, code, state.busy, clipboardError ?: state.message, state.codeRejected,
        state.deadline, state.verifyBlockedUntil, model::back, { form.submit(state.busy, model::verify) },
        { form.update(it); clipboardError = null; model.editCode() },
        { form.update(""); model.requestCode() },
        whatsapp = state.whatsappVerification,
        extra = {
            if (!state.whatsappVerification) AuthSecondaryAction(
                label = copy("Paste code from Qist Lock", "Qist Lock سے کوڈ پیسٹ کریں"),
                icon = R.drawable.detail_bell,
                onClick = {
                    val manager = context.getSystemService(android.content.ClipboardManager::class.java)
                    val pasted = try { manager.primaryClip?.getItemAt(0)?.text?.toString()?.trim() } catch (_: SecurityException) { null }
                    if (pasted?.matches(customerVerificationCodePattern) == true) {
                        form.update(pasted)
                        clipboardError = null
                        model.editCode()
                    } else {
                        clipboardError = "Copy the six-digit code from Qist Lock first."
                    }
                },
                enabled = !state.busy,
            )
        },
    )
}
