package com.duoc.proyectoaldemar.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID

/** Archivos de fotografía en el almacenamiento interno de la app. */
object Fotos {

    fun nuevoArchivo(context: Context): File =
        archivoEnDirectorio(File(context.applicationContext.filesDir, "fotos"))

    private fun archivoEnDirectorio(directorio: File): File {
        directorio.mkdirs()
        val sufijo = UUID.randomUUID().toString().replace("-", "").take(8)
        return File(directorio, "muestra_${System.currentTimeMillis()}_${sufijo}.jpg")
    }

    /** Uri que la app de cámara usa para escribir la foto en nuestro archivo. */
    fun uriPara(context: Context, archivo: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)

    /** Copia la imagen elegida en la galería a nuestra carpeta en Dispatchers.IO sin bloquear la UI. */
    suspend fun copiarDesdeGaleria(
        context: Context,
        uri: Uri,
        dispatcher: CoroutineDispatcher = Dispatchers.IO
    ): Result<File> {
        val appContext = context.applicationContext
        val directorio = File(appContext.filesDir, "fotos")
        return copiarStreamAArchivo(
            directorioDestino = directorio,
            abrirStream = { appContext.contentResolver.openInputStream(uri) },
            dispatcher = dispatcher
        )
    }

    internal suspend fun copiarStreamAArchivo(
        directorioDestino: File,
        abrirStream: () -> InputStream?,
        dispatcher: CoroutineDispatcher = Dispatchers.IO
    ): Result<File> = withContext(dispatcher) {
        directorioDestino.mkdirs()
        var archivoTemporal: File? = null
        var archivoFinal: File? = null
        try {
            currentCoroutineContext().ensureActive()
            val entrada = abrirStream()
                ?: return@withContext Result.failure(IOException("No se pudo abrir la fotografía seleccionada"))

            archivoTemporal = File.createTempFile("galeria_tmp_", ".part", directorioDestino)
            var totalBytes = 0L
            entrada.use { input ->
                archivoTemporal.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val leidos = input.read(buffer)
                        if (leidos == -1) break
                        output.write(buffer, 0, leidos)
                        totalBytes += leidos
                    }
                    output.flush()
                }
            }

            currentCoroutineContext().ensureActive()
            if (totalBytes <= 0L || !archivoTemporal.exists() || !archivoTemporal.isFile || archivoTemporal.length() <= 0L) {
                archivoTemporal.delete()
                return@withContext Result.failure(IOException("La fotografía seleccionada está vacía"))
            }

            val destino = archivoEnDirectorio(directorioDestino)
            if (!archivoTemporal.renameTo(destino)) {
                archivoTemporal.delete()
                return@withContext Result.failure(IOException("No se pudo guardar la fotografía en almacenamiento interno"))
            }
            archivoFinal = destino
            if (!destino.exists() || !destino.isFile || destino.length() <= 0L) {
                destino.delete()
                return@withContext Result.failure(IOException("El archivo de fotografía guardado no es válido"))
            }
            Result.success(destino)
        } catch (ce: CancellationException) {
            archivoTemporal?.delete()
            archivoFinal?.delete()
            throw ce
        } catch (e: SecurityException) {
            archivoTemporal?.delete()
            archivoFinal?.delete()
            Result.failure(e)
        } catch (e: IOException) {
            archivoTemporal?.delete()
            archivoFinal?.delete()
            Result.failure(e)
        } catch (e: Exception) {
            archivoTemporal?.delete()
            archivoFinal?.delete()
            Result.failure(e)
        }
    }

    /** Prioriza el archivo disponible y usa la URL remota si el archivo local ya no existe. */
    fun resolverFuenteFoto(fotoLocalPath: String?, fotoUrlRemota: String?, fotoPathCompatibilidad: String? = null): String? {
        val local = (fotoLocalPath ?: fotoPathCompatibilidad?.takeUnless(::esUrlRemota))?.trim()
        if (!local.isNullOrBlank() && File(local).let { it.exists() && it.isFile && it.length() > 0L }) return local
        return (fotoUrlRemota ?: fotoPathCompatibilidad?.takeIf(::esUrlRemota))
            ?.trim()?.takeIf(::esUrlRemota)
    }

    fun cargarModeloFoto(fotoPath: String?): Any? {
        val pathTrim = fotoPath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (esUrlRemota(pathTrim)) pathTrim else File(pathTrim)
    }

    private fun esUrlRemota(path: String?): Boolean =
        path?.startsWith("http://", ignoreCase = true) == true || path?.startsWith("https://", ignoreCase = true) == true
}
