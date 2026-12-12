package pk.qist.customer.data

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.*

internal data class PaymentSample(
    val id: String, val number: Int, val date: String, val amount: String, val method: String,
    val receiptNumber: Long, val receivedBy: String, val kind: String, val reference: String,
    val allocations: List<Int>,
) {
    val label: String get() = if (kind == "down_payment") "Down payment" else
        if (allocations.isEmpty()) "Payment" else "Installment ${allocations.joinToString(", ")}"
}
internal data class Installment(val number: Int, val date: String, val amount: Long, val paidAmount: Long, val lateFee: Long, val status: String, val dueInDays: Int = 0)
internal data class PlanChoice(
    val id: String, val model: String, val retailer: String, val status: String,
    val dueDate: String, val amount: String, val days: Int, val total: Int, val paidOffDate: String,
) { val completed: Boolean get() = status == "completed" }
internal data class PaymentMethodSample(val kind: String, val accountTitle: String, val accountNumber: String, val bank: String) {
    val cash: Boolean get() = kind == "cash"
    val title: String get() = when (kind) { "cash" -> "Cash at shop"; "easypaisa" -> "Easypaisa"; "jazzcash" -> "JazzCash"; "bank" -> "Bank transfer"; else -> kind }
}
internal data class DashboardSample(
    val name: String, val phone: String, val model: String, val amount: String, val dueDate: String,
    val days: Int, val paid: Int, val total: Int, val retailer: String, val advance: Long,
    val installment: Long, val schedule: List<Installment>, val payments: List<PaymentSample>,
    val totalPrice: Long, val paidTotal: Long, val remaining: Long, val frequency: String,
    val status: String, val lockState: String?, val retailerPhone: String, val retailerAddress: String,
    val paymentMethods: List<PaymentMethodSample>, val contractId: String?, val contracts: List<PlanChoice>,
    val nextCursor: String?,
    val fromCache: Boolean = false,
    val savedAt: Long? = null,
    val notifications: List<CustomerNotice> = emptyList(),
) {
    val id: String? get() = contractId
    val completed: Boolean get() = status == "completed"
}
internal data class CustomerNotice(val id: String, val contractId: String, val kind: String, val title: String, val body: String, val date: String, val read: Boolean)

internal data class PaymentPage(val items: List<PaymentSample>, val nextCursor: String?)
internal fun formatAmount(paisa: Long): String = DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US))
    .format(BigDecimal.valueOf(paisa, 2))
internal fun displayDate(value: String): String {
    if (value.isBlank()) return "—"
    return dayFormat().format(calendarFormat().parseDay(value))
}

private fun dayFormat(zone: String = "UTC") = SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
    timeZone = TimeZone.getTimeZone(zone)
}

private fun calendarFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
    isLenient = false
    timeZone = TimeZone.getTimeZone("UTC")
}

private fun DateFormat.parseDay(value: String): Date =
    parse(value.take(10)) ?: throw CustomerResponseException("Invalid date in server response.")

private const val MILLIS_PER_DAY = 86_400_000L

internal fun JsonObject.requiredText(key: String): String {
    val value = get(key) as? JsonPrimitive
    return value?.takeIf { it.isString }?.contentOrNull?.takeIf { it.isNotBlank() }
        ?: throw CustomerResponseException("Invalid $key in server response.")
}
private fun JsonObject.text(key: String) = get(key)?.jsonPrimitive?.contentOrNull.orEmpty()
private fun JsonObject.amount(key: String) = (get(key) as? JsonPrimitive)?.longOrNull ?: throw CustomerResponseException("Invalid $key in server response.")
private fun JsonObject.rows(key: String) = (get(key) as? JsonArray)?.map { it.jsonObject } ?: throw CustomerResponseException("Missing $key in server response.")
internal fun parsePayments(data: JsonObject): PaymentPage = parsePayments(data, calendarFormat(), dayFormat())

private fun parsePayments(data: JsonObject, calendar: DateFormat, display: DateFormat): PaymentPage {
    val items = data.rows("items").map { row ->
        val allocations = row.rows("allocations").map { it.getValue("number").jsonPrimitive.int }
        val receivedOn = row.requiredText("receivedOn")
        PaymentSample(row.requiredText("id"), allocations.firstOrNull() ?: 0, display.format(calendar.parseDay(receivedOn)),
            formatAmount(row.amount("amount")), row.requiredText("method"), row.amount("receiptNumber"),
            row.text("receivedByName"), row.requiredText("kind"), row.text("reference"), allocations)
    }
    return PaymentPage(items, data["nextCursor"]?.jsonPrimitive?.contentOrNull)
}

