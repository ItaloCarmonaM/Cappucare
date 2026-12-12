package com.example.cappucare.repository
import com.example.cappucare.data.remote.RolRequest
import com.example.cappucare.data.remote.CambioClaveRequest
import com.example.cappucare.data.remote.LoginRequest
import com.example.cappucare.data.remote.PerfilRequest
import com.example.cappucare.data.remote.RecuperarRequest
import com.example.cappucare.data.remote.RegistroRequest
import com.example.cappucare.data.remote.RestablecerRequest
import com.example.cappucare.data.remote.UsuariosApiService
import com.example.cappucare.data.remote.llamarApi
import com.example.cappucare.model.RecuperacionResponse
import com.example.cappucare.model.Usuario
import com.example.cappucare.data.remote.UsuarioRequest
import com.example.cappucare.model.Perfil

// Acceso al microservicio de usuarios
class UsuarioRepository(private val api: UsuariosApiService) {

    // Devuelve el usuario si las credenciales son correctas (error 401 si no)
    suspend fun autenticar(correo: String, clave: String): Result<Usuario> =
        llamarApi { api.login(LoginRequest(correo.trim(), clave)) }

    // Error 409 si el correo ya está en uso. El servidor asigna el perfil
    suspend fun registrar(nombre: String, correo: String, clave: String): Result<Usuario> =
        llamarApi { api.registro(RegistroRequest(nombre.trim(), correo.trim(), clave)) }

    // Error 409 si el correo pertenece a otro usuario
    suspend fun actualizarPerfil(id: Int, nombre: String, correo: String): Result<Usuario> =
        llamarApi { api.actualizarPerfil(id, PerfilRequest(nombre.trim(), correo.trim())) }

    // Error 400 si la clave actual es incorrecta
    suspend fun cambiarClave(id: Int, claveActual: String, claveNueva: String): Result<Unit> =
        llamarApi { api.cambiarClave(id, CambioClaveRequest(claveActual, claveNueva)) }

    // Paso 1: error 404 si no existe una cuenta con ese correo
    suspend fun solicitarCodigo(correo: String): Result<RecuperacionResponse> =
        llamarApi { api.recuperar(RecuperarRequest(correo.trim())) }

    // Paso 2: error 400 si el código es inválido o expiró
    suspend fun restablecerClave(correo: String, codigo: String, claveNueva: String): Result<Unit> =
        llamarApi { api.restablecer(RestablecerRequest(correo.trim(), codigo.trim(), claveNueva)) }
    // Solo Administrador: lista de todos los usuarios
    suspend fun obtenerTodos(): Result<List<Usuario>> =
        llamarApi { api.obtenerUsuarios() }

    // Error 409 si el correo ya está en uso
    suspend fun crear(nombre: String, correo: String, clave: String, perfil: Perfil): Result<Usuario> =
        llamarApi { api.crearUsuario(UsuarioRequest(nombre.trim(), correo.trim(), clave, perfil)) }

    // Cambia solo el rol: reenvía nombre y correo actuales y no manda clave
    suspend fun cambiarRol(usuario: Usuario, nuevoPerfil: Perfil): Result<Usuario> =
        llamarApi { api.cambiarRol(usuario.id, RolRequest(nuevoPerfil)) }

    suspend fun eliminar(id: Int): Result<Unit> =
        llamarApi { api.eliminarUsuario(id) }
}