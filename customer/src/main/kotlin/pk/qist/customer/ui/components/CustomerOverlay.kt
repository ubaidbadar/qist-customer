package pk.qist.customer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Owns transient overlay visibility without moving it into the screen's business state. */
internal class CustomerOverlayState {
    var visible by mutableStateOf(false)
        private set
    fun open() { visible = true }
    fun close() { visible = false }
}

@Composable
internal fun rememberCustomerOverlay(): CustomerOverlayState = remember { CustomerOverlayState() }

@Composable
internal fun CustomerOverlay(state: CustomerOverlayState, content: @Composable (() -> Unit) -> Unit) {
    if (state.visible) content(state::close)
}
