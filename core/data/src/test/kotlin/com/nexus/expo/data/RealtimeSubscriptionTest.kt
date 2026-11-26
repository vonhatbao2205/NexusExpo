package com.nexus.expo.data

import io.github.jan.supabase.annotations.SupabaseInternal
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.realtime.*
import io.github.jan.supabase.realtime.websocket.*
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.websocket.Frame
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@OptIn(SupabaseInternal::class)
class RealtimeSubscriptionTest {
    private class Socket : RealtimeWebsocket, RealtimeWebsocketFactory {
        val outgoing = Channel<RealtimeMessage>(Channel.UNLIMITED)
        val frames = Channel<Frame>(Channel.UNLIMITED)
        private val ref = AtomicInteger()
        override suspend fun create(url: String) = this
        override val hasIncomingMessages = true
        override fun makeRef() = ref.incrementAndGet().toString()
        override suspend fun receive() = frames.receive()
        override suspend fun send(message: RealtimeMessage, vsn: RealtimeProtocolVersion) { outgoing.send(message) }
        override suspend fun send(data: ByteArray) = error("unexpected binary message")
        override suspend fun blockUntilDisconnect() = awaitCancellation()
        override fun disconnect() {}
    }

    @Test fun terminalCloseRejoinsAndStopRemovesEvenAPendingJoin() = runBlocking {
        val socket = Socket()
        val client = createSupabaseClient("http://127.0.0.1:1", "fixture") {
            httpEngine = OkHttp.create()
            install(Realtime) {
                websocketFactory = socket
                vsn = RealtimeProtocolVersion.V1
            }
        }
        try {
            withTimeout(10_000) {
                suspend fun join(): RealtimeMessage {
                    while (true) {
                        val message = socket.outgoing.receive()
                        if (message.event == "phx_join") return message
                    }
                }
                val reads = Channel<Unit>(Channel.UNLIMITED)
                val watching = launch { client.watchTable("sessions") { reads.send(Unit) } }
                val first = join()
                val reply = first.copy(event = "phx_reply", payload = Json.parseToJsonElement(
                    """{"status":"ok","response":{"postgres_changes":[]}}""").jsonObject)
                socket.frames.send(Frame.Text(Json.encodeToString(reply)))
                reads.receive()
                socket.frames.send(Frame.Text(Json.encodeToString(first.copy(event = "phx_close", payload = buildJsonObject {}))))
                val second = join()
                assertNotEquals(first.ref, second.ref)
                assertEquals(1, client.realtime.subscriptions.size)
                watching.cancelAndJoin()
                assertTrue(client.realtime.subscriptions.isEmpty())
                val foreground = launch { client.watchTable("sessions") {} }
                join()
                foreground.cancelAndJoin()
                assertTrue(client.realtime.subscriptions.isEmpty())
            }
        } finally { client.close() }
    }
}
