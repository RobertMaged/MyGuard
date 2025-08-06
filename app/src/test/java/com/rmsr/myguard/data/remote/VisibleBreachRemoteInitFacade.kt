package com.rmsr.myguard.data.remote;

import com.rmsr.myguard.analytics.NoOpAnalyticsHelper
import com.rmsr.myguard.data.database.FakeBreachDao
import com.rmsr.myguard.data.database.dao.BreachDao;
import com.rmsr.myguard.data.database.entity.BreachEntity;
import com.rmsr.myguard.data.mapper.BreachResponseMapper
import com.rmsr.myguard.data.mapper.Mapper;
import com.rmsr.myguard.data.preferences.AppStateData;
import com.rmsr.myguard.data.preferences.MyGuardStatePref;
import com.rmsr.myguard.data.remote.pojo_response.BreachResponse;
import com.rmsr.myguard.data.repository.ErrorHandleImpl
import com.rmsr.myguard.utils.RxSchedulers;
import com.rmsr.myguard.utils.getValue
import com.rmsr.myguard.utils.setValue
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Single

class VisibleBreachRemoteInitFacade(
    api: BreachesRemoteDataSource = FakeBreachRemoteDataSource(emptyList()),
    breachDao: BreachDao = FakeBreachDao(),
    breachMapper: Mapper<BreachResponse, BreachEntity> = BreachResponseMapper(),
    fire: IFire,
    appStatePref: MyGuardStatePref,
    rxSchedulers: RxSchedulers
) : BreachRemoteDataSourceInitFacade(
    api ,
    breachDao,
    breachMapper,
    fire,
    appStatePref,
    NoOpAnalyticsHelper(),
    ErrorHandleImpl(),
    rxSchedulers
) {

    var initState: ApisInitState by super.initStateReference


    public override fun isSyncedRecently(breachesState: AppStateData.BreachesState): Boolean =
        super.isSyncedRecently(breachesState)


    public override fun syncBreachesIfOutdated(
        lastRemoteBreach: BreachResponse,
        lastSyncedBreachState: AppStateData.BreachesState
    ): Single<AppStateData.BreachesState> =
        super.syncBreachesIfOutdated(lastRemoteBreach, lastSyncedBreachState)

    public override fun fetchAndUpdateBreaches(): Completable = super.fetchAndUpdateBreaches()
}



