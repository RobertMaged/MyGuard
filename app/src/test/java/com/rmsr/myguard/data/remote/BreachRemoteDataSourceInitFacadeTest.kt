package com.rmsr.myguard.data.remote

import com.google.common.truth.Truth.assertThat
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.rmsr.myguard.data.database.FakeBreachDao
import com.rmsr.myguard.data.mapper.BreachResponseMapper
import com.rmsr.myguard.data.preferences.AppStateData
import com.rmsr.myguard.data.preferences.MyGuardStatePref
import com.rmsr.myguard.data.preferences.NEVER_UPDATED_STATE
import com.rmsr.myguard.data.remote.pojo_response.BreachResponse
import com.rmsr.myguard.data.remote.pojo_response.addedDateInstant
import com.rmsr.myguard.domain.entity.errors.ErrorEntity
import com.rmsr.myguard.domain.utils.Syncable
import com.rmsr.myguard.utils.RxTestSchedulers
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import io.mockk.verifyOrder
import io.mockk.verifySequence
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Flowable
import io.reactivex.rxjava3.core.Single
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.temporal.ChronoUnit

class BreachRemoteDataSourceInitFacadeTest {

    @get:Rule
    var rxSchedulers = RxTestSchedulers()

    private val responseMapper = BreachResponseMapper()
    private lateinit var fire: IFire
    private lateinit var breachRemoteSource: FakeBreachRemoteDataSource
    private lateinit var breachDao: FakeBreachDao
    private lateinit var appStatePrefs: MyGuardStatePref
    private lateinit var apiFacade: VisibleBreachRemoteInitFacade

    private val breachesResponses = Gson().fromJson<List<BreachResponse>>(
        loadJson("all_breaches"),
        object : TypeToken<List<BreachResponse>>() {}.type
    ).take(10)

    @Before
    fun startUp() {
        fire = mockk()
        breachRemoteSource = spyk(FakeBreachRemoteDataSource(breachesResponses))
        breachDao = spyk(FakeBreachDao())
        appStatePrefs = mockk {
            every { appStateDataFlowable } returns Flowable.just(AppStateData.NEVER_UPDATED_STATE)
            every { updateBreachState(any()) } returns Completable.complete()
        }

        apiFacade = spyk(
            VisibleBreachRemoteInitFacade(
                breachRemoteSource,
                breachDao,
                responseMapper,
                fire,
                appStatePrefs,
                rxSchedulers
            )
        )
    }


    @Test
    fun `initIfNot should complete when all states are initialized`() {
        // Given
        apiFacade.initState = BreachRemoteDataSourceInitFacade.ApisInitState(
            isUserAuthenticated = true,
            isTokensInitialized = true,
        )


        // When
        val testObserver = apiFacade.initIfNot().test()

        // Then
        testObserver.assertNoErrors().assertComplete()
        verify(exactly = 0) { fire.ensureUserSignedIn() }
        verify(exactly = 0) { fire.initAppApis() }
    }

    @Test
    fun `initIfNot should initialize user authentication when not authenticated`() {
        // Given
        apiFacade.initState = BreachRemoteDataSourceInitFacade.ApisInitState(
            isUserAuthenticated = false,
            isTokensInitialized = true,
        )


        every { fire.ensureUserSignedIn() } returns Completable.complete()

        // When
        val testObserver = apiFacade.initIfNot().test()

        // Then
        testObserver.assertComplete()
        verify(exactly = 1) { fire.ensureUserSignedIn() }
        verify(exactly = 0) { fire.initAppApis() }
    }

    @Test
    fun `initIfNot should initialize tokens when not initialized`() {
        // Given
        apiFacade.initState = BreachRemoteDataSourceInitFacade.ApisInitState(
            isUserAuthenticated = true,
            isTokensInitialized = false,
        )


        every { fire.initAppApis() } returns Completable.complete()

        // When
        val testObserver = apiFacade.initIfNot().test()

        // Then
        testObserver.assertNoErrors().assertComplete()
        verify(exactly = 0) { fire.ensureUserSignedIn() }
        verify(exactly = 1) { fire.initAppApis() }
    }


    @Test
    fun `initIfNot should initialize both user authentication and tokens when both are not initialized`() {
        // Given
        apiFacade.initState = BreachRemoteDataSourceInitFacade.ApisInitState(
            isUserAuthenticated = false,
            isTokensInitialized = false,
        )


        every { fire.ensureUserSignedIn() } returns Completable.complete()
        every { fire.initAppApis() } returns Completable.complete()

        // When
        val testObserver = apiFacade.initIfNot().test()

        // Then
        testObserver.assertNoErrors().assertComplete()
        verify(exactly = 1) { fire.ensureUserSignedIn() }
        verify(exactly = 1) { fire.initAppApis() }
    }

