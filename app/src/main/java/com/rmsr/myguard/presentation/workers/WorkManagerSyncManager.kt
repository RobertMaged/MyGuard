package com.rmsr.myguard.presentation.workers

import androidx.work.ExistingWorkPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import com.rmsr.myguard.domain.utils.SyncManager
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [SyncManager] backed by [WorkInfo] from [WorkManager]
 */
class WorkManagerSyncManager @Inject constructor(
    private val workManager: WorkManager
) : SyncManager {

    private val syncWorkerWorkInfosFlow =
        workManager.getWorkInfosForUniqueWorkFlow(SyncWorker.SYNC_WORK_NAME)
            .conflate()

    override val isSyncingFlow: Flow<Boolean> = syncWorkerWorkInfosFlow.map(List<WorkInfo>::anyRunning)

    override fun requestSync(expedited: Boolean){
        val syncRequest = SyncWorker.createSyncWorkRequest(expedited)
        // ensure only one sync worker runs at any time
        workManager.enqueueUniqueWork(
            SyncWorker.SYNC_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            syncRequest,
        )
    }

    override suspend fun requestSyncAndAwaitResult(expedited: Boolean): Boolean {
        // ensure only one sync worker runs at any time
        workManager.enqueueUniqueWork(
            SyncWorker.SYNC_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            SyncWorker.createSyncWorkRequest(expedited),
        ).await()

        // only one work info should be exist/updated because SyncWorker KEEPing policy
        val syncWorkerResult = syncWorkerWorkInfosFlow.dropWhile(List<WorkInfo>::anyRunningOrEnqueued)
            .map { it.single() }
            .map { it.state == WorkInfo.State.SUCCEEDED }
            .firstOrNull()

        return syncWorkerResult ?: false
    }

}

private fun List<WorkInfo>.anyRunning() = any { it.state == WorkInfo.State.RUNNING }
private fun List<WorkInfo>.anyRunningOrEnqueued() = any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }

@Module
@InstallIn(SingletonComponent::class)
abstract class SyncManagerModule {

    @Binds
    @Singleton
    abstract fun bindWorkManagerSyncManger(
        manager: WorkManagerSyncManager
    ): SyncManager

}