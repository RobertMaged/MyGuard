package com.rmsr.myguard.data.preferences.di

import com.rmsr.myguard.data.preferences.MyGuardStatePref
import com.rmsr.myguard.data.preferences.PrefAppMainSyncTimeUpdater
import com.rmsr.myguard.data.preferences.SettingsImpl
import com.rmsr.myguard.domain.repository.Settings
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PreferencesModule {

    @Binds
    @Singleton
    abstract fun provideAppSyncTimeUpdater (
        appStatePref: MyGuardStatePref
    ): PrefAppMainSyncTimeUpdater

    @Binds
    @Singleton
    abstract fun provideSettingsImpl(
        settingsImpl: SettingsImpl,
    ): Settings

}