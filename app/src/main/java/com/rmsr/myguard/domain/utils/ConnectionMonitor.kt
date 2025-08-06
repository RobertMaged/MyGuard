package com.rmsr.myguard.domain.utils

import io.reactivex.rxjava3.core.Observable

interface ConnectionMonitor {
    val status: NetworkStatus

    fun observeState(): Observable<NetworkStatus>
}

sealed class NetworkStatus {
    data object Online : NetworkStatus()
    data object Offline : NetworkStatus()
    data object Checking : NetworkStatus()
    data object VPN : NetworkStatus()
}