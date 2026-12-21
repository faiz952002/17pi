package com.seventeenpi

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import com.seventeenpi.core.common.Notifications
import com.seventeenpi.core.common.RetentionWorker

class SeventeenPiApp : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setMinimumLoggingLevel(android.util.Log.WARN).build()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.ensureChannels(this)
        RetentionWorker.schedule(this)
        if (BuildConfig.UPDATES_ENABLED) com.seventeenpi.core.update.UpdateWorker.schedule(this)
    }
}

val Context.container: AppContainer get() = (applicationContext as SeventeenPiApp).container
