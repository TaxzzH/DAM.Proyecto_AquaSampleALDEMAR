package com.duoc.proyectoaldemar.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.duoc.proyectoaldemar.AquaSampleApp
import com.duoc.proyectoaldemar.ui.componentes.AvisosConexion
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.duoc.proyectoaldemar.model.Rol
import com.duoc.proyectoaldemar.model.Sesion
import com.duoc.proyectoaldemar.ui.admin.AdminUsersScreen
import com.duoc.proyectoaldemar.ui.detalle.DetalleScreen
import com.duoc.proyectoaldemar.ui.inicio.HomeScreen
import com.duoc.proyectoaldemar.ui.login.LoginScreen
import com.duoc.proyectoaldemar.ui.marino.MarineScreen
import com.duoc.proyectoaldemar.ui.navigation.BottomNavItem
import com.duoc.proyectoaldemar.ui.navigation.Screen
import com.duoc.proyectoaldemar.ui.nuevamuestra.AddSampleScreen
import com.duoc.proyectoaldemar.ui.resumen.HistoryScreen
import com.duoc.proyectoaldemar.ui.theme.ModoTema
import com.duoc.proyectoaldemar.ui.theme.ThemePreferences
import com.duoc.proyectoaldemar.viewmodel.AuthViewModel
import com.duoc.proyectoaldemar.viewmodel.esCuentaDemo
import com.duoc.proyectoaldemar.data.PerfilesOffline
import com.duoc.proyectoaldemar.data.EstadoInternet
import com.duoc.proyectoaldemar.data.worker.SyncWorker
import com.duoc.proyectoaldemar.R
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import java.text.DateFormat
import java.util.Date
import com.duoc.proyectoaldemar.viewmodel.ResumenViewModel
import kotlinx.coroutines.launch

