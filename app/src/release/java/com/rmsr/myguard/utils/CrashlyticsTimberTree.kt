package com.rmsr.myguard.utils

import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics
import timber.log.Timber

object CrashlyticsTimberTree : Timber.Tree() {

    private val crashlytics by lazy { FirebaseCrashlytics.getInstance() }
    private const val CRASHLYTICS_KEY_PRIORITY = "priority"
    private const val CRASHLYTICS_KEY_TAG = "tag"
    private const val CRASHLYTICS_KEY_MESSAGE = "message"


    override fun isLoggable(tag: String?, priority: Int): Boolean {
        return priority == Log.WARN || priority == Log.ERROR || priority == Log.ASSERT
    }

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {


        crashlytics.setCustomKey(CRASHLYTICS_KEY_PRIORITY, priority)

        if (tag != null) {
            crashlytics.setCustomKey(CRASHLYTICS_KEY_TAG, tag)
        }

        crashlytics.setCustomKey(CRASHLYTICS_KEY_MESSAGE, message)

        if (t == null)
            crashlytics.recordException(Exception(message))
        else
            crashlytics.recordException(t)

    }

}

object ReleaseTree : Timber.Tree() {

    override fun isLoggable(tag: String?, priority: Int): Boolean {
        return priority != Log.DEBUG && priority != Log.VERBOSE
    }

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?){
        when (priority) {
            Log.INFO -> Log.i(tag, message, t)
            Log.WARN -> Log.w(tag, message, t)
            Log.ERROR -> Log.e(tag, message, t)
        }
    }


}