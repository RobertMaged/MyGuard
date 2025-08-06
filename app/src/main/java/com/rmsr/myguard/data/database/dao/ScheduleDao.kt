package com.rmsr.myguard.data.database.dao

import androidx.room.*
import com.rmsr.myguard.data.database.entity.QueryEntity
import com.rmsr.myguard.data.database.entity.ScheduleEntity
import com.rmsr.myguard.data.database.entity.relations.ScheduleWithQuery
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Flowable
import io.reactivex.rxjava3.core.Maybe
import io.reactivex.rxjava3.core.Single


@Dao
abstract class ScheduleDao {

    @Insert
    abstract fun insert(scheduleEntity: ScheduleEntity): Single<Long>

    @Update
    abstract fun update(scheduleEntity: ScheduleEntity): Completable

    @Delete
    abstract fun delete(scheduleEntity: ScheduleEntity): Completable

    @Query("DELETE FROM ${ScheduleEntity.SCHEMA.TABLE_NAME} WHERE ${ScheduleEntity.SCHEMA.ID} =:scheduleId")
    abstract fun delete(scheduleId: Long): Completable

    @Query("SELECT ${ScheduleEntity.SCHEMA.ID} FROM ${ScheduleEntity.SCHEMA.TABLE_NAME} WHERE ${ScheduleEntity.SCHEMA.QUERY_ID} =:queryId")
    abstract fun findQueryScheduleId(queryId: Long): Maybe<Long>

    /**
     * Returns `true` if Schedules table has at least one element.
     */
    @Query("SELECT EXISTS (SELECT 1 FROM ${ScheduleEntity.SCHEMA.TABLE_NAME} LIMIT 1)")
    abstract fun any(): Single<Boolean>

    @Query("SELECT * FROM ${ScheduleEntity.SCHEMA.TABLE_NAME} WHERE ${ScheduleEntity.SCHEMA.ID} =:scheduleId")
    abstract fun getSchedule(scheduleId: Long): Maybe<ScheduleEntity>

    @Query("SELECT * FROM ${ScheduleEntity.SCHEMA.TABLE_NAME} WHERE ${ScheduleEntity.SCHEMA.ID} IN (:schedulesId)")
    abstract fun getSchedules(schedulesId: List<Long>): Maybe<List<ScheduleEntity>>

    @Query("SELECT * FROM ${ScheduleEntity.SCHEMA.TABLE_NAME} WHERE ${ScheduleEntity.SCHEMA.IS_MUTED} =:isMuted")
    abstract fun getSchedulesByMuteState(isMuted: Boolean = false): Maybe<List<ScheduleEntity>>

    @Query("SELECT * FROM ${ScheduleEntity.SCHEMA.TABLE_NAME} INNER JOIN ${QueryEntity.SCHEMA.TABLE_NAME} ON ${QueryEntity.SCHEMA.ID} = ${ScheduleEntity.SCHEMA.QUERY_ID} WHERE ${ScheduleEntity.SCHEMA.ID} =:scheduleId")
    abstract fun getScheduleWithQuery(scheduleId: Long): Maybe<ScheduleWithQuery>

    @Query("SELECT * FROM ${ScheduleEntity.SCHEMA.TABLE_NAME} INNER JOIN ${QueryEntity.SCHEMA.TABLE_NAME} ON ${QueryEntity.SCHEMA.ID} =  ${ScheduleEntity.SCHEMA.QUERY_ID} WHERE ${ScheduleEntity.SCHEMA.ID} IN (:schedulesId)")
    abstract fun getSchedulesWithQueries(schedulesId: List<Long>): Maybe<List<ScheduleWithQuery>>

    @Query("SELECT * FROM ${ScheduleEntity.SCHEMA.TABLE_NAME} INNER JOIN ${QueryEntity.SCHEMA.TABLE_NAME} ON ${QueryEntity.SCHEMA.ID} =  ${ScheduleEntity.SCHEMA.QUERY_ID}")
    abstract fun observeSchedulesWithQueries(): Flowable<List<ScheduleWithQuery>>


    /*
    @MapInfo(valueColumn = breach.TITLE)
    @Query("SELECT ${schedule.TABLE_NAME}.*, ${query.TABLE_NAME}.*, ${breach.TITLE} FROM ${schedule.TABLE_NAME} INNER JOIN ${query.TABLE_NAME} ON ${query.ID} = ${schedule.QUERY_ID} INNER JOIN ${record.TABLE_NAME} ON ${schedule.ID} = ${record.SCHEDULE_ID} AND ${record.USER_ACKNOWLEDGED} = $FALSE INNER JOIN ${breach.TABLE_NAME} ON ${record.BREACH_ID} = ${breach.ID}")
    abstract fun observeSchedulesWithUnAcknowledgedBreaches() : Flowable<Map<ScheduleWithQuery, List<String>>>
    */

    companion object {
        private const val TRUE = "TRUE"
        private const val FALSE = "FALSE"
    }
}