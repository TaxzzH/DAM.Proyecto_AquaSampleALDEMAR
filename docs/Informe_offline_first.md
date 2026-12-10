# AquaTraz offline-first

## Resumen ejecutivo

La aplicación integrada separa el Modo Offline de una cuenta Supabase temporalmente desconectada. Room 10 conserva las muestras, las fotografías propias y las marcas. La interfaz informa sobre la conexión, la sesión y el resultado de la sincronización de forma independiente. La cadena de WorkManager procesa las muestras enviadas a revisión de la cuenta correspondiente y permite descargar con la cola vacía.

La validación incluye compilación, pruebas unitarias, pruebas en el emulador de trabajo con una instalación aislada y comprobaciones de UI con ADB. El flujo autenticado entre varios dispositivos requiere un Supabase de pruebas autorizado.

## Identidad, datos y sincronización

| Situación | Comportamiento |
| --- | --- |
| Internet regresa sin una cuenta de empresa activa | El acceso remoto se habilita en Login. Si hay un perfil local activo, la sesión permanece abierta en Modo Offline y las muestras siguen en Room. |
| Internet regresa con una cuenta de empresa activa | WorkManager comprueba internet validado, la identidad del SDK y el rol actual de la tabla de usuarios. Renueva la sesión si el token está próximo a vencer y usa la revisión esperada en el envío. Una sesión que requiere autenticación se informa en el panel. |
| Entra otra cuenta | La consulta de Room usa su identidad y sus accesos de lectura. El trabajo encolado se compara con la cuenta activa. Los borradores y las muestras pendientes de la primera cuenta se conservan reservados para esa cuenta. |
| Muestra creada en Modo Offline | Conserva su UUID y el código estable del perfil local del dispositivo. Aparece pendiente de vinculación y permanece fuera de la cola remota. |
| Muestra del antiguo Demo | Conserva el código y la procedencia históricos. El archivo se abre mediante la credencial de pantalla de Android. Sus muestras permanecen excluidas de la cola. |
| Borrador o corrección todavía en edición | Permanece en el dispositivo. Una muestra se vuelve elegible al registrar la intención de envío y satisfacer estado, propietario, identidad y autorización. |
| Revisión con un perfil local | Se registra como revisión local con el código del autor. Opera sobre muestras del espacio local autorizado y carece de efecto en Supabase. |

La aplicación registra una muestra de empresa sin internet con el ID Supabase conocido del operador que inició sesión. Una entrada nueva en Modo Offline usa el código de su perfil local y deja el propietario Supabase vacío. La vinculación futura requiere un contrato explícito que autentique la cuenta receptora, verifique la autoridad sobre el perfil y las muestras, conserve el UUID y la procedencia original y deje una auditoría de aceptación. El contrato disponible no ofrece esa operación. Los datos quedan pendientes en Room y un inicio de sesión por sí solo no los reclama.

Supervisores y analistas de empresa leen el caché correspondiente a su cuenta y las descargas autorizadas por el backend. El cliente refresca los accesos al descargar y retira autorizaciones almacenadas al detectar una pérdida de rol o de sesión. La sesión de empresa de una instalación anterior a esta versión requiere iniciar sesión una vez para guardar su perfil de trabajo sin conexión. Las credenciales de Supabase siguen administradas por el SDK. Los perfiles operativos locales son roles del dispositivo y se eligen sin credenciales de empresa.

La cola única serializa peticiones. Los fallos temporales tienen retroceso exponencial y un límite de cinco intentos por solicitud. Las confirmaciones aplican a la versión local que se envió. Las fotografías nuevas se nombran con un identificador determinista por UUID y contenido, para que una corrección en conflicto no reemplace el objeto ya publicado. Las políticas efectivas de Storage, la privacidad de las URL y la aceptación de esos nombres deben comprobarse en el entorno de pruebas. El contrato presente sincroniza fotografía y conteo total. Las coordenadas de las marcas y el desglose manual/asistido permanecen en Room en el dispositivo que los registra.

## Interfaz y conectividad

