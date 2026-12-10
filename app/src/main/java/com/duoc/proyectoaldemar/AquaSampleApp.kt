package com.duoc.proyectoaldemar

import android.app.Application
import androidx.room.Room
import com.duoc.proyectoaldemar.data.AppDatabase
import com.duoc.proyectoaldemar.data.MuestraRepository
import com.duoc.proyectoaldemar.data.NetworkMonitor
import com.duoc.proyectoaldemar.data.PerfilEnDispositivo
import com.duoc.proyectoaldemar.data.SupabaseProvider
import com.duoc.proyectoaldemar.data.TransientSyncException
import com.duoc.proyectoaldemar.data.crearSyncApi
import com.duoc.proyectoaldemar.data.leerPerfilSupabase
import com.duoc.proyectoaldemar.data.remote.SupabaseMuestraApi
import com.duoc.proyectoaldemar.data.worker.SyncWorker
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Sesion
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AquaSampleApp : Application() {
    private val proceso = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val red by lazy { NetworkMonitor(this) }
    val perfil by lazy { PerfilEnDispositivo(this) }

    private val db by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "aquasample.db")
            .addMigrations(*AppDatabase.migraciones())
            .build()
    }

    internal val consultaMuestras get() = db.muestraDao()

    val repo by lazy {
        MuestraRepository(
            dao = db.muestraDao(),
            api = crearSyncApi(),
            supabaseApi = SupabaseMuestraApi(),
            marcaDao = db.marcaConteoDao(),
            db = db,
            autorizarRemoto = ::rolRemotoActual,
            exigirInternet = ::exigirInternet
        )
    }

    override fun onCreate() {
        super.onCreate()
        Sesion.usuario = perfil.leer()
        proceso.launch {
            red.conexion.map { it.validada }.distinctUntilChanged().collectLatest { online ->
                if (online) {
                    delay(650)
                    SyncWorker.programarSincronizacion(this@AquaSampleApp)
                }
            }
        }
    }

    fun exigirInternet() {
        if (!red.internetValidado()) throw TransientSyncException("Sin internet validado.")
    }

    /** Se invoca con el mutex de autenticación mientras se comprueba la cuenta del trabajo. */
    internal suspend fun rolRemotoActual(id: String): Rol? {
        exigirInternet()
        if (perfil.cuentaRemota() != id) return null
        val auth = SupabaseProvider.client.auth
        auth.awaitInitialization()
        if (auth.currentUserOrNull()?.id != id) {
            consultaMuestras.retirarAccesos(id)
            return null
        }
        val anterior = perfil.leer() ?: return null
        val actual = try {
            val vence = auth.currentSessionOrNull()?.expiresAt?.toEpochMilliseconds() ?: return null
            if (vence - System.currentTimeMillis() <= 120_000L) {
                exigirInternet()
                auth.refreshCurrentSession()
                if (auth.currentUserOrNull()?.id != id) return null
            }
            exigirInternet()
            leerPerfilSupabase(id, anterior.nombre)
        } catch (fallo: RestException) {
            if (fallo.statusCode in listOf(400, 401, 403)) {
                consultaMuestras.retirarAccesos(id)
                return null
            }
            throw fallo
        }
        if (actual.rol != anterior.rol) {
            consultaMuestras.retirarAccesos(id)
            withContext(Dispatchers.IO) { perfil.guardar(actual) }
            withContext(Dispatchers.Main.immediate) { Sesion.usuario = actual }
        }
        return actual.rol
    }
}
