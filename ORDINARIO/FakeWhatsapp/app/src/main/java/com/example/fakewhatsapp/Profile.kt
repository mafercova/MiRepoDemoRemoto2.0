package com.example.fakewhatsapp

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Profile(
    val id: String,
    val nombre: String,
    @SerialName("foto_url")
    val fotoUrl: String? = null,
    val estado: String? = null,
    @SerialName("creado_en")
    val creadoEn: String? = null,
    @SerialName("actualizado_en")
    val actualizadoEn: String? = null,
    @SerialName("ultimo_acceso")
    val ultimoAcceso: String? = null
)

@Serializable
data class ProfileUpsert(
    val id: String,
    val nombre: String,
    @SerialName("foto_url")
    val fotoUrl: String? = null
)
