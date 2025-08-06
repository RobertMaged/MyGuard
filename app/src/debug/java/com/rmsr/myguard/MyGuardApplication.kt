package com.rmsr.myguard

import android.app.Application
import android.os.Build
import android.os.StrictMode
import androidx.appcompat.app.AppCompatDelegate
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import leakcanary.LeakCanary
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class MyGuardApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.VERBOSE)
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectUnsafeIntentLaunch()
                    .penaltyLog()
                    .build()
            )
        }

        //Temporary Disable NightMode until implement in themes.
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)

        LeakCanary.config = LeakCanary.config.copy(dumpHeap = false)
        LeakCanary.showLeakDisplayActivityLauncherIcon(false)

        Timber.plant(ThreadNameDebugTree())
//        RxJavaPlugins.setErrorHandler { MyLog.e("Rob_BaseApplication", "Global RxHandler: $it") }


    }
}

class ThreadNameDebugTree : Timber.DebugTree() {
    private val threadName
        get() = Thread.currentThread().name

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        super.log(priority, tag, "Thread: $threadName / $message", t)
    }
}