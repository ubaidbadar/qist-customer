package pk.qist.customer.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class CustomerPreferences(context: Context) {
    private val appContext = context.applicationContext
    private val privacy by lazy { appContext.getSharedPreferences("customer_privacy", Context.MODE_PRIVATE) }
    private val notifications by lazy { appContext.getSharedPreferences("customer_notifications", Context.MODE_PRIVATE) }

    private val notificationState = MutableStateFlow(notificationsEnabled)
    val notificationPreference = notificationState.asStateFlow()
    val customerActive: Boolean get() = notifications.getBoolean("active", false)
    fun setCustomerActive(active: Boolean) { notifications.edit().putBoolean("active", active).apply() }

    val urdu: Boolean get() = privacy.getBoolean("urdu", java.util.Locale.getDefault().language == "ur")
    fun setUrdu(urdu: Boolean) { privacy.edit().putBoolean("urdu", urdu).apply() }

    val hasAcceptedPrivacy: Boolean
        get() = privacy.getBoolean("accepted_api_v1", false)

    /** A fresh installation gets one automatic trusted-phone attempt. Explicit logout stays logged out. */
    fun claimAutomaticLockerSignin(): Boolean {
        if (privacy.getBoolean("locker_auto_signin_consumed", false)) return false
        // Persist before beginning authentication; a process restart must not replay the attempt.
        if (!privacy.edit().putBoolean("locker_auto_signin_consumed", true).commit()) return false
        // An upgrade must not silently reauthenticate customers who had logged out before this feature existed.
        val info = try {
            if (Build.VERSION.SDK_INT >= 33) {
                appContext.packageManager.getPackageInfo(appContext.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                appContext.packageManager.getPackageInfo(appContext.packageName, 0)
            }
        } catch (_: PackageManager.NameNotFoundException) {
            return false
        }
        return info.firstInstallTime == info.lastUpdateTime
    }

    val notificationsEnabled: Boolean
        get() = notifications.getBoolean("enabled", false)

    val hasNotificationPreference: Boolean
        get() = notifications.contains("enabled")

    fun acceptPrivacy() {
        privacy.edit().putBoolean("accepted_api_v1", true).apply()
    }

    fun setNotifications(enabled: Boolean) {
        notifications.edit().putBoolean("enabled", enabled).apply()
        notificationState.value = enabled
    }
}
