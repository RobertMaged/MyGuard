package com.rmsr.myguard.data.repository

import com.google.common.util.concurrent.RateLimiter
import com.rmsr.myguard.data.remote.BreachesRemoteDataSource
import com.rmsr.myguard.data.remote.LeaksApiError
import com.rmsr.myguard.data.remote.pojo_response.BreachResponse
import io.reactivex.rxjava3.core.Single
import io.reactivex.rxjava3.core.SingleSource
import io.reactivex.rxjava3.core.SingleTransformer
import io.reactivex.rxjava3.disposables.CompositeDisposable
import io.reactivex.rxjava3.disposables.Disposable
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BreachesApiRateLimiter : SingleTransformer<List<BreachResponse>, List<BreachResponse>> {

    val defaultRate: Double

    @Inject constructor(){
        defaultRate =  calculateQPS(BreachesRemoteDataSource.API_BREACHES_RATE_LIMIT_MILLIS)
    }

    constructor(rateInMillis: Int) {
        defaultRate = calculateQPS(rateInMillis)
    }


    private val limiter by lazy { RateLimiter.create(defaultRate) }

    private val delayedRequestsDisposables = CompositeDisposable()

    override fun apply(upstream: Single<List<BreachResponse>>): SingleSource<List<BreachResponse>> {

        var disposable: Disposable? = null

        return Single.defer {
            upstream

                //api request is hit so remove it from delayed(waiting) requests.
                .doOnSubscribe {
                    disposable?.let(delayedRequestsDisposables::delete)
                }

                .delaySubscription(
                    Single.fromCallable {

                        val spentBlockingSeconds = limiter.acquire()
                        Timber.tag("LimiterBlock")
                            .d("requiring limit for upstream, $spentBlockingSeconds spent blocking.")

                    }
                )
        }
            .doOnSubscribe { disposable = it.also(delayedRequestsDisposables::add) }

            //only executed if RateLimit error response
            .doOnError { thr ->

                if (thr !is LeaksApiError.TooManyRequests) return@doOnError

                val newWaitMillis =
                    maxOf(BreachesRemoteDataSource.API_BREACHES_RATE_LIMIT_MILLIS, thr.waitMilliSeconds)

                limiter.rate = calculateQPS(newWaitMillis)

                //to make sure any acquires with previous limit are consumed.
//                        limiter.acquire()
                Timber.tag("LimiterBlock")
                    .d("editing limit for coming requests, ${limiter.acquire()}")

                // FIXME: client side now should decide for requests that exceed rate limit -
                //  if should be error delayed, swallowed, or disposed.

                // cancel all remaining requests, current is not included.
                /* delayedRequestsDisposables.clear() */
            }

            // resubscribe to the same request considering the new rate limit.
            .retry(1) { thr -> thr is LeaksApiError.TooManyRequests }

            //reset rate limit only on next success api response.
            .doOnSuccess {
                if (limiter.rate != defaultRate)
                    limiter.rate = defaultRate
            }
            //NoLeaksFound also represent success api response.
            .doOnError { thr ->
                if (thr !is LeaksApiError.NoLeaksFound) return@doOnError

                if (limiter.rate != defaultRate)
                    limiter.rate = defaultRate
            }

            //only useful when down stream dispose request while it's in delay and not called api yet.
            .doFinally {
                disposable?.let(delayedRequestsDisposables::delete)
            }
    }

    private fun calculateQPS(millis: Int): Double {
        val nRequests = 1
        val perMillis = millis
        val withSafetyDelay = perMillis + 500
        val finallyPerSecond = withSafetyDelay / 1000.toDouble()

        return nRequests / finallyPerSecond
    }

}