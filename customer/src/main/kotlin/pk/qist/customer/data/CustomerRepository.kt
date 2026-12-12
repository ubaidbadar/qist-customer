package pk.qist.customer.data

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.IOException
import java.util.concurrent.TimeUnit

internal class CustomerApiException(val status: Int, message: String, val code: String? = null, val retryAfterSeconds: Long = 0) : IOException(message)
internal class CustomerResponseException(message: String) : IOException(message)
internal class CustomerNetworkException(cause: IOException) : IOException("Could not connect", cause)
internal enum class ServiceGate { Maintenance }
internal data class AppAvailability(val maintenance: Boolean = false, val whatsappAvailable: Boolean = false) {
    fun gate(): ServiceGate? = when {
        maintenance -> ServiceGate.Maintenance
        else -> null
    }
}

internal data class AuthStart(val next: String, val retryAfterSeconds: Int)

internal interface CustomerRepository {
    suspend fun whatsappChallenge(phone: String, nonce: String): DeviceChallenge = throw CustomerApiException(503, "WhatsApp sign-in is unavailable.")
    suspend fun verifyWhatsApp(requestId: String, nonce: String, code: String): DeviceIdentity = throw CustomerApiException(503, "WhatsApp sign-in is unavailable.")
    suspend fun registerPush(token: String)
    suspend fun unregisterPush()
    suspend fun readNotifications(ids: List<String>)
    suspend fun availability(): AppAvailability
    suspend fun deleteAccount()
    suspend fun start(phone: String): AuthStart
    suspend fun setPassword(phone: String, setupToken: String, password: String)
    suspend fun login(phone: String, password: String)
    suspend fun restore(): Boolean
    suspend fun dashboard(contractId: String? = null): DashboardSample
    suspend fun payments(contractId: String, cursor: String): PaymentPage
    suspend fun logout()
    suspend fun clearSession()
}

