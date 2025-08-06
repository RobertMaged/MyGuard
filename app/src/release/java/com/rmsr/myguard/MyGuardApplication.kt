package com.rmsr.myguard

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.rmsr.myguard.utils.CrashlyticsTimberTree
import com.rmsr.myguard.utils.ReleaseTree
import dagger.hilt.android.HiltAndroidApp
import io.reactivex.rxjava3.plugins.RxJavaPlugins
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class MyGuardApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
        .setWorkerFactory(workerFactory)
        .build()

    override fun onCreate() {
        super.onCreate()

        //Temporary Disable NightMode until implement in themes.
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)

        Timber.plant(CrashlyticsTimberTree, ReleaseTree)

        RxJavaPlugins.setErrorHandler { Timber.tag("Global RxHandler").e(it) }
    }
}