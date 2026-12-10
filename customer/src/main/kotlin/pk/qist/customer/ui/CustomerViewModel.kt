package pk.qist.customer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pk.qist.customer.data.CustomerApiException
import pk.qist.customer.data.CustomerRepository
import pk.qist.customer.data.DashboardSample
import pk.qist.customer.data.CustomerResponseException
import pk.qist.customer.data.CustomerNetworkException
import pk.qist.customer.data.ServiceGate
import pk.qist.customer.data.newSigninNonce

internal val customerPhonePattern = Regex("3[0-9]{9}")
internal val customerVerificationCodePattern = Regex("[0-9]{6}")

internal data class CustomerState(
    val route: CustomerRoute = CustomerRoute.Welcome,
    val phone: String = "",
    val busy: Boolean = false,
    val restoring: Boolean = true,
    val refreshing: Boolean = false,
    val switchingPlan: Boolean = false,
    val data: DashboardSample? = null,
    val message: String? = null,
    val deadline: Long = 0L,
    val verifyBlockedUntil: Long = 0L,
    val phoneNotRegistered: Boolean = false,
    val passwordAvailable: Boolean = false,
    val codeRejected: Boolean = false,
    val notificationStatus: String? = null,
    val serviceGate: ServiceGate? = null,
    val checkingService: Boolean = false,
    val whatsappAvailable: Boolean = false,
)

private data class PushRegistration(val token: String?)

