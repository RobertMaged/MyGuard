package com.rmsr.myguard.data.database.dao

import androidx.room.*
import com.rmsr.myguard.data.database.entity.QueryEntity
import com.rmsr.myguard.data.database.entity.SearchHistoryEntity
import com.rmsr.myguard.data.database.entity.relations.HistoryWithQuery
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Flowable
import io.reactivex.rxjava3.core.Maybe
import io.reactivex.rxjava3.core.Single

@Dao
abstract class SearchHistoryDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract fun insert(history: SearchHistoryEntity): Single<Long>

    fun insertOrGet(queryId: Long): Single<Long> {
        return getHistory(historyQueryId = queryId)
            .map { it.queryId }
            .switchIfEmpty(
                Single.just(queryId)
                    .timestamp()
                    .map { idTimed ->
                        SearchHistoryEntity(
                            queryId = idTimed.value(), accessCount = 0,
                            createdTime = idTimed.time(), lastAccessTime = idTimed.time()
                        )
                    }
                    .flatMap { searchEntity ->
                        insert(history = searchEntity)
                    }
            )
    }

    @Query("UPDATE ${SearchHistoryEntity.SCHEMA.TABLE_NAME} SET ${SearchHistoryEntity.SCHEMA.LAST_ACCESS_TIME} =:accessTime, ${SearchHistoryEntity.SCHEMA.ACCESS_COUNT} = ${SearchHistoryEntity.SCHEMA.ACCESS_COUNT}+1 WHERE ${SearchHistoryEntity.SCHEMA.QUERY_ID} = :historyQueryId")
    abstract fun incrementHistoryAccess(
        historyQueryId: Long,
        accessTime: Long = System.currentTimeMillis(),
    ): Completable

    @Update
    abstract fun update(history: SearchHistoryEntity): Completable

    @Query("DELETE FROM ${SearchHistoryEntity.SCHEMA.TABLE_NAME}")
    abstract fun clearHistory(): Single<Int>

    //////////////////////// retrieve ///////////////////////////

    @Query("SELECT * FROM ${SearchHistoryEntity.SCHEMA.TABLE_NAME} WHERE ${SearchHistoryEntity.SCHEMA.QUERY_ID} =:historyQueryId")
    abstract fun getHistory(historyQueryId: Long): Maybe<SearchHistoryEntity>

    @Query("SELECT * FROM ${SearchHistoryEntity.SCHEMA.TABLE_NAME}")
    abstract fun allHistory(): Maybe<List<SearchHistoryEntity>>

    //TODO add limit or pagination.
    @Query("SELECT ${QueryEntity.SCHEMA.CONTENT} FROM ${SearchHistoryEntity.SCHEMA.TABLE_NAME} INNER JOIN ${QueryEntity.SCHEMA.TABLE_NAME} ON ${QueryEntity.SCHEMA.ID} = ${SearchHistoryEntity.SCHEMA.QUERY_ID} ORDER BY ${SearchHistoryEntity.SCHEMA.LAST_ACCESS_TIME} DESC;")
    abstract fun getSearchStack(): Flowable<List<String>>

    @Query("SELECT ${SearchHistoryEntity.SCHEMA.TABLE_NAME}.*, ${QueryEntity.SCHEMA.TABLE_NAME}.* FROM ${SearchHistoryEntity.SCHEMA.TABLE_NAME} INNER JOIN ${QueryEntity.SCHEMA.TABLE_NAME} ON ${QueryEntity.SCHEMA.ID} = ${SearchHistoryEntity.SCHEMA.QUERY_ID} ORDER BY ${SearchHistoryEntity.SCHEMA.LAST_ACCESS_TIME} DESC;")
    abstract fun observeHistory(): Flowable<List<HistoryWithQuery>>

}