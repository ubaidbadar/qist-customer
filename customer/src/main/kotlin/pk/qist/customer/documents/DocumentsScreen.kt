package pk.qist.customer.documents

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import pk.qist.customer.ui.theme.Canvas
import pk.qist.customer.ui.theme.Blue
import pk.qist.customer.ui.theme.BlueBackground
import pk.qist.customer.ui.localization.copy
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.io.IOException
import kotlinx.coroutines.flow.map
import pk.qist.customer.BuildConfig
import pk.qist.customer.R
import pk.qist.customer.data.CustomerSessionStore
import pk.qist.customer.data.KeystoreTextStore
import pk.qist.customer.ui.components.*
import pk.qist.customer.ui.theme.QistSpacing

@Composable
internal fun DocumentsScreen(contractId: String, retailer: String, onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val model = viewModel(key = "documents:$contractId") {
        DocumentsViewModel(DocumentApi(CustomerSessionStore(KeystoreTextStore(context)), BuildConfig.CUSTOMER_API_URL), PrivateUploads(context), contractId)
    }
    val state by model.state.collectAsStateWithLifecycle()
    val workFlow = remember(contractId, context) { WorkManager.getInstance(context).getWorkInfosByTagFlow(planUploadTag(contractId)).map { rows -> rows.sortedBy { it.id.toString() } } }
    val snapshot by workFlow.collectAsStateWithLifecycle(initialValue = null)
    val work = snapshot.orEmpty()
    var observedCompleted by remember { mutableStateOf<Set<java.util.UUID>?>(null) }
    LaunchedEffect(snapshot) {
        if (snapshot != null) {
            val completed = work.filter { it.state == WorkInfo.State.SUCCEEDED }.map { it.id }.toSet()
            if (observedCompleted?.let { (completed - it).isNotEmpty() } == true) model.refresh()
            observedCompleted = completed
        }
    }
    var removing by remember { mutableStateOf<CustomerDocument?>(null) }
    var export by remember { mutableStateOf<CustomerDocument?>(null) }
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val item = export
        if (uri != null && item != null) model.export(item) { body ->
            context.contentResolver.openOutputStream(uri, "w")?.use { output -> body.byteStream().use { input ->
                val buffer = ByteArray(32 * 1024); var total = 0L
                while (true) { val count = input.read(buffer); if (count < 0) break; total += count
                    if (total > 10 * 1024 * 1024) throw IOException("Document is too large.")
                    output.write(buffer, 0, count)
                }
            } } ?: throw IOException("Could not save the selected file.")
        }
        export = null
    }
    Column(Modifier.fillMaxSize().background(Canvas).systemBarsPadding().padding(QistSpacing.Screen)) {
        CustomerPageHeader(copy("Documents", "دستاویزات"), onBack)
        Spacer(Modifier.height(QistSpacing.Section))
        CustomerRefreshBox(
            refreshing = state.refreshing,
            onRefresh = { model.refresh(userInitiated = true) },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(QistSpacing.Section)) {
                item(key = "retailer") {
                    Panel {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(QistSpacing.Item)) {
                            Badge(R.drawable.detail_shield, Blue, BlueBackground)
                            Column(Modifier.weight(1f)) {
                                Text(copy("Document privacy", "دستاویزات کی رازداری"), style = MaterialTheme.typography.titleMedium)
                                Caption(copy("Shared only with $retailer for this plan. Acceptance records staff review and does not independently verify identity.",
                                    "صرف اس منصوبے کے لیے $retailer کے ساتھ شیئر کیا جاتا ہے۔ منظوری عملے کے جائزے کا ریکارڈ ہے، شناخت کی آزاد تصدیق نہیں۔"))
                            }
                        }
                    }
                }
                if (state.loading && state.data == null) item(key = "loading") {
                    val loadingLabel = copy("Loading documents", "دستاویزات لوڈ ہو رہی ہیں")
                    Panel(Modifier.clearAndSetSemantics { contentDescription = loadingLabel }) {
                        repeat(2) { index ->
                            if (index > 0) Spacer(Modifier.height(QistSpacing.Section))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(QistSpacing.Item)) {
                                SkeletonBlock(Modifier.size(36.dp))
                                Column(Modifier.weight(1f)) {
                                    SkeletonTypographyLine(140.dp, 14.dp, MaterialTheme.typography.titleMedium)
                                    SkeletonTypographyLine(100.dp, 12.dp, MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
                val data = state.data
                if (data != null) state.message?.let { message -> item(key = "message") { AccountMessage(message) } }
                if (!state.loading && data == null) item(key = "unavailable") {
                    Panel {
                        AccountEmptyState(
                            R.drawable.detail_document,
                            if (state.unavailable) copy("Documents unavailable", "دستاویزات دستیاب نہیں") else copy("Could not load documents", "دستاویزات لوڈ نہیں ہو سکیں"),
                            state.message ?: copy("Your plan and payment features remain available.", "آپ کے منصوبے اور ادائیگی کی سہولیات دستیاب ہیں۔"),
                            Modifier.fillMaxWidth(),
                        ) {
                            Spacer(Modifier.height(QistSpacing.Section))
                            SecondaryAction(copy("Try again", "دوبارہ کوشش کریں"), { model.refresh() }, enabled = !state.busy)
                        }
                    }
                }
                if (data != null) {
                    if (data.canUpload) item(key = "upload") { Panel { DocumentSubmission(data, state.busy, model::enqueue) } }
                    if (data.items.isEmpty()) item(key = "empty") {
                        Panel {
                            AccountEmptyState(
                                R.drawable.detail_document,
                                copy("No documents yet", "ابھی کوئی دستاویز نہیں"),
                                if (data.canUpload) copy("Documents you submit for this plan will appear here.", "اس منصوبے کے لیے جمع کرائی گئی دستاویزات یہاں دکھائی دیں گی۔")
                                else copy("Your retailer has not enabled customer document uploads.", "آپ کے دکاندار نے دستاویزات اپ لوڈ کرنے کی سہولت فعال نہیں کی۔"),
                                Modifier.fillMaxWidth(),
                            )
                        }
                    } else if (!data.canUpload) item(key = "disabled") {
                        Panel { Caption(copy("Your retailer has not enabled customer document uploads.", "آپ کے دکاندار نے دستاویزات اپ لوڈ کرنے کی سہولت فعال نہیں کی۔")) }
                    }
                    items(data.items, key = { it.id }, contentType = { "document" }) { item ->
                        Panel {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(QistSpacing.Item)) {
                                Badge(R.drawable.detail_document, Blue, BlueBackground)
                                Column(Modifier.weight(1f)) {
                                    Text(item.label, style = MaterialTheme.typography.titleMedium)
                                    Caption(item.status)
                                }
                            }
                            if (item.feedback.isNotBlank()) Text(item.feedback)
                            if (item.canView) TextButton(onClick = { export = item; saveFile.launch(if (item.contentType == "application/pdf") "document.pdf" else "document.jpg") }, enabled = !state.busy) { Text("Save a copy") }
                            if (data.canUpload && item.review != "superseded" && !item.category.startsWith("guarantor")) DocumentSubmission(data, state.busy, model::enqueue, item)
                            if (item.canDelete) TextButton(onClick = { removing = item }, enabled = !state.busy) { Text("Remove submission") }
                        }
                    }
                    if (data.next != null) item(key = "more") { SecondaryAction(copy("Load more", "مزید لوڈ کریں"), model::more, enabled = !state.busy) }
                }
                items(work.filter { it.state != WorkInfo.State.SUCCEEDED }.takeLast(10), key = { "work:${it.id}" }, contentType = { "queued" }) { job ->
                    Panel {
                        Text(when (job.state) { WorkInfo.State.RUNNING -> "Uploading securely…"; WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> "Queued · waiting for connection or retry"; WorkInfo.State.CANCELLED -> "Upload cancelled"; else -> "Upload could not finish" })
                        job.outputData.getString("error")?.let { Caption(it) }
                        if (!job.state.isFinished) TextButton(onClick = { model.cancel(job.id) }, enabled = !state.busy) { Text("Cancel upload") }
                    }
                }
            }
        }
    }
    removing?.let { item -> CustomerDialog(title = "Remove submission?", message = "This removes access to your pending submission. Files already accepted by staff are managed by your retailer.",
        confirmLabel = "Remove", dismissLabel = "Keep", icon = R.drawable.state_error, destructive = true,
        onConfirm = { model.remove(item); removing = null }, onDismiss = { removing = null }) }
}

private data class DocumentFormValues(val category: String, val requestId: String? = null, val selected: Uri? = null, val consent: Boolean = false)

@Composable
private fun DocumentSubmission(data: CustomerDocuments, busy: Boolean, enqueue: (Uri, String, String?, String?, () -> Unit) -> Unit, replacement: CustomerDocument? = null) {
    val overlay = rememberCustomerOverlay()
    val form = rememberCustomerForm(DocumentFormValues(replacement?.category ?: "phone_box"), identity = replacement?.id) {
        it.selected != null && it.consent
    }
    val values = form.value
    val (category, requestId, selected, consent) = values
    fun clearSelection() { form.update(form.value.copy(selected = null, consent = false)); overlay.close() }
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { form.update(form.value.copy(selected = it)) }
    val file = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { form.update(form.value.copy(selected = it)) }
    if (!overlay.visible) {
        val label = if (replacement == null) copy("Add a document", "دستاویز شامل کریں") else copy("Replace this document", "دستاویز تبدیل کریں")
        if (replacement == null) Pill(label, overlay::open, icon = R.drawable.detail_document, enabled = !busy)
        else SecondaryAction(label, overlay::open, enabled = !busy)
        return
    }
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
