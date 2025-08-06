package com.rmsr.myguard.presentation.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.rmsr.myguard.domain.usecase.ObserveConnectionStateUseCase
import com.rmsr.myguard.domain.usecase.settings.InitAppFirstTimeAfterUpdateUseCase
import com.rmsr.myguard.domain.usecase.settings.InitAppFirstTimeEverUseCase
import com.rmsr.myguard.domain.utils.NetworkStatus
import com.rmsr.myguard.domain.utils.SyncManager
import com.rmsr.myguard.presentation.util.AppNotificationsChannelsManager
import com.rmsr.myguard.presentation.workers.ScheduleWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.rx3.asFlow
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class MainActivityViewModel @Inject constructor(
    connectionMonitor: ObserveConnectionStateUseCase,
    @ApplicationContext context: Context,
    private val firstTimeUseCase: InitAppFirstTimeEverUseCase,
    private val firstTimeAfterUpdateUseCase: InitAppFirstTimeAfterUpdateUseCase,
    private val appNotificationsManager: dagger.Lazy<AppNotificationsChannelsManager>,
    private val lazyWorkManager: dagger.Lazy<WorkManager>,
    private val syncManager: SyncManager
) : ViewModel() {
    val connectionState: StateFlow<NetworkStatus> = connectionMonitor.invoke()
        .asFlow()
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            connectionMonitor.stateValue
        )

    init {
        viewModelScope.launch{
            delay(100)
            appFirstTimeInit(context)
            syncManager.requestSync(expedited = true)
        }
    }

    private fun appFirstTimeInit(context: Context) {
        firstTimeUseCase.invoke {
            Timber.d("Initializing app First time")

            ScheduleWorker.enqueuePeriodicWorkRequestCancelingCurrentIfExist(lazyWorkManager.get())

            return@invoke true
        }

        firstTimeAfterUpdateUseCase.invoke {
            Timber.d("Initializing app after new update")


            return@invoke true
        }
            appNotificationsManager.get().initAll(context)
    }


    companion object {
        private const val TAG = "MainViewModel"
    }
}