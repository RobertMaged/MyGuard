package com.rmsr.myguard.domain.entity.errors

import timber.log.Timber

sealed class ErrorEntity(message: String?, cause: Throwable?) : Exception(message, cause) {


    sealed class ValidationError(message: String, cause: Throwable? = null) :
        ErrorEntity(message, cause)

    sealed class Api(val responseCode: Int, message: String?, cause: Throwable?) :
        ErrorEntity(message, cause) {

        class PasswordApiError(
            responseCode: Int, message: String?, cause: Throwable?
        ) : Api(responseCode, message, cause)

        class LeaksApiError(
            responseCode: Int, message: String?, cause: Throwable?
        ) : Api(responseCode, message, cause)
    }

    sealed class NetworkError(message: String?, cause: Throwable?) :
        ErrorEntity(message, cause) {

        class UnsecureConnection(
            message: String?,
            cause: Throwable?
        ) : NetworkError(message, cause)

        class NoInternetConnection : NetworkError("No Internet Connection", null)

    }

    class UnKnownError(message: String?, cause: Throwable?) :
        ErrorEntity(message ?: "UnKnownError", cause) {

        init {
            Timber.d(cause, message)
        }
    }
}

class AlreadyExistedRecordError(
    message: String = "Already existed record.",
    cause: Throwable? = null,
) : ErrorEntity.ValidationError(message, cause)

//Todo implement this in data layer.
class NotExistedReferenceError(
    message: String = "This id has no existed reference.",
    cause: Throwable? = null,
) : ErrorEntity.ValidationError(message, cause)