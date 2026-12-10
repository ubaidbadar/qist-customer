package pk.qist.customer.ui.state

import androidx.compose.runtime.mutableStateOf
import org.junit.Assert.*
import org.junit.Test
import pk.qist.customer.ui.components.CustomerForm

class CustomerFormTest {
    @Test fun invalidOrBusyDoesNotSubmitAndValidValueIsPassed() {
        val form = CustomerForm(mutableStateOf("")) { it.length >= 3 }
        val submitted = mutableListOf<String>()
        form.submit(false) { submitted.add(it) }
        form.update("abc")
        form.submit(true) { submitted.add(it) }
        form.submit(false) { submitted.add(it) }
        assertEquals(listOf("abc"), submitted)
        assertEquals("abc", form.value)
    }
}