private enum class Panel(val titulo: String) {
    PERFIL("Mi perfil"), TEMA("Apariencia"), SYNC("Estado de sincronización"), ACERCA("Acerca de AquaTraz"), SALIR("Cerrar sesión")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation() {
    val nav = rememberNavController()
    val auth: AuthViewModel = viewModel()
    val entrada by nav.currentBackStackEntryAsState()
    val ruta = entrada?.destination?.route
    val usuario = Sesion.usuario
    val rol = usuario?.rol
    val inicio = remember(entrada) { runCatching { nav.getBackStackEntry(Screen.Home.route) }.getOrNull() }
    val resumen = if (usuario != null && rol != Rol.EN_ESPERA && inicio != null) {
        viewModel<ResumenViewModel>(viewModelStoreOwner = inicio, key = "historial-${usuario.codigo}-$rol")
    } else null
    val demo = esCuentaDemo(usuario)
    val inicioSesion = remember { if (usuario == null) Screen.Login.route else Screen.Home.route }
    val principales = listOf(BottomNavItem.Home, BottomNavItem.History, BottomNavItem.Marine)
    val destinos = principales.filter { it != BottomNavItem.History || rol != Rol.EN_ESPERA }
    val principal = usuario != null && destinos.any { it.route == ruta }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val app = context.applicationContext as AquaSampleApp
    val conexion by app.red.conexion.collectAsStateWithLifecycle()
    var panel by remember(usuario?.codigo) { mutableStateOf<Panel?>(null) }

    fun irA(destino: String) {
        if (nav.currentDestination?.route == destino) return
        nav.navigate(destino) {
            popUpTo(Screen.Home.route)
            launchSingleTop = true
        }
    }

    fun mostrar(opcion: Panel) {
        scope.launch {
            drawer.close()
            panel = opcion
        }
    }

    fun volverAlLogin() {
        panel = null
        nav.navigate(Screen.Login.route) {
            popUpTo(nav.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    LaunchedEffect(auth.cerrandoSesion, ruta, usuario) {
        if (!auth.cerrandoSesion && Sesion.usuario == null && ruta != null && ruta != Screen.Login.route) {
            volverAlLogin()
        }
    }

    BackHandler(principal && drawer.isOpen) { scope.launch { drawer.close() } }

    panel?.let { actual ->
        AlertDialog(
            onDismissRequest = { if (!auth.cerrandoSesion) panel = null },
            title = { Text(actual.titulo) },
            text = {
                when (actual) {
                    Panel.PERFIL -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(usuario?.nombre.orEmpty(), style = MaterialTheme.typography.titleMedium)
                        Text(rol?.etiqueta.orEmpty())
                        Text(if (demo) "Sesión local · almacenamiento en este dispositivo" else "Cuenta de empresa")
                    }
                    Panel.TEMA -> Column {
                        ModoTema.entries.forEach { modo ->
                            val activo = ThemePreferences.modoTemaActual == modo
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(activo, { ThemePreferences.guardarModoTema(context, modo) })
                                TextButton({ ThemePreferences.guardarModoTema(context, modo) }) { Text(modo.etiqueta) }
                            }
                        }
                    }
                    Panel.SYNC -> Column(Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(when (conexion.estado) {
                            EstadoInternet.SIN_RED -> "Sin conexión a internet"
                            EstadoInternet.SIN_VALIDAR -> "Red sin internet validado"
                            EstadoInternet.VALIDADO -> "Internet disponible · ${conexion.tipo?.etiqueta.orEmpty()}"
                        }, style = MaterialTheme.typography.titleSmall)
                        Text(if (demo) "Sesión local" else "Cuenta de empresa · ${usuario?.nombre.orEmpty()}")
                        if (demo) {
                            Text(if (PerfilesOffline.esOperativo(usuario?.codigo))
                                "Estos registros se guardan en este dispositivo. Su envío requiere una vinculación autorizada."
                            else "El archivo histórico permanece en este dispositivo.")
                        }
                        resumen?.let { vm ->
                            Text("Muestras disponibles: ${vm.total}")
                            if (demo && vm.sinVincular > 0) Text("Pendientes de vinculación: ${vm.sinVincular}")
                            if (!demo) {
                                Text("Pendientes de envío: ${vm.pendientes} · Sincronizadas: ${vm.sincronizadas}")
                                if (vm.errores > 0) Text("Muestras con error: ${vm.errores}")
                                Text(vm.mensaje.ifBlank { "Servicio remoto sin confirmación reciente." })
                                val ultima = vm.cuentaRemota?.let { SyncWorker.ultimaExitosa(context, it) }
                                if (ultima != null) Text("Última confirmación: ${DateFormat.getDateTimeInstance().format(Date(ultima))}")
                            }
                        }
                    }
                    Panel.ACERCA -> Text("AquaTraz · ALDEMAR SpA\nTrazabilidad de muestras acuícolas.\nVersión " +
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty())
                    Panel.SALIR -> Text(if (auth.cerrandoSesion) "Cerrando sesión…" else auth.error ?: if ((resumen?.pendientes ?: 0) > 0)
                        "Hay ${resumen?.pendientes} muestras pendientes de envío. Se conservan en este dispositivo y podrás retomarlas con esta cuenta."
                    else "Las muestras y fotografías guardadas se conservan en este dispositivo.")
                }
            },
            confirmButton = {
                when {
                    actual == Panel.SALIR -> TextButton(
                        onClick = { auth.cerrarSesion { volverAlLogin() } },
                        modifier = Modifier.testTag("confirmar-cierre-sesion"),
                        enabled = !auth.cerrandoSesion
                    ) { Text("Cerrar sesión") }
                    actual == Panel.SYNC && resumen?.puedeSincronizar == true -> TextButton(
                        onClick = resumen::sincronizar,
                        enabled = conexion.validada && !resumen.sincronizando
                    ) { Text("Sincronizar ahora") }
                    else -> TextButton({ panel = null }) { Text("Listo") }
                }
            },
            dismissButton = {
                if (actual == Panel.SALIR || (actual == Panel.SYNC && !demo && rol != Rol.EN_ESPERA)) {
                    TextButton({ panel = null }, enabled = !auth.cerrandoSesion) { Text("Cancelar") }
                }
            }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = principal && drawer.isOpen,
        drawerContent = {
            ModalDrawerSheet(drawerState = drawer, modifier = Modifier.width(328.dp)) {
                if (principal) {
                    Column(
                        Modifier.fillMaxHeight().padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Column(
                            Modifier.weight(1f).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(36.dp))
                                    Text("AquaTraz", style = MaterialTheme.typography.headlineSmall)
                                }
                                Text("ALDEMAR SpA", style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.height(6.dp))
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium) {
                                    Text(usuario.nombre.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull() }.joinToString("").uppercase(),
                                        Modifier.padding(horizontal = 13.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium)
                                }
                                Text(usuario.nombre, style = MaterialTheme.typography.titleMedium)
                                Text(rol?.etiqueta.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(if (demo) "Modo Offline" else "Cuenta de empresa", style = MaterialTheme.typography.labelMedium)
                            }
                            HorizontalDivider()
                            DrawerAction("Mi perfil", Icons.Default.Person) { mostrar(Panel.PERFIL) }
                            DrawerAction("Apariencia", Icons.Default.Palette) { mostrar(Panel.TEMA) }
                            DrawerAction("Estado de sincronización", Icons.Default.Sync) { mostrar(Panel.SYNC) }
                            if (rol == Rol.ADMINISTRADOR_ACADEMICO && (demo || conexion.validada)) {
                                DrawerAction("Gestión de usuarios", Icons.Default.People) {
                                    scope.launch { drawer.close(); nav.navigate(Screen.AdminUsers.route) { launchSingleTop = true } }
                                }
                            }
                            DrawerAction("Acerca de AquaTraz", Icons.Default.Info) { mostrar(Panel.ACERCA) }
                        }
                        HorizontalDivider()
                        DrawerAction("Cerrar sesión", Icons.AutoMirrored.Filled.ExitToApp, critica = true) { mostrar(Panel.SALIR) }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Column {
                    if (principal) {
                        Surface(color = MaterialTheme.colorScheme.surface) {
                            Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconButton({ scope.launch { drawer.open() } }) { Icon(Icons.Default.Menu, "Abrir menú") }
                                    Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                                        Text("AquaTraz", style = MaterialTheme.typography.titleLarge)
                                        Text("ALDEMAR SpA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    val estado = when {
                                        demo -> "Modo Offline"
                                        !conexion.validada -> "Sin conexión"
                                        resumen?.sincronizando == true -> "Sincronizando"
                                        (resumen?.pendientes ?: 0) > 0 -> "Pendientes: ${resumen?.pendientes}"
                                        else -> null
                                    }
                                    if (estado != null) Row(verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Icon(if (demo || !conexion.validada) Icons.Default.WifiOff else Icons.Default.Sync,
                                            null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Text(estado, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                    if (!principal) Spacer(Modifier.windowInsetsTopHeight(WindowInsets.safeDrawing))
                    AvisosConexion(
                        conexion.validada, sesionLocal = demo, cuentaEmpresa = usuario != null && !demo,
                        sync = resumen?.estadoSync, pendientes = resumen?.pendientes ?: 0
                    ) { resumen?.sincronizar() }
                }
            },
            bottomBar = {
                if (principal) NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                    destinos.forEach { item ->
                        NavigationBarItem(
                            selected = ruta == item.route,
                            onClick = { irA(item.route) },
                            icon = { Icon(item.icon, null) },
                            label = { Text(item.title) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }
        ) { insets ->
            NavHost(nav, inicioSesion, Modifier.padding(insets).consumeWindowInsets(insets)) {
                composable(Screen.Login.route) {
                    LoginScreen(vm = auth, onIngreso = {
                        nav.navigate(Screen.Home.route) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    })
                }
                composable(Screen.Home.route) {
                    HomeScreen(
                        onNueva = { nav.navigate("form/0") },
                        onDetalle = { nav.navigate("detalle/$it") },
                        onResumen = { irA(Screen.History.route) },
                        onGestionUsuarios = { nav.navigate(Screen.AdminUsers.route) { launchSingleTop = true } },
                        vm = viewModel(key = "inicio-${usuario?.codigo}-$rol"),
                        usarCabeceraGeneral = true, actualizando = resumen?.sincronizando == true,
                        gestionDisponible = demo || conexion.validada
                    )
                }
                composable(Screen.AdminUsers.route) {
                    if (Sesion.usuario?.rol == Rol.ADMINISTRADOR_ACADEMICO) AdminUsersScreen(onVolver = { nav.popBackStack() })
                }
                composable("form/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                    AddSampleScreen(onVolver = { nav.popBackStack() })
                }
                composable("detalle/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                    DetalleScreen(onVolver = { nav.popBackStack() }, onEditar = { nav.navigate("form/$it") })
                }
                composable(Screen.History.route) {
                    if (resumen != null) {
                        HistoryScreen(onDetalle = { nav.navigate("detalle/$it") }, vm = resumen)
                    }
                }
                composable(Screen.Marine.route) { MarineScreen(mostrarCabecera = false) }
            }
        }
    }
}

@Composable
private fun DrawerAction(
    label: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    critica: Boolean = false, onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = { Text(label, color = if (critica) MaterialTheme.colorScheme.error else LocalContentColor.current) },
        selected = false,
        icon = { Icon(icon, null, tint = if (critica) MaterialTheme.colorScheme.error else LocalContentColor.current) },
        onClick = onClick
    )
}
