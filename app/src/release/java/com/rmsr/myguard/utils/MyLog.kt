package com.rmsr.myguard.utils

import timber.log.Timber

object MyLog {


    @JvmStatic
    @JvmOverloads
    fun d(tag: String?, msg: String, logThreadName: Boolean = false) = Unit

    @JvmStatic
    @JvmOverloads
    fun d(tag: String, msg: String?, tr: Throwable?, logThreadName: Boolean = false) = Unit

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
    ) = when {
        tag != null -> Timber.tag(tag).e(tr, msg)
        else -> Timber.e(tr, msg)
    }

    @JvmStatic
    @JvmOverloads
    fun w(
        tag: String?,
        msg: String?,
        tr: Throwable?,
        logThreadName: Boolean = false,
        throwIfDebugApp: Boolean = false,
    ) = when {
        tag != null -> Timber.tag(tag).w(tr, msg)
        else -> Timber.w(tr, msg)
    }
}
