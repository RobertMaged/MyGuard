package com.rmsr.myguard.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rmsr.myguard.data.database.entity.BreachEntity
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Flowable
import io.reactivex.rxjava3.core.Maybe

@Dao
abstract class BreachDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract fun insert(breaches: List<BreachEntity>): Completable

    @Query("DELETE from ${BreachEntity.SCHEMA.TABLE_NAME} WHERE ${BreachEntity.SCHEMA.ID} =:breachId")
    abstract fun deleteById(breachId: Long): Completable

    @Query("DELETE from ${BreachEntity.SCHEMA.TABLE_NAME} WHERE ${BreachEntity.SCHEMA.LEAK_NAME} =:breachName")
    abstract fun deleteByName(breachName: String): Completable

    ////////////////////////////////

    @Query("SELECT * FROM ${BreachEntity.SCHEMA.TABLE_NAME} WHERE ${BreachEntity.SCHEMA.ID} =:breachId")
    abstract fun getBreachById(breachId: Long): Maybe<BreachEntity>

    @Query("SELECT * FROM ${BreachEntity.SCHEMA.TABLE_NAME} WHERE ${BreachEntity.SCHEMA.ID} IN (:breachesIds)")
    abstract fun getBreachesByIds(breachesIds: List<Long>): Maybe<List<BreachEntity>>

    @Query("SELECT * FROM ${BreachEntity.SCHEMA.TABLE_NAME} WHERE ${BreachEntity.SCHEMA.LEAK_NAME} IN (:breachesNames)")
    abstract fun getBreachesByNames(breachesNames: List<String>): Maybe<List<BreachEntity>>

    @Query("SELECT ${BreachEntity.SCHEMA.ID} FROM ${BreachEntity.SCHEMA.TABLE_NAME} WHERE ${BreachEntity.SCHEMA.LEAK_NAME} IN (:breachesNames)")
    abstract fun getBreachesIdsByNames(breachesNames: List<String>): Maybe<List<Long>>

    @Query("SELECT * FROM ${BreachEntity.SCHEMA.TABLE_NAME} WHERE ${BreachEntity.SCHEMA.DOMAIN} =:domain")
    abstract fun searchBreachByDomain(domain: String): Maybe<List<BreachEntity>>

    @Query("SELECT ${BreachEntity.SCHEMA.TABLE_NAME}.${BreachEntity.SCHEMA.ID} FROM ${BreachEntity.SCHEMA.TABLE_NAME} WHERE ${BreachEntity.SCHEMA.DOMAIN} =:domain")
    abstract fun searchBreachIdByDomain(domain: String): Maybe<List<Long>>

    @Query("SELECT * FROM ${BreachEntity.SCHEMA.TABLE_NAME} WHERE ${BreachEntity.SCHEMA.TITLE} LIKE :domainName || '%' OR ${BreachEntity.SCHEMA.DOMAIN} LIKE :domainName || '%'")
    abstract fun searchBreachByDomainName(domainName: String): Maybe<List<BreachEntity>>

    @Query("SELECT ${BreachEntity.SCHEMA.TABLE_NAME}.${BreachEntity.SCHEMA.ID} FROM ${BreachEntity.SCHEMA.TABLE_NAME} WHERE ${BreachEntity.SCHEMA.TITLE} LIKE '%' || :domainName || '%' OR ${BreachEntity.SCHEMA.DOMAIN} LIKE '%' || :domainName || '%'")
    abstract fun searchBreachIdByDomainName(domainName: String): Maybe<List<Long>>

    @Query("SELECT * from ${BreachEntity.SCHEMA.TABLE_NAME}")
    abstract fun getAllBreaches(): Maybe<List<BreachEntity>>

    @Suppress("Unused")
    @Query("SELECT * from ${BreachEntity.SCHEMA.TABLE_NAME}")
    abstract fun observeBreaches(): Flowable<List<BreachEntity>>


}