package com.lagradost.cloudstream3.utils

import android.app.Activity

/**
 * In-app APK updater is intentionally disabled in Pd Streaming App so that
 * no remote endpoint can trigger, download, or push application updates.
 */
object InAppUpdater {
    fun Activity.installPreReleaseIfNeeded() {
        // Disabled intentionally
    }

    @Suppress("UNUSED_PARAMETER")
    suspend fun Activity.runAutoUpdate(
        checkAutoUpdate: Boolean = true,
        installPrerelease: Boolean = false
    ): Boolean {
        return false
    }
}
