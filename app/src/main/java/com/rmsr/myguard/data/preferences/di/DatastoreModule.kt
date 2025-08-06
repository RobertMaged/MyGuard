package com.rmsr.myguard.data.preferences.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.rmsr.myguard.di.ApplicationScope
import com.rmsr.myguard.utils.CoroutinesDispatchers
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.plus
import timber.log.Timber
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
class DatastoreModule {

    @Provides
    @Singleton
    fun provideDataStore(
        @ApplicationContext context : Context,
        @ApplicationScope scope: CoroutineScope,
        dispatcherProvider: CoroutinesDispatchers
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(

            ReplaceFileCorruptionHandler { exc ->
                Timber.w(exc, "Replacing current preference file due to corruption.")

                emptyPreferences()
            },
            scope = scope + dispatcherProvider.io(),
            produceFile = { context.preferencesDataStoreFile("myguard_state")}
        )

}