    @Test
    fun `initIfNot should fail when user authentication fails`() {
        // Given
        apiFacade.initState = BreachRemoteDataSourceInitFacade.ApisInitState(
            isUserAuthenticated = false,
            isTokensInitialized = true,
        )


        every { fire.ensureUserSignedIn() } returns Completable.error(IllegalStateException("Authentication failed"))

        // When
        val testObserver = apiFacade.initIfNot().test()

        // Then
        testObserver.assertError(IllegalStateException::class.java)
        verify(exactly = 1) { fire.ensureUserSignedIn() }
        verify(exactly = 0) { fire.initAppApis() }
    }

    @Test
    fun `initIfNot should fail when api tokens initialization fails`() {
        // Given
        apiFacade.initState = BreachRemoteDataSourceInitFacade.ApisInitState(
            isUserAuthenticated = true,
            isTokensInitialized = false,
        )


        every { fire.initAppApis() } returns Completable.error(IllegalArgumentException("failed to extract tokens"))

        // When
        val testObserver = apiFacade.initIfNot().test()

        // Then
        testObserver.assertError(IllegalArgumentException::class.java)

        verify(exactly = 0) { fire.ensureUserSignedIn() }
        verify(exactly = 1) { fire.initAppApis() }
    }

    @Test
    fun `refreshBreaches should be called when syncable call sync`(){
        val syncable: Syncable = apiFacade

        syncable.sync()

        verify(exactly = 1) { apiFacade.refreshBreaches() }

    }

    @Test
    fun `refreshBreaches should fetch and insert breaches successfully`() {

        // When
        val testObserver = apiFacade.refreshBreaches().test()

        // Then
        testObserver.assertNoErrors().assertComplete()


        verifySequence {
            appStatePrefs.appStateDataFlowable
            breachRemoteSource.getLatestBreach()
            breachRemoteSource.getAllBreachesFromApi()
            breachDao.insert(any())
            appStatePrefs.updateBreachState(any())
        }
    }

    @Test
    fun `refreshBreaches shouldn't fetch if breaches synced recently`() {

        every { apiFacade.isSyncedRecently(any()) } returns true


        apiFacade.refreshBreaches().test().assertComplete()


        verify(inverse = true) {
            breachRemoteSource.getLatestBreach()
            apiFacade.syncBreachesIfOutdated(any(), any())
            appStatePrefs.updateBreachState(any())
        }
    }

    @Test
    fun `refreshBreaches should fetch if breaches not synced recently`() {
        every { appStatePrefs.appStateDataFlowable } returns Flowable.just(AppStateData.NEVER_UPDATED_STATE)
        every { apiFacade.isSyncedRecently(AppStateData.NEVER_UPDATED_STATE.breachesState) } returns false


        apiFacade.refreshBreaches().test().assertComplete()


        verify {
            breachRemoteSource.getLatestBreach()
            apiFacade.syncBreachesIfOutdated(any(), any())
            appStatePrefs.updateBreachState(any())
        }
    }

    @Test
    fun `isSyncedRecently should return false if breaches not synced within the past 12 hours`() {

        val now = Instant.now()
        val max = Instant.MAX

        // millis after cause isSyncedRecently itself create Instant.now() so some millis will pass in initializations.
        val millisAfterTime = AppStateData.BreachesState(
            latestRemoteBreachAddedInstant = max, latestKnownBreachName = "",
            lastSyncTime = now.minus(12, ChronoUnit.HOURS)
        )
        val hoursAfterTime = AppStateData.BreachesState(
            latestRemoteBreachAddedInstant = max, latestKnownBreachName = "",
            lastSyncTime = now.minus(24, ChronoUnit.HOURS)
        )
        val daysAfterTime = AppStateData.BreachesState(
            latestRemoteBreachAddedInstant = max, latestKnownBreachName = "",
            lastSyncTime = now.minus(4, ChronoUnit.DAYS)
        )

        assertThat(apiFacade.isSyncedRecently(millisAfterTime)).isFalse()
        assertThat(apiFacade.isSyncedRecently(hoursAfterTime)).isFalse()
        assertThat(apiFacade.isSyncedRecently(daysAfterTime)).isFalse()

    }

