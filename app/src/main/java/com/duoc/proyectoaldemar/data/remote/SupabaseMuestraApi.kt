package com.duoc.proyectoaldemar.data.remote

import com.duoc.proyectoaldemar.data.SupabaseProvider
import com.duoc.proyectoaldemar.model.Estado
import com.duoc.proyectoaldemar.model.MuestraDto
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import io.github.jan.supabase.exceptions.RestException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest

@Serializable
private data class MuestraEliminadaDto(
    @SerialName("sample_id") val sampleId: String
)

sealed interface UploadResult {
    data class Success(val url: String) : UploadResult
    data class TransientError(val exception: Exception) : UploadResult
    data class PermanentError(val message: String) : UploadResult
}

sealed interface ApiResult {
    object Success : ApiResult
    data class SuccessWithVersion(val revisionVersion: Long, val numeroMuestra: String? = null) : ApiResult
    data class Conflict(val message: String) : ApiResult
    data class TransientError(val exception: Exception) : ApiResult
    data class PermanentError(val message: String) : ApiResult
}

sealed interface ReviewResult {
    data class Success(val muestra: MuestraDto) : ReviewResult
    object Conflict : ReviewResult
    data class Failure(val message: String) : ReviewResult
}

class SupabaseMuestraApi {

    /**
     * Sube el archivo de imagen al bucket de Supabase Storage 'muestras'.
     */
    suspend fun subirFotografia(fotoPathLocal: String?, uuidMuestra: String): UploadResult = withContext(Dispatchers.IO) {
        if (fotoPathLocal.isNullOrBlank()) {
            return@withContext UploadResult.PermanentError("Ruta de fotografía nula o vacía")
        }
        if (fotoPathLocal.startsWith("http://", ignoreCase = true) || fotoPathLocal.startsWith("https://", ignoreCase = true)) {
            return@withContext UploadResult.Success(fotoPathLocal)
        }

        val archivo = File(fotoPathLocal)
        if (!archivo.exists()) {
            return@withContext UploadResult.PermanentError("El archivo de fotografía no existe: $fotoPathLocal")
        }
        if (!archivo.isFile || archivo.length() == 0L) {
            return@withContext UploadResult.PermanentError("El archivo de fotografía está vacío o no es válido")
        }

        val bucketNombre = "muestras"

        return@withContext try {
            val bytes = archivo.readBytes()
            // Un intento repetido reutiliza el objeto. Una corrección no reemplaza la evidencia publicada.
            val huella = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            val nombreRemoto = "foto_${uuidMuestra}_$huella.jpg"
            val bucket = SupabaseProvider.client.storage.from(bucketNombre)

            bucket.upload(path = nombreRemoto, data = bytes) {
                upsert = true
            }

            val url = bucket.publicUrl(nombreRemoto)
            if (url.isNotBlank() && (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true))) {
                UploadResult.Success(url)
            } else {
                UploadResult.PermanentError("Supabase Storage no retornó una URL remota válida")
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (esErrorDeRed(e)) {
                UploadResult.TransientError(e)
            } else {
                UploadResult.PermanentError(e.message ?: "Error al subir la fotografía a Storage")
            }
        }
    }

    suspend fun listarMuestras(): List<MuestraDto> = withContext(Dispatchers.IO) {
        val tabla = SupabaseProvider.client.postgrest["muestras"]
        val muestras = mutableListOf<MuestraDto>()
        var ultimoId: String? = null
        while (true) {
            val desde = ultimoId
            val pagina = tabla.select {
                order("id", Order.ASCENDING)
                limit(250)
                if (desde != null) filter { gt("id", desde) }
            }.decodeList<MuestraDto>()
            if (pagina.isEmpty()) break
            ultimoId = pagina.last().id
            check(ultimoId != desde) { "La página de muestras no avanzó." }
            muestras.addAll(pagina)
        }
        muestras
    }

    suspend fun listarMuestrasEliminadas(): List<String> = withContext(Dispatchers.IO) {
        SupabaseProvider.client.postgrest
            .rpc("list_deleted_muestras_for_sync", buildJsonObject {})
            .decodeList<MuestraEliminadaDto>()
            .map { it.sampleId }
    }

    suspend fun obtenerMuestra(id: String): MuestraDto? = withContext(Dispatchers.IO) {
        SupabaseProvider.client.postgrest["muestras"]
            .select {
                filter { eq("id", id) }
            }
            .decodeSingleOrNull<MuestraDto>()
    }

    suspend fun enviarMuestra(dto: MuestraDto): ApiResult = withContext(Dispatchers.IO) {
        return@withContext try {
            val params = buildJsonObject {
                put("p_expected_version", dto.revisionVersion)
                put("p_sample", dto.toJsonObject())
            }
            val remoto = SupabaseProvider.client.postgrest
                .rpc("submit_operator_sample", params)
                .decodeList<MuestraDto>()
                .single()
            ApiResult.SuccessWithVersion(remoto.revisionVersion, remoto.numeroMuestra)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (esErrorDeRed(e)) {
                ApiResult.TransientError(e)
            } else if (esConflictoDeRevision(e)) {
                ApiResult.Conflict(e.message ?: "La muestra cambió en Supabase.")
            } else {
                ApiResult.PermanentError(e.message ?: "Fallo al enviar la muestra a Supabase")
            }
        }
    }

    suspend fun revisarMuestra(
        id: String,
        expectedVersion: Long,
        estado: Estado,
        comentario: String
    ): ReviewResult = withContext(Dispatchers.IO) {
        try {
            val params = buildJsonObject {
                put("p_sample_id", id)
                put("p_expected_version", expectedVersion)
                put("p_new_state", estado.name)
                put("p_comment", comentario)
            }
            val remoto = SupabaseProvider.client.postgrest
                .rpc("review_sample", params)
                .decodeList<MuestraDto>()
                .single()
            ReviewResult.Success(remoto)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            when {
                esConflictoDeRevision(e) -> ReviewResult.Conflict
                esErrorDeRed(e) -> ReviewResult.Failure("No hay conexión para guardar la revisión.")
                else -> ReviewResult.Failure(e.message ?: "No se pudo guardar la revisión.")
            }
        }
    }

    internal fun esConflictoDeRevision(e: Exception): Boolean {
        if (esErrorDeRed(e)) return false

        var current: Throwable? = e
        while (current != null) {
            val msg = current.message?.lowercase() ?: ""
            if (msg.contains("40001") || msg.contains("revision_conflict")) {
                return true
            }
            current = current.cause
        }
        return false
    }

    internal fun esErrorDeRed(t: Throwable): Boolean {
        var current: Throwable? = t
        while (current != null) {
            if (current is com.duoc.proyectoaldemar.data.TransientSyncException ||
                current is RestException && (current.statusCode >= 500 || current.statusCode == 429) ||
                current is UnknownHostException ||
                current is ConnectException ||
                current is SocketTimeoutException ||
                current is IOException) {
                return true
            }
            current = current.cause
        }
        return false
    }
}