package com.rmsr.myguard.data.remote

import com.rmsr.myguard.data.remote.pojo_response.BreachResponse
import com.rmsr.myguard.data.remote.pojo_response.PasteResponse
import io.reactivex.rxjava3.core.Single
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface BreachesRemoteDataSource : BreachesRemoteNoAuthDataSource {

    @GET("/api/v3/$BREACH_ACCOUNT_SERVICE/{accountOrPhone}")
    fun getBreachesByAccountOrPhone(
        @Path("accountOrPhone") query: String,
        @Query("truncateResponse") truncate: Boolean = true
    ): Single<List<BreachResponse>>

    companion object {
        const val API_BREACHES_BASE_URL = BreachesRemoteNoAuthDataSource.API_BREACHES_BASE_URL
        const val BREACH_ACCOUNT_SERVICE = "breachedaccount"

        /**
         * API is limited to 10 requests per 1 minute,
         * Which means 1 request every 6 seconds.
         *
         * Also 500 milliseconds is added to make safe request without exceeding limit.
         */
        const val API_BREACHES_RATE_LIMIT_MILLIS: Int = 6500

        val AUTH_PATHS = arrayOf(
            "/api/v3/$BREACH_ACCOUNT_SERVICE/"
        )
    }
}

/**
 * Breach Remote Data Source interface For no auth needed requests endpoints
 */
interface BreachesRemoteNoAuthDataSource {

    @GET("/api/v3/breaches")
    fun getAllBreachesFromApi(): Single<List<BreachResponse>>

    @GET("/api/v3/pasteaccount/{account}")
    fun getPastesByAccount(@Path("account") account: String): Single<List<PasteResponse>>

    @GET("/api/v3/latestbreach")
    fun getLatestBreach(): Single<BreachResponse>

    @GET("/api/v3/dataclasses")
    fun getAllCompromisedDataClasses(): Single<List<String>>

    @GET("/api/v3/breaches")
    fun getBreachByDomain(@Query("domain") domainName: String): Single<List<BreachResponse>>

    @GET("/api/v3/breach/{name}")
    fun getBreachByName(@Path("name") name: String): Single<BreachResponse>

    companion object{
        const val API_BREACHES_BASE_URL = "https://haveibeenpwned.com"
    }
}