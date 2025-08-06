package com.rmsr.myguard.data.database.dao

import androidx.room.*
import com.rmsr.myguard.data.database.entity.relations.HistoryBreachXRef
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Maybe
import org.jetbrains.annotations.TestOnly

@Dao
abstract class HistoryBreachDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract fun insertHistoryBreachRef(historyBreachList: List<HistoryBreachXRef>): Completable

    @Query("INSERT OR IGNORE INTO ${HistoryBreachXRef.SCHEMA.TABLE_NAME}(${HistoryBreachXRef.SCHEMA.HISTORY_ID}, ${HistoryBreachXRef.SCHEMA.BREACH_ID}) VALUES (:historyId, :breachId)")
    abstract fun insertHistoryBreachRef(historyId: Long, breachId: Long): Completable

    @MapInfo(
        keyColumn = HistoryBreachXRef.SCHEMA.HISTORY_ID,
        valueColumn = HistoryBreachXRef.SCHEMA.BREACH_ID
    )
    @Query("SELECT ${HistoryBreachXRef.SCHEMA.HISTORY_ID}, ${HistoryBreachXRef.SCHEMA.BREACH_ID} FROM ${HistoryBreachXRef.SCHEMA.TABLE_NAME} WHERE ${HistoryBreachXRef.SCHEMA.HISTORY_ID} IN (:historiesIds) ")
    abstract fun getHistoriesXRefs(historiesIds: List<Long>): Maybe<Map<Long, List<Long>>>

    @MapInfo(
        keyColumn = HistoryBreachXRef.SCHEMA.BREACH_ID,
        valueColumn = HistoryBreachXRef.SCHEMA.HISTORY_ID
    )
    @Query("SELECT ${HistoryBreachXRef.SCHEMA.BREACH_ID}, ${HistoryBreachXRef.SCHEMA.HISTORY_ID} FROM ${HistoryBreachXRef.SCHEMA.TABLE_NAME} WHERE ${HistoryBreachXRef.SCHEMA.BREACH_ID} IN (:breachesIds) ")
    abstract fun getBreachesXRefs(breachesIds: List<Long>): Maybe<Map<Long, List<Long>>>

    //////////////////////
    @TestOnly
    @Query("SELECT * FROM ${HistoryBreachXRef.SCHEMA.TABLE_NAME}")
    abstract fun getAll(): Maybe<List<HistoryBreachXRef>>
}