package com.rmsr.myguard.analytics

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.logEvent
import android.os.Bundle
import timber.log.Timber
import javax.inject.Inject

private const val TAG = "FirebaseAnalyticsHelper"

/**
 * Implementation of `AnalyticsHelper` which logs events to a Firebase backend.
 */
internal class FirebaseAnalyticsHelper @Inject constructor(
    private val firebaseAnalytics: FirebaseAnalytics,
) : AnalyticsHelper {

    override fun logEvent(event: AnalyticsEvent) {
        val bundle = Bundle()

        for ((key, value) in event.extras)
        // Truncate parameter keys and values according to firebase maximum length values.
            when (value) {
                is String -> bundle.putString(key.take(40), value.take(100))
                is Int -> bundle.putLong(key.take(40), value.toLong())
                is Long -> bundle.putLong(key.take(40), value)
                is Double -> bundle.putDouble(key.take(40), value)
                is Boolean -> bundle.putBoolean(key.take(40), value)

                else -> {
                    val argumentException = IllegalArgumentException(
                        "Firebase Analytics is not supporting value data type for event: ${event.type} with key: $key"
                    )
                    Timber.tag(TAG)
                        .w(argumentException, "Ignoring event extra log")
                }
            }

        firebaseAnalytics.logEvent(event.type, bundle)
    }
}
