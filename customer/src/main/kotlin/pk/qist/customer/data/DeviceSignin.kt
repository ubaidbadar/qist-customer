package pk.qist.customer.data

import java.security.SecureRandom
import okio.ByteString.Companion.toByteString

internal data class DeviceChallenge(val requestId: String, val expiresAt: String)
internal data class DeviceIdentity(val next: String, val phone: String? = null, val setupToken: String? = null) {
    override fun toString() = "DeviceIdentity(next=$next)"
}

internal fun newSigninNonce(): String = ByteArray(32).also { SecureRandom().nextBytes(it) }.toByteString().base64Url().trimEnd('=')
