package pk.qist.customer.data

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

internal fun overviewFixture(): JsonObject = Json.parseToJsonElement(
    requireNotNull(CustomerMappingTest::class.java.getResource("/overview.json")).readText(),
).jsonObject

class CustomerMappingTest {
    @Test fun `money preserves paisa and large amounts`() {
        assertEquals("40,000.5", formatAmount(4000050))
        assertEquals("0.01", formatAmount(1))
        assertEquals("30,000,000", formatAmount(3000000000L))
    }
    @Test fun `overview uses paid amounts rather than paid row position`() {
        val data = parseOverview(overviewFixture())
        assertEquals(1, data.paid)
        assertEquals("7,550", data.amount)
        assertEquals(-7, data.days)
        assertEquals(2250000L, data.paidTotal)
        assertEquals(2755050L, data.remaining)
        assertEquals(5000050L, data.totalPrice)
        assertEquals("weekly", data.frequency)
        assertNull(data.lockState)
        assertEquals(2000050L, data.schedule.last().amount)
        assertEquals("jazzcash", data.paymentMethods.single().kind)
        assertEquals(2, data.contracts.size)
    }
    @Test fun `receipts retain identity allocation method reference and staff`() {
        val data = parseOverview(overviewFixture())
        val payment = data.payments.first()
        assertEquals("payment-a", payment.id)
        assertEquals(42L, payment.receiptNumber)
        assertEquals(listOf(1, 2), payment.allocations)
        assertEquals("jazzcash", payment.method)
        assertEquals("Staff", payment.receivedBy)
        assertEquals("REF-1", payment.reference)
        assertEquals("Down payment", data.payments.last().label)
        assertEquals("payment-b", data.nextCursor)
    }
    @Test fun `overview preserves date labels and offsets across calendar boundaries`() {
        val fixture = overviewFixture()
        val contracts = buildJsonArray {
            add(buildJsonObject {
                put("id", "plan-a")
                put("nextDueDate", "2026-11-14T00:00:00.000Z")
            })
            add(buildJsonObject {
                put("id", "plan-b")
                put("completedOn", "2026-10-01")
            })
        }
        val data = parseOverview(JsonObject(fixture + ("contracts" to contracts)))

        assertEquals("31 Oct 2026", data.dueDate)
        assertEquals(listOf("06 Nov 2026", "01 Oct 2026"), data.payments.map { it.date })
        assertEquals("14 Nov 2026", data.contracts.first().dueDate)
        assertEquals(7, data.contracts.first().days)
        assertEquals("—", data.contracts.last().dueDate)
        assertEquals("01 Oct 2026", data.contracts.last().paidOffDate)
    }
    @Test fun `empty account has no fabricated plan or payments`() {
        val data = parseOverview(Json.parseToJsonElement("""{"profile":{"name":"Customer","phone":"03001234567"},"today":"2026-11-07","contract":null,"contracts":[],"payments":{"items":[],"nextCursor":null}}""").jsonObject)
        assertNull(data.contractId)
        assertTrue(data.schedule.isEmpty())
        assertTrue(data.payments.isEmpty())
        assertEquals(0, data.total)
        assertEquals(0L, data.remaining)
    }
    @Test fun `completed plan has no next installment`() {
        val fixture = overviewFixture()
        val contract = fixture.getValue("contract").jsonObject.toMutableMap()
        contract["installments"] = JsonArray(contract.getValue("installments").jsonArray.map { row ->
            JsonObject(row.jsonObject + ("status" to JsonPrimitive("paid")))
        })
        val data = parseOverview(JsonObject(fixture + ("contract" to JsonObject(contract))))
        assertEquals("0", data.amount)
        assertEquals("—", data.dueDate)
        assertEquals(3, data.paid)
    }
    @Test fun `cancelled plan has no payable balance or retained advance`() {
        val fixture = overviewFixture()
        val contract = fixture.getValue("contract").jsonObject.toMutableMap().apply {
            put("status", JsonPrimitive("cancelled"))
            put("paidTotal", JsonPrimitive(0))
            put("installments", JsonArray(getValue("installments").jsonArray.map { row ->
                JsonObject(row.jsonObject + mapOf("status" to JsonPrimitive("pending"), "paidAmount" to JsonPrimitive(0)))
            }))
        }
        val data = parseOverview(JsonObject(fixture + mapOf("contract" to JsonObject(contract),
            "payments" to buildJsonObject { put("items", JsonArray(emptyList())); put("nextCursor", JsonNull) })))
        assertEquals(0L, data.advance)
        assertEquals(0L, data.paidTotal)
        assertEquals(0L, data.remaining)
        assertEquals("0", data.amount)
        assertEquals("—", data.dueDate)
        assertEquals(5000050L, data.totalPrice)
    }
    @Test fun `overview carries the real inbox without a separate request`() {
        val fixture = overviewFixture()
        val updated = kotlinx.serialization.json.JsonObject(fixture + ("notifications" to kotlinx.serialization.json.Json.parseToJsonElement("""[{"id":"notice-a","contractId":"plan-a","kind":"payment","title":"Payment recorded","body":"Open Payments","createdAt":"2026-11-07T00:00:00.000Z","read":false}]""")))
        val data = parseOverview(updated)
        assertEquals(1, data.notifications.size); assertFalse(data.notifications.single().read)
        assertEquals("plan-a", data.notifications.single().contractId)
    }

    @Test fun `schedule dates are classified against the server calendar rather than the device clock`() {
        val fixture = overviewFixture()
        val data = parseOverview(fixture)
        val today = fixture.getValue("today").toString().trim('"')
        val date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
        data.schedule.forEach { row ->
            val expected = ((date.parse(row.date)!!.time - date.parse(today)!!.time) / 86400000L).toInt()
            assertEquals(expected, row.dueInDays)
        }
    }

    @Test fun `notification timestamps use the shop calendar across UTC midnight`() {
        val fixture = overviewFixture()
        val updated = kotlinx.serialization.json.JsonObject(fixture + ("notifications" to kotlinx.serialization.json.Json.parseToJsonElement("""[{"id":"notice-a","contractId":"plan-a","kind":"payment","title":"Payment recorded","body":"Open Payments","createdAt":"2026-11-07T20:00:00.000Z","read":false}]""")))
        assertEquals("08 Nov 2026", parseOverview(updated).notifications.single().date)
    }

}
