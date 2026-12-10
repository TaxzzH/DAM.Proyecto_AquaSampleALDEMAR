package com.duoc.proyectoaldemar.data

import androidx.room.withTransaction
import com.duoc.proyectoaldemar.data.remote.ApiResult
import com.duoc.proyectoaldemar.data.remote.ReviewResult
import com.duoc.proyectoaldemar.data.remote.SupabaseMuestraApi
import com.duoc.proyectoaldemar.data.remote.UploadResult
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.EstadoSincronizacion
import com.duoc.proyectoaldemar.model.MarcaConteo
import com.duoc.proyectoaldemar.model.Muestra
import com.duoc.proyectoaldemar.model.MuestraDto
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.aDto
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI

class TransientSyncException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class SyncResultado(
    val exitosas: Int = 0,
    val fallidasPermanentes: Int = 0,
    val fallidasTransitorias: Int = 0,
    val conflictos: Int = 0,
    val descargadas: Int = 0,
    val mensajesError: List<String> = emptyList()
)

fun interface MuestraSyncSender {
    suspend fun enviar(dto: MuestraDto): ApiResult
}

fun interface MuestraPhotoUploader {
    suspend fun subir(path: String, uuid: String): UploadResult
}

/** Único punto de acceso a los datos: Room (local) y Supabase (remoto). */
class MuestraRepository(
    private val dao: MuestraDao,
    private val api: SyncApi,
    private val supabaseApi: SupabaseMuestraApi = SupabaseMuestraApi(),
    private val marcaDao: MarcaConteoDao? = null,
    private val db: AppDatabase? = null,
    private val authenticatedUserId: () -> String? = {
        SupabaseProvider.client.auth.currentUserOrNull()?.id
    },
    private val sender: MuestraSyncSender = MuestraSyncSender { dto -> supabaseApi.enviarMuestra(dto) },
    private val photoUploader: MuestraPhotoUploader = MuestraPhotoUploader { path, uuid -> supabaseApi.subirFotografia(path, uuid) },
    private val deletedSampleIdsProvider: suspend () -> List<String> = { supabaseApi.listarMuestrasEliminadas() },
    private val autorizarRemoto: (suspend (String) -> Rol?)? = null,
    private val exigirInternet: () -> Unit = {},
    private val listarRemotas: suspend () -> List<MuestraDto> = { supabaseApi.listarMuestras() }
) {
    private val syncMutex = Mutex()

    fun todas() = dao.observarTodas()
    fun observar(id: Long) = dao.observar(id)
    suspend fun obtener(id: Long) = dao.obtener(id)

    suspend fun guardar(m: Muestra) {
        val anterior = if (m.id != 0L) dao.obtener(m.id) else null
        val localAnterior = anterior?.let(::fotoLocal)
        val localNuevo = fotoLocal(m)
        val reemplazoLocal = !localNuevo.isNullOrBlank() && localNuevo != localAnterior
        val fotoUrlAjustada = if (reemplazoLocal && m.fotoUrlRemota == anterior?.fotoUrlRemota) {
            null
        } else {
            m.fotoUrlRemota
        }
        val aGuardar = m.copy(
            fotoUrlRemota = fotoUrlAjustada,
            estadoSincronizacion = EstadoSincronizacion.PENDIENTE,
            sincronizada = false
        )
        dao.guardar(aGuardar)
    }

    suspend fun guardarConMarcas(
        m: Muestra, marcas: List<MarcaConteo>, comprobar: (Muestra?) -> Boolean = { true }
    ): Boolean {
        var anterior: Muestra? = null
        suspend fun guardarMuestraYMarcas(): Boolean {
            anterior = if (m.id != 0L) dao.obtener(m.id) else null
            if (!comprobar(anterior)) return false
            val localNuevo = fotoLocal(m)
            val reemplazoLocal = !localNuevo.isNullOrBlank() && localNuevo != anterior?.let(::fotoLocal)
            val aGuardar = m.copy(
                fotoUrlRemota = m.fotoUrlRemota.takeUnless { reemplazoLocal && it == anterior?.fotoUrlRemota },
                estadoSincronizacion = EstadoSincronizacion.PENDIENTE,
                sincronizada = false
            )
            dao.guardar(aGuardar)
            marcaDao?.reemplazarMarcasPorMuestra(aGuardar.uuid, marcas)
            return true
        }
        val guardada = enTransaccion { guardarMuestraYMarcas() }
        if (guardada) {
            val rutasNuevas = rutasLocales(m).toSet()
            rutasLocales(anterior).filter { it !in rutasNuevas }.distinct().forEach { eliminarFotoSiNoReferenciada(it) }
        }
        return guardada
    }

    private suspend fun <T> enTransaccion(accion: suspend () -> T): T =
        if (db == null) accion() else db.withTransaction { accion() }

    fun observarMarcas(muestraUuid: String): Flow<List<MarcaConteo>> =
        marcaDao?.observarPorMuestra(muestraUuid) ?: emptyFlow()

    suspend fun obtenerMarcas(muestraUuid: String): List<MarcaConteo> =
        marcaDao?.obtenerPorMuestra(muestraUuid) ?: emptyList()

    suspend fun guardarMarcas(muestraUuid: String, marcas: List<MarcaConteo>) {
        marcaDao?.reemplazarMarcasPorMuestra(muestraUuid, marcas)
    }

    suspend fun eliminar(m: Muestra) = withContext(Dispatchers.IO) {
        if (m.estado == Estado.BORRADOR) {
            dao.eliminar(m)
            marcaDao?.eliminarPorMuestra(m.uuid)
            rutasLocales(m).distinct().forEach { eliminarFotoSiNoReferenciada(it) }
        }
    }

    /**
     * Sincronización automática utilizada por SyncWorker.
     * Procesa muestras en PENDIENTE o EN_PROCESO (excluye ERROR permanente).
     * Los errores transitorios dejan la muestra en PENDIENTE para ser reintentadas automáticamente.
     */
    suspend fun sincronizarWorker(cuentaEsperada: String? = null): SyncResultado =
        sincronizarSegunPropietario(automatico = true, cuentaEsperada = cuentaEsperada)

    /**
     * Sincronización manual iniciada por el usuario.
     * Rearma las muestras con ERROR previo para permitir su reintento explícito.
     */
    suspend fun sincronizarManual(cuentaEsperada: String? = null): SyncResultado =
        sincronizarSegunPropietario(automatico = false, cuentaEsperada = cuentaEsperada)

    private suspend fun sincronizarSegunPropietario(
        automatico: Boolean, cuentaEsperada: String? = null
    ): SyncResultado =
        syncMutex.withLock {
            SupabaseProvider.authStateMutex.withLock autenticacion@{
                exigirInternet()
                val rol = if (cuentaEsperada != null && autorizarRemoto != null) {
                    autorizarRemoto.invoke(cuentaEsperada)
                } else null
                val userId = authenticatedUserId()
                if (userId.isNullOrBlank() || (cuentaEsperada != null && cuentaEsperada != userId) ||
                    (autorizarRemoto != null && (rol == null || rol == Rol.EN_ESPERA))) {
                    return@autenticacion SyncResultado(fallidasPermanentes = 1)
                }

                val puedeEnviar = autorizarRemoto == null || rol == Rol.OPERADOR
                if (!automatico && puedeEnviar) dao.rearmarErroresParaReintentoManual(userId)
                val candidatos = if (!puedeEnviar) {
                    emptyList()
                } else if (automatico) {
                    dao.porSincronizarParaWorker(userId)
                } else {
                    dao.porSincronizarTodo(userId)
                }
                val resultadoSubida = ejecutarSincronizacion(candidatos.filter {
                    SyncOwnership.perteneceAUsuarioAutenticado(it.propietarioSupabaseId, userId) &&
                        (it.estado == Estado.PENDIENTE || it.estado == Estado.CORREGIDO) &&
                        (autorizarRemoto == null || it.operador == SyncOwnership.operadorAutenticado(userId))
                })
                try {
                    resultadoSubida.copy(descargadas = descargarYFusionar(userId))
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    if (supabaseApi.esErrorDeRed(e)) {
                        resultadoSubida.copy(
                            fallidasTransitorias = resultadoSubida.fallidasTransitorias + 1,
                            mensajesError = resultadoSubida.mensajesError +
                                "Descarga transitoria desde Supabase: ${e.message}"
                        )
                    } else {
                        resultadoSubida.copy(
                            fallidasPermanentes = resultadoSubida.fallidasPermanentes + 1,
                            mensajesError = resultadoSubida.mensajesError +
                                "Fallo al descargar muestras desde Supabase: ${e.message}"
                        )
                    }
                }
            }
        }

    suspend fun sincronizarDetallado(): SyncResultado = sincronizarManual()

    suspend fun descargarDesdeSupabase(cuentaEsperada: String? = null): Result<Int> = syncMutex.withLock {
        SupabaseProvider.authStateMutex.withLock autenticacion@{
            exigirInternet()
            if (autorizarRemoto != null && (cuentaEsperada == null ||
                    autorizarRemoto.invoke(cuentaEsperada).let { it == null || it == Rol.EN_ESPERA })) {
                return@autenticacion Result.failure(IllegalStateException("Sesión sin autorización remota."))
            }
            val cuenta = authenticatedUserId()
            if (cuenta.isNullOrBlank() || (cuentaEsperada != null && cuenta != cuentaEsperada)) {
                return@autenticacion Result.failure(IllegalStateException("La sesión ya no está activa."))
            }
            try {
                Result.success(descargarYFusionar(cuenta))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Result.failure(e)
            }
        }
    }

    suspend fun revisarMuestra(
        muestra: Muestra, estado: Estado, comentario: String, cuentaEsperada: String
    ): ReviewResult =
        SupabaseProvider.authStateMutex.withLock {
            exigirInternet()
            if ((autorizarRemoto != null && autorizarRemoto.invoke(cuentaEsperada) != Rol.SUPERVISOR) ||
                authenticatedUserId() != cuentaEsperada) {
                return@withLock ReviewResult.Failure("No hay una sesión Supabase activa.")
            }
            when (val resultado = supabaseApi.revisarMuestra(
                id = muestra.uuid,
                expectedVersion = muestra.revisionVersion,
                estado = estado,
                comentario = comentario
            )) {
                is ReviewResult.Success -> {
                    enTransaccion { guardarMuestraRemota(resultado.muestra) }
                    resultado
                }
                ReviewResult.Conflict -> {
                    supabaseApi.obtenerMuestra(muestra.uuid)?.let {
                        enTransaccion { guardarMuestraRemota(it) }
                    }
                    ReviewResult.Conflict
                }
                is ReviewResult.Failure -> resultado
            }
        }

    /** Mantiene la firma histórica que retorna la cantidad de muestras exitosas. */
    suspend fun sincronizar(): Int {
        val resultado = sincronizarManual()
        if (resultado.fallidasTransitorias > 0) {
            throw TransientSyncException(
                "Sincronización incompleta: ${resultado.fallidasTransitorias} error(es) transitorio(s) de red"
            )
        }
        return resultado.exitosas
    }

    private suspend fun ejecutarSincronizacion(pendientes: List<Muestra>): SyncResultado {
        var exitosas = 0
        var fallidasTransitorias = 0
        var fallidasPermanentes = 0
        var conflictos = 0
        val mensajesError = mutableListOf<String>()

        for (m in pendientes) {
            exigirInternet()
            val enProceso = m.copy(estadoSincronizacion = EstadoSincronizacion.EN_PROCESO, sincronizada = false)
            if (!actualizarSiCoincide(m) {
                    dao.actualizarEstadoSincronizacion(m.uuid, EstadoSincronizacion.EN_PROCESO, false)
                }) continue
            var esperado = enProceso

            val fotoLocalPath = fotoLocal(m)
            var fotoUrlRemota = fotoRemota(m)
            val tieneReferenciaFoto = !fotoLocalPath.isNullOrBlank() ||
                !m.fotoUrlRemota.isNullOrBlank() ||
                !m.fotoPath.isNullOrBlank()

            if (fotoUrlRemota == null) {
                if (!fotoLocalPath.isNullOrBlank() && esArchivoFotoValido(fotoLocalPath)) {
                    exigirInternet()
                    when (val resFoto = photoUploader.subir(fotoLocalPath, m.uuid)) {
                        is UploadResult.Success -> {
                            val urlSubida = resFoto.url.trim()
                            if (!esUrlRemota(urlSubida)) {
                                registrarEstadoSiCoincide(esperado, EstadoSincronizacion.ERROR)
                                fallidasPermanentes++
                                mensajesError.add("Foto permanente (${m.uuid}): URL remota inválida devuelta por Storage")
                                continue
                            }
                            fotoUrlRemota = urlSubida
                            val conFoto = esperado.copy(fotoLocalPath = fotoLocalPath, fotoUrlRemota = urlSubida)
                            if (!actualizarSiCoincide(esperado) { dao.guardar(conFoto) }) continue
                            esperado = conFoto
                        }
                        is UploadResult.TransientError -> {
                            // Error transitorio: marcar como PENDIENTE para que el Worker pueda reintentar automáticamente
                            registrarEstadoSiCoincide(esperado, EstadoSincronizacion.PENDIENTE)
                            fallidasTransitorias++
                            mensajesError.add("Foto transitorio (${m.uuid}): ${resFoto.exception.message}")
                            continue
                        }
                        is UploadResult.PermanentError -> {
                            // Error permanente: marcar como ERROR (excluido de reintentos automáticos del Worker)
                            registrarEstadoSiCoincide(esperado, EstadoSincronizacion.ERROR)
                            fallidasPermanentes++
                            mensajesError.add("Foto permanente (${m.uuid}): ${resFoto.message}")
                            continue
                        }
                    }
                } else if (tieneReferenciaFoto) {
                    registrarEstadoSiCoincide(esperado, EstadoSincronizacion.ERROR)
                    fallidasPermanentes++
                    mensajesError.add("Foto permanente (${m.uuid}): La fotografía local no existe o no es válida y no hay URL remota")
                    continue
                }
            }

            exigirInternet()
            if (dao.obtenerPorUuid(m.uuid) != esperado) continue
            val dto = esperado.aDto(fotoUrlRemota = fotoUrlRemota)
            when (val resApi = sender.enviar(dto)) {
                is ApiResult.Success -> {
                    if (actualizarSiCoincide(esperado) {
                            dao.actualizarEstadoSincronizacion(m.uuid, EstadoSincronizacion.SINCRONIZADA, true)
                        }) exitosas++
                }
                is ApiResult.SuccessWithVersion -> {
                    if (actualizarSiCoincide(esperado) {
                            dao.guardar(esperado.copy(
                                revisionVersion = resApi.revisionVersion,
                                numeroMuestra = resApi.numeroMuestra ?: esperado.numeroMuestra,
                                estadoSincronizacion = EstadoSincronizacion.SINCRONIZADA,
                                sincronizada = true
                            ))
                        }) exitosas++
                }
                is ApiResult.Conflict -> {
                    registrarEstadoSiCoincide(esperado, EstadoSincronizacion.ERROR)
                    fallidasPermanentes++
                    conflictos++
                    mensajesError.add("La revisión cambió en el servidor. La corrección se conserva en el dispositivo.")
                }
                is ApiResult.TransientError -> {
                    // Error transitorio de red: marcar como PENDIENTE para reintento automático
                    registrarEstadoSiCoincide(esperado, EstadoSincronizacion.PENDIENTE)
                    fallidasTransitorias++
                    mensajesError.add("Envío transitorio (${m.uuid}): ${resApi.exception.message}")
                }
                is ApiResult.PermanentError -> {
                    // Error permanente: marcar como ERROR
                    registrarEstadoSiCoincide(esperado, EstadoSincronizacion.ERROR)
                    fallidasPermanentes++
                    mensajesError.add("Envío permanente (${m.uuid}): ${resApi.message}")
                }
            }
        }

        return SyncResultado(
            exitosas = exitosas,
            fallidasPermanentes = fallidasPermanentes,
            fallidasTransitorias = fallidasTransitorias,
            conflictos = conflictos,
            mensajesError = mensajesError
        )
    }

    private suspend fun actualizarSiCoincide(m: Muestra, actualizar: suspend () -> Unit): Boolean =
        enTransaccion {
            if (dao.obtenerPorUuid(m.uuid) != m) return@enTransaccion false
            actualizar()
            true
        }

    private suspend fun registrarEstadoSiCoincide(m: Muestra, estado: EstadoSincronizacion) {
        actualizarSiCoincide(m) { dao.actualizarEstadoSincronizacion(m.uuid, estado, false) }
    }

    private suspend fun descargarYFusionar(cuenta: String): Int {
        exigirInternet()
        val remotas = listarRemotas()
        exigirInternet()
        val eliminadas = deletedSampleIdsProvider().toSet()
        val disponibles = remotas.filterNot { it.id in eliminadas }

        suspend fun fusionar(): Int {
            var descargadas = 0
            for (remota in disponibles) {
                if (guardarMuestraRemota(remota)) descargadas++
            }
            if (db != null) {
                dao.retirarAccesos(cuenta)
                dao.guardarAccesos(disponibles.map { AccesoMuestra(cuenta, it.id) })
            }
            return descargadas
        }

        val total = if (db != null) db.withTransaction { fusionar() } else fusionar()
        aplicarEliminacionesRemotas(eliminadas)
        return total
    }

    internal suspend fun aplicarEliminacionesRemotas(ids: Set<String>): Int {
        if (ids.isEmpty()) return 0

        val muestrasEliminables = dao.sincronizadasPorUuid(ids.toList())
        if (muestrasEliminables.isEmpty()) return 0

        suspend fun eliminarDeRoom() {
            muestrasEliminables.forEach { muestra ->
                dao.eliminar(muestra)
                marcaDao?.eliminarPorMuestra(muestra.uuid)
            }
        }

        if (db == null) {
            eliminarDeRoom()
        } else {
            db.withTransaction { eliminarDeRoom() }
        }

        muestrasEliminables
            .flatMap(::rutasLocales)
            .distinct()
            .forEach { eliminarFotoSiNoReferenciada(it) }
        return muestrasEliminables.size
    }

    private suspend fun guardarMuestraRemota(remota: MuestraDto): Boolean {
        val existente = dao.obtenerPorUuid(remota.id)
        if (existente != null && (
                (existente.propietarioSupabaseId == null && !existente.operador.startsWith("IF-")) ||
                !existente.sincronizada || existente.revisionVersion > remota.revisionVersion
            )
        ) return false

        val nueva = remota.aMuestraLocal(existente)
        if (nueva == existente) return false
        dao.guardar(nueva)
        return true
    }

    private fun fotoLocal(m: Muestra): String? =
        m.fotoLocalPath?.trim()?.takeIf { it.isNotEmpty() && !esUrlRemota(it) }
            ?: m.fotoPath?.trim()?.takeIf { it.isNotEmpty() && !esUrlRemota(it) }

    private fun fotoRemota(m: Muestra): String? =
        m.fotoUrlRemota?.trim()?.takeIf(::esUrlRemota)
            ?: m.fotoPath?.trim()?.takeIf { m.fotoLocalPath.isNullOrBlank() && esUrlRemota(it) }

    private fun esArchivoFotoValido(path: String): Boolean {
        val file = File(path)
        return file.exists() && file.isFile && file.length() > 0L
    }

    private fun rutasLocales(m: Muestra?): List<String> = m?.let {
        listOfNotNull(fotoLocal(it), it.fotoPath?.takeIf { path -> path.isNotBlank() && !esUrlRemota(path) })
            .map(String::trim).filter(String::isNotEmpty)
    }.orEmpty()

    private suspend fun eliminarFotoSiNoReferenciada(path: String) = withContext(Dispatchers.IO) {
        if (path.isBlank() || esUrlRemota(path) || dao.fotoLocalReferenciada(path)) return@withContext
        val file = File(path)
        if (file.exists() && file.isFile) file.delete()
    }

    private fun esUrlRemota(path: String?): Boolean {
        val trimmed = path?.trim() ?: return false
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return false
        }
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        return !uri.host.isNullOrBlank()
    }
}
