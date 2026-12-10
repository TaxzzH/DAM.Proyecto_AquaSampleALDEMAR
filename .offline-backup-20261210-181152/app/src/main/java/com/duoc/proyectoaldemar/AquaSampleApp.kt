package com.duoc.proyectoaldemar

import android.app.Application
import androidx.room.Room
import com.duoc.proyectoaldemar.data.AppDatabase
import com.duoc.proyectoaldemar.data.MuestraRepository
import com.duoc.proyectoaldemar.data.crearSyncApi
import com.duoc.proyectoaldemar.data.remote.SupabaseMuestraApi
import com.duoc.proyectoaldemar.data.worker.SyncWorker

/** Crea una sola vez el repositorio; los ViewModel lo toman de aquí. */
class AquaSampleApp : Application() {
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
            db = db
        )
    }

    override fun onCreate() {
        super.onCreate()
        // Programar sincronización de muestras pendientes al iniciar la aplicación
        SyncWorker.programarSincronizacion(this)
    }
}
