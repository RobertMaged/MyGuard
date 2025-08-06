package com.rmsr.myguard.data.remote

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.rmsr.myguard.data.remote.ErrorResponseBody.Companion.deserialize
import com.rmsr.myguard.domain.entity.errors.ErrorEntity
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import timber.log.Timber




internal fun OkHttpClient.Builder.addPasswordApiErrorInterceptor(): OkHttpClient.Builder =
    addInterceptor { chain ->

    val response = chain.proceed(chain.request())
    if (response.isSuccessful) return@addInterceptor response

    val errorBody = response.body.string().deserialize(response.code)

    Timber.d("Passwords API Error: ${response.code} - $errorBody")
    throw ErrorEntity.Api.PasswordApiError(response.code, errorBody?.message, null)
}

internal fun OkHttpClient.Builder.addLeaksApiErrorInterceptor(): OkHttpClient.Builder =
    addInterceptor { chain ->
        val response = chain.proceed(chain.request())

        if (response.isSuccessful)
            return@addInterceptor response

        throw response.use(::getResponseException)
    }

internal fun OkHttpClient.Builder.addLoggingInterceptor(fire: IFire?): OkHttpClient.Builder {

    val loggingInterceptor = HttpLoggingInterceptor {
        Timber.tag("Rob_Requests").d(it)
    }
    addInterceptor(loggingInterceptor)

    loggingInterceptor.level = HttpLoggingInterceptor.Level.BASIC

    fire ?: return this

    for (header in fire.authHeaders)
        loggingInterceptor.redactHeader(header.key)

    return this
}

internal fun OkHttpClient.Builder.addAuthInterceptor(
    fire: IFire
): OkHttpClient.Builder = addInterceptor { chain ->

    val requestBuilder = chain.request().newBuilder()

    for (header in fire.authHeaders)
        requestBuilder.addHeader(header.key, header.value)

    return@addInterceptor chain.proceed(requestBuilder.build())
}

private fun getResponseException(response: Response): LeaksApiError {

    if (response.code == 404) return LeaksApiError.NoLeaksFound(cause = null)

    val errorResponse = response.body.string().deserialize(response.code)

    val message = errorResponse?.message ?: "Unknown response error"

    Timber.d("Leaks API Error: ${response.code} - $errorResponse")

    return when (response.code) {
        400 -> LeaksApiError.BadRequest(msg = message, cause = null)
        401 -> LeaksApiError.Unauthorised(msg = message, cause = null)
        403 -> LeaksApiError.Forbidden(msg = message, cause = null)
        503 -> LeaksApiError.ServiceUnavailable(msg = message, cause = null)

        429 -> {
            val retryAfter = response.headers["retry-after"]?.toIntOrNull() ?: 2

            LeaksApiError.TooManyRequests(
                message = message,
                cause = null,
                waitMilliSeconds = Math.multiplyExact(retryAfter, 1000)
            )
        }

        else -> LeaksApiError.UnExpectedResponse(response.code, msg = message, cause = null)
    }
}

private data class ErrorResponseBody(
    val statusCode: Int,
    val message: String
) {
    companion object {
        val gson = Gson()

        fun String.deserialize(responseCode: Int): ErrorResponseBody? = try {
            gson.fromJson(this, ErrorResponseBody::class.java)
        }catch (e: JsonParseException){
            Timber.w(e, "Failed to parse error response body.")
            ErrorResponseBody(statusCode = responseCode, message = this)
        }
    }
}