internal class HttpCustomerRepository(
    private val session: SessionStore,
    baseUrl: String,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS).retryOnConnectionFailure(false).build(),
    private val overviewCache: OverviewCache? = null,
    private val appVersionCode: Long = 1,
) : CustomerRepository {
    private val base = baseUrl.trimEnd('/').plus('/').toHttpUrl().also {
        require(it.isHttps) { "Customer API must use HTTPS" }
    }
    private var token: String? = null

    override suspend fun whatsappChallenge(phone: String, nonce: String): DeviceChallenge {
        val response = request("auth/whatsapp/request", body = buildJsonObject { put("phone", phone); put("nonce", nonce) })
        return DeviceChallenge(response.requiredText("requestId"), response.requiredText("expiresAt"))
    }
    override suspend fun verifyWhatsApp(requestId: String, nonce: String, code: String): DeviceIdentity {
        val response = request("auth/whatsapp/verify", body = buildJsonObject {
            put("requestId", requestId); put("nonce", nonce); put("code", code)
            put("passwordSetup", true); put("passwordReset", true)
        })
        if (response.requiredText("next") != "password")
            throw CustomerResponseException("WhatsApp password verification is unavailable. Please try again later.")
        val phone = response.requiredText("phone")
        val proof = response.requiredText("setupToken")
        if (!phone.matches(Regex("03[0-9]{9}")) || !proof.matches(Regex("[A-Za-z0-9_-]{43}")))
            throw CustomerResponseException("Invalid password setup proof.")
        return DeviceIdentity("password", phone, proof)
    }

    override suspend fun restore(): Boolean {
        token = try { session.read() } catch (error: CustomerApiException) { overviewCache?.clear(); throw error }
        if (token == null) overviewCache?.clear()
        return token != null
    }
    override suspend fun login(phone: String, password: String) {
        val response = request("auth/login", body = buildJsonObject { put("phone", phone); put("password", password) })
        saveSession(response)
    }
    override suspend fun start(phone: String): AuthStart {
        val response = request("auth/start", body = buildJsonObject { put("phone", phone) })
        val next = response.requiredText("next")
        if (next !in listOf("password", "device", "unregistered")) throw CustomerResponseException("Invalid sign-in response.")
        return AuthStart(next, (response["retryAfterSeconds"] as? JsonPrimitive)?.intOrNull ?: 60)
    }
    override suspend fun setPassword(phone: String, setupToken: String, password: String) {
        val response = request("auth/set-password", body = buildJsonObject { put("phone", phone); put("setupToken", setupToken); put("password", password) })
        saveSession(response)
    }

    private suspend fun saveSession(response: JsonObject) {
        val accessToken = response.requiredText("accessToken")
        session.save(accessToken, response.requiredText("expiresAt"))
        token = accessToken
        overviewCache?.clear()
    }
    override suspend fun registerPush(token: String) { request("push-token", authorized = true, body = buildJsonObject { put("token", token) }) }
    override suspend fun unregisterPush() { request("push-token", authorized = true, deleteRequest = true) }
    override suspend fun readNotifications(ids: List<String>) { request("notifications/read", authorized = true, body = buildJsonObject { put("ids", JsonArray(ids.map(::JsonPrimitive))) }) }
    override suspend fun availability(): AppAvailability {
        val response = request("config", timeoutSeconds = 5)
        return AppAvailability(
            (response["maintenance"] as? JsonPrimitive)?.booleanOrNull ?: throw CustomerResponseException("Invalid app configuration"),
            (response["whatsappAvailable"] as? JsonPrimitive)?.booleanOrNull ?: false)
    }
    override suspend fun dashboard(contractId: String?): DashboardSample = withContext(Dispatchers.IO) {
        val owner = token ?: throw CustomerApiException(401, "Please sign in again.")
        val response = try { request("overview", query = mapOf("contractId" to contractId), authorized = true) }
        catch (error: CustomerNetworkException) {
            if (session.read() != owner) { clearSession(); throw CustomerApiException(401, "Please sign in again.") }
            val saved = overviewCache?.read(owner, contractId) ?: throw error
            return@withContext parseOverview(saved.data).copy(fromCache = true, savedAt = saved.savedAt)
        }
        val data = parseOverview(response)
        val savedAt = System.currentTimeMillis()
        val saved = overviewCache?.save(owner, response, savedAt) ?: false
        data.copy(savedAt = if (saved) savedAt else null)
    }
    override suspend fun deleteAccount() {
        request("account", authorized = true, deleteRequest = true)
        clearSession()
    }
    override suspend fun payments(contractId: String, cursor: String): PaymentPage = withContext(Dispatchers.IO) {
        parsePayments(request("payments", query = mapOf("contractId" to contractId, "cursor" to cursor), authorized = true))
    }
    override suspend fun logout() {
        try {
            request("auth/logout", body = buildJsonObject {}, authorized = true, timeoutSeconds = 5)
        } catch (_: IOException) {
            // Remote revocation is best effort; a disconnected device must still be able to sign out.
        } finally {
            withContext(NonCancellable) { clearSession() }
        }
    }
    override suspend fun clearSession() {
        token = null
        session.clear()
        overviewCache?.clear()
    }
    private suspend fun request(path: String, body: JsonObject? = null, query: Map<String, String?> = emptyMap(), authorized: Boolean = false, deleteRequest: Boolean = false, timeoutSeconds: Long = 35): JsonObject = withContext(Dispatchers.IO) {
        val url = base.newBuilder().addPathSegments(path).apply {
            query.forEach { (key, value) -> if (value != null) addQueryParameter(key, value) }
        }.build()
        val request = Request.Builder().url(url).header("Accept", "application/json").header("X-Customer-App-Version", appVersionCode.toString()).apply {
            if (authorized) header("Authorization", "Bearer ${token ?: throw CustomerApiException(401, "Please sign in again.")}")
            if (deleteRequest) delete()
            if (body != null) post(body.toString().toRequestBody("application/json".toMediaType()))
        }.build()
        val response = suspendCancellableCoroutine<okhttp3.Response> { continuation ->
            val call = client.newCall(request)
            call.timeout().timeout(timeoutSeconds, TimeUnit.SECONDS)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(CustomerNetworkException(e))
                }
                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                    continuation.resume(response) { _, value, _ -> value.close() }
                }
            })
        }
        response.use {
            val content = try { response.body.string() } catch (error: IOException) {
                // An error status must retain its auth/service meaning even if its body cannot be read.
                if (!response.isSuccessful) throw CustomerApiException(response.code, "Request failed (${response.code}). Please try again.")
                throw CustomerNetworkException(error)
            }
            val envelope = try { Json.parseToJsonElement(content).jsonObject } catch (_: IllegalArgumentException) {
                if (!response.isSuccessful) throw CustomerApiException(response.code, "Request failed (${response.code}). Please try again.")
                throw CustomerResponseException("The server returned an invalid response. Please try again.")
            }
            if (!response.isSuccessful) {
                val message = ((envelope["error"] as? JsonObject)?.get("message") as? JsonPrimitive)?.contentOrNull
                throw CustomerApiException(response.code, message ?: "Request failed (${response.code}). Please try again.",
                    ((envelope["error"] as? JsonObject)?.get("code") as? JsonPrimitive)?.contentOrNull,
                    response.header("Retry-After")?.toLongOrNull()?.coerceIn(0, 86400)
                        ?: (((envelope["error"] as? JsonObject)?.get("details") as? JsonObject)?.get("retryAfterSeconds") as? JsonPrimitive)?.longOrNull?.coerceIn(0, 86400) ?: 0)
            }
            envelope["data"] as? JsonObject ?: throw CustomerResponseException("The server response is missing data.")
        }
    }
}
