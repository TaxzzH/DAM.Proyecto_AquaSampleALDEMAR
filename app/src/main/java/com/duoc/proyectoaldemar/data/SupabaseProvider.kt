package com.duoc.proyectoaldemar.data

import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import kotlinx.coroutines.sync.Mutex

object SupabaseProvider {
    /** Serializa cambios de autenticación con el procesamiento de muestras. */
    val authStateMutex = Mutex()

    val client by lazy {
        createSupabaseClient(
            supabaseUrl = "https://xtcnbjtskhlcppsohhzh.supabase.co",
            supabaseKey = "sb_publishable_uxDofisEn1icevFDQGNwdQ_GRVBOVjO"
        ) {
            install(Auth) { alwaysAutoRefresh = false }
            install(Postgrest)
            install(Storage)
        }
    }
}
