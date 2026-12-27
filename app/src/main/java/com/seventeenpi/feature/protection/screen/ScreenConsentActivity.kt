package com.seventeenpi.feature.protection.screen

import android.app.Activity
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/**
 * Shows Android's own screen-capture consent dialog (entire screen only). 17π cannot skip or pre-approve it;
 * Android asks again every time Screen Guard is started.
 */
class ScreenConsentActivity : ComponentActivity() {

    private val launcher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            ScreenGuardService.start(this, result.resultCode, result.data!!)
        } else {
            ScreenGuardService.reportConsentDenied()
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            val mpm = getSystemService(MediaProjectionManager::class.java)
            // Android 14+ lets the person share "a single app" instead of the whole screen; Screen Guard would then only
            // see that one app (often 17π itself) and never the others. Ask for the entire screen only.
            launcher.launch(
                if (Build.VERSION.SDK_INT >= 34) mpm.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
                else mpm.createScreenCaptureIntent(),
            )
        }
    }
}
