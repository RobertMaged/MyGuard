package com.rmsr.myguard.data.repository

import com.rmsr.myguard.data.remote.PasswordsRemoteDataSource
import com.rmsr.myguard.domain.entity.errors.ErrorEntity
import com.rmsr.myguard.utils.RxTestSchedulers
import io.mockk.MockKAnnotations
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.reactivex.rxjava3.core.Single
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class PasswordRepositoryImplTest {
    @get:Rule
    var rxSchedulers = RxTestSchedulers()

    @MockK
    lateinit var passwordApi: PasswordsRemoteDataSource

    private val errorHandler = ErrorHandleImpl()

    private lateinit var repository: PasswordRepositoryImpl

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)
        repository = PasswordRepositoryImpl(passwordApi, errorHandler, rxSchedulers)
    }

    @Test
    fun `findPasswordLeaksCount returns count when leak found`() {
        val hash = "ABCDE1234567890"
        val first5 = "ABCDE"
        val rest = "1234567890"
        val apiResponse = "1234567890:42\nOTHERHASH:1\n"
        every { passwordApi.getHashSuffixes(first5hashChars = first5) } returns Single.just(
            apiResponse
        )

        val testObserver = repository.findPasswordLeaksCount(hash).test()
        testObserver.assertComplete()
        testObserver.assertValue(42)
    }

    @Test
    fun `findPasswordLeaksCount returns empty when no leak found`() {
        val hash = "ABCDE1234567890"
        val first5 = "ABCDE"
        val rest = "1234567890"
        val apiResponse = "OTHERHASH:1\n"
        every { passwordApi.getHashSuffixes(first5hashChars = first5) } returns Single.just(
            apiResponse
        )

        val testObserver = repository.findPasswordLeaksCount(hash).test()
        testObserver.assertComplete()
        testObserver.assertNoValues()
    }

    @Test
    fun `findPasswordLeaksCount handles IOException`() {
        val hash = "ABCDE1234567890"
        val first5 = "ABCDE"
        every { passwordApi.getHashSuffixes(first5hashChars = first5) } returns Single.error(
            ErrorEntity.NetworkError.NoInternetConnection()
        )

        val testObserver = repository.findPasswordLeaksCount(hash).test()
        testObserver.assertError(ErrorEntity.NetworkError.NoInternetConnection::class.java)
    }

    @Test
    fun `findPasswordLeaksCount should not gets HttpExceptions in first place`() {
        val hash = "ABCDE1234567890"
        val first5 = "ABCDE"

        // http exception with raw response error 404 and body `NotFound`, with host url `api.password.com`
        val httpException = HttpException(
            Response.error<String>(
                "Not found".toResponseBody(null),
                okhttp3.Response.Builder()
                    .request(
                        okhttp3.Request.Builder()
                            .url("https://api.pwnedpasswords.com/range/$first5").build()
                    )
                    .protocol(okhttp3.Protocol.HTTP_1_1)
                    .code(404)
                    .message("Not Found")
                    .build()
            )
        )


        every { passwordApi.getHashSuffixes(first5hashChars = first5) } returns Single.error(
            httpException
        )

        val testObserver = repository.findPasswordLeaksCount(hash).test()
        testObserver.assertError(IllegalStateException::class.java)
    }

    @Test
    fun `findPasswordLeaksCount handles unknown error`() {
        val hash = "ABCDE1234567890"
        val first5 = "ABCDE"
        every { passwordApi.getHashSuffixes(first5hashChars = first5) } returns Single.error(
            RuntimeException("Unknown error")
        )

        val testObserver = repository.findPasswordLeaksCount(hash).test()
        testObserver.assertError(ErrorEntity.UnKnownError::class.java)
    }

    @Test
    fun `findPasswordLeaksCount handles empty response`() {
        val hash = "ABCDE1234567890"
        val first5 = "ABCDE"
        every { passwordApi.getHashSuffixes(first5hashChars = first5) } returns Single.just("")

        val testObserver = repository.findPasswordLeaksCount(hash).test()
        testObserver.assertComplete()
        testObserver.assertNoValues()
    }


}