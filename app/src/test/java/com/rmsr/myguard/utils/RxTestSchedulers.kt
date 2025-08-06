package com.rmsr.myguard.utils

import io.reactivex.rxjava3.android.plugins.RxAndroidPlugins
import io.reactivex.rxjava3.core.Scheduler
import io.reactivex.rxjava3.plugins.RxJavaPlugins
import io.reactivex.rxjava3.schedulers.Schedulers
import org.junit.rules.TestWatcher
import org.junit.runner.Description

class RxTestSchedulers(var scheduler: Scheduler = Schedulers.trampoline()) : TestWatcher(), RxSchedulers {

    public override fun starting(description: Description) {
        RxJavaPlugins.setComputationSchedulerHandler { scheduler }
        RxJavaPlugins.setIoSchedulerHandler { scheduler }
        RxJavaPlugins.setNewThreadSchedulerHandler { scheduler }
        RxJavaPlugins.setSingleSchedulerHandler { scheduler }

        RxAndroidPlugins.setMainThreadSchedulerHandler { scheduler }
        RxAndroidPlugins.initMainThreadScheduler { scheduler }

    }

    public override fun finished(description: Description) {
        RxJavaPlugins.reset()
        RxAndroidPlugins.reset()
    }


    override fun io(): Scheduler = scheduler

    override fun computation(): Scheduler = scheduler

    override fun trampoline(): Scheduler = scheduler

    override fun mainThread(): Scheduler = scheduler

    override fun single(): Scheduler = scheduler
}