package com.rmsr.myguard.data.repository

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.rmsr.myguard.data.database.FakeBreachDao
import com.rmsr.myguard.data.database.history_caching.HistoryCachingStrategyFactory
import com.rmsr.myguard.data.database.history_caching.HistoryDisabledStrategy
import com.rmsr.myguard.data.mapper.BreachEntityMapper
import com.rmsr.myguard.data.mapper.BreachRepositoryMappers
import com.rmsr.myguard.data.mapper.BreachResponseMapper
import com.rmsr.myguard.data.mapper.QueryEntityMapper
import com.rmsr.myguard.data.remote.BreachRemoteDataSourceInitFacade
import com.rmsr.myguard.data.remote.BreachesRemoteDataSource
import com.rmsr.myguard.data.remote.addLeaksApiErrorInterceptor
import com.rmsr.myguard.data.remote.pojo_response.BreachResponse
import com.rmsr.myguard.domain.entity.Breach
import com.rmsr.myguard.domain.entity.BreachId
import com.rmsr.myguard.domain.entity.SearchQuery
import com.rmsr.myguard.domain.entity.errors.ErrorEntity
import com.rmsr.myguard.utils.RxTestSchedulers
import io.mockk.every
import io.mockk.mockk
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Observable
import io.reactivex.rxjava3.observers.TestObserver
import io.reactivex.rxjava3.schedulers.Schedulers
import io.reactivex.rxjava3.schedulers.TestScheduler
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.Description
import retrofit2.Retrofit
import retrofit2.adapter.rxjava3.RxJava3CallAdapterFactory
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class BreachRepositoryImplTest {

    @get:Rule
    var rxSchedulers = RxTestSchedulers()

    private val testScheduler
        get() = rxSchedulers.scheduler as TestScheduler

    companion object {

        private const val RATE_LIMIT = 1000.toLong()

        private val breachMappers = BreachRepositoryMappers(
            BreachResponseMapper(), BreachEntityMapper(), QueryEntityMapper()
        )

        private lateinit var breachDao: FakeBreachDao

        private lateinit var breachRemoteSource: BreachesRemoteDataSource


        private val apiFacade: BreachRemoteDataSourceInitFacade = mockk{
            every { initIfNot() } returns Completable.complete()
        }


        private val historyStrategyFactory: HistoryCachingStrategyFactory = mockk{
            every { fromMode(any()) } returns HistoryDisabledStrategy()
        }

        private lateinit var server: MockWebServer

        private val allBreachesJson: String = getJson("all_breaches")

    }

    private lateinit var breachRepository: BreachRepositoryImpl

    @Before
    fun startUp() {
        breachDao = FakeBreachDao().apply {
            val allBreaches = Gson().fromJson<List<BreachResponse>>(
                allBreachesJson,
                object : TypeToken<List<BreachResponse>>() {}.type
            )

            val breachesEntities = breachMappers.breachResponse.map(allBreaches)
            insert(breachesEntities)
        }

        server = MockWebServer()
        server.start()
        val baseUrl = server.url("/")

        breachRemoteSource = Retrofit.Builder()
            .baseUrl(baseUrl)
            .addConverterFactory(GsonConverterFactory.create())
            .addCallAdapterFactory(
                RxJava3CallAdapterFactory.createSynchronous()
            )
            .client(OkHttpClient.Builder().addLeaksApiErrorInterceptor().build())
            .build()
            .create(BreachesRemoteDataSource::class.java)


        breachRepository = BreachRepositoryImpl(
            apiFacade,
            breachRemoteSource,
            breachDao,
            breachMappers,
            { upstream -> upstream },
            historyStrategyFactory,
            ErrorHandleImpl(),
            rxSchedulers
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private val breachesMockResponse = MockResponse().apply {
        setResponseCode(200)
        setBody("""[{"Name":"Adobe"},{"Name":"Gawker"}]""")
    }

    private val errorMockResponse = MockResponse().apply {
        setResponseCode(429)
        addHeader("retry-after", "4")
        setBody("""{ "statusCode": 429, "message": "Rate limit is exceeded. Try again in 4 seconds." }""")
    }

    @Test()
    fun `given search query to searchForLeaks return two breaches`() {
        server.enqueue(breachesMockResponse)

        val observer = breachRepository.searchForLeaks(SearchQuery.Email("test")).test()

        observer.assertNoErrors()
            .assertValue { it.size == 2 }

        val request = server.takeRequest(1000, TimeUnit.MILLISECONDS)


        assertThat(
            request?.path?.contains(
                BreachesRemoteDataSource.BREACH_ACCOUNT_SERVICE
            )
        ).isTrue()

    }

    @Test
    fun `searchForLeaks with email and no leaks returns empty`() {
        server.enqueue(MockResponse().setResponseCode(404))
        val observer = breachRepository.searchForLeaks(SearchQuery.Email("test@test.com")).test()
        observer.assertNoErrors().assertNoValues()
    }

    @Test
    fun `searchForLeaks with phone and no leaks returns empty`() {
        server.enqueue(MockResponse().setResponseCode(404))
        val observer = breachRepository.searchForLeaks(SearchQuery.Phone("1234567890")).test()
        observer.assertNoErrors().assertNoValues()
    }

    @Test
    fun `searchForLeaks with domain returns breaches`() {
        val observer = breachRepository.searchForLeaks(SearchQuery.Domain("adobe.com")).test()
        observer.assertNoErrors().assertValue { it.isNotEmpty() }
    }

    @Test
    fun `searchForLeaks with domain and no leaks returns empty`() {
        val observer = breachRepository.searchForLeaks(SearchQuery.Domain("nonexistent.com")).test()
        observer.assertNoErrors().assertNoValues()
    }

    @Test
    fun `searchForLeaks with domain name returns breaches`() {
        val observer = breachRepository.searchForLeaks(SearchQuery.DomainName("Adobe")).test()
        observer.assertNoErrors().assertValue { it.count() == 1 }
    }

    @Test
    fun `searchForLeaks with domain name and no leaks returns empty`() {
        val observer = breachRepository.searchForLeaks(SearchQuery.DomainName("NonExistent")).test()
        observer.assertNoErrors().assertNoValues()
    }

    @Test
    fun `searchForLeaks with api error returns api error`() {
        server.enqueue(errorMockResponse)
        val observer = breachRepository.searchForLeaks(SearchQuery.Email("test@test.com")).test()
        observer.assertError(ErrorEntity.Api.LeaksApiError::class.java)
    }


    @Test
    fun `searchForLeaksIds with email returns list of ids`() {
        server.enqueue(breachesMockResponse)
        val observer = breachRepository.searchForLeaksIds(SearchQuery.Email("test@test.com")).test()
        observer.assertNoErrors().assertValue { it.isNotEmpty() }
    }

    @Test
    fun `searchForLeaksIds with email and no leaks returns empty`() {
        server.enqueue(MockResponse().setResponseCode(404))
        val observer = breachRepository.searchForLeaksIds(SearchQuery.Email("test@test.com")).test()
        observer.assertNoErrors().assertNoValues()
    }

    @Test
    fun `searchForLeaksIds with phone returns list of ids`() {
        server.enqueue(breachesMockResponse)
        val observer = breachRepository.searchForLeaksIds(SearchQuery.Phone("1234567890")).test()
        observer.assertNoErrors().assertValue { it.isNotEmpty() }
    }

    @Test
    fun `searchForLeaksIds with phone and no leaks returns empty`() {
        server.enqueue(MockResponse().setResponseCode(404))
        val observer = breachRepository.searchForLeaksIds(SearchQuery.Phone("1234567890")).test()
        observer.assertNoErrors().assertNoValues()
    }

    @Test
    fun `searchForLeaksIds with domain returns list of ids`() {
        val observer = breachRepository.searchForLeaksIds(SearchQuery.Domain("adobe.com")).test()
        observer.assertNoErrors().assertValue { it.isNotEmpty() }
    }

    @Test
    fun `searchForLeaksIds with domain and no leaks returns empty`() {
        val observer = breachRepository.searchForLeaksIds(SearchQuery.Domain("nonexistent.com")).test()
        observer.assertNoErrors().assertNoValues()
    }

    @Test
    fun `searchForLeaksIds with domain name returns list of ids`() {
        val observer = breachRepository.searchForLeaksIds(SearchQuery.DomainName("Adobe")).test()
        observer.assertNoErrors().assertValue { it.isNotEmpty() }
    }

    @Test
    fun `searchForLeaksIds with domain name and no leaks returns empty`() {
        val observer = breachRepository.searchForLeaksIds(SearchQuery.DomainName("NonExistent")).test()
        observer.assertNoErrors().assertNoValues()
    }

    @Test
    fun `searchForLeaksIds with api error returns api error`() {
        server.enqueue(errorMockResponse)
        val observer = breachRepository.searchForLeaksIds(SearchQuery.Email("test@test.com")).test()
        observer.assertError(ErrorEntity.Api.LeaksApiError::class.java)
    }


    @Test
    fun `getAllBreaches returns all breaches`() {
        val observer = breachRepository.getAllBreaches().test()
        observer.assertNoErrors().assertValue { it.isNotEmpty() }
    }

    @Test
    fun `getAllBreaches when no breaches returns empty`() {
        breachDao.db.clear()

        val observer = breachRepository.getAllBreaches().test()
        observer.assertNoErrors().assertNoValues()
    }

    @Test
    fun `getBreachById when no breach returns empty`() {
        val observer = breachRepository.getBreachById(BreachId(9999)).test()
        observer.assertNoErrors().assertNoValues()
    }

    @Test
    fun `getBreachesByIds returns breaches`() {
        breachDao.db.take(2).mapIndexed{ i, breachEntity -> breachEntity.copy(id = i.toLong()+1) }.apply (breachDao::insert)
        val observer = breachRepository.getBreachesByIds(listOf(1L, 2L)).test()
        observer.assertNoErrors().assertValue { it.size == 2 }
    }

    @Test
    fun `getBreachesByIds when no breaches returns empty`() {
        val observer = breachRepository.getBreachesByIds(listOf(9999L, 9998L)).test()
        observer.assertNoErrors().assertNoValues()
    }

    @Test
    fun `getBreachesByIds with list of BreachId returns breaches`() {
        breachDao.db.take(2).mapIndexed{ i, breachEntity -> breachEntity.copy(id = i.toLong()+1) }.apply (breachDao::insert)
        val observer = breachRepository.getBreachesByIds(listOf(BreachId(1), BreachId(2))).test()
        observer.assertNoErrors().assertValue { it.size == 2 }
    }

    @Test
    fun `getBreachesByIds with list of BreachId and no breaches returns empty`() {
        val observer = breachRepository.getBreachesByIds(listOf(BreachId(9999), BreachId(9998))).test()
        observer.assertNoErrors().assertNoValues()
    }

    ///////////////////////// Rate limit test ////////////////////////////////////////

    @Test
    @Ignore
    fun `make sure call searchForLeaks() respects rateLimit`() {
        val noLeaksErrorResponse = MockResponse().apply {
            setResponseCode(404)
        }
        val serviceNotAvailableErrorResponse = MockResponse().apply {
            setResponseCode(503)
        }
        server.enqueue(breachesMockResponse)
        server.enqueue(noLeaksErrorResponse)
        server.enqueue(breachesMockResponse)
        server.enqueue(serviceNotAvailableErrorResponse)

        val queries = List(4) { SearchQuery.Email("test") }
        val observers = mutableListOf<TestObserver<List<Breach>>>()

        for ((i, query) in queries.withIndex())
            observers.add(i, breachRepository.searchForLeaks(query).test())


        testScheduler.triggerActions()
        observers[0].assertNoErrors().assertValue { it.size == 2 }
        observers[1].assertNotComplete().assertNoErrors().assertNoValues()
        observers[2].assertNotComplete().assertNoErrors().assertNoValues()
        observers[3].assertNotComplete().assertNoErrors().assertNoValues()

        testScheduler.advanceTimeBy(
            RATE_LIMIT + 2,
            TimeUnit.MILLISECONDS
        )
        observers[1].assertNoErrors().assertNoValues().assertComplete()
        observers[2].assertNotComplete().assertNoErrors().assertNoValues()
        observers[3].assertNotComplete().assertNoErrors().assertNoValues()

        testScheduler.advanceTimeBy(
            RATE_LIMIT + 2,
            TimeUnit.MILLISECONDS
        )
        observers[2].assertNoErrors().assertValue { it.size == 2 }
        observers[3].assertNotComplete().assertNoErrors().assertNoValues()

        testScheduler.advanceTimeBy(
            RATE_LIMIT + 2,
            TimeUnit.MILLISECONDS
        )
        observers[3].assertNotComplete().assertNoValues().assertError {
            it is ErrorEntity.Api.LeaksApiError && it.responseCode == 503
        }
    }


    // "Must Run on non test threads."
    @Test
    @Ignore
    fun `make sure call searchForLeaks() for List respects rateLimit`() {
        // test done on with real schedulers and clocks.
        rxSchedulers.finished(Description.EMPTY)
        rxSchedulers.scheduler = Schedulers.trampoline()

        repeat(4) { server.enqueue(breachesMockResponse) }

        val queries = List(4) { SearchQuery.Email("test") }

        Observable.fromIterable(queries)
            .subscribeOn(rxSchedulers.scheduler)
            .flatMapMaybe { query ->
                breachRepository.searchForLeaksIds(query).subscribeOn(Schedulers.io())
            }
            .toList()
            .blockingGet()
            .run {
                assertThat(size).isEqualTo(4)
            }
//            .test()
//            .assertNoErrors()
//            .assertComplete()
//            .assertValueCount(4)

        server.enqueue(breachesMockResponse)
        server.enqueue(breachesMockResponse)
        server.enqueue(errorMockResponse)
        server.enqueue(breachesMockResponse)
        server.enqueue(breachesMockResponse)

        Observable.fromIterable(queries)
            .concatMapMaybeDelayError { query ->
                breachRepository.searchForLeaks(query).subscribeOn(Schedulers.io())
                    .map { it.map(Breach::title) }
            }
            .toList()
            .blockingGet()
            .run {
                assertThat(size).isEqualTo(4)
            }
//        .test()
////        .assertError(ErrorEntity.ApiError::class.java)
//        .assertNoErrors()
//        .assertValueCount(4)
//        .assertComplete()
    }

    @Test
    @Ignore
    fun `make sure all requests queue disposed when one request return rateLimit error`() {
        server.enqueue(breachesMockResponse)
        server.enqueue(errorMockResponse)
        server.enqueue(breachesMockResponse)

        val queries = List(3) { SearchQuery.Email("test") }
        val observers = mutableListOf<TestObserver<List<Breach>>>()

        for ((i, query) in queries.withIndex())
            observers.add(i, breachRepository.searchForLeaks(query).test())


        testScheduler.triggerActions()
        observers[0].assertNoErrors().assertValue { it.size == 2 }
        observers[1].assertNotComplete().assertNoErrors().assertNoValues()
        observers[2].assertNotComplete().assertNoErrors().assertNoValues()

        testScheduler.advanceTimeBy(
            RATE_LIMIT + 2,
            TimeUnit.MILLISECONDS
        )
        observers[1].assertError {
            it is ErrorEntity.Api.LeaksApiError && it.responseCode == 429
        }
        observers[2].assertNotComplete().assertNoErrors().assertNoValues()

        testScheduler.advanceTimeBy(
            RATE_LIMIT + 1000,
            TimeUnit.MILLISECONDS
        )

        observers[2].assertNotComplete().assertNoErrors().assertNoValues()
    }

    @Test
    @Ignore
    fun `api return rateLimit error, watch waitMillis updates`() {
        val twoBreachResponse = MockResponse()
        twoBreachResponse.setResponseCode(200)
        twoBreachResponse.setBody("""[{"Name":"Adobe"},{"Name":"Gawker"}]""")

        val tryAfterSeconds = 4

        val errorResponse = MockResponse()
        errorResponse.setResponseCode(429)
        errorResponse.addHeader("retry-after", tryAfterSeconds.toString())
        errorResponse.setBody("""{ "statusCode": 429, "message": "Rate limit is exceeded. Try again in $tryAfterSeconds seconds." }""")

        repeat(4) { i ->
            server.enqueue(if (i == 1) errorResponse else twoBreachResponse)
        }


//        val waitMillis = breachRepository.javaClass.getDeclaredField("waitMillis")
        val waitMillis = breachRepository.javaClass.getDeclaredField("rateLimitManager")
            .let { reflectField ->
                reflectField.isAccessible = true

                val innerClass = reflectField[breachRepository]
                innerClass.javaClass.getDeclaredField("waitMillis").let {
                    it.isAccessible = true
                    it[innerClass] as AtomicInteger
                }
            }

        assertThat(waitMillis.get()).isEqualTo(RATE_LIMIT)

        val queries = List(3) { SearchQuery.Email("test") }
        val observers = mutableListOf<TestObserver<List<Breach>>>()

        for ((i, query) in queries.withIndex())
            observers.add(i, breachRepository.searchForLeaks(query).test())


        testScheduler.triggerActions()

        assertThat(waitMillis.get()).isEqualTo(RATE_LIMIT)

        testScheduler.advanceTimeBy(
            RATE_LIMIT + 2,
            TimeUnit.MILLISECONDS
        )
        observers[1].assertError {
            assertThat(it.message).contains("busy")
            it is ErrorEntity.Api.LeaksApiError && it.responseCode == 429
        }

        assertWithMessage("waitMillis should updated to error response wait seconds")
            .that(waitMillis.get()).isEqualTo(tryAfterSeconds * 1000)


        testScheduler.advanceTimeBy(
            RATE_LIMIT + 1000, TimeUnit.MILLISECONDS
        )
        observers[2].assertNotComplete().assertNoErrors().assertNoValues()
            .withTag("Request should be disposed.")

        assertThat(waitMillis.get()).isEqualTo(tryAfterSeconds * 1000)

        testScheduler.advanceTimeTo(0, TimeUnit.MILLISECONDS)

        val newRequest = breachRepository.searchForLeaks(queries.first()).test()

        testScheduler.advanceTimeBy(
            RATE_LIMIT + 2, TimeUnit.MILLISECONDS
        )
        newRequest.assertNotComplete().assertNoErrors().assertNoValues()
        testScheduler.advanceTimeBy(
            (tryAfterSeconds * 1000) - RATE_LIMIT + 2,
            TimeUnit.MILLISECONDS
        )
        newRequest.assertNoErrors().assertValue { it.size == 2 }

        assertThat(waitMillis.get()).isEqualTo(RATE_LIMIT)
    }


}

private fun getJson(
    fileName: String,
    path: String = "src/test/java/com/rmsr/myguard/data/remote/responses/json"
): String {
    return File("$path/$fileName.json").readText()
}
