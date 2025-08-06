package com.rmsr.myguard.domain.utils

import io.reactivex.rxjava3.core.Completable
import kotlinx.coroutines.flow.Flow

interface SyncManager {

    val isSyncingFlow: Flow<Boolean>

    fun requestSync(expedited : Boolean = false)

    suspend fun requestSyncAndAwaitResult(expedited: Boolean = false): Boolean
}

interface Syncable{
    val id : String

    fun sync(): Completable
}