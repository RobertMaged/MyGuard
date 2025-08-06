package com.rmsr.myguard.analytics

/**
 * Interface for logging analytics events. See `FirebaseAnalyticsHelper` and
 * `StubAnalyticsHelper` for implementations.
 */
interface AnalyticsHelper {
    fun logEvent(event: AnalyticsEvent)

    fun logEvent(type: String, extrasBlock: AnalyticsEvent.ParamBuilder.() -> Unit = {}) {
        val extras: List<AnalyticsEvent.Param> = AnalyticsEvent.ParamBuilder().run {
            extrasBlock()
            build()
        }

        this.logEvent(AnalyticsEvent(type, extras))
    }
}