    @Test
    fun `isSyncedRecently should return true if breaches is synced within the past 12 hours`() {

        val now = Instant.now()
        val max = Instant.MAX

        val secondsUntilTime = AppStateData.BreachesState(
            latestRemoteBreachAddedInstant = max, latestKnownBreachName = "",
            lastSyncTime = now.minus(11, ChronoUnit.HOURS)
                .minus(59, ChronoUnit.MINUTES)
        )
        val hoursUntilTime = AppStateData.BreachesState(
            latestRemoteBreachAddedInstant = max, latestKnownBreachName = "",
            lastSyncTime = now.minus(6, ChronoUnit.HOURS)
        )
        val justSyncedNow = AppStateData.BreachesState(
            latestRemoteBreachAddedInstant = max, latestKnownBreachName = "",
            lastSyncTime = now
        )

        assertThat(apiFacade.isSyncedRecently(secondsUntilTime)).isTrue()
        assertThat(apiFacade.isSyncedRecently(hoursUntilTime)).isTrue()
        assertThat(apiFacade.isSyncedRecently(justSyncedNow)).isTrue()

    }

    @Test
    fun `refreshBreaches should update data when new remote breach available`() {
        val now = Instant.now()
        breachRemoteSource.remoteLatestBreach = BreachResponse(
            name = "new-breach-name", addedDate = now.toString()
        )
        val currBreachesState = AppStateData.BreachesState(
            latestRemoteBreachAddedInstant = now.minus(2, ChronoUnit.HOURS),
            latestKnownBreachName = "curr-breach-name",
            lastSyncTime = now
        )

        val currAppState = AppStateData.NEVER_UPDATED_STATE.copy(breachesState = currBreachesState)

        every { appStatePrefs.appStateDataFlowable } returns Flowable.just(currAppState)

        every { apiFacade.isSyncedRecently(any()) } returns false

        every { breachRemoteSource.getAllBreachesFromApi() } returns Single.just(
            listOf(
                breachRemoteSource.remoteLatestBreach
            )
        )

        apiFacade.refreshBreaches()
            .test()
            .assertComplete()

        verify {
            breachRemoteSource.getLatestBreach()
            apiFacade.fetchAndUpdateBreaches()
            breachDao.insert(any())
        }


        assertThat(
            breachDao.getBreachByName("new-breach-name")?.copy(createdTime = 0)
        ).isEqualTo(
            responseMapper.map(breachRemoteSource.remoteLatestBreach)
        )

    }

    @Test
    fun `refreshBreaches should not update data when remote breach is already synced `() {
        val now = Instant.now()
        breachRemoteSource.remoteLatestBreach = BreachResponse(
            name = "last-remote-breach-available", addedDate = now.toString()
        )
        val currBreachesState = AppStateData.BreachesState(
            latestRemoteBreachAddedInstant = now,
            latestKnownBreachName = "last-remote-breach-available",
            lastSyncTime = now
        )

        val currAppState = AppStateData.NEVER_UPDATED_STATE.copy(breachesState = currBreachesState)

        every { appStatePrefs.appStateDataFlowable } returns Flowable.just(currAppState)

        every { apiFacade.isSyncedRecently(any()) } returns false
//
//        every { breachRemoteSource.getAllBreachesFromApi() } returns Single.just(
//            listOf(
//                breachRemoteSource.remoteLatestBreach
//            )
//        )

        apiFacade.refreshBreaches()
            .test()
            .assertComplete()

        verifyOrder {
            breachRemoteSource.getLatestBreach()
            apiFacade.syncBreachesIfOutdated(any(), any())
        }
        verify(inverse = true) {
            apiFacade.fetchAndUpdateBreaches()
            breachDao.insert(any())
        }

    }

    @Test
    fun `refreshBreaches should not update sync state when breaches recently synced`() {
        every { apiFacade.isSyncedRecently(any()) } returns true andThen false

        apiFacade.refreshBreaches().test().assertComplete()
        verify(inverse = true) { appStatePrefs.updateBreachState(any()) }

        apiFacade.refreshBreaches().test().assertComplete()
        verify(exactly = 1) { appStatePrefs.updateBreachState(any()) }

    }


    @Test
    fun `syncBreachesIfOutdated should not fetchAndUpdateBreaches and return breaches state with only sync time updated when no new updates found`() {

        val remoteLatestBreachResponse = breachRemoteSource.remoteLatestBreach
        val breachesSyncState = AppStateData.BreachesState(
            latestRemoteBreachAddedInstant = remoteLatestBreachResponse.addedDateInstant,
            latestKnownBreachName = "this should be same as remote last breach name, but this for testing only sync time change",
            lastSyncTime = Instant.now().minus(12, ChronoUnit.HOURS)
        )

        val resultBreachesState = apiFacade.syncBreachesIfOutdated(
            remoteLatestBreachResponse,
            breachesSyncState
        ).test()

        verify(inverse = true) { apiFacade.fetchAndUpdateBreaches() }

        val updatedBreachState = resultBreachesState.assertNoErrors().assertComplete()
            .values().single()

        assertThat(updatedBreachState.latestKnownBreachName).isEqualTo(
            "this should be same as remote last breach name, but this for testing only sync time change"
        )
        assertThat(updatedBreachState.latestRemoteBreachAddedInstant).isEqualTo(
            remoteLatestBreachResponse.addedDateInstant
        )
        assertThat(updatedBreachState.lastSyncTime)
            .isAtLeast(Instant.now().minusSeconds(3))
    }

