# Informe técnico de integración de AquaTraz

10 de diciembre de 2026 · Proyecto_AquaTraz_Integrado

## Resultado

La carpeta integrada combina el avance de Supabase y el diseño marino de la rama del compañero con el menú lateral, las herramientas fotográficas y los componentes de análisis de la rama actualizada. Conserva el código y el historial de los proyectos originales. La validación en un dispositivo Android y en Supabase queda pendiente por los bloqueos detallados abajo.

**Origen de los cambios.** Se combinó la copia descargada de `feature/migracionInsForge-Supabase` en `03bfb27` con los cambios locales de `Proyecto`, cuya rama Git `feature/migracionInsForge-Supabase-actualizacion` sigue en `b39e408`. La comprobación posterior mostró los mismos 13 archivos modificados y 6 sin seguimiento en `Proyecto`. Se trabajó sobre una tercera carpeta. No se hicieron commits, pushes, cambios en Supabase ni borrados de datos de las aplicaciones originales.

## 1. Comprobación previa

Las dos copias de diagnóstico compilaron y generaron sus APK con identificadores distintos (`com.duoc.proyectoaldemar.auditactual` y `com.duoc.proyectoaldemar.auditanterior`). La separación de paquetes permite instalar las versiones con bases locales y sesiones independientes. Se preparó un AVD nuevo con Android 37 x86_64, sin reutilizar el almacenamiento del emulador habitual. Android Emulator 37.3.10.0 no inició ese dispositivo porque exigió aceleración de hardware y la comprobación de Hyper-V/WHP no quedó operativa. El modo software normal también se detuvo. La alternativa TCG indicada por el ejecutable llegó a inicializar el emulador, pero no confirmó el arranque de Android en los tres minutos de observación. El transporte ADB alternativo devolvió 10060 al consultar el puerto local; nunca hubo un dispositivo utilizable. Tampoco había credenciales autorizadas disponibles para reproducir el acceso de las capturas.

| Comprobación | Evidencia y alcance |
|---|---|
| Inicio vacío en `Proyecto` | La captura actualizada muestra «0 en la lista». El código consultaba Room con el propietario actual incluso para el administrador, y la versión omitía la descarga. Ambos factores pueden producir la lista vacía. El conteo real de esa cuenta queda pendiente. |
| Supabase en `Proyecto_penultima_rama` | Una captura muestra «7 descargadas» y 10 resultados. El código de esa versión descarga al abrir Historial y permite actualizar con cola vacía. La sesión y el servidor de la captura quedan sin reproducir. |
| Alcance de Inicio e Historial | En la rama actualizada, Inicio filtraba por cuenta y el Historial anterior aplicaba el rol sobre otra consulta. En la versión integrada, ambas pantallas leen el mismo ámbito. Inicio muestra la actividad pertinente al rol e Historial expone el conjunto filtrable. |
| Cierre de Historial | El emulador no inició ningún proceso de la app, por lo que no se obtuvo una excepción de Logcat. Los dos proyectos comparten `applicationId` y usan Room 7 y 9. Sobre el mismo almacenamiento, una instalación en el orden 9→7 requeriría una migración de descenso inexistente. Esta es una hipótesis para la incidencia reportada. |
| Aspecto visual | Las capturas 1–4 documentan el icono y la interfaz de la rama del compañero. Las capturas 5–6 muestran el cajón de navegación y la marca repetida en Inicio. La comparación final se hizo sobre recursos y código de pantalla. |

**Defectos preexistentes en la rama actualizada.** Cabecera repetida, descarga ausente, botón de sincronización condicionado a la cola, consultas distintas y gráficos interactivos definidos fuera del flujo normal de Historial.

**Defectos preexistentes en la rama descargada.** El reenvío de una corrección omitía la versión de revisión en la conversión a DTO. Su formulario guardaba solo el campo manual y el asistente podía reemplazar ese valor. Su fixture instrumentado de Room 5 usaba un nombre de columna incompatible con la migración de propietario.

## 2. Integración

