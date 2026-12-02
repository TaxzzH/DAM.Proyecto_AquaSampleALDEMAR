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
import com.duoc.proyectoaldemar.data.InsforgeProvider
import com.duoc.proyectoaldemar.data.SyncOwnership
import com.duoc.proyectoaldemar.data.worker.SyncWorker
import com.duoc.proyectoaldemar.model.Formulario
import com.duoc.proyectoaldemar.model.MarcaConteo
import com.duoc.proyectoaldemar.model.Sesion
import com.duoc.proyectoaldemar.util.Fotos
import com.duoc.proyectoaldemar.util.Reglas
import com.duoc.proyectoaldemar.util.Validador
import dev.insforge.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

/** Formulario de muestra. El id llega mediante SavedStateHandle (0 = nueva muestra). */
class MuestraFormViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    private val repo = (app as AquaSampleApp).repo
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
        val id = handle.get<Long>("id") ?: 0L
        if (id != 0L) {
            viewModelScope.launch {
                repo.obtener(id)?.let { muestra ->
                    f = Formulario.desde(muestra)
                    marcas = repo.obtenerMarcas(muestra.uuid)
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
        val actualManual = f.conteoManual.toLongOrNull()
        if (actualManual == null) {
            // Si el contenido actual no es numérico, se conserva sin sobrescribir el texto inválido
            return
        }
        val nuevoLong = actualManual + delta.toLong()
        if (nuevoLong !in 0L..5000L) {
            // No permite superar 5000 ni valores negativos
            return
        }
        f = f.copy(conteoManual = nuevoLong.toInt().toString())
    }

    fun actualizarMarcas(nuevasMarcas: List<MarcaConteo>, nuevoConteoAsistido: Int? = null) {
        marcas = nuevasMarcas
        val asistido = (nuevoConteoAsistido ?: nuevasMarcas.size).coerceIn(0, 5000)
        f = f.copy(conteoAsistido = asistido.toString())
    }

    /** Aplica el resultado del conteo asistido directamente en Conteo Manual sin duplicar totales. */
    fun aplicarConteoAsistidoEnManual(nuevasMarcas: List<MarcaConteo>, nuevoConteo: Int) {
        marcas = nuevasMarcas
        val total = nuevoConteo.coerceIn(0, 5000)
        f = f.copy(
            conteoManual = total.toString(),
            conteoAsistido = "0"
        )
    }

    /** enviar = false guarda borrador; enviar = true exige datos completos y fotografía. */
    fun guardar(enviar: Boolean) {
        if (copiandoFoto) return
        if (Sesion.usuario == null) {
            errores = mapOf("general" to "Sesión no válida. Inicia sesión nuevamente.")
            return
        }
        errores = Validador.validar(f, enviar)
        if (errores.isNotEmpty()) return
        val estado = if (enviar) Reglas.estadoAlEnviar(f.estado) else f.estado
        viewModelScope.launch {
            f.aMuestra(estado).fold(
                onSuccess = { muestra ->
                    val propietario = SyncOwnership.propietarioAlGuardar(
                        esNueva = f.id == 0L,
                        propietarioExistente = muestra.propietarioInsforgeId,
                        userId = InsforgeProvider.client.auth.currentSession.value?.user?.id
                    )
                    val conPropietario = muestra.copy(propietarioInsforgeId = propietario)
                    repo.guardarConMarcas(conPropietario, marcas)
                    if (enviar) {
                        SyncWorker.programarSincronizacion(getApplication())
                    }
                    guardado = true
                },
                onFailure = { e ->
                    errores = mapOf("conteo" to (e.message ?: "Datos de conteo inválidos"))
                }
            )
        }
    }
}
