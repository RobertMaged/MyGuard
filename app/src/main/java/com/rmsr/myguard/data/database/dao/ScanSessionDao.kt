package com.rmsr.myguard.data.database.dao

import androidx.room.*
import com.rmsr.myguard.data.database.entity.ScanSessionEntity
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Maybe
import io.reactivex.rxjava3.core.Single


@Dao
abstract class ScanSessionDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract fun insert(scanSession: ScanSessionEntity): Single<Long>

    @Update
    abstract fun update(scanSession: ScanSessionEntity): Completable

    @Deprecated("")
    @Query("UPDATE ${ScanSessionEntity.SCHEMA.TABLE_NAME} SET ${ScanSessionEntity.SCHEMA.USER_RESPOND} = $TRUE WHERE ${ScanSessionEntity.SCHEMA.ID} =:sessionId")
    abstract fun userRespondedToSession(sessionId: Long): Completable

    /////////////////// Retrieve Section /////////////

    @Query("SELECT * FROM ${ScanSessionEntity.SCHEMA.TABLE_NAME} WHERE ${ScanSessionEntity.SCHEMA.ID} =:sessionId")
    abstract fun getSession(sessionId: Long): Maybe<ScanSessionEntity>

    @Query("SELECT * FROM ${ScanSessionEntity.SCHEMA.TABLE_NAME} WHERE ${ScanSessionEntity.SCHEMA.ID} IN (:sessionsIds)")
    abstract fun getSessions(sessionsIds: List<Long>): Maybe<List<ScanSessionEntity>>

    @Query("SELECT * FROM ${ScanSessionEntity.SCHEMA.TABLE_NAME} ORDER BY ${ScanSessionEntity.SCHEMA.CREATED} DESC LIMIT 1")
    abstract fun getLastSession(): Maybe<ScanSessionEntity>

    @Query("SELECT * FROM ${ScanSessionEntity.SCHEMA.TABLE_NAME}")
    abstract fun allScanSessions(): Maybe<List<ScanSessionEntity>>

    companion object {
        private const val TRUE = "1"
        private const val FALSE = "0"
    }
}