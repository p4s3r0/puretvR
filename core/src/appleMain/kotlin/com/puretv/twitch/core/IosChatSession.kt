package com.puretv.twitch.core

import com.puretv.twitch.core.chat.ChatChange
import com.puretv.twitch.core.chat.ChatTimeline
import com.puretv.twitch.core.chat.ChatTimelineState
import com.puretv.twitch.core.chat.TwitchChatClient
import com.puretv.twitch.core.chat.applying
import com.puretv.twitch.core.chat.batchedEvery
import com.puretv.twitch.core.chat.buildSelfEcho
import com.puretv.twitch.core.chat.outgoingChatBody
import com.puretv.twitch.core.model.ChatEvent
import com.puretv.twitch.core.model.ChatMessage
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

data class IosChatSnapshot(
    val messages: List<ChatMessage>,
    val connected: Boolean,
    val canSend: Boolean,
)

class IosChatSession internal constructor(
    http: HttpClient,
    private val channel: String,
    private val token: String?,
    private val login: String?,
) {
    private val scope = MainScope()
    private val client = TwitchChatClient(http, scope)
    private val timeline = ChatTimeline(channel, { login }, ::nowMillis)
    private var state = ChatTimelineState()
    private var connected = false
    private var identity: ChatEvent.SelfState? = null
    private var nextEcho = 0
    private var observer: ((IosChatSnapshot) -> Unit)? = null

    fun start(onUpdate: (IosChatSnapshot) -> Unit) {
        check(observer == null) { "Chat is already running" }
        observer = onUpdate
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            client.events.batchedEvery().collect { events ->
                for (event in events) {
                    if (event is ChatEvent.ConnectionState) {
                        connected = event.connected
                        if (!connected) identity = null
                    } else if (event is ChatEvent.SelfState) {
                        identity = event
                    }
                }
                state = state.applying(timeline.changesFor(events))
                publish()
            }
        }
        scope.launch { client.connect(channel, token, login) }
    }

    @Throws(Exception::class)
    suspend fun send(text: String) = withContext(Dispatchers.Main.immediate) {
        val viewer = checkNotNull(login) { "Sign in to send chat messages" }
        val self = checkNotNull(identity) { "Chat is still signing in" }
        check(connected && token != null) { "Chat is disconnected" }
        val body = outgoingChatBody(text)
        check(body.isNotBlank()) { "Chat message is empty" }
        client.sendMessage(channel, body)
        val echo = buildSelfEcho(
            id = "ios-local-${nextEcho++}",
            login = viewer,
            displayName = self.displayName,
            color = self.color,
            badges = self.badges,
            channel = channel,
            text = body,
            timestamp = nowMillis(),
            userId = self.userId,
        )
        state = state.applying(listOf(ChatChange.Add(echo)))
        publish()
    }

    fun stop() {
        observer = null
        client.disconnect()
        scope.cancel()
    }

    private fun publish() {
        observer?.invoke(IosChatSnapshot(state.messages, connected, connected && identity != null && token != null))
    }

    private fun nowMillis(): Long = (NSDate().timeIntervalSince1970 * 1000).toLong()
}
