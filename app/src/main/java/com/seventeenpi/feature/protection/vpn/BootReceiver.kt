package com.seventeenpi.feature.protection.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.seventeenpi.container
import kotlinx.coroutines.launch

/**
 * Restarts website protection after a reboot or app update — only if the user had
 * switched it on and the VPN consent is still in place. For the strongest setup,
 * docs recommend also enabling Android's "Always-on VPN" for 17π.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        val c = context.container
        c.appScope.launch {
            try {
                if (c.settings.current().websiteProtection && VpnService.prepare(context) == null) {
                    FilterVpnService.start(context)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
