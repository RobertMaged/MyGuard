package com.rmsr.myguard.utils

import com.rmsr.myguard.BuildConfig
import timber.log.Timber

object MyLog {

    private val isDebug: Boolean
        get() = BuildConfig.DEBUG

    @JvmStatic
    @JvmOverloads
    fun d(tag: String?, msg: String, logThreadName: Boolean = false) = when {
            tag != null -> Timber.tag(tag).d(msg)
            else -> Timber.d(msg)
        }

    @JvmStatic
    @JvmOverloads
    fun d(tag: String, msg: String?, tr: Throwable?, logThreadName: Boolean = false) {
        Timber.tag(tag).d(tr, msg)
    }

    @JvmStatic
    @JvmOverloads
    fun e(tag: String?, msg: String, logThreadName: Boolean = false) = when {
        tag != null -> Timber.tag(tag).e(msg)
        else -> Timber.e(msg)
    }

    @JvmStatic
    @JvmOverloads
    fun e(
        tag: String?,
        msg: String?,
        tr: Throwable?,
        logThreadName: Boolean = false,
        throwIfDebugApp: Boolean = false,
    ) {
        when {
            tag != null -> Timber.tag(tag).e(tr, msg)
            else -> Timber.e(tr, msg)
        }

        if (throwIfDebugApp && isDebug && tr != null)
            throw tr
    }

    @JvmStatic
    @JvmOverloads
    fun w(
        tag: String?,
        msg: String?,
        tr: Throwable?,
        logThreadName: Boolean = false,
        throwIfDebugApp: Boolean = false,
    ) {
        when {
            tag != null -> Timber.tag(tag).w(tr, msg)
            else -> Timber.w(tr, msg)
        }

        if (throwIfDebugApp && isDebug && tr != null)
            throw tr
    }
}
