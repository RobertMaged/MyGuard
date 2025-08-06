package com.rmsr.myguard.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.rmsr.myguard.data.remote.LeaksApiError
import com.rmsr.myguard.domain.entity.errors.AlreadyExistedRecordError
import com.rmsr.myguard.domain.entity.errors.ErrorEntity
import com.rmsr.myguard.domain.repository.ErrorHandler
import retrofit2.HttpException
import java.security.cert.CertificateException
import javax.inject.Inject

class ErrorHandleImpl @Inject constructor() : ErrorHandler {

    override fun getError(throwable: Throwable): ErrorEntity = when (throwable) {
        is ErrorEntity -> throwable
        is SQLiteConstraintException -> AlreadyExistedRecordError(
            throwable.message.orEmpty(),
            cause = throwable
        )
        is LeaksApiError -> {
            check(throwable !is LeaksApiError.NoLeaksFound){
                "LeaksApiError.NoLeaksFound should not be handled by ErrorHandleImpl, " +
                        "it should be handled by BreachesRepository"
            }

            ErrorEntity.Api.LeaksApiError(
                throwable.responseCode,
                throwable.message,
                throwable.cause
            )
        }
        is HttpException -> error("http exception should handled by interceptors")

        is CertificateException -> ErrorEntity.NetworkError.UnsecureConnection(
            throwable.message.orEmpty(),
            cause = throwable
        )

        else -> ErrorEntity.UnKnownError(
            throwable.message,
            throwable
        )
    }
}
