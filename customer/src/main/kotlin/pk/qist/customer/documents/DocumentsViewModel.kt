package pk.qist.customer.documents

import android.net.Uri
import java.io.IOException
import java.util.UUID
import pk.qist.customer.ui.state.RequestSlot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

internal data class DocumentsState(val data: CustomerDocuments? = null, val loading: Boolean = true,
    val busy: Boolean = false, val message: String? = null, val unavailable: Boolean = false,
    val refreshing: Boolean = false)
internal class DocumentsViewModel(private val api: DocumentApi, private val uploads: PrivateUploads, private val contractId: String) : ViewModel() {
    private val mutable = MutableStateFlow(DocumentsState())
    val state = mutable.asStateFlow()
    private val query = RequestSlot(viewModelScope)
    private val mutation = RequestSlot(viewModelScope)
    init { refresh() }
    fun refresh(userInitiated: Boolean = false) {
        if (mutation.running || query.running) return
        query.start(
            onStart = { mutable.value = mutable.value.copy(loading = mutable.value.data == null, refreshing = userInitiated, message = null) },
            onFailure = { error ->
                if (error !is IOException) throw error
                mutable.value = mutable.value.copy(
                    message = if (error is pk.qist.customer.data.CustomerApiException) error.message else "Could not load documents. Check your connection and try again.",
                    unavailable = error is pk.qist.customer.data.CustomerApiException && error.status == 404,
                )
            },
            onFinish = { mutable.value = mutable.value.copy(loading = false, refreshing = false) },
        ) {
            mutable.value = mutable.value.copy(data = api.list(contractId), unavailable = false)
        }
    }
    fun more() = action {
        val current = mutable.value.data ?: return@action
        val cursor = current.next ?: return@action
        val next = api.list(contractId, cursor)
        mutable.value = mutable.value.copy(data = current.copy(items = (current.items + next.items).distinctBy { it.id }, next = next.next))
    }
    fun enqueue(uri: Uri, category: String, requestId: String?, replacesId: String?, onQueued: () -> Unit) = action {
        val current = mutable.value.data ?: return@action
        uploads.enqueue(uri, contractId, category, current.maxBytes, requestId, replacesId)
        mutable.value = mutable.value.copy(message = "File queued securely. Uploading may wait for an internet connection.")
        onQueued()
    }
    fun remove(item: CustomerDocument) = action {
        api.remove(item)
        mutable.value = mutable.value.copy(data = mutable.value.data?.let { it.copy(items = it.items.filterNot { old -> old.id == item.id }) })
    }
    fun cancel(id: UUID) = action { uploads.cancel(id) }
    fun export(item: CustomerDocument, write: (okhttp3.ResponseBody) -> Unit) = action { api.export(item, write) }
    private fun action(block: suspend () -> Unit) {
        if (query.running || mutation.running) return
        mutation.start(
            onStart = { mutable.value = mutable.value.copy(busy = true, message = null) },
            onFailure = { error ->
                val message = when (error) {
                    is pk.qist.customer.data.CustomerApiException, is DocumentInputException -> error.message
                    is IOException -> "Could not complete the document request. Check your connection or choose the file again."
                    is java.security.GeneralSecurityException -> "Secure file storage is unavailable. Please try again."
                    is SecurityException -> "File access was denied. Choose the file again."
                    else -> throw error
                }
                mutable.value = mutable.value.copy(message = message)
            },
            onFinish = { mutable.value = mutable.value.copy(busy = false) },
            block = block,
        )
    }
}
