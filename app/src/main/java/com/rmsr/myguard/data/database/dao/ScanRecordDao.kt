package com.rmsr.myguard.data.database.dao

import androidx.room.*
import com.rmsr.myguard.data.database.entity.*
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Flowable
import io.reactivex.rxjava3.core.Maybe
import org.jetbrains.annotations.TestOnly


@Dao
abstract class ScanRecordDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract fun insert(scanRecords: List<ScheduleScanRecordEntity>): Completable

    @Update
    abstract fun update(scanRecords: List<ScheduleScanRecordEntity>): Completable

    @Query("UPDATE ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME} SET ${ScheduleScanRecordEntity.SCHEMA.NOTIFY_TIME} = CURRENT_TIMESTAMP, ${ScheduleScanRecordEntity.SCHEMA.USER_NOTIFIED} = $TRUE WHERE ${ScheduleScanRecordEntity.SCHEMA.SESSION_ID} =:sessionId")
    abstract fun updateRecordsNotified(sessionId: Long): Completable

    @Query("SELECT ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME}.* FROM ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME} WHERE ${ScheduleScanRecordEntity.SCHEMA.SESSION_ID} =:sessionId")
    abstract fun getSessionRecords(sessionId: Long): Maybe<List<ScheduleScanRecordEntity>>


    @Query("SELECT ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME}.* FROM ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME} WHERE ${ScheduleScanRecordEntity.SCHEMA.SCHEDULE_ID} =:scheduleId")
    abstract fun getScheduleRecords(scheduleId: Long): Maybe<List<ScheduleScanRecordEntity>>

    @Query("SELECT ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME}.* FROM ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME}  WHERE ${ScheduleScanRecordEntity.SCHEMA.SCHEDULE_ID} IN (:schedulesIds)")
    abstract fun observeSchedulesRecords(schedulesIds: List<Long>): Flowable<List<ScheduleScanRecordEntity>>

    ///////////////////////// relational /////////////////////////////////

    /**
     * if user acknowledged there for he must be notified too.
     */
    @Query("UPDATE ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME} SET ${ScheduleScanRecordEntity.SCHEMA.ACKNOWLEDGE_TIME} = CASE WHEN ${ScheduleScanRecordEntity.SCHEMA.ACKNOWLEDGE_TIME} = 0 THEN CURRENT_TIMESTAMP ELSE ${ScheduleScanRecordEntity.SCHEMA.ACKNOWLEDGE_TIME} END, ${ScheduleScanRecordEntity.SCHEMA.USER_ACKNOWLEDGED} = $TRUE WHERE ${ScheduleScanRecordEntity.SCHEMA.SCHEDULE_ID} =:scheduleId")
    abstract fun setScheduleRecordsAcknowledged(scheduleId: Long): Completable


    @Query("SELECT ${BreachEntity.SCHEMA.ID} FROM ${BreachEntity.SCHEMA.TABLE_NAME} INNER JOIN ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME} ON ${ScheduleScanRecordEntity.SCHEMA.BREACH_ID} = ${BreachEntity.SCHEMA.ID} WHERE ${ScheduleScanRecordEntity.SCHEMA.SCHEDULE_ID} =:scheduleId")
    abstract fun getScheduleAllBreachesIds(scheduleId: Long): Maybe<List<Long>>

    @Transaction
    @Query("SELECT ${BreachEntity.SCHEMA.ID} FROM ${BreachEntity.SCHEMA.TABLE_NAME} INNER JOIN ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME} ON ${ScheduleScanRecordEntity.SCHEMA.BREACH_ID} = ${BreachEntity.SCHEMA.ID} WHERE ${ScheduleScanRecordEntity.SCHEMA.SCHEDULE_ID} =:scheduleId AND ${ScheduleScanRecordEntity.SCHEMA.USER_ACKNOWLEDGED} = $FALSE")
    abstract fun getScheduleUnacknowledgedBreachesIds(scheduleId: Long): Maybe<List<Long>>


    @Suppress("Maybe refactored.")
    @Query("SELECT ${ScheduleEntity.SCHEMA.ID}, ${BreachEntity.SCHEMA.ID} FROM ${ScheduleEntity.SCHEMA.TABLE_NAME} LEFT OUTER JOIN ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME} ON ${ScheduleScanRecordEntity.SCHEMA.SCHEDULE_ID} = ${ScheduleEntity.SCHEMA.ID} AND ${ScheduleScanRecordEntity.SCHEMA.USER_ACKNOWLEDGED} = $FALSE LEFT OUTER JOIN ${BreachEntity.SCHEMA.TABLE_NAME} ON ${BreachEntity.SCHEMA.ID} = ${ScheduleScanRecordEntity.SCHEMA.BREACH_ID} WHERE ${ScheduleEntity.SCHEMA.ID} IN (:schedulesIds) ")
    @MapInfo(keyColumn = ScheduleEntity.SCHEMA.ID, valueColumn = BreachEntity.SCHEMA.ID)
    abstract fun getSchedulesUnacknowledgedBreachesIds(schedulesIds: List<Long>): Maybe<Map<Long, List<Long>>>

    @Suppress("Not Used")
    @Query("SELECT ${BreachEntity.SCHEMA.ID} FROM ${BreachEntity.SCHEMA.TABLE_NAME} INNER JOIN ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME} ON ${ScheduleScanRecordEntity.SCHEMA.BREACH_ID} = ${BreachEntity.SCHEMA.ID} WHERE ${ScheduleScanRecordEntity.SCHEMA.SCHEDULE_ID} =:scheduleId AND ${ScheduleScanRecordEntity.SCHEMA.USER_NOTIFIED} = $FALSE")
    abstract fun getScheduleUnNotifiedLeaksBreachesIds(scheduleId: Long): Maybe<List<Long>>


    @Query("SELECT ${BreachEntity.SCHEMA.ID} FROM ${BreachEntity.SCHEMA.TABLE_NAME} INNER JOIN ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME} ON ${ScheduleScanRecordEntity.SCHEMA.BREACH_ID} = ${BreachEntity.SCHEMA.ID} WHERE ${ScheduleScanRecordEntity.SCHEMA.SESSION_ID} = (SELECT i FROM (SELECT ${ScanSessionEntity.SCHEMA.ID} as i, MAX(${ScanSessionEntity.SCHEMA.CREATED}) FROM ${ScanSessionEntity.SCHEMA.TABLE_NAME})) AND ${ScheduleScanRecordEntity.SCHEMA.USER_NOTIFIED} = $FALSE")
    abstract fun getLastSessionUnNotifiedLeaksIds(): Maybe<List<Long>>

    @Suppress("Stay", "Not Used")
    @Query("SELECT ${BreachEntity.SCHEMA.ID} FROM ${BreachEntity.SCHEMA.TABLE_NAME} INNER JOIN ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME} ON ${ScheduleScanRecordEntity.SCHEMA.BREACH_ID} = ${BreachEntity.SCHEMA.ID} WHERE ${ScheduleScanRecordEntity.SCHEMA.SESSION_ID} IS NOT NULL AND ${ScheduleScanRecordEntity.SCHEMA.USER_NOTIFIED} = $FALSE")
    abstract fun getAllUnNotifiedLeaks(): Maybe<List<Long>>

    @Query("SELECT ${BreachEntity.SCHEMA.ID} FROM ${BreachEntity.SCHEMA.TABLE_NAME} INNER JOIN ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME} ON ${ScheduleScanRecordEntity.SCHEMA.BREACH_ID} = ${BreachEntity.SCHEMA.ID} WHERE ${ScheduleScanRecordEntity.SCHEMA.SESSION_ID} =:sessionId AND ${ScheduleScanRecordEntity.SCHEMA.USER_NOTIFIED} = $FALSE")
    abstract fun getSessionUnNotifiedLeaksIds(sessionId: Long): Maybe<List<Long>>

    @Query("SELECT ${BreachEntity.SCHEMA.ID} FROM ${BreachEntity.SCHEMA.TABLE_NAME} INNER JOIN ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME} ON ${ScheduleScanRecordEntity.SCHEMA.BREACH_ID} = ${BreachEntity.SCHEMA.ID} WHERE ${ScheduleScanRecordEntity.SCHEMA.SESSION_ID} =:sessionId")
    abstract fun getSessionAllLeaksIds(sessionId: Long): Maybe<List<Long>>

    ////////////////////////

    ////////////////////////

    @TestOnly
    @Query("SELECT ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME}.* FROM ${ScheduleScanRecordEntity.SCHEMA.TABLE_NAME}")
    abstract fun allRecords(): Maybe<List<ScheduleScanRecordEntity>>

    companion object {
        private const val TRUE = "1"
        private const val FALSE = "0"
    }
}