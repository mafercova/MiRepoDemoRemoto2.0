package com.example.fakewhatsapp

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.broadcast
import io.github.jan.supabase.realtime.broadcastFlow
import io.github.jan.supabase.realtime.postgresChangeFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

class RealtimeMessages {
    private val client = SupabaseProvider.client
    private var channel: RealtimeChannel? = null

    suspend fun subscribe(
        onMessageChanged: () -> Unit,
        onTypingChanged: (conversationId: String, isTyping: Boolean) -> Unit
    ) = coroutineScope {
        unsubscribe()
        val realtimeChannel = client.channel("mensajes-global") {}
        channel = realtimeChannel

        // Register the listeners before joining the channel so the first database event
        // cannot arrive before the flows are collecting.
        val typingEvents = realtimeChannel.broadcastFlow<JsonObject>("typing")
        val inserts = realtimeChannel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "mensajes"
        }
        val updates = realtimeChannel.postgresChangeFlow<PostgresAction.Update>(schema = "public") {
            table = "mensajes"
        }

        launch(start = CoroutineStart.UNDISPATCHED) {
            typingEvents?.collect { payload ->
                val profileId = (payload["perfil_id"] as? JsonPrimitive)?.content
                if (profileId == client.auth.currentUserOrNull()?.id) return@collect
                val conversationId = (payload["conversacion_id"] as? JsonPrimitive)?.content
                    ?: return@collect
                val isTyping = (payload["escribiendo"] as? JsonPrimitive)?.content?.toBoolean()
                    ?: return@collect
                onTypingChanged(conversationId, isTyping)
            }
        }

        launch(start = CoroutineStart.UNDISPATCHED) {
            merge(inserts, updates).collect {
                onMessageChanged()
            }
        }

        realtimeChannel.subscribe()
    }

    suspend fun unsubscribe() {
        channel?.unsubscribe()
        channel = null
    }

    suspend fun sendTyping(conversationId: String, isTyping: Boolean) {
        val activeChannel = channel ?: return
        val profileId = client.auth.currentUserOrNull()?.id ?: return
        activeChannel.broadcast(
            event = "typing",
            message = kotlinx.serialization.json.buildJsonObject {
                put("conversacion_id", JsonPrimitive(conversationId))
                put("perfil_id", JsonPrimitive(profileId))
                put("escribiendo", JsonPrimitive(isTyping))
            }
        )
    }

    fun typingEvents(): kotlinx.coroutines.flow.Flow<JsonObject>? =
        channel?.broadcastFlow("typing")
}
