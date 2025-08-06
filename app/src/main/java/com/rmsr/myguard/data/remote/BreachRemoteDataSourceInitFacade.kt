package com.rmsr.myguard.data.remote

import androidx.annotation.VisibleForTesting
import com.rmsr.myguard.analytics.AnalyticsHelper
import com.rmsr.myguard.data.database.dao.BreachDao
import com.rmsr.myguard.data.database.entity.BreachEntity
import com.rmsr.myguard.data.mapper.Mapper
import com.rmsr.myguard.data.preferences.AppStateData
import com.rmsr.myguard.data.preferences.MyGuardStatePref
import com.rmsr.myguard.data.remote.pojo_response.BreachResponse
import com.rmsr.myguard.data.remote.pojo_response.addedDateInstant
import com.rmsr.myguard.data.repository.ErrorHandleImpl
import com.rmsr.myguard.domain.utils.Syncable
import com.rmsr.myguard.utils.RxSchedulers
import com.rmsr.myguard.utils.component1
import com.rmsr.myguard.utils.component2
import com.rmsr.myguard.utils.onErrorHandleWith
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Single
import timber.log.Timber
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Optional
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject

open class BreachRemoteDataSourceInitFacade @Inject constructor(
    private val api: BreachesRemoteNoAuthDataSource,
    private val breachDao: BreachDao,
    private val breachMapper: Mapper<BreachResponse, BreachEntity>,
    private val fire: IFire,
    private val appStatePref: MyGuardStatePref,
    private val analytics: AnalyticsHelper,
    private val errorHandler: ErrorHandleImpl,
    private val rxSchedulers: RxSchedulers,
) : Syncable {

    protected val initStateReference: AtomicReference<ApisInitState> =
        AtomicReference(ApisInitState())

    override val id: String get() = "syncable_breaches_id"

    override fun sync(): Completable = refreshBreaches()

    fun initIfNot(): Completable {
        val initializedState = initStateReference.get()

        if (initializedState.isAllInit)
            return Completable.complete()

        val sequentialRequiredInitOperations = listOfNotNull(
            getEnsureUserSignedInCompletableOrNull(initializedState),
            getInitAppApisCompletableOrNull(initializedState)
        )

        return Completable.concatArray(
            *sequentialRequiredInitOperations.toTypedArray(),
        ).subscribeOn(rxSchedulers.io())
            .doOnComplete { Timber.d("initApiFire: done") }
            .doOnError { cause -> Timber.e(cause, "initApiFire: error") }
    }

    private fun getEnsureUserSignedInCompletableOrNull(initializedState: ApisInitState): Completable? {
        if (initializedState.isUserAuthenticated)
            return null

        return fire.ensureUserSignedIn().doOnComplete {
            initStateReference.updateAndGet { currState -> currState.copy(isUserAuthenticated = true) }
        }
    }


    private fun getInitAppApisCompletableOrNull(initializedState: ApisInitState): Completable? {
        if (initializedState.isTokensInitialized)
            return null

        return fire.initAppApis().doOnComplete {
            initStateReference.updateAndGet { currState -> currState.copy(isTokensInitialized = true) }
        }
    }

    fun refreshBreaches(): Completable {
        val syncEventAnalyticParams = linkedMapOf<String, Any>()
        syncEventAnalyticParams["sync_request_at"] = Instant.now().toString()
        Timber.i("refreshing breaches...")


        return appStatePref.appStateDataFlowable.firstOrError().map { it.breachesState }
            .mapOptional { breachState ->
                syncEventAnalyticParams["last_sync_at"] = breachState.lastSyncTime.toString()

                if (isSyncedRecently(breachState)) {
                    syncEventAnalyticParams["synced_recently"] = true
                    return@mapOptional Optional.empty()
                }

                syncEventAnalyticParams["synced_recently"] = false
                Optional.of(breachState)
            }

            .flatMapSingle { breachState ->
                api.getLatestBreach().subscribeOn(rxSchedulers.io())
                    .map { remoteBreachResponse -> breachState to remoteBreachResponse }
            }
            .flatMapSingle { (lastSyncedBreachState, remoteBreachResponse) ->

                return@flatMapSingle syncBreachesIfOutdated(
                    remoteBreachResponse,
                    lastSyncedBreachState
                ).doOnSuccess { updatedBreachState ->
                    updatedBreachState.latestKnownBreachName != lastSyncedBreachState.latestKnownBreachName

                    syncEventAnalyticParams["new_breach_found_name"] =
                        if (updatedBreachState.latestKnownBreachName != lastSyncedBreachState.latestKnownBreachName)
                            updatedBreachState.latestKnownBreachName
                        else
                            "null"
                }
            }
            .flatMapCompletable { newBreachState ->
                appStatePref.updateBreachState(newBreachState)
                    .doOnComplete {
                        Timber.v("Breaches state preference updated.")
                        syncEventAnalyticParams["breaches_synced_at"] = newBreachState.lastSyncTime.toString()
                    }
            }
            .doOnEvent { nullableException ->
                if (nullableException != null) {
                    Timber.e(nullableException, "Breaches sync failed")
                    if (nullableException.message != null)
                        syncEventAnalyticParams["sync_failed_error"] = nullableException.message.orEmpty()
                }

                analytics.logEvent("breaches_sync") {
                    for (param in syncEventAnalyticParams)
                        param(param.key, param.value)
                }
            }
            .onErrorHandleWith(errorHandler)

    }

    /**
     *
     * @return result state of Breaches after sync.
     */
    protected open fun syncBreachesIfOutdated(
        lastRemoteBreach: BreachResponse,
        lastSyncedBreachState: AppStateData.BreachesState
    ): Single<AppStateData.BreachesState> {
        val remoteAddedDateInstant = lastRemoteBreach.addedDateInstant
        val isBreachesUpToDate =
            lastSyncedBreachState.latestRemoteBreachAddedInstant == remoteAddedDateInstant

        if (isBreachesUpToDate) {
            val justLastSyncTimeUpdatedState =
                lastSyncedBreachState.copy(lastSyncTime = Instant.now())
            return Single.just(justLastSyncTimeUpdatedState)
        }

        val newSyncedBreachState = AppStateData.BreachesState(
            remoteAddedDateInstant,
            lastRemoteBreach.name,
            Instant.now()
        )
        return fetchAndUpdateBreaches().toSingleDefault(newSyncedBreachState)
    }

    protected open fun isSyncedRecently(breachesState: AppStateData.BreachesState): Boolean {
        val isHalfDayPassed =
            breachesState.lastSyncTime.until(Instant.now(), ChronoUnit.HALF_DAYS) > 0
        return !isHalfDayPassed
    }

    protected open fun fetchAndUpdateBreaches(): Completable {

        return api.getAllBreachesFromApi()
            .subscribeOn(rxSchedulers.io())
            .map { breachResponseList -> breachMapper.map(breachResponseList) }
            .flatMapCompletable { allBreaches -> insertBreaches(allBreaches) }
    }


    private fun insertBreaches(list: List<BreachEntity>): Completable {
        return Single.just(list)
            .timestamp()
            .map { (time, breaches) ->
                breaches.map { it.copy(createdTime = time) }
            }
            .flatMapCompletable { breachEntities ->
                breachDao.insert(breachEntities)
            }
    }


    @VisibleForTesting
    data class ApisInitState(
        val isUserAuthenticated: Boolean = false,
        val isTokensInitialized: Boolean = false,
        val isDataRefreshed: Boolean = true // FIXME: true until Remove, since sync is now delegated to BreachRepoImpl
    ) {
        val isAllInit: Boolean
            get() = isUserAuthenticated && isTokensInitialized && isDataRefreshed
    }


}

