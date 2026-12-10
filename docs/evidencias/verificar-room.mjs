import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { DatabaseSync } from 'node:sqlite';

const kotlin = new URL('../../app/src/main/java/com/duoc/proyectoaldemar/data/', import.meta.url);
const database = readFileSync(new URL('AppDatabase.kt', kotlin), 'utf8');
const dao = readFileSync(new URL('MuestraDao.kt', kotlin), 'utf8');
const migrations = new Map(
  [...database.matchAll(/val MIGRATION_(\d+)_(\d+) = object[\s\S]*?(?=        val MIGRATION_|^    }$)/gm)].map(([source, from, to]) => [
    Number(from),
    {
      to: Number(to),
      sql: [...source.matchAll(/db\.execSQL\(\s*(?:"""([\s\S]*?)"""|"([^"\r\n]+)")/g)].map((match) => match[1] ?? match[2])
    }
  ])
);
const query = dao.match(/@Query\("""([\s\S]*?)"""\)\s*fun observarConsulta/)[1];

function fixture() {
  const db = new DatabaseSync(':memory:');
  db.exec(`
    PRAGMA foreign_keys = ON;
    CREATE TABLE muestras (
      id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, uuid TEXT NOT NULL, fechaHora INTEGER NOT NULL,
      centro TEXT NOT NULL, tren TEXT NOT NULL, linea TEXT NOT NULL, tramoCm INTEGER NOT NULL,
      operador TEXT NOT NULL, conteo INTEGER NOT NULL, conteoManual INTEGER NOT NULL,
      conteoAsistido INTEGER NOT NULL, calibreMm REAL, fotoPath TEXT, observaciones TEXT NOT NULL,
      estado TEXT NOT NULL, comentarioSupervisor TEXT NOT NULL, sincronizada INTEGER NOT NULL,
      estadoSincronizacion TEXT NOT NULL, propietarioInsforgeId TEXT
    );
    CREATE UNIQUE INDEX index_muestras_uuid ON muestras(uuid);
    CREATE TABLE marcas_conteo (
      id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, muestraUuid TEXT NOT NULL,
      xNorm REAL NOT NULL, yNorm REAL NOT NULL, orden INTEGER NOT NULL,
      FOREIGN KEY (muestraUuid) REFERENCES muestras(uuid) ON DELETE CASCADE
    );
    CREATE INDEX index_marcas_conteo_muestraUuid ON marcas_conteo(muestraUuid);
    INSERT INTO muestras VALUES
      (1, 'manual', 1, 'Sur', '1', '1', 20, 'IF-a', 28, 18, 10, NULL, '/qa/foto.jpg', '', 'OBSERVADO', 'Revisar', 0, 'ERROR', 'a'),
      (2, 'remota', 2, 'Norte', '1', '1', 20, 'IF-b', 8, 8, 0, NULL, 'https://example.test/qa.jpg', '', 'VALIDADO', '', 1, 'SINCRONIZADA', 'b');
    INSERT INTO marcas_conteo VALUES(1, 'manual', 0.2, 0.7, 1);
  `);
  return db;
}

function migrate(db, base, target) {
  for (let version = base; version < target;) {
    const migration = migrations.get(version);
    assert.ok(migration?.sql.length, `Falta SQL desde la versión ${version}`);
    db.exec('BEGIN');
    for (const sql of migration.sql) db.exec(sql);
    db.exec(`PRAGMA user_version = ${migration.to}; COMMIT;`);
    version = migration.to;
  }
}

for (const base of [7, 8, 9]) {
  const db = fixture();
  migrate(db, 5, base);
  if (base >= 8) db.exec("UPDATE muestras SET revisionVersion=7 WHERE id=1");
  if (base >= 9) db.exec("UPDATE muestras SET numeroMuestra='M-01' WHERE id=1");
  migrate(db, base, 10);
  assert.equal(db.prepare('PRAGMA user_version').get().user_version, 10);
  const row = db.prepare('SELECT * FROM muestras WHERE id=1').get();
  assert.equal(row.revisionVersion, base >= 8 ? 7 : 0);
  assert.equal(row.numeroMuestra, base >= 9 ? 'M-01' : null);
  assert.equal(row.conteoManual + row.conteoAsistido, row.conteo);
  assert.equal(row.propietarioSupabaseId, 'a');
  assert.equal(row.fotoLocalPath, '/qa/foto.jpg');
  assert.equal(row.estadoSincronizacion, 'ERROR');
  assert.equal(db.prepare('SELECT COUNT(*) AS n FROM marcas_conteo').get().n, 1);
  assert.equal(db.prepare('SELECT fotoUrlRemota FROM muestras WHERE id=2').get().fotoUrlRemota, 'https://example.test/qa.jpg');
  assert.deepEqual(db.prepare('PRAGMA foreign_key_check').all(), []);

  const leer = (propietario, soloOperador, incluir = null, muestraId = null) =>
    db.prepare(query).all({
      codigo: 'IF-' + propietario, propietario, soloOperador, incluir, excluir: null, muestraId
    }).map((muestra) => muestra.uuid);

  assert.deepEqual(leer('admin', 0), []);
  db.exec("INSERT INTO accesos_muestras (cuenta, muestraUuid) VALUES ('admin', 'remota'), ('admin', 'manual')");
  assert.deepEqual(leer('admin', 0), ['remota']);
  assert.deepEqual(leer('admin', 1), []);
  assert.deepEqual(leer('a', 0, null, 2), []);
  assert.deepEqual(leer('a', 0), ['manual']);
  db.exec("DELETE FROM accesos_muestras WHERE cuenta='admin'");
  assert.deepEqual(leer('admin', 0), []);
  db.close();
  console.log(`SQLite ${base} -> 10: identidad, revisión, número, conteo, archivos, marcas y permisos preservados`);
}
