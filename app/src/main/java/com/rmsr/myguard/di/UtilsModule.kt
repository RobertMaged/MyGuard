package com.rmsr.myguard.di

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import com.rmsr.myguard.data.utils.NetworkConnectionMonitoring
import com.rmsr.myguard.domain.utils.ConnectionMonitor
import com.rmsr.myguard.utils.CoroutinesDispatchers
import com.rmsr.myguard.utils.PermissionHelper
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import timber.log.Timber
import javax.inject.Singleton


@Module
@InstallIn(SingletonComponent::class)
interface UtilsModule {

    @Binds
    @Singleton
    fun bindNetworkMonitor(
        networkConnectionMonitoring: NetworkConnectionMonitoring
    ): ConnectionMonitor

    companion object {

        @ApplicationScope
        @Singleton
        @Provides
        fun provideApplicationCoroutineScope(dispatchersProvider: CoroutinesDispatchers): CoroutineScope {

            val coroutineContext =
                SupervisorJob() + dispatchersProvider.default() +
                        CoroutineName("FaceR Application Scope") +
                        CoroutineExceptionHandler { _, throwable ->
                            Timber.tag("MyGuardApplication Scope").e(throwable)
                        }

            return CoroutineScope(coroutineContext)
        }


        @Provides
        @Singleton
        fun providePermissionHelper(
            @ApplicationContext context: Context
        ): PermissionHelper {

            return PermissionHelper(
                onPermissionCheck = {
                    ContextCompat.checkSelfPermission(
                        context,
                        it
                    ) == PackageManager.PERMISSION_GRANTED
                })
        }

        @Provides
        @Singleton
        fun provideWorkManager(
            @ApplicationContext context: Context
        ): WorkManager = WorkManager.getInstance(context)

    }
}