@file:OptIn(ExperimentalCoroutinesApi::class, ExperimentalCoroutinesApi::class)

package com.rmsr.myguard.data.preferences

import android.annotation.SuppressLint
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.rxjava3.RxDataStore
import com.rmsr.myguard.utils.RxSchedulers
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Single
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.rx3.asCoroutineDispatcher
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

private object PrefKey {
    val LATEST_BREACH_ADDED_DATETIME_IN_SECONDS = longPreferencesKey("last_breach_added_date")
    val LATEST_BREACH_NAME = stringPreferencesKey("last_breach_added_name")
    val LAST_BREACHES_SYNC_TIMESTAMP = longPreferencesKey("last_breaches_sync_timestamp")
    val APP_TOKENS_VERSION = intPreferencesKey("tokens_version")
    val LAST_TOKENS_SYNC_TIMESTAMP = longPreferencesKey("last_tokens_sync_timestamp")
    val LAST_APP_SYNC_TIMESTAMP = longPreferencesKey("last_app_sync_timestamp")
}

fun interface PrefAppMainSyncTimeUpdater {
    fun updateLastAppSyncToNow(): Completable
}

@Singleton
class MyGuardStatePref @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    rxSchedulers: RxSchedulers
) : PrefAppMainSyncTimeUpdater {

    @SuppressLint("RestrictedApi")
    private val rxDataStore = RxDataStore.create(
        dataStore,
        CoroutineScope(rxSchedulers.io().asCoroutineDispatcher() + Job())
    )

    val appStateDataFlow = dataStore.data
        .map { AppStateData.fromPref(it) }


    val appStateDataFlowable = rxDataStore.data()
        .map { AppStateData.fromPref(it) }


    fun updateBreachState(breachesState: AppStateData.BreachesState): Completable = rxDataStore.updateDataAsync {
        val mutablePreferences = it.toMutablePreferences()
        mutablePreferences[PrefKey.LATEST_BREACH_NAME] = breachesState.latestKnownBreachName
        mutablePreferences[PrefKey.LATEST_BREACH_ADDED_DATETIME_IN_SECONDS] = breachesState.latestRemoteBreachAddedInstant.epochSecond
        mutablePreferences[PrefKey.LAST_BREACHES_SYNC_TIMESTAMP] = breachesState.lastSyncTime.epochSecond

        Single.just(mutablePreferences.toPreferences())
    }.ignoreElement()


    override fun updateLastAppSyncToNow(): Completable = rxDataStore.updateDataAsync {
        val mutablePreferences = it.toMutablePreferences()
        mutablePreferences[PrefKey.LAST_APP_SYNC_TIMESTAMP] = Instant.now().epochSecond

        Single.just(mutablePreferences.toPreferences())
    }.ignoreElement()


    private fun AppStateData.Companion.fromPref(pref: Preferences): AppStateData {

        val breachesState = AppStateData.BreachesState(
            latestRemoteBreachAddedInstant = pref[PrefKey.LATEST_BREACH_ADDED_DATETIME_IN_SECONDS]?.let(
                Instant::ofEpochSecond
            )
                ?: Instant.EPOCH,
            latestKnownBreachName = pref[PrefKey.LATEST_BREACH_NAME].orEmpty(),
            lastSyncTime = pref[PrefKey.LAST_BREACHES_SYNC_TIMESTAMP]?.let(Instant::ofEpochSecond)
                ?: Instant.EPOCH
        )

        val tokensState = AppStateData.AppTokensState(
            appTokensVersion = pref[PrefKey.APP_TOKENS_VERSION] ?: -1,

            lastSyncTime = pref[PrefKey.LAST_TOKENS_SYNC_TIMESTAMP]?.let(Instant::ofEpochSecond)
                ?: Instant.EPOCH
        )

        return AppStateData(
            lastAppSyncTime = pref[PrefKey.LAST_APP_SYNC_TIMESTAMP]?.let(Instant::ofEpochSecond)
                ?: Instant.EPOCH,
            breachesState = breachesState,
            tokensState = tokensState
        )
    }

}

data class AppStateData(
    val lastAppSyncTime: Instant,
    val breachesState: BreachesState,
    val tokensState: AppTokensState
) {

    data class BreachesState(
        val latestRemoteBreachAddedInstant: Instant,
        val latestKnownBreachName: String,
        val lastSyncTime: Instant
    )

    data class AppTokensState(
        val appTokensVersion: Int,
        val lastSyncTime: Instant
    )

    companion object
}

val AppStateData.Companion.NEVER_UPDATED_STATE
    get() = AppStateData(
        lastAppSyncTime = Instant.EPOCH,
        breachesState = AppStateData.BreachesState(
            latestRemoteBreachAddedInstant = Instant.EPOCH,
            latestKnownBreachName = "N/A",
            lastSyncTime = Instant.EPOCH
        ),
        tokensState = AppStateData.AppTokensState(
            appTokensVersion = Int.MIN_VALUE,
            lastSyncTime = Instant.EPOCH
        )
    )