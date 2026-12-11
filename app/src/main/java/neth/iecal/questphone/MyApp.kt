package neth.iecal.questphone

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.backed.sync.SyncTrigger
import neth.iecal.questphone.core.services.reloadServiceInfo
import nethical.questphone.core.core.utils.CrashLogger
import nethical.questphone.core.core.utils.VibrationHelper
import javax.inject.Inject

@HiltAndroidApp
class MyApp : Application(), Configuration.Provider {

    @Inject lateinit var userRepository: UserRepository
    @Inject lateinit var questRepository: QuestRepository
    @Inject lateinit var hiltWorkerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(hiltWorkerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        VibrationHelper.init(this)
        reloadServiceInfo(this)
        Thread.setDefaultUncaughtExceptionHandler(CrashLogger(this))
        // Defer non-critical sync init so launcher cold-start stays instant
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                SyncTrigger.init(this, userRepository, questRepository)
            } catch (_: Exception) {}
            try {
                neth.iecal.questphone.core.sync.AutoMirrorEngine.init(this)
                neth.iecal.questphone.core.sync.AutoMirrorEngine.triggerSync(this, debounceMs = 300L)
            } catch (_: Exception) {}
            try {
                val u = userRepository.userInfo
                neth.iecal.questphone.core.sync.QuestBlockBridge.requestSync(
                    ctx = this,
                    coins = u.coins,
                    xp = u.xp,
                    streak = u.streak.currentStreak,
                    activeQuests = 0,
                )
            } catch (_: Exception) {}
        }, 1500L)
    }
}
