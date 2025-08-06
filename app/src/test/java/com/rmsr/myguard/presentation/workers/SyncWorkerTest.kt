package com.rmsr.myguard.presentation.workers
/*
import org.junit.Assert.*

class SyncWorkerTest{


}

@RunWith(RobolectricTestRunner::class)
class SyncWorkerTest {
    private lateinit var worker: SyncWorker
    private lateinit var rxSchedulers: RxSchedulers
    private lateinit var appState: MyAppStatePref
    private lateinit var syncable1: Syncable
    private lateinit var syncable2: Syncable
    private lateinit var analytics: AnalyticsHelper


    @Before
    fun setUp() {
        rxSchedulers = mockk {
            every { io() } returns Schedulers.trampoline()
        }
        appState = mockk()
        syncable1 = mockk()
        syncable2 = mockk()
        analytics = mockk(relaxed = true)

        worker = TestListenableWorkerBuilder<SyncWorker>(RuntimeEnvironment.application)
            .setWorkerFactory(HiltTestWorkerFactory())
            .build() as SyncWorker

        every { worker.rxSchedulers } returns rxSchedulers
        every { worker.appState } returns appState
        every { worker.syncable } returns setOf(syncable1, syncable2)
        every { worker.analytics } returns analytics
    }

    @Test
    fun `createWork should sync only components that need syncing`() {
        // Given
        every { syncable1.syncerId } returns "syncable1"
        every { syncable2.syncerId } returns "syncable2"
        every { syncable1.shouldSync() } returns Single.just(true)
        every { syncable2.shouldSync() } returns Single.just(false)
        every { syncable1.sync() } returns Completable.complete()
        every { appState.updateLastSyncTime(any()) } returns Completable.complete()

        // When
        val result = worker.createWork().blockingGet()

        // Then
        assert(result is ListenableWorker.Result.Success)
        verify(exactly = 1) { syncable1.sync() }
        verify(exactly = 0) { syncable2.sync() }
        verify(exactly = 1) { appState.updateLastSyncTime("syncable1") }
        verify(exactly = 0) { appState.updateLastSyncTime("syncable2") }
        verify { analytics.logEvent("main_sync_started", any()) }
        verify { analytics.logEvent("main_sync_successful") }
    }

    @Test
    fun `createWork should handle errors and return retry`() {
        // Given
        every { syncable1.syncerId } returns "syncable1"
        every { syncable1.shouldSync() } returns Single.just(true)
        every { syncable1.sync() } returns Completable.error(RuntimeException("Sync failed"))

        // When
        val result = worker.createWork().blockingGet()

        // Then
        assert(result is ListenableWorker.Result.Retry)
        verify(exactly = 1) { syncable1.sync() }
        verify(exactly = 0) { appState.updateLastSyncTime(any()) }
        verify { analytics.logEvent("main_sync_started", any()) }
        verify { analytics.logEvent("main_sync_failed") }
    }

    @Test
    fun `createWork should not sync when no components need syncing`() {
        // Given
        every { syncable1.shouldSync() } returns Single.just(false)
        every { syncable2.shouldSync() } returns Single.just(false)

        // When
        val result = worker.createWork().blockingGet()

        // Then
        assert(result is ListenableWorker.Result.Success)
        verify(exactly = 0) { syncable1.sync() }
        verify(exactly = 0) { syncable2.sync() }
        verify(exactly = 0) { appState.updateLastSyncTime(any()) }
        verify { analytics.logEvent("main_sync_started", any()) }
        verify { analytics.logEvent("main_sync_successful") }
    }
}

 */