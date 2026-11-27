package com.example.fakewhatsapp

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ConversationInsert(
    val id: String,
    val tipo: String = "privada",
    val nombre: String? = null,
    @SerialName("creado_por")
    val creadoPor: String
)

@Serializable
data class ConversationMemberInsert(
    @SerialName("conversacion_id")
    val conversacionId: String,
    @SerialName("perfil_id")
    val perfilId: String,
    val administrador: Boolean = false
)

@Serializable
data class ConversationMember(
    @SerialName("conversacion_id")
    val conversacionId: String,
    @SerialName("perfil_id")
    val perfilId: String
)

@Serializable
data class MessagePreview(
    val contenido: String,
    @SerialName("enviado_en")
    val enviadoEn: String
)

data class ConversationPreview(
    val id: String,
    val participant: Profile,
    val lastMessage: MessagePreview?
)
