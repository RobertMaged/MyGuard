package com.rmsr.myguard.analytics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch

/**
 * Global key used to obtain access to the AnalyticsHelper through a CompositionLocal.
 */
val LocalAnalyticsHelper = staticCompositionLocalOf<AnalyticsHelper> {
    // Provide a default AnalyticsHelper which does nothing. This is so that tests and previews
    // do not have to provide one. For real app builds provide a different implementation.
    NoOpAnalyticsHelper()
}

/**
 * A side-effect which records a screen view event.
 */
@Composable
fun TrackScreenViewEvent(
    screenName: String,
    analyticsHelper: AnalyticsHelper = LocalAnalyticsHelper.current,
    withExtras: AnalyticsEvent.ParamBuilder.() -> Unit = {}
) = DisposableEffect(Unit) {
    analyticsHelper.logScreenView(screenName, withExtras)
    onDispose {}
}


fun LifecycleOwner.trackScreenViewEvent(
    screenName: String,
    analyticsHelper: AnalyticsHelper,
    withExtras: AnalyticsEvent.ParamBuilder.() -> Unit = {}
) {
    lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.RESUMED) {
            analyticsHelper.logScreenView(screenName, withExtras)
        }
    }
}

/**
 * Classes and functions associated with analytics events for the UI.
 */
fun AnalyticsHelper.logScreenView(
    screenName: String,
    withExtras: AnalyticsEvent.ParamBuilder.() -> Unit = {}
) {
    logEvent(AnalyticsEvent.Types.SCREEN_VIEW) {
        param(AnalyticsEvent.ParamKeys.SCREEN_NAME, screenName)
        withExtras()
    }
}
