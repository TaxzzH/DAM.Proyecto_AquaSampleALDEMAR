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
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.duoc.proyectoaldemar.demo.DemoUsuarios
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
    LaunchedEffect(resumen) { resumen?.actualizarDesdeServidor() }
    val demo = DemoUsuarios.usuarios.any { it.codigo == usuario?.codigo }
    val principales = listOf(BottomNavItem.Home, BottomNavItem.History, BottomNavItem.Marine)
    val destinos = principales.filter { it != BottomNavItem.History || rol != Rol.EN_ESPERA }
    val principal = usuario != null && destinos.any { it.route == ruta }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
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
                        Text(if (demo) "Sesión Demo · almacenamiento local" else "Sesión de empresa")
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
                    Panel.SYNC -> Text(
                        if (demo) "Las muestras Demo permanecen en este dispositivo."
                        else "Consulta los envíos de esta cuenta en Historial. El estado de una muestra solo cambia cuando se confirma su envío."
                    )
                    Panel.ACERCA -> Text("AquaTraz · ALDEMAR SpA\nTrazabilidad de muestras acuícolas.")
                    Panel.SALIR -> Text(if (auth.cerrandoSesion) "Cerrando sesión…" else "Las muestras y fotografías guardadas se conservan en este dispositivo.")
                }
            },
            confirmButton = {
                when {
                    actual == Panel.SALIR -> TextButton(
                        onClick = { auth.cerrarSesion { volverAlLogin() } },
                        modifier = Modifier.testTag("confirmar-cierre-sesion"),
                        enabled = !auth.cerrandoSesion
                    ) { Text("Cerrar sesión") }
                    actual == Panel.SYNC && !demo && rol != Rol.EN_ESPERA -> TextButton({
                        panel = null
                        irA(Screen.History.route)
                    }) { Text("Abrir historial") }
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
                                Text("AquaTraz", style = MaterialTheme.typography.headlineSmall)
                                Text("ALDEMAR SpA", style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.height(6.dp))
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium) {
                                    Text(usuario.nombre.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull() }.joinToString("").uppercase(),
                                        Modifier.padding(horizontal = 13.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium)
                                }
                                Text(usuario.nombre, style = MaterialTheme.typography.titleMedium)
                                Text(rol?.etiqueta.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (demo) Text("Modo Demo", style = MaterialTheme.typography.labelMedium)
                            }
                            HorizontalDivider()
                            DrawerAction("Mi perfil", Icons.Default.Person) { mostrar(Panel.PERFIL) }
                            DrawerAction("Apariencia", Icons.Default.Palette) { mostrar(Panel.TEMA) }
                            DrawerAction("Estado de sincronización", Icons.Default.Sync) { mostrar(Panel.SYNC) }
                            if (rol == Rol.ADMINISTRADOR_ACADEMICO) {
                                DrawerAction("Gestión de usuarios", Icons.Default.People) {
                                    scope.launch { drawer.close(); nav.navigate(Screen.AdminUsers.route) { launchSingleTop = true } }
                                }
                            }
                            DrawerAction("Acerca de AquaTraz", Icons.Default.Info) { mostrar(Panel.ACERCA) }
                        }
                        HorizontalDivider()
                        DrawerAction("Cerrar sesión", Icons.AutoMirrored.Filled.ExitToApp) { mostrar(Panel.SALIR) }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                if (principal) {
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton({ scope.launch { drawer.open() } }) { Icon(Icons.Default.Menu, "Abrir menú") }
                                Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                                    Text("AquaTraz", style = MaterialTheme.typography.titleLarge)
                                    Text("ALDEMAR SpA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (demo) Text("DEMO", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider()
                        }
                    }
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
            NavHost(nav, Screen.Login.route, Modifier.padding(insets).consumeWindowInsets(insets)) {
                composable(Screen.Login.route) {
                    LoginScreen(onIngreso = {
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
                        usarCabeceraGeneral = true, actualizando = resumen?.sincronizando == true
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
                        HistoryScreen(onVolver = { irA(Screen.Home.route) }, onDetalle = { nav.navigate("detalle/$it") }, vm = resumen)
                    }
                }
                composable(Screen.Marine.route) { MarineScreen(mostrarCabecera = false) }
            }
        }
    }
}

@Composable
private fun DrawerAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    NavigationDrawerItem(label = { Text(label) }, selected = false, icon = { Icon(icon, null) }, onClick = onClick)
}
