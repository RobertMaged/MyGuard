package com.rmsr.myguard.di

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorkerFactory
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.rmsr.myguard.domain.utils.ConnectionMonitor
import com.rmsr.myguard.domain.utils.NetworkStatus
import com.rmsr.myguard.utils.PermissionHelper
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import io.reactivex.rxjava3.core.Observable
import javax.inject.Singleton

@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [UtilsModule::class]
)
@Module
object TestUtilsModule {

    @Provides
    fun providePermissionHelper(): PermissionHelper {

        return PermissionHelper(onPermissionCheck = { true })
    }

    @Provides
    fun provideConnectionMonitor(): ConnectionMonitor {
        return object : ConnectionMonitor {
            override val status: NetworkStatus
                get() = NetworkStatus.Online

            override fun observeState(): Observable<NetworkStatus> =
                Observable.just(NetworkStatus.Online)
        }
    }

    @Provides
    @Singleton
    fun provideWorkManager(
        workerFactory: HiltWorkerFactory
    ): WorkManager {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .setWorkerFactory(workerFactory)
            .build()


        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        return WorkManager.getInstance(context)
    }

}