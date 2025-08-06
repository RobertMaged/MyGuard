package com.rmsr.myguard.domain.usecase.breaches

import com.rmsr.myguard.data.remote.PasswordsRemoteDataSource
import com.rmsr.myguard.data.repository.ErrorHandleImpl
import com.rmsr.myguard.data.repository.PasswordRepositoryImpl
import com.rmsr.myguard.domain.entity.errors.ErrorEntity
import com.rmsr.myguard.domain.entity.errors.InvalidPasswordException
import com.rmsr.myguard.domain.repository.ErrorHandler
import com.rmsr.myguard.domain.repository.PasswordRepository
import com.rmsr.myguard.utils.RxTestSchedulers
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import io.reactivex.rxjava3.core.Maybe
import io.reactivex.rxjava3.core.Single
import org.junit.Rule
import org.junit.Test

class CountPasswordLeaksUseCaseTest {

    @get:Rule
    val schedulers = RxTestSchedulers()

    private val errorHandler: ErrorHandler = ErrorHandleImpl()
    private val passwordApi = mockk<PasswordsRemoteDataSource>()
    private val repository: PasswordRepository = spyk((PasswordRepositoryImpl(passwordApi, errorHandler, schedulers)))

    private val useCase = CountPasswordLeaksUseCase(repository, errorHandler)

    @Test
    fun `invoke should return leak count when password is valid and repository is successful`() {
        val password = "password"
        val leakCount = 5
        every { repository.findPasswordLeaksCount(any()) } returns Maybe.just(leakCount)

        useCase.invoke(password).test().assertValue(leakCount)
    }

    @Test
    fun `invoke should return InvalidPasswordException when password is blank`() {
        val password = ""

        useCase.invoke(password).test().assertError(InvalidPasswordException::class.java)
    }

    @Test
    fun `invoke should return unknown error when repository fails`() {
        val password = "password"
        val error = RuntimeException("error")
        every { passwordApi.getHashSuffixes(any()) } returns Single.error(error)

        useCase.invoke(password).test().assertError(ErrorEntity.UnKnownError::class.java)
    }

    @Test
    fun `search should return success result when password is valid and repository is successful`() {
        val password = "password"
        val leakCount = 5
        every { repository.findPasswordLeaksCount(any()) } returns Maybe.just(leakCount)

        useCase.search(password).test().assertValue(Result.success(leakCount))
    }

    @Test
    fun `search should return failure with InvalidPasswordException when password is blank`() {
        val password = ""

        useCase.search(password).test().assertValue { it.isFailure && it.exceptionOrNull() is InvalidPasswordException }
    }

    @Test
    fun `search should return failure with unknown error when repository returns error`() {
        val password = "password"
        val error = Exception("validation error")
        every { repository.findPasswordLeaksCount(any()) } returns Maybe.error(error)

        useCase.search(password).test()
            .assertValue{it.isFailure}
            .assertValue { it.exceptionOrNull() is ErrorEntity.UnKnownError }
    }

    @Test
    fun `invoke should not call repository when password is blank`() {
        val password = " "
        useCase.invoke(password).test()
        verify(exactly = 0) { repository.findPasswordLeaksCount(any()) }
    }

    @Test
    fun `search should not call repository when password is blank`() {
        val password = " "
        useCase.search(password).test()
        verify(exactly = 0) { repository.findPasswordLeaksCount(any()) }
    }
}