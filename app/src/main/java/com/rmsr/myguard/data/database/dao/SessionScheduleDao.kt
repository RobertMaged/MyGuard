package com.rmsr.myguard.data.database.dao

import androidx.room.*
import com.rmsr.myguard.data.database.entity.relations.SessionScheduleXRef
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Maybe
import org.jetbrains.annotations.TestOnly

@Dao
abstract class SessionScheduleDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract fun insertSessionScheduleRef(sessionScheduleList: List<SessionScheduleXRef>): Completable

    @Query("INSERT OR IGNORE INTO ${SessionScheduleXRef.SCHEMA.TABLE_NAME}(${SessionScheduleXRef.SCHEMA.SESSION_ID}, ${SessionScheduleXRef.SCHEMA.SCHEDULE_ID}) VALUES (:sessionId, :scheduleId)")
    abstract fun insertSessionScheduleRef(sessionId: Long, scheduleId: Long): Completable

    @MapInfo(
        keyColumn = SessionScheduleXRef.SCHEMA.SESSION_ID,
        valueColumn = SessionScheduleXRef.SCHEMA.SCHEDULE_ID
    )
    @Query("SELECT ${SessionScheduleXRef.SCHEMA.SESSION_ID}, ${SessionScheduleXRef.SCHEMA.SCHEDULE_ID} FROM ${SessionScheduleXRef.SCHEMA.TABLE_NAME} WHERE ${SessionScheduleXRef.SCHEMA.SESSION_ID} IN (:sessionsIds)")
    abstract fun getSessionsXRefs(sessionsIds: List<Long>): Maybe<Map<Long, List<Long>>>

    @MapInfo(
        keyColumn = SessionScheduleXRef.SCHEMA.SCHEDULE_ID,
        valueColumn = SessionScheduleXRef.SCHEMA.SESSION_ID
    )
    @Query("SELECT ${SessionScheduleXRef.SCHEMA.SCHEDULE_ID} , ${SessionScheduleXRef.SCHEMA.SESSION_ID} FROM ${SessionScheduleXRef.SCHEMA.TABLE_NAME} WHERE ${SessionScheduleXRef.SCHEMA.SCHEDULE_ID} IN (:schedulesIds)")
    abstract fun getSchedulesXRefs(schedulesIds: List<Long>): Maybe<Map<Long, List<Long>>>

    //////////////////////
    @TestOnly
    @Query("SELECT * FROM ${SessionScheduleXRef.SCHEMA.TABLE_NAME}")
    abstract fun getAll(): Maybe<List<SessionScheduleXRef>>
}