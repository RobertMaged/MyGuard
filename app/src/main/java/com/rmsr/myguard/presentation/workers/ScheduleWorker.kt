package com.rmsr.myguard.presentation.workers

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.annotation.VisibleForTesting
import androidx.concurrent.futures.await
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.rxjava3.RxWorker
import androidx.work.workDataOf
import com.rmsr.myguard.R
import com.rmsr.myguard.analytics.AnalyticsHelper
import com.rmsr.myguard.domain.usecase.schedules.SchedulesScanUseCase
import com.rmsr.myguard.domain.utils.SyncManager
import dagger.Module
import dagger.Provides
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import dagger.hilt.android.scopes.ViewModelScoped
import dagger.multibindings.IntoSet
import io.reactivex.rxjava3.core.Maybe
import io.reactivex.rxjava3.core.Single
import kotlinx.coroutines.rx3.rxSingle
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaDuration


@HiltWorker
class ScheduleWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val scanUseCase: SchedulesScanUseCase,
    private val workManager: dagger.Lazy<WorkManager>,
    private val syncManager: SyncManager,
    private val analytics: AnalyticsHelper
) : RxWorker(appContext, workerParams) {

    private val timber
        get() = Timber.tag(TAG)

    private val scanEventAnalyticParams = linkedMapOf <String, Any>()

    @SuppressLint("RestrictedApi")
    override fun createWork(): Single<Result> {
        timber.i("starting Schedule Worker.")
        scanEventAnalyticParams["schedules_work_request_at"] = Instant.now().toString()

        return requestSync()
            .flatMap { isSyncSucceed ->
                scanEventAnalyticParams["sync_succeed"] = isSyncSucceed

                if (isSyncSucceed)
                    return@flatMap startSchedulesScan()

                timber.w("App syncing failed, going to stop ScheduleWorker with Retry result.")
                return@flatMap Single.just(Result.retry())
            }
            .doOnEvent { workResult, _ ->
                scanEventAnalyticParams["schedules_scan_succeed"] = workResult != null && workResult is Result.Success
            }
            .doFinally {
                scanEventAnalyticParams["schedules_work_finished_at"] = Instant.now().toString()

                analytics.logEvent("schedules_scan"){
                    for (p in scanEventAnalyticParams)
                        param(p.key, p.value)
                }
            }
    }


    private fun requestSync(): Single<Boolean> = rxSingle {
        timber.i("Requesting sync and waiting for success result.")

        val isSyncSucceed = withTimeoutOrNull(_SYNC_REQUEST_TIMEOUT_DURATION){
            syncManager.requestSyncAndAwaitResult()
        }

        scanEventAnalyticParams["sync_finished_within_timeout"] = (isSyncSucceed != null)

        if (isSyncSucceed == null)
            timber.w("Sync request TimeOut, syncing take more than %d minutes.", _SYNC_REQUEST_TIMEOUT_DURATION.inWholeMinutes)

        return@rxSingle isSyncSucceed ?: false
    }

    private fun startSchedulesScan(): Single<Result> = scanUseCase.invoke()

        .doOnSubscribe {
            timber.d("starting schedules scan.")
            scanEventAnalyticParams["schedules_scan_requested_at"] = Instant.now().toString()
        }

        //check done so send sessionId to NotifyWorker
        .flatMap { sessionId ->
            timber.d("scan done with sessionId: $sessionId.")
            scanEventAnalyticParams["schedules_scan_session"] = sessionId.toLong()

            enqueueNotifyWorker(sessionId.value)
            return@flatMap Maybe.just(Result.success(workDataOf("SESSION_ID" to sessionId.value)))
        }


        .onErrorReturn { error ->
            timber.e(error, "scan interrupted with some error.")
            Result.retry()
        }

        .doOnComplete {
            timber.v("scan done with NO sessionId: No Schedules saved.")
            scanEventAnalyticParams["schedules_scan_empty"] = true
        }
        //this means no Schedules is saved, so no check session created.
        .defaultIfEmpty(Result.success())


    private fun enqueueNotifyWorker(sessionId: Long) {
        timber.d("Creating NotifiedWorker.")
        val notifyWorker = NotifiedWorker.createOneTimeWork(sessionId = sessionId)

        workManager.get()
            .enqueueUniqueWork("notify", ExistingWorkPolicy.KEEP, notifyWorker)
    }

    override fun getForegroundInfo(): Single<ForegroundInfo> {
        return Single.just(createForegroundInfo())
    }

    private fun createForegroundInfo(): ForegroundInfo {
        val notification = NotificationCompat.Builder(
            appContext,
            ScheduleWorkerNotificationsModule.CHECK_CHANNEL_ID
        )
            .setSmallIcon(R.drawable.ic_binoculars_notification)
            .setContentTitle("Syncing Schedules")
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
//            .addAction(R.drawable.ic_binoculars, "Later", notifiedPendingIntent)
            .setAutoCancel(false)
            .build()


        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
            return ForegroundInfo(
                ScheduleWorkerNotificationsModule.CHECKING_NOTIFICATION_ID,
                notification
            )


        return ForegroundInfo(
            ScheduleWorkerNotificationsModule.CHECKING_NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )
    }


    @Module
    @InstallIn(ViewModelComponent::class)
    object ScheduleWorkerNotificationsModule {

        const val CHECK_CHANNEL_ID = "schedules_checking_foreground_worker"
        const val CHECKING_NOTIFICATION_ID = 139

        @Provides
        @ViewModelScoped
        @IntoSet
        fun provideSchedulesCheckingNotificationChannel() = NotificationChannelCompat.Builder(
            CHECK_CHANNEL_ID,
            NotificationManagerCompat.IMPORTANCE_LOW
        )
            .setGroup(SchedulesChannelsModule.SCHEDULES_GROUP_CHANNEL_ID)
            .setName("Schedules Checking")
//            .setDescription("todo set sync channel description")
            .setLightsEnabled(false)
            .setSound(null, null)
            .setShowBadge(false)
            .setVibrationEnabled(false)
            .build()
    }

    companion object {
        private const val TAG = "ScheduleWorker"
        const val DEFAULT_INTERVAL_IN_DAYS = 4L
        const val SCHEDULE_WORKER_UNIQUE_NAME = "periodicLoopWork"
        val _SYNC_REQUEST_TIMEOUT_DURATION = 3.minutes
        private val constraints
            get() = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()


        fun enqueuePeriodicWorkRequestCancelingCurrentIfExist(
            workManager: WorkManager,
            repeatInterval: Long = DEFAULT_INTERVAL_IN_DAYS,
            repeatIntervalTimeUnit: TimeUnit = TimeUnit.DAYS,
        ): PeriodicWorkRequest {

            val schedulesPeriodicWorker =
                createPeriodicScheduleWorkerRequest(repeatInterval, repeatIntervalTimeUnit)

            workManager.enqueueUniquePeriodicWork(
                SCHEDULE_WORKER_UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
                schedulesPeriodicWorker
            )

            return schedulesPeriodicWorker
        }

        suspend fun updateWorkerInterval(
            workManager: WorkManager,
            repeatInterval: Long,
            repeatIntervalTimeUnit: TimeUnit,
        ): PeriodicWorkRequest {

            val schedulesWorkInfoList =
                workManager.getWorkInfosForUniqueWork(SCHEDULE_WORKER_UNIQUE_NAME).await()

            val schedulesWorkerInfoId = schedulesWorkInfoList.singleOrNull()?.id

            checkNotNull(schedulesWorkerInfoId) {
                "Schedules worker should be enqueued first before updated."
            }

            val updatedSchedulesWorker = updatedPeriodicScheduleWorkerRequest(
                schedulesWorkerInfoId,
                repeatInterval,
                repeatIntervalTimeUnit
            )

            workManager.updateWork(updatedSchedulesWorker)

            return updatedSchedulesWorker
        }

        @VisibleForTesting
        fun updatedPeriodicScheduleWorkerRequest(
            workerId: UUID,
            repeatInterval: Long = DEFAULT_INTERVAL_IN_DAYS,
            repeatIntervalTimeUnit: TimeUnit = TimeUnit.DAYS,
        ): PeriodicWorkRequest = PeriodicWorkRequestBuilder<ScheduleWorker>(
            repeatInterval,
            repeatIntervalTimeUnit
        ).apply {
            setId(workerId)
            setConstraints(constraints)
            addTag("periodicLoop")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                setBackoffCriteria(BackoffPolicy.LINEAR, 3.hours.toJavaDuration())
        }.build()


        @VisibleForTesting
        fun createPeriodicScheduleWorkerRequest(
            repeatInterval: Long = DEFAULT_INTERVAL_IN_DAYS,
            repeatIntervalTimeUnit: TimeUnit = TimeUnit.DAYS,
        ): PeriodicWorkRequest = PeriodicWorkRequestBuilder<ScheduleWorker>(
            repeatInterval,
            repeatIntervalTimeUnit
        ).apply {
            setInitialDelay(repeatInterval, repeatIntervalTimeUnit)
            setConstraints(constraints)
            addTag("periodicLoop")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                setBackoffCriteria(BackoffPolicy.LINEAR, 3.hours.toJavaDuration())
        }.build()


    }
}