package com.rmsr.myguard.domain.entity


data class ScheduleStuff(
    val schedule: Schedule,
    val leaks: LeaksFeed,
    val sessions: SessionsFeed,
    val scanRecords: List<ScanRecord>,
) {
    val lastMassageTime: Long
        get() =
            sessions.lastLeaksFoundSession?.sessionInfo?.createdTime
                ?: schedule.createdTime
}
