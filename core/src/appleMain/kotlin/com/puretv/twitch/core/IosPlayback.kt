package com.puretv.twitch.core

import com.puretv.twitch.core.adblock.AdBlockConfig
import com.puretv.twitch.core.adblock.AdBlockEngine
import com.puretv.twitch.core.adblock.BackupStreamResolver
import com.puretv.twitch.core.adblock.MediaPlaylistCleaner
import com.puretv.twitch.core.stream.MasterPlaylistResult
import com.puretv.twitch.core.stream.StreamResolver
import com.puretv.twitch.core.stream.protectedHlsContent
import com.puretv.twitch.core.stream.rebaseHlsMedia
import com.puretv.twitch.core.stream.routeHlsMaster
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.TimeSource

data class IosMediaPlaylist(val content: String?, val waitingForContent: Boolean)

class IosPlayback internal constructor(
    private val httpClient: HttpClient,
    resolver: StreamResolver,
    private val channel: String,
    master: MasterPlaylistResult,
) {
    private val routed = routeHlsMaster(master.masterUrl, master.rawContent)
    private val requests = SupervisorJob()
    val masterPlaylist = routed.content
    private val locks = routed.media.mapValues { Mutex() }
    private val clock = TimeSource.Monotonic.markNow()
    private val cleaner = MediaPlaylistCleaner(
        adBlockEngine = AdBlockEngine(AdBlockConfig(), httpClient),
        backupStreamResolver = BackupStreamResolver(httpClient, resolver),
        httpClient = httpClient,
        nowMs = { clock.elapsedNow().inWholeMilliseconds },
        holdEmptyWindows = true,
        holdMaxMs = 15_000,
        preparePlaylist = ::rebaseHlsMedia,
    )

    fun hasMediaRoute(name: String): Boolean = name in routed.media

    fun stop() { requests.cancel() }

    @Throws(Exception::class)
    suspend fun mediaPlaylist(name: String): IosMediaPlaylist = withContext(requests) {
        val route = routed.media.getValue(name)
        locks.getValue(name).withLock {
            val response = httpClient.get(route.url)
            check(response.status.isSuccess()) { "Twitch media playlist request returned HTTP ${response.status.value}" }
            val result = cleaner.clean(route.url, response.bodyAsText(), channel, route.quality)
            val playable = result.protectedHlsContent()
            IosMediaPlaylist(content = playable, waitingForContent = playable == null)
        }
    }
}
