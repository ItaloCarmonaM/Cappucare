package com.example.cappucare.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cappucare.CappucareApp
import com.example.cappucare.model.Perfil
import com.example.cappucare.model.Usuario
import com.example.cappucare.model.UsuarioFormUiState
import com.example.cappucare.model.UsuariosUiState
import com.example.cappucare.repository.UsuarioRepository
import com.example.cappucare.viewmodel.validacion.Validadores
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Gestión de usuarios (solo Administrador): listar, crear, cambiar rol y eliminar.
// No consulta al crearse: la pantalla llama a cargar() cada vez que aparece
class UsuariosViewModel(
    private val repository: UsuarioRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(UsuariosUiState())
    val estado: StateFlow<UsuariosUiState> = _estado.asStateFlow()

    private var cargaJob: Job? = null

    // Segunda barrera: aunque la pantalla se oculte, el ViewModel no actúa sin permiso
    private fun autorizado() = Sesion.perfil.puedeGestionarUsuarios

    // Nadie puede cambiarse el rol ni eliminarse a sí mismo (evita quedarse sin administrador)
    private fun esPropio(usuario: Usuario) = usuario.id == Sesion.usuario?.id

    fun cargar() {
        cargaJob?.cancel()
        cargaJob = viewModelScope.launch {
            _estado.update { it.copy(cargando = true, error = null) }

            repository.obtenerTodos()
                .onSuccess { lista ->
                    _estado.update { it.copy(usuarios = lista, cargando = false) }
                }
                .onFailure { error ->
                    // Se conservan los usuarios que ya se estaban mostrando
                    _estado.update { it.copy(cargando = false, error = MensajesApi.de(error)) }
                }
        }
    }

    // ---------- Crear ----------

    fun abrirFormulario() {
        if (!autorizado()) return
        _estado.update { it.copy(formulario = UsuarioFormUiState()) }
    }

    fun cerrarFormulario() {
        _estado.update { it.copy(formulario = null) }
    }

    fun onNombreChange(valor: String) =
        editarFormulario { it.copy(nombre = valor, errorNombre = null, errorGeneral = null) }

    fun onCorreoChange(valor: String) =
        editarFormulario { it.copy(correo = valor, errorCorreo = null, errorGeneral = null) }

    fun onClaveChange(valor: String) =
        editarFormulario { it.copy(clave = valor, errorClave = null, errorGeneral = null) }

    fun onPerfilChange(valor: Perfil) =
        editarFormulario { it.copy(perfil = valor, errorGeneral = null) }

    fun crear() {
        if (!autorizado()) return
        val f = _estado.value.formulario ?: return
        if (f.guardando) return

        val errorNombre = Validadores.obligatorio(f.nombre, "el nombre")
        val errorCorreo = Validadores.correo(f.correo)
        val errorClave = Validadores.clave(f.clave)
        if (errorNombre != null || errorCorreo != null || errorClave != null) {
            editarFormulario {
                it.copy(errorNombre = errorNombre, errorCorreo = errorCorreo, errorClave = errorClave)
            }
            return
        }

        viewModelScope.launch {
            editarFormulario { it.copy(guardando = true, errorGeneral = null) }

            repository.crear(f.nombre, f.correo, f.clave, f.perfil)
                .onSuccess { nuevo ->
                    _estado.update { it.copy(usuarios = it.usuarios + nuevo, formulario = null) }
                }
                .onFailure { error ->
                    // Por ejemplo 409: el correo ya está en uso
                    editarFormulario { it.copy(guardando = false, errorGeneral = MensajesApi.de(error)) }
                }
        }
    }

    private fun editarFormulario(cambio: (UsuarioFormUiState) -> UsuarioFormUiState) {
        _estado.update { e -> e.formulario?.let { e.copy(formulario = cambio(it)) } ?: e }
    }

    // ---------- Cambiar rol y eliminar ----------

    fun cambiarRol(usuario: Usuario, nuevoPerfil: Perfil) {
        if (!autorizado() || esPropio(usuario)) return
        if (_estado.value.procesando || usuario.perfil == nuevoPerfil) return

        viewModelScope.launch {
            _estado.update { it.copy(procesando = true, errorAccion = null) }

            repository.cambiarRol(usuario, nuevoPerfil)
                .onSuccess { actualizado ->
                    _estado.update { e ->
                        e.copy(
                            procesando = false,
                            usuarios = e.usuarios.map { u -> if (u.id == actualizado.id) actualizado else u }
                        )
                    }
                }
                .onFailure { error ->
                    _estado.update { it.copy(procesando = false, errorAccion = MensajesApi.de(error)) }
                }
        }
    }

    fun eliminar(usuario: Usuario) {
        if (!autorizado() || esPropio(usuario)) return
        if (_estado.value.procesando) return

        viewModelScope.launch {
            _estado.update { it.copy(procesando = true, errorAccion = null) }

            repository.eliminar(usuario.id)
                .onSuccess {
                    _estado.update { e ->
                        e.copy(procesando = false, usuarios = e.usuarios.filterNot { u -> u.id == usuario.id })
                    }
                }
                .onFailure { error ->
                    _estado.update { it.copy(procesando = false, errorAccion = MensajesApi.de(error)) }
                }
        }
    }

    fun descartarErrorAccion() {
        _estado.update { it.copy(errorAccion = null) }
    }

    companion object {
        // Crea el ViewModel con el repositorio que guarda CappucareApp
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CappucareApp
                UsuariosViewModel(app.usuarioRepository)
            }
        }
    }
}