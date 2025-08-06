package com.rmsr.myguard.presentation.workers

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkerParameters
import androidx.work.rxjava3.RxWorker
import com.rmsr.myguard.R
import com.rmsr.myguard.analytics.AnalyticsHelper
import com.rmsr.myguard.data.preferences.PrefAppMainSyncTimeUpdater
import com.rmsr.myguard.domain.utils.Syncable
import dagger.Module
import dagger.Provides
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import dagger.hilt.android.scopes.ViewModelScoped
import dagger.multibindings.IntoSet
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Single
import timber.log.Timber
import java.util.UUID

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val syncTimeUpdater: PrefAppMainSyncTimeUpdater,
    private val syncable: Set<@JvmSuppressWildcards Syncable>,
    private val analytics: AnalyticsHelper
) : RxWorker(appContext, workerParams) {

    override fun createWork(): Single<Result> {
        Timber.i("Syncing worker started")

        analytics.logEvent("main_sync_started") {
            param("syncable_count", syncable.size)
        }

        val mergedCompletable = Completable.mergeArrayDelayError(
            *syncable.map { it.sync() }.toTypedArray()
        )


        return mergedCompletable.concatWith(syncTimeUpdater.updateLastAppSyncToNow())

            .andThen(Single.just(Result.success()))
            .doOnSuccess { _ ->
                Timber.i("Syncing worker completed successfully")
                analytics.logEvent("main_sync_successful")
            }
            .onErrorReturn { e ->
                Timber.w(e, "Syncing worker failed")
                analytics.logEvent("main_sync_failed")
                Result.retry()
            }
    }

    override fun getForegroundInfo(): Single<ForegroundInfo> {
        return Single.just(createForegroundInfo())
    }

    private fun createForegroundInfo(): ForegroundInfo {
        val notification = NotificationCompat.Builder(
            appContext,
            SyncWorkerNotificationsModule.SYNC_CHANNEL_ID
        )
            .setSmallIcon(R.drawable.ic_binoculars_notification)
            .setContentTitle("Syncing")
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
//            .addAction(R.drawable.ic_binoculars, "Later", notifiedPendingIntent)
            .setAutoCancel(false)
            .build()


        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
            return ForegroundInfo(
                SyncWorkerNotificationsModule.SYNCING_NOTIFICATION_ID,
                notification
            )


        return ForegroundInfo(
            SyncWorkerNotificationsModule.SYNCING_NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )
    }

    companion object {
        const val SYNC_WORK_NAME = "MainSyncWork"

        /**
         * Expedited one time work to sync data on app startup
         */
        fun createSyncWorkRequest(expedited: Boolean, id: UUID = UUID.randomUUID()): OneTimeWorkRequest {

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            return OneTimeWorkRequestBuilder<SyncWorker>().run {
                if (expedited)
                    setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)

                setId(id)
                setConstraints(constraints)
                build()
            }

        }

    }

    @Module
    @InstallIn(ViewModelComponent::class)
    object SyncWorkerNotificationsModule {

        const val SYNC_CHANNEL_ID = "app_syncing_foreground_worker"
        const val SYNCING_NOTIFICATION_ID = 162


        @Provides
        @ViewModelScoped
        @IntoSet
        fun provideMainSyncingNotificationChannel() = NotificationChannelCompat.Builder(
            SYNC_CHANNEL_ID,
            NotificationManagerCompat.IMPORTANCE_LOW
        )
            .setName("Syncing")
//            .setDescription("todo set sync channel description")
            .setLightsEnabled(false)
            .setSound(null, null)
            .setShowBadge(false)
            .setVibrationEnabled(false)
            .build()
    }

}