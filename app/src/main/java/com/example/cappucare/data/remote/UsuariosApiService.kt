package com.example.cappucare.data.remote

import com.example.cappucare.model.RecuperacionResponse
import com.example.cappucare.model.Usuario
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

// Endpoints del microservicio de usuarios
interface UsuariosApiService {

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): Usuario

    @POST("api/auth/registro")
    suspend fun registro(@Body request: RegistroRequest): Usuario

    @POST("api/auth/recuperar")
    suspend fun recuperar(@Body request: RecuperarRequest): RecuperacionResponse

    @POST("api/auth/restablecer")
    suspend fun restablecer(@Body request: RestablecerRequest)

    @GET("api/usuarios")
    suspend fun obtenerUsuarios(): List<Usuario>

    @GET("api/usuarios/{id}")
    suspend fun obtenerUsuario(@Path("id") id: Int): Usuario

    @POST("api/usuarios")
    suspend fun crearUsuario(@Body request: UsuarioRequest): Usuario

    @PUT("api/usuarios/{id}")
    suspend fun actualizarUsuario(@Path("id") id: Int, @Body request: UsuarioRequest): Usuario

    @PUT("api/usuarios/{id}/perfil")
    suspend fun actualizarPerfil(@Path("id") id: Int, @Body request: PerfilRequest): Usuario

    @PUT("api/usuarios/{id}/clave")
    suspend fun cambiarClave(@Path("id") id: Int, @Body request: CambioClaveRequest)

    @PUT("api/usuarios/{id}/rol")
    suspend fun cambiarRol(@Path("id") id: Int, @Body request: RolRequest): Usuario
    @DELETE("api/usuarios/{id}")
    suspend fun eliminarUsuario(@Path("id") id: Int)

}