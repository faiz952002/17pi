package com.seventeenpi

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import com.seventeenpi.core.common.Notifications
import com.seventeenpi.core.common.RetentionWorker
import kotlinx.coroutines.launch

class SeventeenPiApp : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setMinimumLoggingLevel(android.util.Log.WARN).build()

    override fun onCreate() {
        super.onCreate()
        com.seventeenpi.ui.components.Appearance.load(this)
        container = AppContainer(this)
        Notifications.ensureChannels(this)
        RetentionWorker.schedule(this)
        com.seventeenpi.core.common.CleanDays.startDay(this)   // clean days are counted from the first day this version runs
        com.seventeenpi.core.common.LifeReminders.schedule(this)
        container.talkCenter.start()
        container.appScope.launch { container.settings.touchSubscriptionClock() }
        if (BuildConfig.UPDATES_ENABLED) com.seventeenpi.core.update.UpdateWorker.schedule(this)
    }
}

val Context.container: AppContainer get() = (applicationContext as SeventeenPiApp).container