- Un único `NetworkCallback` de aplicación publica el estado de la red predeterminada. El monitor distingue ausencia, red sin validación e internet validado, además de Wi-Fi, móvil y otras redes. La pérdida se procesa desde el callback y la recuperación se estabiliza durante 650 ms.
- El login conserva los campos al cambiar de red. El botón de acceso remoto depende de internet validado. La interfaz distingue credenciales inválidas, pérdida de red y fallo del servicio. Los avisos aparecen dentro del Scaffold y anuncian pérdida, recuperación y resultados de sincronización con región accesible.
- Inicio tiene un saludo compacto, métricas basadas en Room y acciones por rol. El drawer conserva las secciones y añade el icono real, el estado de sesión y la advertencia de envíos pendientes al salir.
- Historial muestra filtros en una hoja inferior con borrador independiente, chips removibles y conteo real de resultados. El dashboard ofrece dona seleccionable, evolución temporal, barras horizontales, un selector común de métrica y categorías por centro, tren y línea.
- El PDF conserva el formato empresarial, la generación en segundo plano y FileProvider. La acción se encuentra arriba en Historial para el rol autorizado y exporta la consulta filtrada. El reporte identifica los datos sin confirmación y el archivo histórico, si corresponde.
- Detalle y tarjetas distinguen revisión y sincronización. El visor transforma el anclaje de las marcas y dibuja su tamaño en coordenadas de pantalla. El conteo manual y el asistido siguen sumándose de forma independiente.
- Marino conserva el layout y Open-Meteo Marine. Se guarda por ubicación una caché de hasta seis horas, con hora de descarga y aviso de falta de actualización.
- Administración distingue roles, incluye búsqueda, resumen de cuentas y filtros. La gestión de empresa comprueba la autorización actual y exige internet. Los perfiles locales conservan la gestión de roles del dispositivo.

## Archivos intervenidos

| Área | Archivos |
| --- | --- |
| Configuración | `app/build.gradle.kts`, `AndroidManifest.xml`, `offline_strings.xml` |
| Aplicación, identidad y red | `AquaSampleApp.kt`, `IdentidadLocal.kt`, `NetworkMonitor.kt`, `PerfilSupabase.kt`, `SupabaseProvider.kt`, `SyncOwnership.kt`, `DemoUsuarios.kt`, `AuthViewModel.kt`, `AmbitoConsulta.kt` |
| Datos, sincronización y formulario | `MuestraDao.kt`, `MuestraRepository.kt`, `SupabaseMuestraApi.kt`, `SyncWorker.kt`, `Muestra.kt`, `MuestraFormViewModel.kt`, `DetalleViewModel.kt`, `ResumenViewModel.kt`, `MuestrasViewModel.kt`, `AnalisisMuestras.kt` |
| Pantallas | `AppNavigation.kt`, `AvisosConexion.kt`, `LoginScreen.kt`, `HomeScreen.kt`, `HistoryScreen.kt`, `HistoriaGraficos.kt`, `Componentes.kt`, `DetalleScreen.kt`, `AddSampleScreen.kt`, `Theme.kt` |
| Evidencia y utilidades | `VisorFotoConteo.kt`, `TransformacionVisorFoto.kt`, `ConteoAsistidoScreen.kt`, `PdfReportGenerator.kt`, `MarineScreen.kt`, `MarineViewModel.kt`, `AdminUsersScreen.kt`, `AdminUsersViewModel.kt` |
| Pruebas | `ConectividadOfflineTest.kt`, `ExampleInstrumentedTest.kt`, `FotoOfflineRepositoryTest.kt`, `PropiedadSyncRoomTest.kt`, `AquaTrazNavegacionTest.kt`, `FormularioComposeUiTest.kt`, `VisorFotoConteoTest.kt` |

## Validación

El respaldo de referencia se guardó en `.offline-backup-20261210-181152`. Incluye 107 archivos de `app/src` además de configuraciones y contratos locales. Las tres tareas Gradle de referencia terminaron correctamente y se ejecutaron 49 pruebas unitarias.

