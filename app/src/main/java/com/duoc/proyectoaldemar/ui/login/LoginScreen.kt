package com.duoc.proyectoaldemar.ui.login

import android.util.Patterns
import android.app.Activity
import android.app.KeyguardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.duoc.proyectoaldemar.R
import com.duoc.proyectoaldemar.data.EstadoInternet
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazButton
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazScreen
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazTextField
import com.duoc.proyectoaldemar.viewmodel.AuthViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onIngreso: () -> Unit = {},
    onLoginSuccess: (() -> Unit)? = null,
    vm: AuthViewModel = viewModel()
) {
    val conexion by vm.conexion.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    val colores = MaterialTheme.colorScheme
    var aviso by rememberSaveable { mutableStateOf<String?>(null) }
    var elegirPerfil by rememberSaveable { mutableStateOf(false) }
    var abrirArchivo by rememberSaveable { mutableStateOf(false) }
    var perfilArchivo by rememberSaveable { mutableStateOf<String?>(null) }
    var avisoArchivo by rememberSaveable { mutableStateOf<String?>(null) }
    val bloqueo = LocalContext.current.getSystemService(KeyguardManager::class.java)
    val confirmarArchivo = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) {
            perfilArchivo?.let { vm.abrirArchivoVerificado(it, onLoginSuccess ?: onIngreso) }
        }
        perfilArchivo = null
    }
    val alIngresar = onLoginSuccess ?: onIngreso

    fun ingresar() {
        if (vm.cargando || !conexion.validada) return
        aviso = when {
            vm.correo.isBlank() || vm.clave.isBlank() -> "Completa tus datos para continuar."
            !Patterns.EMAIL_ADDRESS.matcher(vm.correo.trim()).matches() -> "Revisa el formato del correo electrónico."
            else -> null
        }
        if (aviso == null) {
            focus.clearFocus()
            vm.ingresar(alIngresar)
        }
    }

    if (elegirPerfil) ModalBottomSheet(onDismissRequest = {
        if (!vm.cargando) {
            elegirPerfil = false
            abrirArchivo = false
            perfilArchivo = null
            avisoArchivo = null
            vm.limpiarError()
        }
    }) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(stringResource(R.string.modo_offline), style = MaterialTheme.typography.headlineSmall)
            Text("Elige un perfil de este dispositivo. Cada operador conserva sus propias muestras locales.",
                color = colores.onSurfaceVariant)
            if (!abrirArchivo) {
                vm.perfilesLocales.forEach { perfil ->
                    OutlinedButton(
                        onClick = { vm.entrarOffline(perfil.codigo, alIngresar) },
                        enabled = !vm.cargando,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Person, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${perfil.nombre} · ${perfil.rol.etiqueta}")
                    }
                }
                TextButton({ abrirArchivo = true }) { Text("Abrir archivo histórico") }
            } else {
                Text("Confirma el bloqueo del dispositivo para abrir un perfil histórico.",
                    color = colores.onSurfaceVariant)
                vm.perfilesArchivo.forEach { perfil ->
                    OutlinedButton(onClick = {
                        @Suppress("DEPRECATION")
                        val confirmacion = bloqueo.createConfirmDeviceCredentialIntent("Archivo de AquaTraz", null)
                        if (confirmacion == null) {
                            avisoArchivo = "Configura un bloqueo de pantalla en Android para consultar el archivo histórico."
                        } else {
                            avisoArchivo = null
                            perfilArchivo = perfil.codigo
                            confirmarArchivo.launch(confirmacion)
                        }
                    }, enabled = !vm.cargando, modifier = Modifier.fillMaxWidth()) {
                        Text("${perfil.nombre} · ${perfil.rol.etiqueta}")
                    }
                }
                avisoArchivo?.let { Text(it, color = colores.error) }
                TextButton({
                    abrirArchivo = false
                    avisoArchivo = null
                    vm.limpiarError()
                }) { Text("Volver a perfiles locales") }
            }
            vm.error?.let { Text(it, color = colores.error) }
            Spacer(Modifier.height(12.dp))
        }
    }

    AquaTrazScreen(Modifier.imePadding()) {
        Column(
            Modifier.align(Alignment.CenterHorizontally).widthIn(max = 440.dp)
                .fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = colores.surfaceContainer,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(84.dp))
                    Text("AquaTraz", style = MaterialTheme.typography.headlineLarge)
                    Text("ALDEMAR SpA", style = MaterialTheme.typography.labelLarge, color = colores.primary)
                    Text("Trazabilidad acuícola", style = MaterialTheme.typography.bodyMedium,
                        color = colores.onSurfaceVariant)
                }
            }
            Text("Inicia sesión", style = MaterialTheme.typography.headlineSmall)
            if (!conexion.validada) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WifiOff, null, tint = colores.onSurfaceVariant)
                    Column {
                        Text(stringResource(if (conexion.estado == EstadoInternet.SIN_VALIDAR)
                            R.string.red_sin_validar else R.string.sin_internet))
                        Text("Puedes continuar en modo Offline.", style = MaterialTheme.typography.bodySmall,
                            color = colores.onSurfaceVariant)
                    }
                }
            }
            AquaTrazTextField(
                value = vm.correo,
                onValueChange = { vm.correo = it; aviso = null; vm.limpiarError() },
                label = "Correo electrónico",
                placeholder = "nombre@empresa.cl",
                icono = Icons.Default.Email,
                tipoAutofill = ContentType.EmailAddress,
                enabled = !vm.cargando,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
            )
            AquaTrazTextField(
                value = vm.clave,
                onValueChange = { vm.clave = it; aviso = null; vm.limpiarError() },
                label = "Contraseña",
                placeholder = "Introduce tu contraseña",
                isPassword = true,
                icono = Icons.Default.Lock,
                tipoAutofill = ContentType.Password,
                enabled = !vm.cargando,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { ingresar() })
            )
            val mensaje = aviso ?: vm.error.takeUnless { elegirPerfil }
            if (mensaje != null) {
                Surface(color = colores.errorContainer, shape = MaterialTheme.shapes.medium) {
                    Text(mensaje,
                        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.padding(12.dp),
                        color = colores.onErrorContainer)
                }
            }
            AquaTrazButton(
                text = if (vm.cargando) "Iniciando sesión…" else "Iniciar sesión",
                onClick = { ingresar() },
                enabled = !vm.cargando && conexion.validada
            )
            if (vm.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
            OutlinedButton(
                onClick = { focus.clearFocus(); vm.limpiarError(); elegirPerfil = true },
                enabled = !vm.cargando,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.trabajar_sin_conexion)) }
        }
    }
}
