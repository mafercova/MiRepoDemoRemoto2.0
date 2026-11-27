package com.example.fakewhatsapp

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Message(
    val id: String,
    @SerialName("conversacion_id")
    val conversacionId: String,
    @SerialName("remitente_id")
    val remitenteId: String,
    val contenido: String,
    val tipo: String = "texto",
    @SerialName("enviado_en")
    val enviadoEn: String,
    @SerialName("recibido_en")
    val recibidoEn: String? = null,
    @SerialName("leido_en")
    val leidoEn: String? = null
)

@Serializable
data class MessageInsert(
    @SerialName("conversacion_id")
    val conversacionId: String,
    @SerialName("remitente_id")
    val remitenteId: String,
    val contenido: String,
    val tipo: String = "texto"
)
