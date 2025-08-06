package com.rmsr.myguard.di

import com.rmsr.myguard.BuildConfig
import com.rmsr.myguard.data.remote.BreachesRemoteDataSource
import com.rmsr.myguard.data.remote.BreachesRemoteNoAuthDataSource
import com.rmsr.myguard.data.remote.Fire
import com.rmsr.myguard.data.remote.IFire
import com.rmsr.myguard.data.remote.PasswordsRemoteDataSource
import com.rmsr.myguard.data.remote.addAuthInterceptor
import com.rmsr.myguard.data.remote.addLeaksApiErrorInterceptor
import com.rmsr.myguard.data.remote.addLoggingInterceptor
import com.rmsr.myguard.data.remote.addPasswordApiErrorInterceptor
import com.rmsr.myguard.data.remote.secureWithCertificatePinning
import com.rmsr.myguard.domain.entity.errors.ErrorEntity
import com.rmsr.myguard.domain.utils.ConnectionMonitor
import com.rmsr.myguard.domain.utils.NetworkStatus
import com.rmsr.myguard.utils.RxSchedulers
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.adapter.rxjava3.RxJava3CallAdapterFactory
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.converter.scalars.ScalarsConverterFactory
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RetrofitModule {

    @Provides
    @Singleton
    fun provideBreachesNoAuthService(
        networkConnection: ConnectionMonitor,
        rxSchedulersProvider: RxSchedulers
    ): BreachesRemoteNoAuthDataSource {

        val clientBuilder = OkHttpClient.Builder()
            .addNetworkStatusInterceptor(networkConnection)
            .addLeaksApiErrorInterceptor()

        // DEBUGONLY:
        if (BuildConfig.DEBUG)
            clientBuilder.addLoggingInterceptor(null)


        return Retrofit.Builder()
            .baseUrl(BreachesRemoteNoAuthDataSource.API_BREACHES_BASE_URL)
            .addCallAdapterFactory(RxJava3CallAdapterFactory.createWithScheduler(rxSchedulersProvider.io()))
            .addConverterFactory(GsonConverterFactory.create())
            .client(clientBuilder.build())
            .build()
            .create(BreachesRemoteNoAuthDataSource::class.java)
    }

    @Provides
    @Singleton
    @Named("auth")
    fun provideBreachesService(
        networkConnection: ConnectionMonitor,
        fire: IFire,
        rxSchedulersProvider: RxSchedulers
    ): BreachesRemoteDataSource {

        val clientBuilder = OkHttpClient.Builder()
            .addNetworkStatusInterceptor(networkConnection)
            .addAuthInterceptor(fire)
            .secureWithCertificatePinning(fire)
            .addLeaksApiErrorInterceptor()

        // DEBUGONLY:
        if (BuildConfig.DEBUG)
            clientBuilder.addLoggingInterceptor(fire)


        return Retrofit.Builder()
            .baseUrl(BreachesRemoteDataSource.API_BREACHES_BASE_URL)
            .addCallAdapterFactory(RxJava3CallAdapterFactory.createWithScheduler(rxSchedulersProvider.io()))
            .addConverterFactory(GsonConverterFactory.create())
            .client(clientBuilder.build())
            .build()
            .create(BreachesRemoteDataSource::class.java)
    }

    @Provides
    @Singleton
    fun providePasswordsService(
        networkConnection: ConnectionMonitor,
    ): PasswordsRemoteDataSource {
        val client = OkHttpClient.Builder()
            .addNetworkStatusInterceptor(networkConnection)
            .addPasswordApiErrorInterceptor()
            .build()

        return Retrofit.Builder()
            .baseUrl(PasswordsRemoteDataSource.API_PASSWORDS_BASE_URL)
            .addCallAdapterFactory(RxJava3CallAdapterFactory.createSynchronous())
            .addConverterFactory(ScalarsConverterFactory.create())
            .client(client)
            .build()
            .create(PasswordsRemoteDataSource::class.java)
    }

    @Provides
    @Singleton
    fun provideFire(): IFire = Fire

    private fun OkHttpClient.Builder.addNetworkStatusInterceptor(
        networkConnection: ConnectionMonitor,
    ): OkHttpClient.Builder = addInterceptor { chain ->

        if (networkConnection.status != NetworkStatus.Online)
            throw ErrorEntity.NetworkError.NoInternetConnection()

        chain.proceed(chain.request())
    }

}
