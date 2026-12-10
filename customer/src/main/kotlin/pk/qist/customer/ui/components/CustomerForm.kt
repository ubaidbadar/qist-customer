package pk.qist.customer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable

/** Form values are owned locally; the screen's existing operation owner guards actual network writes. */
internal class CustomerForm<T>(
    private val values: MutableState<T>,
    private val valid: (T) -> Boolean,
) {
    val value: T get() = values.value
    val isValid: Boolean get() = valid(value)
    fun update(value: T) { values.value = value }
    fun submit(busy: Boolean, action: (T) -> Unit) {
        val snapshot = value
        if (!busy && valid(snapshot)) action(snapshot)
    }
}

/** Deliberately not saveable: suitable for passwords, OTPs and transient document selections. */
@Composable
internal fun <T> rememberCustomerForm(initial: T, identity: Any? = Unit, valid: (T) -> Boolean): CustomerForm<T> {
    val validator = rememberUpdatedState(valid)
    return remember(identity) { CustomerForm(mutableStateOf(initial)) { validator.value(it) } }
}

/** Only for non-secret text such as the existing phone input. */
@Composable
internal fun rememberRestorableTextForm(initial: String, valid: (String) -> Boolean): CustomerForm<String> {
    val values = rememberSaveable { mutableStateOf(initial) }
    val validator = rememberUpdatedState(valid)
    return remember(values) { CustomerForm(values) { validator.value(it) } }
}