| Área | Implementación |
|---|---|
| Navegación y aspecto | Menú lateral como entrada a perfil, apariencia, sincronización, información y gestión de usuarios según el rol. Una cabecera en Inicio, Historial y Marino. Se conservaron los 19 recursos del icono del compañero, con SHA-256 idéntico, y su diseño de clima marino. El nombre del launcher quedó como AquaTraz. |
| Historial | Pestañas Dashboard y Registros. Filtros por período, rango personalizado, ubicación, estado y búsqueda. Los gráficos enlazan a registros filtrados. Se paginaron las series largas para acotar la medición de Compose. El PDF empresarial conserva el acceso del rol analista y exporta la consulta activa. |
| Consulta y sincronización | Inicio, Historial y Detalle usan la consulta de Room por sesión y rol. Las muestras de terceros deben provenir de una descarga autorizada para esa cuenta. La descarga automática parte al entrar a la sesión y la actualización manual funciona con la cola vacía. Los registros antiguos sin propietario siguen disponibles para su operador autenticado por código y permanecen en el dispositivo. |
| Revisiones | La versión local viaja como versión esperada en las operaciones remotas. Un conflicto conserva la corrección pendiente en el dispositivo. La revisión del supervisor muestra el resultado y bloquea pulsaciones repetidas durante la solicitud. |
| Conteo y fotografía | El total oficial vuelve a ser manual + asistido, con máximo de 5000. Supabase recibe ese total en el campo existente `conteo`. Al abrir datos antiguos se conserva el total guardado y el desglose se ajusta a ese total. Se conservan captura, galería, visor y edición de marcas. |
| Base de datos | Room 10 añade permisos de lectura remota por cuenta. Las migraciones preservan muestras, fotos, marcas, números y revisiones. Los SQL del compañero se conservaron como archivos del proyecto. |

La actualización de permisos se guarda localmente después de una descarga completa. Una falla de red conserva la consulta local disponible. La aplicación integrada sigue usando la configuración de Supabase del proyecto.

## 3. Validación final

**Compilación correcta.** Gradle completó `:app:testDebugUnitTest`, `:app:assembleDebug` y `:app:assembleDebugAndroidTest`. Las **49 pruebas unitarias** pasaron sin fallos. La suite incluye conteo combinado, compatibilidad con registros antiguos, revisión esperada al reenviar, propiedad de muestras y análisis de grandes listas. Los APK de aplicación e instrumentación se generaron a partir de la misma compilación.

- SQLite del host ejecutó el SQL extraído de las migraciones reales de Room en bases sintéticas de versiones 7, 8 y 9. Verificó los tres recorridos hasta la versión 10, el conteo, las referencias a imágenes, las marcas, el número de muestra, la revisión y el aislamiento de lecturas.
- Se comprobaron los 19 recursos del launcher contra la copia descargada mediante SHA-256. En `MarineScreen.kt` se cambió la presentación de la cabecera para utilizar la barra compartida. Los datos, tarjetas y diseño del módulo se conservaron.
- Quedan pendientes la prueba instrumentada en un dispositivo, la captura visual propia, Logcat del cierre y la comparación de registros con la misma cuenta de Supabase. La robustez de Historial quedó reforzada en el código. La incidencia reportada requiere reproducirse antes de darla por cerrada.

## Evidencias reproducibles

| Archivo | Contenido |
|---|---|
| `docs/evidencias/emulador.log` | Error de arranque del AVD y resultado de ADB. |
| `docs/evidencias/baseline-actual.apk` y `baseline-anterior.apk` | APK de diagnóstico con identificadores separados. Sus compilaciones están en `gradle-baseline-actual.log` y `gradle-baseline-anterior.log`. |
| `docs/evidencias/sqlite-migraciones.log` | Resultados de las tres migraciones y consultas verificadas. |
| `docs/evidencias/verificar-room.mjs` | Reproducción de las verificaciones SQLite con Node 24 y datos sintéticos. |
| `docs/evidencias/procedencia-y-recursos.log` | Líneas base de Git y hashes del icono. |
| `docs/evidencias/gradle-integrado.log` y `pruebas-unitarias.log` | Compilación y recuento por suite. |
| `docs/evidencias/app-debug.apk` y `app-debug-androidTest.apk` | APK de la app y APK instrumentado. |
| `docs/evidencias/apk-integrado.log` | Identificador, actividad de inicio y SHA-256 de los APK. |

Para continuar la prueba en Android Studio, abre la carpeta `Proyecto_AquaTraz_Integrado` y usa un AVD nuevo o un dispositivo de prueba. El paquete de la aplicación conserva su identificador histórico y la base instalada migra a Room 10. La verificación sobre una instalación aislada conserva el almacenamiento de las versiones originales.
