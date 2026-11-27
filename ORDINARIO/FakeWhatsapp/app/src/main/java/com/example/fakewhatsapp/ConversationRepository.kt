package com.example.fakewhatsapp

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import java.util.UUID

class ConversationRepository {
    private val client = SupabaseProvider.client

    suspend fun createOrGetPrivateConversation(otherProfileId: String): String {
        val currentProfileId = client.auth.currentUserOrNull()?.id
            ?: error("Debes iniciar sesión para crear una conversación.")
        require(currentProfileId != otherProfileId) {
            "No puedes crear una conversación contigo mismo."
        }

        val existingConversation = findPrivateConversation(currentProfileId, otherProfileId)
        if (existingConversation != null) {
            return existingConversation
        }

        val conversationId = UUID.randomUUID().toString()
        client.from("conversaciones").insert(
            ConversationInsert(
                id = conversationId,
                creadoPor = currentProfileId
            )
        )
        client.from("conversaciones_miembros").insert(
            listOf(
                ConversationMemberInsert(conversationId, currentProfileId, administrador = true),
                ConversationMemberInsert(conversationId, otherProfileId)
            )
        )
        return conversationId
    }

    suspend fun getConversationPreviews(): List<ConversationPreview> {
        val currentProfileId = client.auth.currentUserOrNull()?.id
            ?: return emptyList()
        val memberships = client.from("conversaciones_miembros").select {
            filter { eq("perfil_id", currentProfileId) }
        }.decodeList<ConversationMember>()

        return memberships.mapNotNull { membership ->
            val otherMember = client.from("conversaciones_miembros").select {
                filter {
                    eq("conversacion_id", membership.conversacionId)
                    neq("perfil_id", currentProfileId)
                }
                limit(1)
            }.decodeSingleOrNull<ConversationMember>() ?: return@mapNotNull null

            val profile = client.from("perfiles").select(
                columns = Columns.list("id", "nombre", "foto_url", "estado", "ultimo_acceso")
            ) {
                filter { eq("id", otherMember.perfilId) }
            }.decodeSingleOrNull<Profile>() ?: return@mapNotNull null

            val lastMessage = client.from("mensajes").select(
                columns = Columns.list("contenido", "enviado_en")
            ) {
                filter { eq("conversacion_id", membership.conversacionId) }
                order("enviado_en", Order.DESCENDING)
                limit(1)
            }.decodeSingleOrNull<MessagePreview>()

            ConversationPreview(membership.conversacionId, profile, lastMessage)
        }
    }

    private suspend fun findPrivateConversation(firstProfileId: String, secondProfileId: String): String? {
        val firstMemberships = client.from("conversaciones_miembros").select {
            filter { eq("perfil_id", firstProfileId) }
        }.decodeList<ConversationMember>()
        val secondMemberships = client.from("conversaciones_miembros").select {
            filter { eq("perfil_id", secondProfileId) }
        }.decodeList<ConversationMember>()
        val sharedIds = firstMemberships.map { it.conversacionId }
            .intersect(secondMemberships.map { it.conversacionId }.toSet())
        return sharedIds.firstOrNull()
    }
}
