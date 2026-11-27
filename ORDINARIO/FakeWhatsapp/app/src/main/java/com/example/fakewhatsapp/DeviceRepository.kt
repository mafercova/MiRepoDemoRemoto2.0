package com.example.fakewhatsapp

import android.os.Build
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import java.time.Instant

class DeviceRepository {
    private val client = SupabaseProvider.client

    suspend fun updateLastAccess() {
        val profileId = client.auth.currentUserOrNull()?.id ?: return
        val deviceName = currentDeviceName()
        val now = Instant.now().toString()
        client.from("perfiles").update(mapOf("ultimo_acceso" to now)) {
            filter { eq("id", profileId) }
        }
        val devices = findCurrentDevice(profileId, deviceName)

        if (devices.isEmpty()) {
            client.from("dispositivos").insert(
                DeviceInsert(
                    perfilId = profileId,
                    nombre = deviceName,
                    ultimoAcceso = now
                )
            )
        } else {
            devices.forEach { device ->
                client.from("dispositivos").update(mapOf("ultimo_acceso" to now)) {
                    filter { eq("id", device.id) }
                }
            }
        }
    }

    suspend fun registerPushToken(token: String) {
        val profileId = client.auth.currentUserOrNull()?.id ?: return
        val deviceName = currentDeviceName()
        val now = Instant.now().toString()
        val devices = findCurrentDevice(profileId, deviceName)

        if (devices.isEmpty()) {
            client.from("dispositivos").insert(
                DeviceInsert(profileId, deviceName, now, token)
            )
        } else {
            devices.forEach { device ->
                client.from("dispositivos").update(
                    mapOf("token_push" to token, "ultimo_acceso" to now)
                ) {
                    filter { eq("id", device.id) }
                }
            }
        }
    }

    private suspend fun findCurrentDevice(profileId: String, deviceName: String) =
        client.from("dispositivos").select(columns = Columns.list("id")) {
            filter {
                eq("perfil_id", profileId)
                eq("nombre", deviceName)
            }
        }.decodeList<DeviceId>()

    private fun currentDeviceName() = "${Build.MANUFACTURER} ${Build.MODEL}"
}

@kotlinx.serialization.Serializable
private data class DeviceId(val id: String)

@kotlinx.serialization.Serializable
private data class DeviceInsert(
    @kotlinx.serialization.SerialName("perfil_id")
    val perfilId: String,
    val nombre: String,
    @kotlinx.serialization.SerialName("ultimo_acceso")
    val ultimoAcceso: String,
    @kotlinx.serialization.SerialName("token_push")
    val tokenPush: String? = null
)
