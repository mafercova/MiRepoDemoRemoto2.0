package com.example.fakewhatsapp

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import java.time.Instant

class MessageRepository {
    private val client = SupabaseProvider.client

    suspend fun getMessages(conversationId: String): List<Message> =
        client.from("mensajes").select(
            columns = Columns.list(
                "id", "conversacion_id", "remitente_id", "contenido", "tipo",
                "enviado_en", "recibido_en", "leido_en"
            )
        ) {
            filter { eq("conversacion_id", conversationId) }
            order("enviado_en", Order.ASCENDING)
        }.decodeList()

    suspend fun markReceived(conversationId: String) {
        val currentUserId = client.auth.currentUserOrNull()?.id ?: return
        client.from("mensajes").update(
            mapOf("recibido_en" to Instant.now().toString())
        ) {
            filter {
                eq("conversacion_id", conversationId)
                neq("remitente_id", currentUserId)
            }
        }
    }

    suspend fun markRead(conversationId: String) {
        val currentUserId = client.auth.currentUserOrNull()?.id ?: return
        client.from("mensajes").update(
            mapOf(
                "recibido_en" to Instant.now().toString(),
                "leido_en" to Instant.now().toString()
            )
        ) {
            filter {
                eq("conversacion_id", conversationId)
                neq("remitente_id", currentUserId)
            }
        }
    }

    suspend fun sendMessage(conversationId: String, content: String) {
        val senderId = client.auth.currentUserOrNull()?.id
            ?: error("Debes iniciar sesión para enviar mensajes.")
        client.from("mensajes").insert(
            MessageInsert(
                conversacionId = conversationId,
                remitenteId = senderId,
                contenido = content
            )
        )
    }
}
