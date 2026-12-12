package com.example.cappucare.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cappucare.model.Perfil
import com.example.cappucare.model.Usuario
import com.example.cappucare.ui.components.CampoSelector
import com.example.cappucare.ui.components.CampoTexto
import com.example.cappucare.ui.components.CargandoCentrado
import com.example.cappucare.ui.components.ErrorAnimado
import com.example.cappucare.ui.components.ErrorConReintento
import com.example.cappucare.ui.utils.anchoMaximoContenido
import com.example.cappucare.ui.utils.etiqueta
import com.example.cappucare.ui.utils.rememberTamanoVentana
import com.example.cappucare.viewmodel.Sesion
import com.example.cappucare.viewmodel.UsuariosViewModel

// Gestión de usuarios (solo Administrador): listar, crear, cambiar rol y eliminar
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsuariosScreen(
    vm: UsuariosViewModel = viewModel(factory = UsuariosViewModel.Factory)
) {
    val estado by vm.estado.collectAsState()
    val usuarios = estado.usuarios
    val error = estado.error
    val anchoMaximo = rememberTamanoVentana().anchoMaximoContenido
    val idPropio = Sesion.usuario?.id
    var porEliminar by remember { mutableStateOf<Usuario?>(null) }

    // Cada vez que la pantalla aparece se consulta de nuevo
    LaunchedEffect(Unit) { vm.cargar() }

    Scaffold(
        // El menú inferior ya lo maneja AppNavigation: aquí no se repiten los márgenes
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { TopAppBar(title = { Text("Usuarios") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = vm::abrirFormulario) {
                Icon(Icons.Default.PersonAdd, contentDescription = "Agregar usuario")
            }
        }
    ) { padding ->
        val modificador = Modifier.padding(padding)
        when {
            estado.cargando && usuarios.isEmpty() -> CargandoCentrado(modificador)

            error != null && usuarios.isEmpty() -> ErrorConReintento(error, vm::cargar, modificador)

            usuarios.isEmpty() -> Box(modificador.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No hay usuarios registrados")
            }

            else -> Box(modificador.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = anchoMaximo).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 88.dp) // espacio para el botón flotante
                ) {
                    items(usuarios, key = { it.id }) { usuario ->
                        FilaUsuario(
                            usuario = usuario,
                            esPropio = usuario.id == idPropio,
                            habilitado = !estado.procesando,
                            onCambiarRol = { nuevo -> vm.cambiarRol(usuario, nuevo) },
                            onEliminar = { porEliminar = usuario }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    // Diálogo para crear un usuario
    estado.formulario?.let { f ->
        AlertDialog(
            onDismissRequest = { if (!f.guardando) vm.cerrarFormulario() },
            title = { Text("Nuevo usuario") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    CampoTexto(
                        valor = f.nombre,
                        onValorChange = vm::onNombreChange,
                        etiqueta = "Nombre",
                        icono = Icons.Default.Person,
                        error = f.errorNombre,
                        habilitado = !f.guardando
                    )
                    CampoTexto(
                        valor = f.correo,
                        onValorChange = vm::onCorreoChange,
                        etiqueta = "Correo",
                        icono = Icons.Default.Email,
                        error = f.errorCorreo,
                        tipoTeclado = KeyboardType.Email,
                        habilitado = !f.guardando
                    )
                    CampoTexto(
                        valor = f.clave,
                        onValorChange = vm::onClaveChange,
                        etiqueta = "Contraseña",
                        icono = Icons.Default.Lock,
                        error = f.errorClave,
                        esClave = true,
                        imeAction = ImeAction.Done,
                        habilitado = !f.guardando
                    )
                    CampoSelector(
                        valor = f.perfil.etiqueta(),
                        opciones = Perfil.entries.map { it.etiqueta() },
                        onSeleccion = { texto ->
                            Perfil.entries.firstOrNull { it.etiqueta() == texto }?.let(vm::onPerfilChange)
                        },
                        etiqueta = "Rol",
                        icono = Icons.Default.ManageAccounts,
                        habilitado = !f.guardando
                    )
                    ErrorAnimado(f.errorGeneral)
                }
            },
            confirmButton = {
                TextButton(onClick = vm::crear, enabled = !f.guardando) {
                    if (f.guardando) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Crear")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = vm::cerrarFormulario, enabled = !f.guardando) { Text("Cancelar") }
            }
        )
    }

    // Confirmación antes de eliminar
    porEliminar?.let { usuario ->
        AlertDialog(
            onDismissRequest = { porEliminar = null },
            title = { Text("Eliminar usuario") },
            text = { Text("¿Seguro que quieres eliminar a \"${usuario.nombre}\"? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    porEliminar = null
                    vm.eliminar(usuario)
                }) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { porEliminar = null }) { Text("Cancelar") }
            }
        )
    }

    // El servidor rechazó el cambio de rol o la eliminación
    estado.errorAccion?.let { mensaje ->
        AlertDialog(
            onDismissRequest = vm::descartarErrorAccion,
            title = { Text("No se pudo completar la acción") },
            text = { Text(mensaje) },
            confirmButton = { TextButton(onClick = vm::descartarErrorAccion) { Text("Entendido") } }
        )
    }
}

@Composable
private fun FilaUsuario(
    usuario: Usuario,
    esPropio: Boolean,
    habilitado: Boolean,
    onCambiarRol: (Perfil) -> Unit,
    onEliminar: () -> Unit
) {
    var menuAbierto by remember { mutableStateOf(false) }

    ListItem(
        headlineContent = { Text(if (esPropio) "${usuario.nombre} (tú)" else usuario.nombre) },
        supportingContent = {
            Column {
                Text(usuario.correo)
                Text(
                    usuario.perfil.etiqueta(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        trailingContent = {
            // Tu propio usuario no se puede cambiar de rol ni eliminar
            if (!esPropio) {
                Row {
                    Box {
                        IconButton(onClick = { menuAbierto = true }, enabled = habilitado) {
                            Icon(Icons.Default.ManageAccounts, contentDescription = "Cambiar rol")
                        }
                        DropdownMenu(expanded = menuAbierto, onDismissRequest = { menuAbierto = false }) {
                            Perfil.entries.forEach { perfil ->
                                DropdownMenuItem(
                                    text = { Text(perfil.etiqueta()) },
                                    enabled = perfil != usuario.perfil,
                                    onClick = {
                                        menuAbierto = false
                                        onCambiarRol(perfil)
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = onEliminar, enabled = habilitado) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar usuario")
                    }
                }
            }
        }
    )
}