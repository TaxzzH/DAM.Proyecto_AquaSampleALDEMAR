package com.duoc.proyectoaldemar.data

import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Usuario
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

internal suspend fun leerPerfilSupabase(id: String, nombreAlternativo: String): Usuario {
    val fila = SupabaseProvider.client.postgrest["usuarios"].select {
        filter { eq("id", id) }
    }.decodeSingleOrNull<JsonObject>()
    return Usuario(
        codigo = SyncOwnership.operadorAutenticado(id),
        nombre = fila?.get("nombre")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: nombreAlternativo,
        clave = "",
        rol = Rol.desdeString(fila?.get("rol")?.jsonPrimitive?.contentOrNull)
    )
}