internal class CustomerViewModel(
    private val repository: CustomerRepository,
    private val acceptedPrivacy: Boolean,
    private val privacyAccepted: () -> Boolean = { acceptedPrivacy },
    private val clock: () -> Long = { android.os.SystemClock.elapsedRealtime() },
) : ViewModel() {
    private val mutable = MutableStateFlow(CustomerState())
    val state = mutable.asStateFlow()
    private data class PendingSignin(val requestId: String, val nonce: String, val until: Long)
    private var pendingSignin: PendingSignin? = null
    private var setupToken: String? = null
    private var pendingRealtime = false
    private var operation: Job? = null
    private var operationVersion = 0L
    private var backgroundOperation = false
    private val pushSync = Mutex()
    private var pushRegistration: PushRegistration? = null
    private var pushSession = 0L
    private var availabilityJob: Job? = null
    init {
        checkServiceStatus()
        perform {
            val restored = repository.restore()
            if (restored) {
                mutable.value = mutable.value.copy(restoring = false,
                    route = if (acceptedPrivacy) CustomerRoute.Home else CustomerRoute.Consent)
                if (acceptedPrivacy) load(null)
            } else {
                mutable.value = mutable.value.copy(restoring = false)
            }
        }
    }
    fun checkServiceStatus(userInitiated: Boolean = false) {
        availabilityJob?.cancel()
        availabilityJob = viewModelScope.launch {
            mutable.value = mutable.value.copy(checkingService = true)
            try {
                val availability = repository.availability()
                val gate = availability.gate()
                mutable.value = mutable.value.copy(whatsappAvailable = availability.whatsappAvailable)
                if (gate != null || userInitiated) mutable.value = mutable.value.copy(serviceGate = gate, message = null)
                if (userInitiated && gate == null && mutable.value.route == CustomerRoute.Home) refreshOverview()
            } catch (error: CancellationException) { throw error }
            catch (_: IOException) {
                if (userInitiated) mutable.value = mutable.value.copy(message = "Could not check availability. Check your internet and try again.")
            } catch (_: IllegalArgumentException) {
                if (userInitiated) mutable.value = mutable.value.copy(message = "Could not check availability. Please try again.")
            } finally { mutable.value = mutable.value.copy(checkingService = false) }
        }
    }
    private fun perform(background: Boolean = false, block: suspend () -> Unit) {
        if (mutable.value.busy) return
        if (backgroundOperation && background) return
        val previous = operation.takeIf { backgroundOperation }
        // User actions supersede automatic reads. An old coroutine must not clear a newer action's state.
        val version = ++operationVersion
        backgroundOperation = background
        previous?.cancel()
        mutable.value = mutable.value.copy(busy = !background, message = null)
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                block()
            } catch (error: CancellationException) {
                throw error
            } catch (error: CustomerApiException) {
                val gate = when (error.code) {
                    "MAINTENANCE_MODE" -> ServiceGate.Maintenance
                    else -> null
                }
                if (gate != null) mutable.value = mutable.value.copy(serviceGate = gate)
                if (error.status == 401 && (mutable.value.route in listOf(CustomerRoute.Home, CustomerRoute.Consent) || mutable.value.restoring)) {
                    repository.clearSession()
                    invalidatePushRegistration()
                    mutable.value = mutable.value.copy(route = CustomerRoute.SessionExpired, data = null, phone = "")
                }
                if (mutable.value.route == CustomerRoute.Verify && error.status == 429 && error.retryAfterSeconds > 0) {
                    mutable.value = mutable.value.copy(verifyBlockedUntil = clock() + error.retryAfterSeconds * 1000,
                        codeRejected = false)
                } else if (mutable.value.route == CustomerRoute.Verify && error.code == "OTP_CODE_INVALID") {
                    mutable.value = mutable.value.copy(codeRejected = true)
                }
                mutable.value = mutable.value.copy(message = error.message)
            } catch (_: CustomerNetworkException) {
                val saved = mutable.value.data
                mutable.value = mutable.value.copy(data = saved?.copy(fromCache = true), message = if (saved == null)
                    "Could not connect. Check your internet and try again." else "Could not connect. Showing saved data where available.")
            } catch (_: CustomerResponseException) { invalidResponse()
            } catch (_: IOException) { mutable.value = mutable.value.copy(message = "Could not connect. Check your internet and try again.")
            } catch (_: java.security.GeneralSecurityException) { mutable.value = mutable.value.copy(message = "Could not securely save your session. Please try again.")
            } catch (_: NoSuchElementException) { invalidResponse()
            } catch (_: java.text.ParseException) { invalidResponse()
            } catch (_: IllegalArgumentException) { invalidResponse()
            } finally {
                if (version == operationVersion) {
                    operation = null
                    backgroundOperation = false
                    mutable.value = mutable.value.copy(busy = false, restoring = false, switchingPlan = false, refreshing = false)
                    if (pendingRealtime) { pendingRealtime = false; if (mutable.value.route == CustomerRoute.Home) refreshOverview() }
                }
            }
        }
        operation = job
        job.start()
    }
    private fun invalidResponse() { mutable.value = mutable.value.copy(message = "Could not read the server response. Please try again.") }
    fun editPhone() { if (!mutable.value.busy) mutable.value = mutable.value.copy(phoneNotRegistered = false, message = null) }
    fun editCode() { if (!mutable.value.busy && mutable.value.codeRejected) mutable.value = mutable.value.copy(codeRejected = false, message = null) }
    fun signInAgain() { if (!mutable.value.busy) mutable.value = CustomerState(route = CustomerRoute.Phone, restoring = false, whatsappAvailable = mutable.value.whatsappAvailable) }
    fun begin() {
        if (!mutable.value.busy) mutable.value = mutable.value.copy(route = CustomerRoute.Phone, message = null)
    }
    fun requestWhatsApp(phone: String) {
        if (!phone.matches(customerPhonePattern) || mutable.value.busy) return
        perform { createWhatsAppCode(phone) }
    }

    private suspend fun createWhatsAppCode(phone: String) {
        val nonce = newSigninNonce()
        val challenge = repository.whatsappChallenge("0$phone", nonce)
        setupToken = null
        val now = clock()
        pendingSignin = PendingSignin(challenge.requestId, nonce, now + 300_000)
        mutable.value = mutable.value.copy(route = CustomerRoute.Verify, phone = phone,
            deadline = now + 60_000, phoneNotRegistered = false, codeRejected = false,
            verifyBlockedUntil = 0, message = null)
    }

    fun back() {
        if (mutable.value.busy) return
        pendingSignin = null
        setupToken = null
        val current = mutable.value
        val next = when (current.route) {
            CustomerRoute.Verify, CustomerRoute.SetPassword ->
                if (current.passwordAvailable) CustomerRoute.Password else CustomerRoute.Phone
            CustomerRoute.Password -> CustomerRoute.Phone
            CustomerRoute.Phone -> CustomerRoute.Welcome
            else -> CustomerRoute.Welcome
        }
        mutable.value = current.copy(route = next, message = null, deadline = 0,
            codeRejected = false, verifyBlockedUntil = 0)
    }

    fun start(phone: String) {
        if (!phone.matches(customerPhonePattern)) {
            mutable.value = mutable.value.copy(message = "Enter a valid mobile number starting with 3.")
            return
        }
        if (mutable.value.phoneNotRegistered) return
        perform {
            setupToken = null
            pendingSignin = null
            mutable.value = mutable.value.copy(phone = phone, phoneNotRegistered = false,
                passwordAvailable = false, codeRejected = false, verifyBlockedUntil = 0)
            when (repository.start("0$phone").next) {
                "password" -> mutable.value = mutable.value.copy(route = CustomerRoute.Password, passwordAvailable = true)
                "device" -> createWhatsAppCode(phone)
                else -> mutable.value = mutable.value.copy(route = CustomerRoute.Phone, phoneNotRegistered = true,
                    message = "No plan is linked to this number. Ask your retailer to check your registered number.")
            }
        }
    }

    fun requestCode() {
        val now = clock()
        if (now < mutable.value.verifyBlockedUntil || now < mutable.value.deadline) return
        requestWhatsApp(mutable.value.phone)
    }

    fun verify(code: String) {
        val pending = pendingSignin ?: return
        val now = clock()
        if (mutable.value.route != CustomerRoute.Verify ||
            now < mutable.value.verifyBlockedUntil || !code.matches(customerVerificationCodePattern)) return
        if (now >= pending.until) {
            mutable.value = mutable.value.copy(message = "This code expired. Request a new code.")
            return
        }
        perform {
            val identity = repository.verifyWhatsApp(pending.requestId, pending.nonce, code)
            if (identity.next != "password" || identity.phone != "0${mutable.value.phone}" || identity.setupToken == null)
                throw CustomerResponseException("Invalid WhatsApp password proof. Request a new code.")
            pendingSignin = null
            setupToken = identity.setupToken
            mutable.value = mutable.value.copy(route = CustomerRoute.SetPassword)
        }
    }

    fun login(password: String, accepted: Boolean) = perform {
        repository.login("0${mutable.value.phone}", password)
        signedIn(accepted)
    }
    fun savePassword(password: String, accepted: Boolean) {
        val proof = setupToken ?: return
        perform {
            repository.setPassword("0${mutable.value.phone}", proof, password)
            setupToken = null
            signedIn(accepted)
        }
    }
    private suspend fun signedIn(accepted: Boolean) {
        invalidatePushRegistration()
        mutable.value = mutable.value.copy(route = if (accepted) CustomerRoute.Home else CustomerRoute.Consent, data = null)
        if (accepted) load(null)
    }
    fun acceptPrivacy() = perform { mutable.value = mutable.value.copy(route = CustomerRoute.Home); load(null) }
    fun declinePrivacy() = perform { repository.clearSession(); invalidatePushRegistration(); mutable.value = CustomerState(restoring = false, whatsappAvailable = mutable.value.whatsappAvailable) }
    fun deleteAccount() = perform { repository.deleteAccount(); invalidatePushRegistration(); setupToken = null; mutable.value = CustomerState(restoring = false, whatsappAvailable = mutable.value.whatsappAvailable) }
    fun logout() = perform { repository.logout(); invalidatePushRegistration(); mutable.value = CustomerState(restoring = false, whatsappAvailable = mutable.value.whatsappAvailable) }
    private suspend fun load(id: String?) {
        val data = repository.dashboard(id)
        mutable.value = mutable.value.copy(data = data)
    }
    private fun invalidatePushRegistration() { pushSession++; pushRegistration = null }

    /** One applied registration per session, retained across Activity recreation and serialized across callers. */
    suspend fun syncPushToken(token: String?): Boolean = pushSync.withLock {
        if (mutable.value.route != CustomerRoute.Home) return@withLock false
        if (pushRegistration != null && pushRegistration?.token == token) return@withLock true
        val session = pushSession
        try {
            if (token == null) repository.unregisterPush() else repository.registerPush(token)
            if (session != pushSession || mutable.value.route != CustomerRoute.Home) return@withLock false
            pushRegistration = PushRegistration(token)
            mutable.value = mutable.value.copy(notificationStatus = null)
            true
        } catch (error: CancellationException) { throw error }
        catch (_: IOException) { if (session == pushSession && mutable.value.route == CustomerRoute.Home) pushUnavailable(); false }
    }
    fun pushUnavailable() { mutable.value = mutable.value.copy(notificationStatus = "Notifications could not connect. They will retry when you reopen the app.") }
    fun onForeground() { if (mutable.value.route == CustomerRoute.Home && !mutable.value.busy && mutable.value.data != null) refreshOverview() }
    fun onRealtimeChange() { if (mutable.value.route != CustomerRoute.Home) return; if (mutable.value.busy || backgroundOperation) pendingRealtime = true else refreshOverview() }
    fun markNotificationsRead(ids: List<String>) = perform {
        val unread = ids.take(30)
        if (unread.isNotEmpty()) {
            repository.readNotifications(unread)
            mutable.value = mutable.value.copy(data = mutable.value.data?.let { data -> data.copy(notifications = data.notifications.map { if (it.id in unread) it.copy(read = true) else it }) })
        }
    }
    fun openNotification(id: String) {
        val current = mutable.value.data ?: return
        val notice = current.notifications.firstOrNull { it.id == id } ?: return
        if (notice.contractId == current.id) {
            // The destination already has the requested device's overview.
            // Only acknowledge the notification; navigating tabs needs no dashboard request.
            if (!notice.read) markNotificationsRead(listOf(id))
            return
        }
        perform {
            mutable.value = mutable.value.copy(switchingPlan = true)
            if (!notice.read) repository.readNotifications(listOf(id))
            load(notice.contractId)
        }
    }
    /** Only a user pull requests the top indicator; resume and push updates keep content visible. */
    fun refresh() = refreshOverview(showIndicator = true)
    private fun refreshOverview(showIndicator: Boolean = false) {
        if (mutable.value.route != CustomerRoute.Home) return
        perform(background = !showIndicator && mutable.value.data != null) {
            mutable.value = mutable.value.copy(refreshing = showIndicator)
            load(mutable.value.data?.id)
        }
    }
    fun selectPlan(id: String) {
        if (id == mutable.value.data?.id || mutable.value.busy) return
        perform { mutable.value = mutable.value.copy(switchingPlan = true); load(id) }
    }
    fun morePayments() {
        val current = mutable.value.data ?: return
        val id = current.id ?: return
        val cursor = current.nextCursor ?: return
        perform {
            val page = repository.payments(id, cursor)
            mutable.value = mutable.value.copy(data = current.copy(payments = (current.payments + page.items).distinctBy { it.id }, nextCursor = page.nextCursor))
        }
    }
}
