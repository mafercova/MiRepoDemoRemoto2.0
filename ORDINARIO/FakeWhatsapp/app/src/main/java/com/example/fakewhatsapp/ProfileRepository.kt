package com.example.fakewhatsapp

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order

class ProfileRepository {
    private val client = SupabaseProvider.client

    suspend fun saveCurrentProfile(nombre: String, fotoUrl: String?) {
        val userId = client.auth.currentUserOrNull()?.id
            ?: error("Debes iniciar sesión para guardar tu perfil.")

        client.from("perfiles").upsert(
            ProfileUpsert(
                id = userId,
                nombre = nombre,
                fotoUrl = fotoUrl?.takeIf { it.isNotBlank() }
            )
        )
    }

    suspend fun getProfiles(search: String = ""): List<Profile> {
        val normalizedSearch = search.trim()
        val currentUserId = client.auth.currentUserOrNull()?.id
        return client.from("perfiles").select(
            columns = Columns.list(
                "id", "nombre", "foto_url", "estado", "creado_en", "actualizado_en", "ultimo_acceso"
            )
        ) {
            filter {
                if (currentUserId != null) {
                    neq("id", currentUserId)
                }
                if (normalizedSearch.isNotEmpty()) {
                    ilike("nombre", "%$normalizedSearch%")
                }
            }
            order("nombre", Order.ASCENDING)
        }.decodeList()
    }

    suspend fun getCurrentProfile(): Profile? {
        val userId = client.auth.currentUserOrNull()?.id ?: return null
        return client.from("perfiles").select {
            filter {
                eq("id", userId)
            }
        }.decodeSingleOrNull()
    }
}
