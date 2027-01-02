package com.seventeenpi

import android.content.Context
import com.seventeenpi.core.ai.ContentClassifier
import com.seventeenpi.core.ai.LiteRtClassifier
import com.seventeenpi.core.ai.MediaAnalyzer
import com.seventeenpi.core.permissions.PermissionManager
import com.seventeenpi.core.security.LocalCrypto
import com.seventeenpi.data.db.AppDatabase
import com.seventeenpi.data.db.GrowthDatabase
import com.seventeenpi.data.repositories.GrowthRepository
import com.seventeenpi.data.repositories.BlocklistRepository
import com.seventeenpi.data.repositories.MediaRepository
import com.seventeenpi.data.repositories.Sensitivity
import com.seventeenpi.data.repositories.SettingsRepository
import com.seventeenpi.data.repositories.StatsRepository
import com.seventeenpi.engine.ThresholdPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Manual dependency container — light and fast to build on an 8 GB machine (no DI code generation). */
class AppContainer(context: Context) {
    private val app = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase by lazy { AppDatabase.create(app) }
    val crypto: LocalCrypto by lazy { LocalCrypto() }
    val settings = SettingsRepository(app)
    val permissions = PermissionManager(app)
    val blocklist = BlocklistRepository(app)
    val stats: StatsRepository by lazy { StatsRepository(database) }
    val growthDb: GrowthDatabase by lazy { GrowthDatabase.create(app) }
    val growth: GrowthRepository by lazy { GrowthRepository(growthDb) }
    val life: com.seventeenpi.data.repositories.LifeRepository by lazy { com.seventeenpi.data.repositories.LifeRepository(growthDb) }
    val lifePrefs: com.seventeenpi.data.repositories.LifePrefs by lazy { com.seventeenpi.data.repositories.LifePrefs(app) }
    val learnDb: com.seventeenpi.data.db.LearnDatabase by lazy { com.seventeenpi.data.db.LearnDatabase.create(app) }
    val learn: com.seventeenpi.data.repositories.LearnRepository by lazy { com.seventeenpi.data.repositories.LearnRepository(app, learnDb, growth) }
    val account: com.seventeenpi.core.account.AccountManager by lazy { com.seventeenpi.core.account.AccountManager(app, settings) }
    val updater: com.seventeenpi.core.update.Updater by lazy { com.seventeenpi.core.update.Updater(app) }

    val classifier: ContentClassifier by lazy { LiteRtClassifier(app) }

    /** Current thresholds follow the Sensitivity setting live. */
    private val sensitivity = settings.settings.map { it.sensitivity }
        .stateIn(appScope, SharingStarted.Eagerly, Sensitivity.STANDARD)

    fun currentPolicy(): ThresholdPolicy = ThresholdPolicy(sensitivity.value.thresholds)

    val mediaAnalyzer: MediaAnalyzer by lazy { MediaAnalyzer(app, classifier, ::currentPolicy) }
    val community: com.seventeenpi.core.community.Community by lazy {
        com.seventeenpi.core.community.Community(app, com.seventeenpi.core.community.Supabase(app, crypto), mediaAnalyzer)
    }
    val talk: com.seventeenpi.core.community.Talk by lazy { com.seventeenpi.core.community.Talk(community.api) }
    val calls: com.seventeenpi.core.call.CallManager by lazy { com.seventeenpi.core.call.CallManager(app, talk) }
    val talkCenter: com.seventeenpi.core.call.TalkCenter by lazy { com.seventeenpi.core.call.TalkCenter(app as android.app.Application, appScope, { community }, { talk }, { calls }) }
    val media: MediaRepository by lazy { MediaRepository(app, database, crypto, mediaAnalyzer, stats) }
}
