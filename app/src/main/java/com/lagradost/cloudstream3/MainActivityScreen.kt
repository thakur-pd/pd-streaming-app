package com.lagradost.cloudstream3

import androidx.compose.runtime.Composable
import com.lagradost.cloudstream4.compose.Screen
import com.lagradost.cloudstream4.viewmodels.GithubViewModel

/**
 * Self-update dialog & remote release polling are disabled in Pd Streaming App.
 */
object MainActivityScreen : Screen {
    @Composable
    fun githubViewModel(): GithubViewModel? = null

    @Composable
    override fun Content() {
        // No remote app update checks or dialogs
    }
}
