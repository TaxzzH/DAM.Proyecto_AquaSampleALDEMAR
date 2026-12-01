package com.duoc.proyectoaldemar.data.remote

import com.duoc.proyectoaldemar.data.InsforgeProvider
import com.duoc.proyectoaldemar.model.MuestraDto
import dev.insforge.database.database
import dev.insforge.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonArray
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed interface UploadResult {
    data class Success(val url: String) : UploadResult
    data class TransientError(val exception: Exception) : UploadResult
    data class PermanentError(val message: String) : UploadResult
}

sealed interface ApiResult {
    object Success : ApiResult
    data class TransientError(val exception: Exception) : ApiResult
    data class PermanentError(val message: String) : ApiResult
}

class InsforgeMuestraApi {

    /**
     * Sube el archivo de imagen al bucket de InsForge Storage 'muestras' (si existe y la foto no es nula).
     * Retorna UploadResult con el estado específico (éxito, error transitorio o permanente).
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
        val nombreRemoto = "foto_$uuidMuestra.jpg"

        return@withContext try {
            val bytes = archivo.readBytes()
            val res = InsforgeProvider.client.storage.from(bucketNombre)
                .upload(nombreRemoto, bytes)
            val url = res.url
            if (url.isNotBlank() && (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true))) {
                UploadResult.Success(url)
            } else {
                UploadResult.PermanentError("Respuesta de InsForge Storage no retornó una URL remota válida")
            }
        } catch (e: Exception) {
            if (esErrorDeRed(e)) {
                UploadResult.TransientError(e)
            } else {
                UploadResult.PermanentError(e.message ?: "Error al subir la fotografía a Storage")
            }
        }
    }

    /**
     * Envía una muestra a la tabla remota 'muestras' de InsForge.
     * Retorna ApiResult especificando éxito o tipo de fallo.
     */
    suspend fun enviarMuestra(dto: MuestraDto): ApiResult = withContext(Dispatchers.IO) {
        val jsonObj = dto.toJsonObject()
        return@withContext try {
            InsforgeProvider.client.database.from("muestras")
                .insert(buildJsonArray { add(jsonObj) })
                .execute<JsonElement>()
            ApiResult.Success
        } catch (e: Exception) {
            if (esErrorDeRed(e)) {
                ApiResult.TransientError(e)
            } else if (esErrorConflictoClaveDuplicada(e)) {
                try {
                    InsforgeProvider.client.database.from("muestras")
                        .eq("id", dto.id)
                        .update(jsonObj)
                        .execute<JsonElement>()
                    ApiResult.Success
                } catch (updateEx: Exception) {
                    if (esErrorDeRed(updateEx)) {
                        ApiResult.TransientError(updateEx)
                    } else {
                        ApiResult.PermanentError(updateEx.message ?: "Fallo al actualizar la muestra existente")
                    }
                }
            } else {
                ApiResult.PermanentError(e.message ?: "Fallo permanente al enviar la muestra")
            }
        }
    }

    internal fun esErrorConflictoClaveDuplicada(e: Exception): Boolean {
        if (esErrorDeRed(e)) {
            return false
        }

        var current: Throwable? = e
        while (current != null) {
            if (esErrorDeRed(current)) {
                return false
            }

            val msg = current.message?.lowercase() ?: ""

            if (msg.contains("401") || msg.contains("403") || msg.contains("unauthorized") ||
                msg.contains("forbidden") || msg.contains("500") || msg.contains("502") ||
                msg.contains("503") || msg.contains("504")) {
                return false
            }

            if (msg.contains("23505") ||
                msg.contains("duplicate key") ||
                msg.contains("unique constraint") ||
                msg.contains("already exists")) {
                return true
            }

            current = current.cause
        }

        return false
    }

    internal fun esErrorDeRed(t: Throwable): Boolean {
        var current: Throwable? = t
        while (current != null) {
            if (current is UnknownHostException ||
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
