package com.seventeenpi.feature.protection

import androidx.compose.material3.MaterialTheme
import com.seventeenpi.ui.i18n.Text
import androidx.compose.runtime.Composable
import com.seventeenpi.feature.dashboard.ProtectionUiState
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.SecondaryButton
import com.seventeenpi.ui.components.SectionLabel

/**
 * Plain explanation of the local VPN: what it checks, what it can never see, where allowed lookups
 * go (live), what is stored, and how to check it yourself. Every statement matches the code
 * (FilterVpnService, UpstreamResolver, StatsRepository); see docs/security/VPN_AUDIT.md.
 */
@Composable
fun VpnPrivacyScreen(state: ProtectionUiState, onBack: () -> Unit, onChangeResolver: () -> Unit) {
    val up = state.settings.upstream
    PiScaffold("How website protection works", onBack) {
        PiCard {
            Title("What the local VPN checks")
            Note("Only the names of websites that apps look up, like “example.com” (DNS lookups).")
            Note("Each name is compared with the adult-site list stored on this phone. A blocked name gets the answer 0.0.0.0, so nothing loads. Google, Bing, DuckDuckGo and YouTube are pointed to their safe versions when those switches are on.")
        }
        PiCard {
            Title("What it never sees")
            Note("Only DNS lookups enter the VPN (it routes just one address, 10.111.222.1). Web pages, videos, app data and everything else go straight to the internet as usual and never pass through 17π.")
            Note("So 17π cannot read your emails, passwords, messages, chats, forms, photos or the pages you open. Most of that traffic is encrypted (HTTPS) anyway.")
        }
        SectionLabel("Where allowed lookups go")
        PiCard {
            Title(up.label)
            Note("Servers: ${up.servers.joinToString(", ")} (port 53)")
            Note(if (state.vpnRunning) "Website protection is on: allowed lookups go to these servers now." else "Website protection is off: your phone uses its normal DNS.")
            Note("This is standard DNS, like your Wi-Fi or mobile network uses without 17π. It is not encrypted, so your network provider can see website names, just as without 17π. Blocked names are answered on the phone and are not sent anywhere.")
            Note("Replies are only accepted from these servers and only if they answer the exact question asked.")
            SecondaryButton("Change resolver", onClick = onChangeResolver)
        }
        PiCard {
            Title("What is stored")
            Note("• No browsing history and no list of websites. Domain names are never written to storage.")
            Note("• Only counters: time, layer (“website”) and level (“blocked”). Deleted after 90 days, or any time in Privacy center.")
            Note("• Websites you add yourself to your block or allow list, and your settings.")
            Note("• While running, a short-lived number made from a blocked name (not the name) prevents counting the same site twice within 30 seconds.")
        }
        PiCard {
            Title("What leaves this phone")
            Note("• Allowed DNS lookups, to the resolver above.")
            if (!com.seventeenpi.BuildConfig.PLAY_STORE) Note("• Once a day, an update check with GitHub (can be switched off in App updates). It sends nothing about you.")
            Note("• Nothing else: no analytics, no advertising code, no account, no uploads.")
        }
        PiCard {
            Title("Check it yourself")
            Note("• While it runs, Android shows a key icon and a “17π website protection” notification.")
            Note("• Android Settings → Network → VPN shows 17π; you can disconnect it there at any time.")
            Note("• No other app's VPN can run at the same time; if one starts, 17π stops and tells you.")
        }
        PiCard {
            Title("Limits")
            Note("Apps or browsers with their own encrypted DNS, and Android's Private DNS setting, can bypass the filter (Device status warns you). Very large DNS answers that need TCP are not supported and fail instead of bypassing.")
        }
    }
}

@Composable
private fun Title(text: String) = Text(text, style = MaterialTheme.typography.titleMedium)
