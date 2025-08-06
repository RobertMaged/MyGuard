package com.rmsr.myguard.presentation.util

import android.content.Context
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationChannelGroupCompat
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.scopes.ViewModelScoped
import timber.log.Timber
import javax.inject.Inject

@ViewModelScoped
open class AppNotificationsChannelsManager @Inject constructor(
    protected val channels: Set<@JvmSuppressWildcards NotificationChannelCompat>,
    protected val channelsGroups: Set<@JvmSuppressWildcards NotificationChannelGroupCompat>
) {

    open fun initAll(context: Context) {
        Timber.d("init: ${channels.size} channels, and ${channelsGroups.size} groups.")

        NotificationManagerCompat.from(context).apply {
            createNotificationChannelGroupsCompat(channelsGroups.toList())
            createNotificationChannelsCompat(channels.toList())
        }

        Timber.i("""
            |MyGuard NotificationChannelsManager initiated successfully,
            |with ${channels.size} channels and ${channelsGroups.size} groups.
            |""".trimMargin())
    }
}