La ejecución final de `:app:assembleDebug`, `:app:testDebugUnitTest` y `:app:assembleDebugAndroidTest` terminó correctamente. Pasaron **53 pruebas unitarias**. La suite instrumentada se ejecutó en `de_prueba` (API 37) con el identificador `com.duoc.proyectoaldemar.isolated`. Pasaron **34 pruebas instrumentadas**. La repetición final con la APK actual obtuvo `OK (34 tests)` mediante ADB, conservando las muestras de la instalación aislada. La ejecución anterior detectó dos fallos. El caso de reutilización de evidencia se ajustó para usar una corrección elegible, y el PDF recuperó el número local en cabeceras de continuación.

En el emulador, ADB confirmó la deshabilitación del login durante un corte real de Wi-Fi y datos, los avisos de pérdida y recuperación, y la continuidad de la sesión local al volver internet. Se abrió CameraX sin internet y se guardó una muestra sintética con fotografía, 20 individuos manuales y 7 asistidos. Tras cerrar el proceso y abrirlo de nuevo, se recuperaron el perfil y la muestra. El detalle conservó las marcas y el total de 27. Las pruebas instrumentadas verificaron zoom y tamaño de marca, cancelación de importación de galería, migración hacia Room 10, exclusión de borradores y datos sin propietario de la cola, confirmación concurrente y exportación PDF.

[Captura anterior del login](evidencia-offline/antes-login.png) · [Login nuevo](evidencia-offline/despues-login-conectado.png) · [Sin internet](evidencia-offline/despues-aviso-sin-conexion.png) · [Internet restablecido](evidencia-offline/despues-conexion-restablecida.png) · [Conteo asistido](evidencia-offline/despues-conteo-asistido.png)

Se verificó el aislamiento entre los dos operadores locales. El supervisor local validó la muestra y el analista local generó el PDF correspondiente, siempre en el dispositivo. También se inspeccionaron Administración, filtros, dashboard, estados de sincronización y los temas claro y oscuro. Al deshabilitar Wi-Fi y conservar datos móviles, el panel identificó internet validado por datos móviles. Las radios del emulador se devolvieron a su estado inicial.

[Dashboard con muestra](evidencia-offline/despues-dashboard-muestras.png) · [Filtros](evidencia-offline/despues-filtros.png) · [Detalle](evidencia-offline/despues-detalle.png) · [Estado de sincronización](evidencia-offline/despues-estado-sync.png) · [PDF local](evidencia-offline/despues-pdf-local.png) · [Administración local](evidencia-offline/despues-administracion-local.png) · [Tema oscuro](evidencia-offline/despues-login-oscuro.png) · [Datos móviles](evidencia-offline/despues-datos-moviles.png)

Se guardaron 22 capturas reales. Las dos capturas de referencia muestran el acceso remoto y el acceso local de la versión anterior. El directorio de evidencias también contiene registros, drawer y el estado offline de Marino. No se capturaron avisos de sincronización remota porque no se ejecutó una sincronización contra cuentas de pruebas. El gesto de zoom y el tamaño de marca se comprobaron con Compose UI. La cámara se probó con la escena virtual del emulador. La importación desde una galería real y el uso con fuentes ampliadas quedan pendientes de comprobación manual.


## Pendientes de entorno

- Ejecutar el recorrido de dos muestras con fotografías entre operador, supervisor y analista, utilizando cuentas y un backend de pruebas. La subida y descarga reales, la expiración de sesión, el cambio A/B con Supabase y las políticas RLS y Storage siguen pendientes de verificación remota.
- Autorizar y definir la vinculación de perfiles operativos locales si sus muestras se deben transferir posteriormente. El cliente conserva esos registros hasta contar con el contrato. El esquema instalado sigue en Room 10 y la implementación actual no requiere una migración.
- Completar la matriz de conectividad con una Wi-Fi sin internet, fallos de servidor con red validada y cambios rápidos entre transportes. Los casos de red simulados y los pasos reales de emulador se detallan arriba.

## Estado final del proyecto

La raíz integrada carece de metadatos Git, por lo que la rama, el HEAD y el estado del índice no están disponibles. El listado de archivos se obtuvo comparando con el respaldo inicial. Los proyectos originales, Room 10 y los SQL de Supabase se conservaron. Las instalaciones de prueba usan identificadores separados de la aplicación habitual. El artefacto final está en `app/build/outputs/apk/debug/app-debug.apk`, con el identificador habitual. No se instaló esa APK en el emulador y no se publicaron cambios.
