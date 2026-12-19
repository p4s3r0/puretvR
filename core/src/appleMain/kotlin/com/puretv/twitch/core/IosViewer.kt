package com.puretv.twitch.core

import com.puretv.twitch.core.api.DeviceAuth
import com.puretv.twitch.core.api.DeviceCodeResponse
import com.puretv.twitch.core.api.DevicePollResult
import com.puretv.twitch.core.api.TokenInfo
import com.puretv.twitch.core.api.TokenRefreshException
import com.puretv.twitch.core.api.TokenResponse
import com.puretv.twitch.core.api.TwitchApiClient
import com.puretv.twitch.core.api.TwitchConfig
import com.puretv.twitch.core.di.buildKtorClient
import com.puretv.twitch.core.follows.FollowedChannelsService
import com.puretv.twitch.core.stream.StreamResolver
import com.puretv.twitch.core.stream.TwitchGqlClient
import com.puretv.twitch.core.stream.TwitchGqlDirectoryClient
import io.ktor.client.call.body
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess

data class IosChannel(
    val login: String,
    val name: String,
    val title: String,
    val category: String,
    val artwork: String,
    val isLive: Boolean,
    val viewerCount: Int? = null,
    val avatarUrl: String? = null,
)

class IosViewer(publicClientId: String?) {
    val clientId = publicClientId ?: TwitchConfig.CLIENT_ID
    val canRefreshSession = publicClientId != null || TwitchConfig.PUBLIC_CLIENT_ID != null
    val activationUrl = TwitchConfig.ACTIVATE_URL
    private val httpClient = buildKtorClient(Darwin.create())
    private val directory = TwitchGqlDirectoryClient(httpClient)
    private val streamResolver = StreamResolver(httpClient, TwitchGqlClient(httpClient))

    @Throws(Exception::class)
    suspend fun requestAuthorization(): DeviceCodeResponse =
        DeviceAuth.requestDeviceCode(httpClient, clientId, IOS_SCOPES)

    @Throws(Exception::class)
    suspend fun pollAuthorization(deviceCode: String): DevicePollResult =
        DeviceAuth.pollOnce(httpClient, deviceCode, clientId, IOS_SCOPES)

    fun chat(login: String, accessToken: String?, viewerLogin: String?): IosChatSession =
        IosChatSession(httpClient, login, accessToken, viewerLogin)

    @Throws(Exception::class)
    suspend fun validateSession(accessToken: String): TokenInfo? {
        val response = httpClient.get("${TwitchConfig.AUTH_BASE}/validate") {
            header("Authorization", "OAuth $accessToken")
        }
        if (response.status == HttpStatusCode.Unauthorized) return null
        check(response.status.isSuccess()) { "Twitch token validation returned HTTP ${response.status.value}" }
        return response.body<TokenInfo>().also {
            check(it.userId.isNotBlank() && it.login.isNotBlank()) { "Twitch did not identify this user" }
            check(it.has(FOLLOW_SCOPE)) { "Twitch did not grant access to followed channels" }
        }
    }

    @Throws(Exception::class)
    suspend fun renewSession(refreshToken: String): TokenResponse? {
        check(canRefreshSession) { "A public Twitch client ID is required for token renewal" }
        return try {
            DeviceAuth.refreshToken(httpClient, refreshToken, clientId, clientSecret = null)
        } catch (error: TokenRefreshException) {
            if (error.revoked) null else throw error
        }
    }

    @Throws(Exception::class)
    suspend fun followedChannels(accessToken: String, userId: String): List<IosChannel> {
        val api = TwitchApiClient(httpClient, clientId) { accessToken }
        val followed = FollowedChannelsService(api).load(userId, emptyList()) {}
        return (followed.live + followed.offline).map { channel ->
            IosChannel(
                login = channel.login,
                name = channel.displayName,
                title = channel.title,
                category = channel.gameName,
                artwork = channel.thumbnailUrl.takeIf { it.isNotBlank() }
                    ?.replace("{width}", "320")?.replace("{height}", "180")
                    ?: channel.avatarUrl.orEmpty(),
                isLive = channel.isLive,
                viewerCount = channel.viewerCount.takeIf { channel.isLive },
                avatarUrl = channel.avatarUrl,
            )
        }
    }

    @Throws(Exception::class)
    suspend fun topChannels(): List<IosChannel> = directory.topStreams().map { stream ->
        IosChannel(
            login = stream.userLogin,
            name = stream.userName,
            title = stream.title,
            category = stream.gameName,
            artwork = stream.thumbnailUrl.replace("{width}", "640").replace("{height}", "360"),
            isLive = true,
            viewerCount = stream.viewerCount,
        )
    }

    @Throws(Exception::class)
    suspend fun profileImage(accessToken: String, userId: String): String? =
        TwitchApiClient(httpClient, clientId) { accessToken }
            .getUsers(ids = listOf(userId)).singleOrNull()?.profileImageUrl?.takeIf { it.isNotBlank() }

    @Throws(Exception::class)
    suspend fun searchChannels(query: String): List<IosChannel> =
        directory.searchChannels(query).map { channel ->
            IosChannel(
                login = channel.broadcaster_login,
                name = channel.display_name,
                title = channel.title,
                category = channel.game_name,
                artwork = channel.thumbnail_url,
                isLive = channel.is_live,
            )
        }

    @Throws(Exception::class)
    suspend fun playback(login: String): IosPlayback {
        val master = streamResolver.resolveMasterPlaylist(login, playerType = StreamResolver.PRIMARY_PLAYER_TYPE)
        return IosPlayback(httpClient, streamResolver, login, master)
    }

    private companion object {
        const val FOLLOW_SCOPE = "user:read:follows"
        const val IOS_SCOPES = "$FOLLOW_SCOPE chat:read chat:edit"
    }
}
