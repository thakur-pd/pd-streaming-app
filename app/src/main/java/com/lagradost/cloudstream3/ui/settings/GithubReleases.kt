package com.lagradost.cloudstream3.ui.settings

import com.lagradost.cloudstream4.viewmodels.GithubFile
import com.lagradost.cloudstream4.viewmodels.GithubRepository

/**
 * Remote GitHub app release checks are disabled in Pd Streaming App.
 */
object GithubReleases : GithubRepository {
    override suspend fun getSha(
        userName: String,
        repository: String,
        tag: String,
    ): String {
        throw UnsupportedOperationException("App self-update is disabled")
    }

    override suspend fun getRelease(
        userName: String,
        repository: String,
        prerelease: Boolean,
        prereleaseTag: String,
        contentType: String,
    ): GithubFile {
        throw UnsupportedOperationException("App self-update is disabled")
    }
}
