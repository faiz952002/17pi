package com.seventeenpi.core.common

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build

data class DeviceInfo(
    val androidVersion: String,
    val sdk: Int,
    val manufacturer: String,
    val model: String,
    /** True when Android's Private DNS (DNS-over-TLS) is active on the current network. */
    val privateDnsActive: Boolean?,
    val privateDnsServer: String?,
    val anotherVpnActive: Boolean,
)

object DeviceStatus {
    fun read(context: Context, ownVpnRunning: Boolean): DeviceInfo {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val active = cm.activeNetwork
        val lp = active?.let { cm.getLinkProperties(it) }
        val caps = active?.let { cm.getNetworkCapabilities(it) }
        val vpnOnActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        return DeviceInfo(
            androidVersion = Build.VERSION.RELEASE,
            sdk = Build.VERSION.SDK_INT,
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            privateDnsActive = if (Build.VERSION.SDK_INT >= 28) lp?.isPrivateDnsActive else null,
            privateDnsServer = if (Build.VERSION.SDK_INT >= 28) lp?.privateDnsServerName else null,
            anotherVpnActive = vpnOnActive && !ownVpnRunning,
        )
    }
}
