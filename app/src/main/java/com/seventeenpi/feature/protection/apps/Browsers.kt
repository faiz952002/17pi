package com.seventeenpi.feature.protection.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/** Installed apps that can open web pages (package name to label). */
object Browsers {
    fun installed(ctx: Context): Map<String, String> {
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)
        val flags = PackageManager.MATCH_ALL
        return runCatching {
            pm.queryIntentActivities(i, flags).associate { it.activityInfo.packageName to it.loadLabel(pm).toString() }
        }.getOrDefault(emptyMap())
    }

    /** The first one the person likely uses: Chrome if installed, else the phone's default browser. */
    fun suggested(ctx: Context, list: Map<String, String>): String? {
        if ("com.android.chrome" in list) return "com.android.chrome"
        val def = runCatching {
            ctx.packageManager.resolveActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        }.getOrNull()
        return def?.takeIf { it in list } ?: list.keys.firstOrNull()
    }
}