internal fun parseOverview(data: JsonObject): DashboardSample {
    val calendar = calendarFormat()
    val display = dayFormat()
    val today = calendar.parseDay(data.requiredText("today")).time
    val profile = data.getValue("profile").jsonObject
    val contract = data["contract"] as? JsonObject
    val cancelled = contract?.text("status") == "cancelled"
    val schedule = contract?.rows("installments")?.map { row ->
        val dueDate = row.requiredText("dueDate")
        Installment(row.getValue("number").jsonPrimitive.int, dueDate, row.amount("amount"), row.amount("paidAmount"), row.amount("lateFee"), row.requiredText("status"),
            ((calendar.parseDay(dueDate).time - today) / MILLIS_PER_DAY).toInt())
    }.orEmpty()
    val next = if (cancelled) null else schedule.firstOrNull { it.status != "paid" && it.status != "waived" && it.amount + it.lateFee > it.paidAmount }
    val page = parsePayments(data.getValue("payments").jsonObject, calendar, display)
    val agreedAdvance = contract?.amount("downPayment") ?: 0L
    // Cancellation refunds/voids the advance; the original sale price remains historical.
    val advance = if (cancelled) 0L else agreedAdvance
    val payable = contract?.amount("totalPayable") ?: 0L
    val paid = contract?.amount("paidTotal") ?: 0L
    return DashboardSample(
        name = profile.requiredText("name"), phone = profile.requiredText("phone"),
        model = contract?.text("deviceLabel").orEmpty(),
        amount = formatAmount(next?.let { (it.amount + it.lateFee - it.paidAmount).coerceAtLeast(0) } ?: 0L),
        dueDate = next?.let { display.format(calendar.parseDay(it.date)) } ?: "—",
        days = next?.dueInDays ?: 0,
        paid = schedule.count { it.status == "paid" }, total = schedule.size,
        retailer = contract?.text("retailer") ?: profile.text("retailer"), advance = advance, installment = next?.amount ?: schedule.firstOrNull()?.amount ?: 0L,
        schedule = schedule, payments = page.items, totalPrice = agreedAdvance + payable,
        paidTotal = if (cancelled) 0L else advance + paid,
        remaining = if (cancelled) 0L else (payable + (contract?.amount("lateFees") ?: 0L) - paid).coerceAtLeast(0L),
        frequency = contract?.text("frequency").orEmpty(), status = contract?.text("status").orEmpty(),
        lockState = contract?.get("deviceLockState")?.jsonPrimitive?.contentOrNull,
        retailerPhone = contract?.text("retailerPhone") ?: profile.text("retailerPhone"), retailerAddress = contract?.text("retailerAddress").orEmpty(),
        paymentMethods = contract?.get("paymentMethods")?.jsonArray?.map { value ->
            val row = value.jsonObject
            PaymentMethodSample(row.text("kind"), row.text("accountTitle"), row.text("accountNumber"), row.text("bankName"))
        }.orEmpty(),
        contractId = contract?.text("id"),
        contracts = data.rows("contracts").map { row ->
            val nextDue = row.text("nextDueDate").takeIf { it.isNotBlank() }?.let { calendar.parseDay(it) }
            val completed = row.text("completedOn").takeIf { it.isNotBlank() }?.let { calendar.parseDay(it) }
            PlanChoice(row.requiredText("id"), row.text("deviceLabel"), row.text("retailer"), row.text("status"),
                nextDue?.let { display.format(it) } ?: "—",
                formatAmount((row["nextAmount"] as? JsonPrimitive)?.longOrNull ?: 0L),
                nextDue?.let { ((it.time - today) / MILLIS_PER_DAY).toInt() } ?: 0,
                (row["count"] as? JsonPrimitive)?.intOrNull ?: 0, completed?.let { display.format(it) } ?: "—")
        },
        nextCursor = page.nextCursor,
        notifications = parseNotifications(data["notifications"] as? JsonArray),
    )
}

private fun parseNotifications(items: JsonArray?): List<CustomerNotice> {
    if (items.isNullOrEmpty()) return emptyList()
    val timestamps = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        isLenient = false
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val display = dayFormat("Asia/Karachi")
    return items.map { item ->
        val row = item.jsonObject
        val timestamp = timestamps.parse(row.requiredText("createdAt"))
            ?: throw CustomerResponseException("Invalid notification date")
        CustomerNotice(row.requiredText("id"), row.requiredText("contractId"), row.text("kind"), row.text("title"), row.text("body"),
            display.format(timestamp), row["read"]?.jsonPrimitive?.booleanOrNull ?: false)
    }
}
