package com.rmsr.myguard.presentation.workers

import android.content.Context
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.concurrent.futures.await
import androidx.hilt.work.HiltWorkerFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.filters.MediumTest
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.await
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.google.common.truth.Truth.assertThat
import com.rmsr.myguard.RxJavaSchedulersRule
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@MediumTest
@HiltAndroidTest
class ScheduleWorkerTest {

    @get:Rule(order = 0)
    var hiltTestRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    var instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule(order = 2)
    var rxJavaSchedulersRule = RxJavaSchedulersRule()

    private lateinit var context: Context

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var workManager: WorkManager

    @Before
    fun setUp() {
        hiltTestRule.inject()
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    @Ignore
    fun scheduleWorkReturnSuccess() {
        val resultData = workDataOf("new_leaks_titles" to emptyArray<String>())
        val worker =
            TestListenableWorkerBuilder<ScheduleWorker>(context, inputData = resultData)
                .setWorkerFactory(workerFactory)
                .build()



        worker.createWork().test().assertNoErrors().assertValue(ListenableWorker.Result.retry())
    }

    @Test
    fun testPeriodicWithConstraints() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        val request =
            PeriodicWorkRequestBuilder<ScheduleWorker>(1, TimeUnit.DAYS)
                //.setInitialDelay(repeatInterval, repeatIntervalTimeUnit)
                .setConstraints(constraints)
                .addTag("periodicLoop")
                .build()

        val testDriver = WorkManagerTestInitHelper.getTestDriver(context)


        workManager.enqueue(request).result.get()

        testDriver?.setAllConstraintsMet(request.id)
        testDriver?.setInitialDelayMet(request.id)

        val workInfo = workManager.getWorkInfoById(request.id).get()
        val output = workInfo?.outputData
    }

    @Test
    fun test_enqueuePeriodicWorkRequestCancelingCurrentIfExist_createAndReplace_oldWorkers() = runTest {
        val scheduleWorkerRequest = ScheduleWorker.createPeriodicScheduleWorkerRequest()

        assertThat(workManager.getWorkInfoById(scheduleWorkerRequest.id).await()).isNull()

        workManager.enqueueUniquePeriodicWork(
            ScheduleWorker.SCHEDULE_WORKER_UNIQUE_NAME,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            scheduleWorkerRequest
        ).await()

        val newEnqueuedScheduleWorkerRequest =
            ScheduleWorker.enqueuePeriodicWorkRequestCancelingCurrentIfExist(workManager)

        val workersInfo = workManager.getWorkInfosForUniqueWork(ScheduleWorker.SCHEDULE_WORKER_UNIQUE_NAME)
            .await()

        assertThat(workersInfo.size).isEqualTo(1)

        val schedulesWorkInfo = workersInfo.single()
        assertThat(schedulesWorkInfo.generation).isEqualTo(0)
        assertThat(schedulesWorkInfo.id).isNotEqualTo(scheduleWorkerRequest.id)
        assertThat(schedulesWorkInfo.id).isEqualTo(newEnqueuedScheduleWorkerRequest.id)
    }

    @Test
    fun test_updateWorkerInterval_should_update_oldWorker() = runTest {
        val scheduleWorkerRequest = ScheduleWorker.createPeriodicScheduleWorkerRequest()

        assertThat(workManager.getWorkInfoById(scheduleWorkerRequest.id).await()).isNull()

        workManager.enqueueUniquePeriodicWork(
            ScheduleWorker.SCHEDULE_WORKER_UNIQUE_NAME,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            scheduleWorkerRequest
        ).await()

        val newUpdatedScheduleWorkerRequest =
            ScheduleWorker.updateWorkerInterval(
                workManager = workManager,
                repeatInterval = ScheduleWorker.DEFAULT_INTERVAL_IN_DAYS,
                repeatIntervalTimeUnit = TimeUnit.DAYS
            )

        assertThat(scheduleWorkerRequest.id).isEqualTo(newUpdatedScheduleWorkerRequest.id)

        val workersInfo = workManager.getWorkInfosForUniqueWork(ScheduleWorker.SCHEDULE_WORKER_UNIQUE_NAME)
            .await()

        assertThat(workersInfo.size).isEqualTo(1)

        val schedulesWorkInfo = workersInfo.single()
        assertThat(schedulesWorkInfo.generation).isEqualTo(scheduleWorkerRequest.workSpec.generation + 1)
        assertThat(schedulesWorkInfo.id).isEqualTo(scheduleWorkerRequest.id)
        assertThat(schedulesWorkInfo.id).isEqualTo(newUpdatedScheduleWorkerRequest.id)
    }

    @Test
    fun test_updateWorkerInterval_should_update_oldWorker_with_new_timeInterval() = runTest {
        val scheduleWorkerRequest = ScheduleWorker.createPeriodicScheduleWorkerRequest(
            repeatInterval = 2,
            repeatIntervalTimeUnit = TimeUnit.DAYS
        )

        assertThat(workManager.getWorkInfoById(scheduleWorkerRequest.id).await()).isNull()

        workManager.enqueueUniquePeriodicWork(
            ScheduleWorker.SCHEDULE_WORKER_UNIQUE_NAME,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            scheduleWorkerRequest
        ).await()

        val newUpdatedScheduleWorkerRequest =
            ScheduleWorker.updateWorkerInterval(workManager,repeatInterval = 3,
                repeatIntervalTimeUnit = TimeUnit.DAYS
            )

        assertThat(newUpdatedScheduleWorkerRequest.workSpec.intervalDuration).isNotEqualTo(scheduleWorkerRequest.workSpec.intervalDuration)

        val workersInfo = workManager.getWorkInfosForUniqueWork(ScheduleWorker.SCHEDULE_WORKER_UNIQUE_NAME)
            .await()

        assertThat(workersInfo.size).isEqualTo(1)

        val schedulesWorkInfo = workersInfo.single()
        assertThat(schedulesWorkInfo.generation).isEqualTo(scheduleWorkerRequest.workSpec.generation + 1)
        assertThat(schedulesWorkInfo.id).isEqualTo(scheduleWorkerRequest.id)
        assertThat(schedulesWorkInfo.id).isEqualTo(newUpdatedScheduleWorkerRequest.id)
    }
}