    @Test
    fun `syncBreachesIfOutdated should call fetchAndUpdateBreaches and return breaches state fully updated when new remote updates found`() {

        val remoteLatestBreachResponse = breachRemoteSource.remoteLatestBreach
        val breachesSyncState = AppStateData.BreachesState(
            latestRemoteBreachAddedInstant = Instant.now().minus(4, ChronoUnit.DAYS),
            latestKnownBreachName = "current outdated breach name",
            lastSyncTime = Instant.now().minus(12, ChronoUnit.HOURS)
        )

        val resultBreachesState = apiFacade.syncBreachesIfOutdated(
            remoteLatestBreachResponse,
            breachesSyncState
        ).test()

        verify(exactly = 1) { apiFacade.fetchAndUpdateBreaches() }

        val updatedBreachState = resultBreachesState.assertNoErrors().assertComplete()
            .values().single()

        assertThat(updatedBreachState.latestKnownBreachName).isEqualTo(
            remoteLatestBreachResponse.name
        )
        assertThat(updatedBreachState.latestRemoteBreachAddedInstant).isEqualTo(
            remoteLatestBreachResponse.addedDateInstant
        )
        assertThat(updatedBreachState.lastSyncTime)
            .isAtLeast(Instant.now().minusSeconds(3))
    }


    @Test
    fun `refreshBreaches - network error`() {

        every {
            breachRemoteSource.getLatestBreach()
        } returns Single.error(ErrorEntity.NetworkError.NoInternetConnection())


        apiFacade.refreshBreaches()
            .test()
            .assertNotComplete()
            .assertError(ErrorEntity.NetworkError.NoInternetConnection::class.java)
    }

    @Test
    fun `refreshBreaches - unknown error`() {

        every { breachRemoteSource.getLatestBreach() } returns Single.error(RuntimeException("Unknown error"))

        apiFacade.refreshBreaches()
            .test()
            .assertNotComplete()
            .assertError(ErrorEntity.UnKnownError::class.java)
    }


    @Test
    fun `refreshBreaches should handle failure when fetching all breaches`() {
        // Given
        every { appStatePrefs.appStateDataFlowable } returns Flowable.just(AppStateData.NEVER_UPDATED_STATE)

        every { breachRemoteSource.getAllBreachesFromApi() } returns Single.error(IOException("Fetching breaches failed"))

        // When
        val testObserver = apiFacade.refreshBreaches().test()

        // Then
        testObserver.assertError(ErrorEntity.UnKnownError::class.java)
    }

    @Test
    fun `refreshBreaches should handle failure when inserting breaches`() {
        // Given
        every { appStatePrefs.appStateDataFlowable } returns Flowable.just(AppStateData.NEVER_UPDATED_STATE)
        every { breachDao.insert(any()) } returns Completable.error(IOException("Insertion failed"))

        // When
        val testObserver = apiFacade.refreshBreaches().test()

        // Then
        testObserver.assertError(ErrorEntity.UnKnownError::class.java)
    }

    @Test
    fun `refreshBreaches should handle failure when updating latest breach state`() {
        // Given
        every { appStatePrefs.appStateDataFlowable } returns Flowable.just(AppStateData.NEVER_UPDATED_STATE)
        every { appStatePrefs.updateBreachState(any()) } returns Completable.error(IOException("Update failed"))

        // When
        val testObserver = apiFacade.refreshBreaches().test()

        // Then
        testObserver.assertError(ErrorEntity.UnKnownError::class.java)
    }


    @Test
    fun `refreshBreaches should not gets HttpException to handle it`() {

        every { breachRemoteSource.getLatestBreach() } returns Single.error(
            HttpException(
                Response.error<String>(
                    503,
                    "Service error".toResponseBody("application/json".toMediaType())
                )
            )
        )

        apiFacade.refreshBreaches().test().assertError(IllegalStateException::class.java)
    }


    companion object {

        private fun loadJson(
            fileName: String,
            path: String = "src/test/java/com/rmsr/myguard/data/remote/responses/json"
        ): String = File("$path/$fileName.json").readText()
    }

}
