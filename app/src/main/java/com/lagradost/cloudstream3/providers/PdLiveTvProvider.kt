package com.lagradost.cloudstream3.providers

import android.net.Uri
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.removeKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey
import com.lagradost.cloudstream3.HomePageList
import com.lagradost.cloudstream3.HomePageResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageData
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.newHomePageResponse
import com.lagradost.cloudstream3.newLiveSearchResponse
import com.lagradost.cloudstream3.newLiveStreamLoadResponse
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.INFER_TYPE
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Built-in Live TV, Sports & custom IPTV M3U playlist provider for Pd Stream.
 */
class PdLiveTvProvider : MainAPI() {
    override var name = PROVIDER_NAME
    override var mainUrl = "https://iptv-org.github.io"
    override var lang = "hi"
    override val hasMainPage = true
    override val hasDownloadSupport = false
    override val supportedTypes = setOf(TvType.Live)

    override val mainPage = listOf(
        MainPageData(name = "Custom M3U Channels", data = "custom"),
        MainPageData(name = "India Live TV", data = "https://iptv-org.github.io/iptv/countries/in.m3u"),
        MainPageData(name = "Live Sports & Cricket", data = "https://iptv-org.github.io/iptv/categories/sports.m3u"),
        MainPageData(name = "Live News", data = "https://iptv-org.github.io/iptv/categories/news.m3u"),
        MainPageData(name = "Live Movies", data = "https://iptv-org.github.io/iptv/categories/movies.m3u"),
        MainPageData(name = "Live Music", data = "https://iptv-org.github.io/iptv/categories/music.m3u"),
    )

    companion object {
        const val PROVIDER_NAME = "PD Live TV & IPTV"
        const val CUSTOM_M3U_URL_KEY = "pd_live_tv_custom_m3u_url"

        fun getCustomPlaylistUrl(): String? =
            getKey<String>(CUSTOM_M3U_URL_KEY)?.trim()?.takeIf { it.isNotBlank() }

        fun setCustomPlaylistUrl(url: String?) {
            val cleaned = url?.trim()
            if (cleaned.isNullOrBlank()) {
                removeKey(CUSTOM_M3U_URL_KEY)
            } else {
                setKey(CUSTOM_M3U_URL_KEY, cleaned)
            }
        }
    }

    private data class IptvChannel(
        val title: String,
        val streamUrl: String,
        val logoUrl: String?,
        val group: String?,
    )

