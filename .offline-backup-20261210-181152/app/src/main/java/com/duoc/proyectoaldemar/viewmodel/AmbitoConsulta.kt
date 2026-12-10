package com.duoc.proyectoaldemar.viewmodel

import com.duoc.proyectoaldemar.AquaSampleApp
import com.duoc.proyectoaldemar.data.SupabaseProvider
import com.duoc.proyectoaldemar.data.SyncOwnership
import com.duoc.proyectoaldemar.demo.DemoUsuarios
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Usuario
import com.duoc.proyectoaldemar.util.Reglas
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

internal fun esCuentaDemo(cuenta: Usuario?): Boolean =
    DemoUsuarios.usuarios.any { it.codigo == cuenta?.codigo }

internal fun filtrarAmbitoConsulta(
    muestras: List<Muestra>,
    cuenta: Usuario?,
    esDemo: Boolean,
    idAutenticado: String?,
    uuidsAutorizados: Set<String> = emptySet()
): List<Muestra> {
    if (cuenta == null || cuenta.rol == Rol.EN_ESPERA) return emptyList()
    return when {
        esDemo -> muestras.filter {
            it.propietarioSupabaseId == null && it.operador == cuenta.codigo && Reglas.esVisible(cuenta, it)
        }
        !idAutenticado.isNullOrBlank() && SyncOwnership.operadorAutenticado(idAutenticado) == cuenta.codigo ->
            muestras.filter {
                (it.propietarioSupabaseId == idAutenticado || it.uuid in uuidsAutorizados ||
                    (it.propietarioSupabaseId == null && it.operador == cuenta.codigo)) &&
                    Reglas.esVisible(cuenta, it)
            }
        else -> emptyList()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun observarAmbitoConsulta(
    app: AquaSampleApp, cuenta: Usuario?, muestraId: Long? = null
): Flow<List<Muestra>> {
    if (cuenta == null || cuenta.rol == Rol.EN_ESPERA) return flowOf(emptyList())
    fun consultar(id: String?, demo: Boolean) =
        app.consultaMuestras.observarConsulta(
            codigo = cuenta.codigo,
            propietario = id,
            soloOperador = cuenta.rol == Rol.OPERADOR,
            incluir = Estado.VALIDADO.takeIf { cuenta.rol == Rol.ANALISTA },
            excluir = Estado.BORRADOR.takeIf { cuenta.rol == Rol.SUPERVISOR },
            muestraId = muestraId
        ).map { registros ->
            val autorizados = if (demo) emptySet() else registros.mapTo(hashSetOf()) { it.uuid }
            filtrarAmbitoConsulta(registros, cuenta, demo, id, autorizados)
        }

    if (esCuentaDemo(cuenta)) {
        return consultar(null, demo = true)
    }
    return SupabaseProvider.client.auth.sessionStatus.flatMapLatest { status ->
        val id = (status as? SessionStatus.Authenticated)?.session?.user?.id
        if (id.isNullOrBlank() || SyncOwnership.operadorAutenticado(id) != cuenta.codigo) {
            flowOf(emptyList())
        } else {
            consultar(id, demo = false)
        }
    }
}
