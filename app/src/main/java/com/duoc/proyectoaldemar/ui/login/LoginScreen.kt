package com.duoc.proyectoaldemar.ui.login

import android.util.Patterns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazButton
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazHeader
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazScreen
import com.duoc.proyectoaldemar.ui.componentes.AquaTrazTextField
import com.duoc.proyectoaldemar.viewmodel.AuthViewModel

@Composable
fun LoginScreen(
    onIngreso: () -> Unit = {},
    onLoginSuccess: (() -> Unit)? = null,
    vm: AuthViewModel = viewModel()
) {
    val focus = LocalFocusManager.current
    val colores = MaterialTheme.colorScheme
    var aviso by rememberSaveable { mutableStateOf<String?>(null) }
    var mostrarAyudaDemo by rememberSaveable { mutableStateOf(false) }
    var intento by rememberSaveable { mutableStateOf(false) }
    val demo = vm.esModoDemo

    fun ingresar() {
        if (vm.cargando) return
        aviso = when {
            vm.correo.isBlank() || vm.clave.isBlank() -> "Completa tus datos para continuar."
            !demo && !Patterns.EMAIL_ADDRESS.matcher(vm.correo.trim()).matches() -> "Revisa el formato del correo electrónico."
            else -> null
        }
        intento = aviso == null
        if (intento) {
            focus.clearFocus()
            vm.ingresar(onLoginSuccess ?: onIngreso)
        }
    }

    AquaTrazScreen {
        Column(
            Modifier.align(Alignment.CenterHorizontally).widthIn(max = 440.dp)
                .fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AquaTrazHeader()
            Surface(color = colores.primaryContainer, shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Trazabilidad acuícola", style = MaterialTheme.typography.labelLarge, color = colores.onPrimaryContainer)
                    Text(if (demo) "Acceso Demo" else "Inicia sesión", style = MaterialTheme.typography.headlineMedium, color = colores.onPrimaryContainer)
                    Text(
                        if (demo) "Sesión local para probar el flujo de trabajo." else "Registra y consulta muestras de cultivo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colores.onPrimaryContainer
                    )
                }
            }
            AquaTrazTextField(
                value = vm.correo,
                onValueChange = { vm.correo = it
                    aviso = null
                    intento = false },
                label = if (demo) "Código de usuario" else "Correo electrónico",
                placeholder = if (demo) "Código Demo" else "nombre@empresa.cl",
                icono = Icons.Default.Person,
                enabled = !vm.cargando,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (demo) KeyboardType.Ascii else KeyboardType.Email,
                    imeAction = ImeAction.Next
                )
            )
            AquaTrazTextField(
                value = vm.clave,
                onValueChange = { vm.clave = it
                    aviso = null
                    intento = false },
                label = "Contraseña",
                placeholder = "Introduce tu contraseña",
                isPassword = true,
                icono = Icons.Default.Lock,
                enabled = !vm.cargando,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { ingresar() })
            )
            val mensaje = aviso ?: vm.error?.takeIf { intento }?.let {
                if (demo) "No se pudo iniciar la sesión Demo. Revisa el código y la contraseña."
                else "No se pudo iniciar sesión. Revisa tus datos o vuelve a intentar cuando el servicio esté disponible."
            }
            if (mensaje != null) {
                Surface(color = colores.errorContainer, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        mensaje,
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.padding(12.dp),
                        color = colores.onErrorContainer
                    )
                }
            }
            AquaTrazButton(
                text = if (vm.cargando) "Iniciando sesión…" else if (demo) "Ingresar en Demo" else "Ingresar",
                onClick = { ingresar() },
                enabled = !vm.cargando
            )
            if (vm.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (demo) {
                TextButton(onClick = { mostrarAyudaDemo = !mostrarAyudaDemo }) {
                    Text(if (mostrarAyudaDemo) "Ocultar cuentas Demo" else "Ver cuentas Demo")
                }
                if (mostrarAyudaDemo) {
                    Text("Operador OP-01 · Supervisor SUP-01 · Analista AN-01\nAdministrador ADM-01 · En espera ESP-01\nContraseña Demo: 1234")
                }
            }
            TextButton(
                onClick = {
                    vm.esModoDemo = !demo
                    vm.correo = ""
                    vm.clave = ""
                    aviso = null
                    intento = false
                    mostrarAyudaDemo = false
                },
                enabled = !vm.cargando,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(if (demo) "Volver al acceso de empresa" else "Usar modo Demo")
            }
        }
    }
}
