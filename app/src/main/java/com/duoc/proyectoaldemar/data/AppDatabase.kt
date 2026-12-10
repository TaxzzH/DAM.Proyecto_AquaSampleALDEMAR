package com.duoc.proyectoaldemar.data

import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.duoc.proyectoaldemar.model.MarcaConteo
import com.duoc.proyectoaldemar.model.Muestra

@Entity(
    tableName = "accesos_muestras",
    primaryKeys = ["cuenta", "muestraUuid"],
    foreignKeys = [ForeignKey(
        entity = Muestra::class,
        parentColumns = ["uuid"],
        childColumns = ["muestraUuid"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("muestraUuid")]
)
data class AccesoMuestra(val cuenta: String, val muestraUuid: String)

@Database(entities = [Muestra::class, MarcaConteo::class, AccesoMuestra::class], version = 10, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun muestraDao(): MuestraDao
    abstract fun marcaConteoDao(): MarcaConteoDao

    companion object {
        fun migraciones(): Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10
        )

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE muestras ADD COLUMN uuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE muestras ADD COLUMN estadoSincronizacion TEXT NOT NULL DEFAULT 'PENDIENTE'")
                db.execSQL("UPDATE muestras SET uuid = lower(hex(randomblob(4)) || '-' || hex(randomblob(2)) || '-4' || substr(hex(randomblob(2)), 2) || '-a' || substr(hex(randomblob(2)), 2) || '-' || hex(randomblob(6))) WHERE uuid = '' OR uuid IS NULL")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_muestras_uuid ON muestras(uuid)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `marcas_conteo` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `muestraUuid` TEXT NOT NULL,
                        `xNorm` REAL NOT NULL,
                        `yNorm` REAL NOT NULL,
                        `orden` INTEGER NOT NULL,
                        FOREIGN KEY(`muestraUuid`) REFERENCES `muestras`(`uuid`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_marcas_conteo_muestraUuid` ON `marcas_conteo` (`muestraUuid`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE muestras ADD COLUMN conteoManual INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE muestras ADD COLUMN conteoAsistido INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE muestras SET conteoManual = conteo WHERE conteoManual = 0 AND conteo > 0")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE muestras ADD COLUMN propietarioInsforgeId TEXT")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE muestras ADD COLUMN fotoLocalPath TEXT")
                db.execSQL("ALTER TABLE muestras ADD COLUMN fotoUrlRemota TEXT")
                db.execSQL("UPDATE muestras SET fotoUrlRemota = fotoPath WHERE lower(trim(fotoPath)) LIKE 'http://%' OR lower(trim(fotoPath)) LIKE 'https://%'")
                db.execSQL("UPDATE muestras SET fotoLocalPath = fotoPath WHERE fotoPath IS NOT NULL AND TRIM(fotoPath) != '' AND lower(trim(fotoPath)) NOT LIKE 'http://%' AND lower(trim(fotoPath)) NOT LIKE 'https://%'")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE muestras RENAME COLUMN propietarioInsforgeId TO propietarioSupabaseId")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE muestras ADD COLUMN revisionVersion INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE muestras ADD COLUMN ultimaRevisionPor TEXT")
                db.execSQL("ALTER TABLE muestras ADD COLUMN ultimaRevisionEn TEXT")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS accesos_muestras (
                        cuenta TEXT NOT NULL,
                        muestraUuid TEXT NOT NULL,
                        PRIMARY KEY (cuenta, muestraUuid),
                        FOREIGN KEY (muestraUuid) REFERENCES muestras (uuid) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_accesos_muestras_muestraUuid ON accesos_muestras(muestraUuid)")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE muestras ADD COLUMN numeroMuestra TEXT")
            }
        }
    }
}
