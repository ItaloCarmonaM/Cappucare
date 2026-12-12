package com.example.cappucare.model

// Estado de la pantalla de gestión de usuarios
data class UsuariosUiState(
    val usuarios: List<Usuario> = emptyList(),
    val cargando: Boolean = false,
    val error: String? = null,           // No se pudo cargar la lista
    val procesando: Boolean = false,     // Cambiando rol o eliminando
    val errorAccion: String? = null,     // Falló un cambio de rol o una eliminación
    val formulario: UsuarioFormUiState? = null   // null = diálogo de crear cerrado
)

// Diálogo para crear un usuario
data class UsuarioFormUiState(
    val nombre: String = "",
    val correo: String = "",
    val clave: String = "",
    val perfil: Perfil = Perfil.CONSULTOR,
    val errorNombre: String? = null,
    val errorCorreo: String? = null,
    val errorClave: String? = null,
    val errorGeneral: String? = null,
    val guardando: Boolean = false
)