    private fun parseM3uContent(raw: String, maxChannels: Int = 80): List<IptvChannel> {
        val channels = ArrayList<IptvChannel>()
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        var pendingTitle: String? = null
        var pendingLogo: String? = null
        var pendingGroup: String? = null

        val logoRegex = Regex("""tvg-logo="([^"]+)"""")
        val groupRegex = Regex("""group-title="([^"]+)"""")

        for (line in lines) {
            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                pendingLogo = logoRegex.find(line)?.groupValues?.getOrNull(1)?.takeIf { it.startsWith("http") }
                pendingGroup = groupRegex.find(line)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                pendingTitle = line.substringAfterLast(",", "").trim().ifBlank { "Live Channel" }
            } else if (!line.startsWith("#")) {
                if (line.startsWith("http://", ignoreCase = true) || line.startsWith("https://", ignoreCase = true)) {
                    val title = pendingTitle ?: line.substringAfterLast("/").substringBefore("?").ifBlank { "Live Stream" }
                    channels.add(
                        IptvChannel(
                            title = title,
                            streamUrl = line,
                            logoUrl = pendingLogo,
                            group = pendingGroup
                        )
                    )
                    if (channels.size >= maxChannels) break
                }
                pendingTitle = null
                pendingLogo = null
                pendingGroup = null
            }
        }
        return channels
    }

    private fun encodeChannelUrl(channel: IptvChannel): String {
        val t = URLEncoder.encode(channel.title, "UTF-8")
        val u = URLEncoder.encode(channel.streamUrl, "UTF-8")
        val p = URLEncoder.encode(channel.logoUrl ?: "", "UTF-8")
        val g = URLEncoder.encode(channel.group ?: "Live TV", "UTF-8")
        return "https://pdlivetv.local/channel?title=$t&url=$u&logo=$p&group=$g"
    }

    private fun decodeChannelUrl(encoded: String): IptvChannel? {
        return try {
            val uri = Uri.parse(encoded)
            val streamUrl = uri.getQueryParameter("url")?.let { URLDecoder.decode(it, "UTF-8") } ?: return null
            val title = uri.getQueryParameter("title")?.let { URLDecoder.decode(it, "UTF-8") } ?: "Live Channel"
            val logo = uri.getQueryParameter("logo")?.let { URLDecoder.decode(it, "UTF-8") }?.takeIf { it.isNotBlank() }
            val group = uri.getQueryParameter("group")?.let { URLDecoder.decode(it, "UTF-8") }?.takeIf { it.isNotBlank() }
            IptvChannel(title, streamUrl, logo, group)
        } catch (_: Throwable) {
            null
        }
    }

    private fun IptvChannel.toSearchResponse(): SearchResponse {
        return newLiveSearchResponse(this.title, encodeChannelUrl(this), TvType.Live, fix = false) {
            this.posterUrl = this@toSearchResponse.logoUrl
        }
    }

    private suspend fun fetchPlaylistChannels(playlistUrl: String, maxChannels: Int = 60): List<IptvChannel> {
        return try {
            if (playlistUrl.contains(".m3u8", ignoreCase = true) && !playlistUrl.contains("iptv", ignoreCase = true)) {
                val text = app.get(playlistUrl, timeout = 8).text
                if (text.contains("#EXTINF", ignoreCase = true)) {
                    parseM3uContent(text, maxChannels)
                } else {
                    listOf(IptvChannel("Custom Live Stream", playlistUrl, null, "Custom"))
                }
            } else {
                val text = app.get(playlistUrl, timeout = 10).text
                parseM3uContent(text, maxChannels)
            }
        } catch (t: Throwable) {
            logError(t)
            emptyList()
        }
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        if (page > 1) return newHomePageResponse(emptyList(), hasNext = false)
        val sections = mutableListOf<HomePageList>()

        if (request.data == "custom") {
            val customUrl = getCustomPlaylistUrl()
            if (customUrl != null) {
                val customChannels = fetchPlaylistChannels(customUrl, maxChannels = 80)
                if (customChannels.isNotEmpty()) {
                    sections.add(
                        HomePageList(
                            "My Custom IPTV Channels",
                            customChannels.map { it.toSearchResponse() }
                        )
                    )
                }
            }
            if (sections.isEmpty()) {
                val indiaChannels = fetchPlaylistChannels("https://iptv-org.github.io/iptv/countries/in.m3u", maxChannels = 45)
                if (indiaChannels.isNotEmpty()) {
                    sections.add(HomePageList("India Live TV", indiaChannels.map { it.toSearchResponse() }))
                }
            }
        } else {
            val channels = fetchPlaylistChannels(request.data, maxChannels = 60)
            if (channels.isNotEmpty()) {
                sections.add(HomePageList(request.name, channels.map { it.toSearchResponse() }))
            }
        }

        return newHomePageResponse(sections, hasNext = false)
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return emptyList()
        val pools = buildList {
            getCustomPlaylistUrl()?.let { add(it) }
            add("https://iptv-org.github.io/iptv/countries/in.m3u")
            add("https://iptv-org.github.io/iptv/categories/sports.m3u")
            add("https://iptv-org.github.io/iptv/categories/news.m3u")
        }
        val matched = mutableListOf<IptvChannel>()
        for (playlist in pools) {
            val items = fetchPlaylistChannels(playlist, maxChannels = 120)
            matched += items.filter {
                it.title.lowercase().contains(q) || (it.group?.lowercase()?.contains(q) == true)
            }
        }
        return matched.distinctBy { it.streamUrl }.take(40).map { it.toSearchResponse() }
    }

    override suspend fun load(url: String): LoadResponse? {
        val channel = decodeChannelUrl(url) ?: return null
        return newLiveStreamLoadResponse(channel.title, url, channel.streamUrl) {
            this.posterUrl = channel.logoUrl
            this.plot = "Live TV Stream • ${channel.group ?: "IPTV"}\n${channel.streamUrl}"
            this.tags = listOfNotNull(channel.group, "Live TV")
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val streamUrl = data.trim()
        if (streamUrl.isBlank()) return false
        val linkType = when {
            streamUrl.contains(".m3u8", ignoreCase = true) -> ExtractorLinkType.M3U8
            streamUrl.contains(".mpd", ignoreCase = true) -> ExtractorLinkType.DASH
            else -> INFER_TYPE
        }
        callback.invoke(
            newExtractorLink(
                source = PROVIDER_NAME,
                name = "Live Stream (Direct)",
                url = streamUrl,
                type = linkType
            ) {
                this.quality = Qualities.P1080.value
            }
        )
        return true
    }
}
