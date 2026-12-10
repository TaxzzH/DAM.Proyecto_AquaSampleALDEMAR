package com.duoc.proyectoaldemar.viewmodel

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.duoc.proyectoaldemar.AquaSampleApp
import com.duoc.proyectoaldemar.data.SupabaseProvider
import com.duoc.proyectoaldemar.data.SyncOwnership
import com.duoc.proyectoaldemar.data.worker.SyncWorker
import com.duoc.proyectoaldemar.model.Formulario
import com.duoc.proyectoaldemar.model.MarcaConteo
import com.duoc.proyectoaldemar.model.MAX_CONTEO_MUESTRA
import com.duoc.proyectoaldemar.model.Sesion
import com.duoc.proyectoaldemar.model.Rol
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import com.duoc.proyectoaldemar.util.Fotos
import com.duoc.proyectoaldemar.util.Reglas
import com.duoc.proyectoaldemar.util.Validador
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

/** Formulario de muestra. El id llega mediante SavedStateHandle (0 = nueva muestra). */
class MuestraFormViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    private val appMuestras = app as AquaSampleApp
    private val repo = appMuestras.repo
    private val cuenta = Sesion.usuario
    private val idSolicitado = handle.get<Long>("id") ?: 0L
    var cargando by mutableStateOf(idSolicitado != 0L)
        private set
    var guardando by mutableStateOf(false)
        private set
    private var galeriaJob: Job? = null
    private var importacionSeq = 0L

    var f by mutableStateOf(Formulario(operador = Sesion.usuario?.codigo ?: ""))
        private set
    var errores by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var guardado by mutableStateOf(false)
        private set
    var marcas by mutableStateOf<List<MarcaConteo>>(emptyList())
        private set
    var copiandoFoto by mutableStateOf(false)
        private set
    var errorFotoCarga by mutableStateOf<String?>(null)
        private set

    init {
        if (idSolicitado != 0L) {
            viewModelScope.launch {
                try {
                    val muestra = observarAmbitoConsulta(appMuestras, cuenta, idSolicitado).first().singleOrNull()
                    if (muestra != null && cuenta?.let { it == Sesion.usuario && Reglas.puedeEditar(it, muestra) } == true) {
                        marcas = repo.obtenerMarcas(muestra.uuid)
                        f = Formulario.desde(muestra)
                    } else {
                        errores = mapOf("general" to "La muestra no está disponible para edición.")
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    errores = mapOf("general" to "No se pudo leer la muestra guardada.")
                } finally {
                    cargando = false
                }
            }
        } else {
            if (f.uuid.isBlank()) {
                f = f.copy(uuid = UUID.randomUUID().toString())
            }
        }
    }

    fun editar(nuevo: Formulario) { f = nuevo }

    /** Registra una fotografía local confirmada, invalidando evidencia remota y marcas previas sin tocar conteo manual. */
    fun confirmarFotoLocal(rutaLocal: String) {
        val rutaLimpia = rutaLocal.trim()
        if (rutaLimpia.isEmpty()) return
        errorFotoCarga = null
        marcas = emptyList()
        errores = errores - "foto"
        f = f.copy(
            fotoPath = null,
            fotoLocalPath = rutaLimpia,
            fotoUrlRemota = null,
            conteoAsistido = "0"
        )
    }

    /** Elimina la fotografía vigente, sus marcas y reinicia únicamente el conteo asistido. */
    fun eliminarFoto() {
        galeriaJob?.cancel()
        copiandoFoto = false
        errorFotoCarga = null
        marcas = emptyList()
        f = f.copy(
            fotoPath = null,
            fotoLocalPath = null,
            fotoUrlRemota = null,
            conteoAsistido = "0"
        )
    }

    fun importarFotoDeGaleria(
        uri: Uri,
        copiador: suspend (Uri) -> Result<File> = { Fotos.copiarDesdeGaleria(getApplication(), it) }
    ) {
        galeriaJob?.cancel()
        val seq = ++importacionSeq
        copiandoFoto = true
        errorFotoCarga = null
        galeriaJob = viewModelScope.launch {
            try {
                val resultado = copiador(uri)
                resultado.fold(
                    onSuccess = { archivo ->
                        if (archivo.exists() && archivo.isFile && archivo.length() > 0L) {
                            confirmarFotoLocal(archivo.absolutePath)
                        } else {
                            archivo.delete()
                            errorFotoCarga = "No se pudo cargar la fotografía seleccionada."
                        }
                    },
                    onFailure = {
                        errorFotoCarga = "No se pudo cargar la fotografía seleccionada. Verifica que esté disponible e intenta nuevamente."
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                errorFotoCarga = "No se pudo cargar la fotografía seleccionada. Verifica que esté disponible e intenta nuevamente."
            } finally {
                if (importacionSeq == seq) {
                    copiandoFoto = false
                }
            }
        }
    }

    fun cancelarImportacionFoto() {
        galeriaJob?.cancel()
        galeriaJob = null
        copiandoFoto = false
    }

    fun sumarConteo(delta: Int) {
        val actualManual = f.conteoManual.toIntOrNull() ?: return
        val nuevo = actualManual.toLong() + delta
        if (nuevo !in 0L..MAX_CONTEO_MUESTRA.toLong()) return
        val actualizado = f.copy(conteoManual = nuevo.toString())
        if (actualizado.totalCalculado != null) f = actualizado
    }

    fun actualizarMarcas(nuevasMarcas: List<MarcaConteo>, nuevoConteoAsistido: Int? = null) {
        marcas = nuevasMarcas
        val asistido = (nuevoConteoAsistido ?: nuevasMarcas.size).coerceIn(0, 5000)
        f = f.copy(conteoAsistido = asistido.toString())
    }

    /** enviar = false guarda borrador; enviar = true exige datos completos y fotografía. */
    fun guardar(enviar: Boolean) {
        if (copiandoFoto || cargando || guardando) return
        val usuario = cuenta?.takeIf { it == Sesion.usuario && it.rol == Rol.OPERADOR }
        if (usuario == null || (idSolicitado != 0L && f.id != idSolicitado)) {
            errores = mapOf("general" to "La muestra no está disponible para esta cuenta.")
            return
        }
        errores = Validador.validar(f, enviar)
        if (errores.isNotEmpty()) return
        val estado = if (enviar) Reglas.estadoAlEnviar(f.estado) else f.estado
        val formulario = f
        val marcasGuardadas = marcas
        val demo = esCuentaDemo(usuario)
        guardando = true
        viewModelScope.launch {
            try {
                val muestra = formulario.aMuestra(estado).getOrThrow()
                val guardada = SupabaseProvider.authStateMutex.withLock {
                    val cuentaId = if (demo) null else usuario.codigo.removePrefix("IF-").takeIf {
                        SupabaseProvider.client.auth.currentUserOrNull()?.id == it
                    }
                    if (cuenta != Sesion.usuario || (!demo && cuentaId == null)) return@withLock false
                    if (formulario.id != 0L && repo.obtener(formulario.id)?.let { Reglas.puedeEditar(usuario, it) } != true) {
                        return@withLock false
                    }
                    val propietario = SyncOwnership.propietarioAlGuardar(
                        esNueva = formulario.id == 0L,
                        propietarioExistente = muestra.propietarioSupabaseId,
                        userId = cuentaId
                    )
                    repo.guardarConMarcas(muestra.copy(propietarioSupabaseId = propietario), marcasGuardadas)
                    true
                }
                if (!guardada) {
                    errores = mapOf("general" to "La cuenta o el estado de la muestra cambió. Vuelve a abrir el formulario.")
                    return@launch
                }
                guardado = true
                if (enviar && !demo) SyncWorker.programarSincronizacion(getApplication())
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                errores = mapOf("general" to "No se pudo guardar la muestra. Revisa los datos e inténtalo nuevamente.")
            } finally {
                guardando = false
            }
        }
    }
}
