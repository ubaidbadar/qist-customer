package pk.qist.customer.documents

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import pk.qist.customer.R
import pk.qist.customer.ui.components.Caption
import pk.qist.customer.ui.components.Pill
import pk.qist.customer.ui.components.SecondaryAction
import pk.qist.customer.ui.components.rememberCustomerForm
import pk.qist.customer.ui.components.rememberCustomerOverlay
import pk.qist.customer.ui.localization.copy
import pk.qist.customer.ui.theme.QistSpacing

private data class DocumentFormValues(val category: String, val requestId: String? = null, val selected: Uri? = null, val consent: Boolean = false)

@Composable
internal fun DocumentSubmission(data: CustomerDocuments, busy: Boolean, enqueue: (Uri, String, String?, String?, () -> Unit) -> Unit, replacement: CustomerDocument? = null) {
    val overlay = rememberCustomerOverlay()
    val form = rememberCustomerForm(DocumentFormValues(replacement?.category ?: "phone_box"), identity = replacement?.id) {
        it.selected != null && it.consent
    }
    val values = form.value
    val (category, requestId, selected, consent) = values
    fun clearSelection() { form.update(form.value.copy(selected = null, consent = false)); overlay.close() }
    if (!overlay.visible) {
        val label = if (replacement == null) copy("Add a document", "دستاویز شامل کریں") else copy("Replace this document", "دستاویز تبدیل کریں")
        if (replacement == null) Pill(label, overlay::open, icon = R.drawable.detail_document, enabled = !busy)
        else SecondaryAction(label, overlay::open, enabled = !busy)
        return
    }
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { form.update(form.value.copy(selected = it)) }
    val file = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { form.update(form.value.copy(selected = it)) }
    Column(verticalArrangement = Arrangement.spacedBy(QistSpacing.Item)) {
        Text(if (replacement == null) "New document" else "Replace ${replacement.label}", style = MaterialTheme.typography.titleMedium)
        if (replacement == null) {
            var expanded by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { expanded = true }, enabled = !busy) { Text(documentLabels[category] ?: "Document") }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    documentLabels.filterKeys { !it.startsWith("guarantor") }.forEach { (key, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { form.update(form.value.copy(category = key, requestId = null)); expanded = false }) }
                    data.requests.forEach { request -> DropdownMenuItem(text = { Text("Requested: ${documentLabels[request.category] ?: "Document"}") }, onClick = { form.update(form.value.copy(category = request.category, requestId = request.id)); expanded = false }) }
                }
            }
        }
        data.requests.firstOrNull { it.id == requestId }?.let { Text(it.message) }
        SecondaryAction(copy("Choose photo", "تصویر منتخب کریں"), { photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !busy)
        SecondaryAction(copy("Choose PDF or image file", "پی ڈی ایف یا تصویر منتخب کریں"), { file.launch(arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")) }, enabled = !busy)
        if (selected != null) Caption("File selected · up to ${data.maxBytes / (1024 * 1024)} MB")
        Caption(data.notice)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = consent, onCheckedChange = { form.update(form.value.copy(consent = it)) }, enabled = !busy)
            Text(copy("I have permission to share this document with this retailer for this plan.", "مجھے یہ دستاویز اس منصوبے کے لیے دکاندار کے ساتھ شیئر کرنے کی اجازت ہے۔"), modifier = Modifier.weight(1f))
        }
        Pill(copy("Submit for staff review", "عملے کے جائزے کے لیے جمع کریں"), onClick = { form.submit(busy) { input -> input.selected?.let { uri -> enqueue(uri, input.category, input.requestId, replacement?.id, ::clearSelection) } } }, enabled = form.isValid, busy = busy)
        TextButton(onClick = ::clearSelection, enabled = !busy) { Text("Cancel") }
    }
}
