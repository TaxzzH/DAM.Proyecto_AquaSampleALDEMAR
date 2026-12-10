package com.duoc.proyectoaldemar.data.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.duoc.proyectoaldemar.AquaSampleApp
import com.duoc.proyectoaldemar.data.SyncResultado
import com.duoc.proyectoaldemar.data.TransientSyncException
import io.github.jan.supabase.exceptions.RestException
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class FaseSync { EN_CURSO, COMPLETA, PARCIAL, ERROR, REINTENTO, SESION_REQUERIDA }

internal data class EstadoSync(val cuenta: String, val fase: FaseSync, val resultado: SyncResultado? = null)

/** Los resultados de sesión y de servidor se muestran por cuenta, al margen del estado de internet. */
class SyncWorker(appContext: Context, workerParams: WorkerParameters) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as AquaSampleApp
        val cuenta = inputData.getString(CUENTA) ?: return Result.success()
        if (app.perfil.cuentaRemota() != cuenta) return Result.success()

        if (!app.red.internetValidado()) return reintentar(cuenta)
        estado.value = EstadoSync(cuenta, FaseSync.EN_CURSO)
        try {
            val resultado = if (inputData.getBoolean(MANUAL, false)) app.repo.sincronizarManual(cuenta)
                else app.repo.sincronizarWorker(cuenta)
            if (app.perfil.cuentaRemota() != cuenta) return Result.success()
            val huboConfirmaciones = resultado.exitosas > 0 || resultado.descargadas > 0
            return when {
                resultado.fallidasTransitorias > 0 -> reintentar(cuenta, resultado)
                resultado.fallidasPermanentes > 0 -> {
                    val fase = when {
                        huboConfirmaciones -> FaseSync.PARCIAL
                        resultado.mensajesError.isEmpty() -> FaseSync.SESION_REQUERIDA
                        else -> FaseSync.ERROR
                    }
                    estado.value = EstadoSync(cuenta, fase, resultado)
                    Result.success(workDataOf("fase" to fase.name))
                }
                else -> {
                    app.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE)
                        .edit().putLong(cuenta, System.currentTimeMillis()).apply()
                    estado.value = EstadoSync(cuenta, FaseSync.COMPLETA, resultado)
                    Result.success()
                }
            }
        } catch (cancelacion: CancellationException) {
            if (estado.value?.cuenta == cuenta && estado.value?.fase == FaseSync.EN_CURSO) estado.value = null
            throw cancelacion
        } catch (fallo: Exception) {
            return when {
                esTransitorio(fallo) -> reintentar(cuenta)
                else -> {
                    estado.value = EstadoSync(cuenta,
                        if (fallo is RestException && fallo.statusCode in listOf(401, 403))
                            FaseSync.SESION_REQUERIDA else FaseSync.ERROR)
                    Result.success(workDataOf("fase" to estado.value?.fase?.name))
                }
            }
        }
    }

    private fun reintentar(cuenta: String, resultado: SyncResultado? = null): Result {
        val permitido = runAttemptCount < 4
        val fase = when {
            permitido -> FaseSync.REINTENTO
            resultado != null && (resultado.exitosas > 0 || resultado.descargadas > 0) -> FaseSync.PARCIAL
            else -> FaseSync.ERROR
        }
        estado.value = EstadoSync(cuenta, fase, resultado)
        return if (permitido) Result.retry() else Result.success(workDataOf("fase" to fase.name))
    }

    internal companion object {
        const val WORK_NAME = "AquaTrazSyncWorker"
        private const val CUENTA = "cuenta"
        private const val MANUAL = "manual"
        private const val PREFERENCIAS = "aquatraz_sync_confirmado"
        private val estado = MutableStateFlow<EstadoSync?>(null)
        val estadoSync = estado.asStateFlow()

        fun ultimaExitosa(context: Context, cuenta: String): Long? =
            context.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE)
                .getLong(cuenta, 0L).takeIf { it > 0L }

        fun cancelarSincronizacion(context: Context) {
            estado.value = null
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }

        fun programarSincronizacion(context: Context, manual: Boolean = false) {
            val app = context.applicationContext as AquaSampleApp
            val cuenta = app.perfil.cuentaRemota() ?: return
            val solicitud = OneTimeWorkRequestBuilder<SyncWorker>()
                .setInputData(workDataOf(CUENTA to cuenta, MANUAL to manual))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            // La cadena única conserva solicitudes ingresadas durante una sincronización activa.
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, solicitud)
        }

        internal fun esTransitorio(error: Throwable): Boolean =
            generateSequence(error) { it.cause }.any {
                it is TransientSyncException || it is IOException ||
                    (it is RestException && (it.statusCode >= 500 || it.statusCode == 429)) ||
                    it::class.simpleName in setOf("HttpRequestException", "HttpRequestTimeoutException")
            }
    }
}
