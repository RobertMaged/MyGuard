package com.rmsr.myguard.data.repository

import com.rmsr.myguard.data.database.dao.BreachDao
import com.rmsr.myguard.data.database.entity.BreachEntity
import com.rmsr.myguard.data.database.entity.QueryEntity
import com.rmsr.myguard.data.database.history_caching.HistoryCachingStrategy
import com.rmsr.myguard.data.database.history_caching.HistoryCachingStrategyFactory
import com.rmsr.myguard.data.mapper.BreachRepositoryMappers
import com.rmsr.myguard.data.remote.BreachRemoteDataSourceInitFacade
import com.rmsr.myguard.data.remote.BreachesRemoteDataSource
import com.rmsr.myguard.data.remote.LeaksApiError
import com.rmsr.myguard.data.remote.pojo_response.BreachResponse
import com.rmsr.myguard.domain.entity.Breach
import com.rmsr.myguard.domain.entity.BreachId
import com.rmsr.myguard.domain.entity.QueryType
import com.rmsr.myguard.domain.entity.SearchQuery
import com.rmsr.myguard.domain.repository.BreachRepository
import com.rmsr.myguard.domain.repository.ErrorHandler
import com.rmsr.myguard.domain.utils.HistoryMode
import com.rmsr.myguard.domain.utils.Syncable
import com.rmsr.myguard.utils.RxSchedulers
import com.rmsr.myguard.utils.onEmptyListComplete
import com.rmsr.myguard.utils.onErrorHandleWith
import io.reactivex.rxjava3.core.Maybe
import io.reactivex.rxjava3.core.Single
import io.reactivex.rxjava3.core.SingleTransformer
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Singleton
class BreachRepositoryImpl(
    private val breachApiFacade: BreachRemoteDataSourceInitFacade,
    private val breachesRemoteDataSource: BreachesRemoteDataSource,
    private val breachDao: BreachDao,
    private val mappers: BreachRepositoryMappers,
    private val rateLimitManager: SingleTransformer<List<BreachResponse>, List<BreachResponse>>,
    private val historyStrategy: HistoryCachingStrategyFactory,
    private val errorHandler: ErrorHandler,
    private val rxSchedulers: RxSchedulers,
) : BreachRepository, Syncable by breachApiFacade {

    @Inject
    constructor(
        breachApiFacade: BreachRemoteDataSourceInitFacade,
        @Named("auth") breachesRemoteDataSource: BreachesRemoteDataSource,
        breachDao: BreachDao,
        mappers: BreachRepositoryMappers,
        breachesRateLimiter: BreachesApiRateLimiter,
        historyStrategy: HistoryCachingStrategyFactory,
        rxSchedulers: RxSchedulers,
    ) : this(
        breachApiFacade,
        breachesRemoteDataSource,
        breachDao,
        mappers,
        rateLimitManager = breachesRateLimiter,
        historyStrategy,
        ErrorHandleImpl(),
        rxSchedulers
    )

    override fun searchForLeaks(
        query: SearchQuery,
        historyMode: HistoryMode,
    ): Maybe<List<Breach>> {
        val queryEntity = mappers.queryEntity.mapReversed(query)

        return when (queryEntity.type) {
            QueryType.EMAIL, QueryType.Phone ->
                runIfDataUpdated { getBreachesByEmailOrPhone(queryEntity.content) }

            QueryType.DOMAIN ->
                breachDao.searchBreachByDomain(queryEntity.content)

            QueryType.DOMAIN_NAME ->
                breachDao.searchBreachByDomainName(queryEntity.content)
        }

            .subscribeOn(rxSchedulers.io())

            .saveToHistory(queryEntity, historyMode)

            .onEmptyListComplete()

            //map breach entities to domain.
            .map { entityList: List<BreachEntity> ->
                mappers.breachEntity.map(entityList)
            }

            .onErrorHandleWith(errorHandler)

    }

    override fun searchForLeaksIds(
        query: SearchQuery,
        historyMode: HistoryMode,
    ): Maybe<List<BreachId>> {
        val queryEntity = mappers.queryEntity.mapReversed(query)

        return when (queryEntity.type) {
            QueryType.EMAIL, QueryType.Phone ->
                runIfDataUpdated { getBreachesIdsByEmailOrPhone(queryEntity.content) }

            QueryType.DOMAIN ->
                breachDao.searchBreachIdByDomain(queryEntity.content)

            QueryType.DOMAIN_NAME ->
                breachDao.searchBreachIdByDomainName(queryEntity.content)
        }
            .subscribeOn(rxSchedulers.io())

            .saveIdsToHistory(queryEntity, mode = historyMode)

            .onEmptyListComplete()

            .map { it.map { BreachId(it) } }

            .onErrorHandleWith(errorHandler)
    }

    override fun getAllBreaches(): Maybe<List<Breach>> {
        return breachDao.getAllBreaches()
            .subscribeOn(rxSchedulers.io())
            .onEmptyListComplete()
            .map { mappers.breachEntity.map(it) }
            .onErrorHandleWith(errorHandler)
    }

    override fun getBreachById(breachId: BreachId): Maybe<Breach> {
        return breachDao.getBreachById(breachId.value)
            .subscribeOn(rxSchedulers.io())
            .map { mappers.breachEntity.map(it) }
            .onErrorHandleWith(errorHandler)
    }

    override fun getBreachesByIds(breachesIds: Iterable<Long>): Maybe<List<Breach>> {
        return breachDao.getBreachesByIds(breachesIds = breachesIds.toList())
            .subscribeOn(rxSchedulers.io())
            .onEmptyListComplete()
            .map { mappers.breachEntity.map(it) }
            .onErrorHandleWith(errorHandler)
    }

    override fun getBreachesByIds(breachesIds: List<BreachId>): Maybe<List<Breach>> {
        return Single.just(breachesIds)
            .subscribeOn(rxSchedulers.io())

            .map { it: List<BreachId> -> it.map { it.value } }
            .flatMapMaybe(breachDao::getBreachesByIds)
            .onEmptyListComplete()
            .map { breachEntities -> mappers.breachEntity.map(breachEntities) }
            .onErrorHandleWith(errorHandler)
    }

    private inline fun <reified T : Any> runIfDataUpdated(crossinline function: () -> Maybe<T>): Maybe<T> {
        return breachApiFacade.initIfNot().andThen(function())
    }

    private fun getBreachesByEmailOrPhone(query: String): Maybe<List<BreachEntity>> {

        return searchForBreachesNamesByEmailOrPhone(query = query)
            .flatMap(breachDao::getBreachesByNames)
    }

    private fun getBreachesIdsByEmailOrPhone(query: String): Maybe<List<Long>> {
        return searchForBreachesNamesByEmailOrPhone(query = query)
            .flatMap(breachDao::getBreachesIdsByNames)
    }


    private fun searchForBreachesNamesByEmailOrPhone(query: String): Maybe<List<String>> {
        return breachesRemoteDataSource
            .getBreachesByAccountOrPhone(query = query, truncate = true)
            .compose(rateLimitManager)
            .onErrorComplete { thr -> thr is LeaksApiError.NoLeaksFound }
            .map { responseList -> responseList.map { it.name } }
    }


    /**
     * Cache the result with searched query to history using [HistoryCachingStrategy].
     *
     * No changes made to the flow.
     */
    private fun <T : List<BreachEntity>> Maybe<T>.saveToHistory(
        queryEntity: QueryEntity, mode: HistoryMode,
    ): Maybe<T> {
        val cachingStrategy = historyStrategy.fromMode(mode)

        return this.flatMapSingle { entityList ->
            cachingStrategy.cacheQueryWithFoundBreaches(
                queryEntity = queryEntity,
                resultBreachesId = entityList.map { it.id }
            )
                //just keep the flow as it is with the entities result.
                .toSingleDefault(entityList)
        }
            //case query have no leaks.
            .switchIfEmpty(
                Maybe.fromCompletable(
                    cachingStrategy.cacheQueryWithFoundBreaches(
                        queryEntity = queryEntity,
                        resultBreachesId = emptyList()
                    )
                )
            )
    }

    /**
     * Cache the result with searched query to history using [HistoryCachingStrategy].
     *
     * No changes made to the flow.
     */
    private fun <T : List<Long>> Maybe<T>.saveIdsToHistory(
        queryEntity: QueryEntity, mode: HistoryMode,
    ): Maybe<T> {
        val cachingStrategy = historyStrategy.fromMode(mode)

        return this.flatMapSingle { entityList ->
            cachingStrategy.cacheQueryWithFoundBreaches(
                queryEntity = queryEntity,
                resultBreachesId = entityList
            )
                //just keep the flow as it is with the entities result.
                .toSingleDefault(entityList)
        }
            //case query have no leaks.
            .switchIfEmpty(
                Maybe.fromCompletable(
                    cachingStrategy.cacheQueryWithFoundBreaches(
                        queryEntity = queryEntity,
                        resultBreachesId = emptyList()
                    )
                )
            )
    }


    companion object {
        private const val TAG = "BreachRepository"
    }
}