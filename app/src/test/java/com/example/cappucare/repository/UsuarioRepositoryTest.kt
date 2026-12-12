package com.example.cappucare.repository

import com.example.cappucare.HttpFalso
import com.example.cappucare.data.remote.ApiException
import com.example.cappucare.data.remote.CambioClaveRequest
import com.example.cappucare.data.remote.LoginRequest
import com.example.cappucare.data.remote.PerfilRequest
import com.example.cappucare.data.remote.RecuperarRequest
import com.example.cappucare.data.remote.RegistroRequest
import com.example.cappucare.data.remote.RestablecerRequest
import com.example.cappucare.data.remote.UsuariosApiService
import com.example.cappucare.model.Perfil
import com.example.cappucare.model.RecuperacionResponse
import com.example.cappucare.model.Usuario
import com.example.cappucare.data.remote.RolRequest
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import java.io.IOException

class UsuarioRepositoryTest : StringSpec({

    val encargado = Usuario(1, "María González", "encargado@cappucare.cl", Perfil.ENCARGADO)

    fun errorDe(resultado: Result<*>): ApiException = resultado.exceptionOrNull() as ApiException

    "autenticar con credenciales correctas devuelve el usuario" {
        val api = mockk<UsuariosApiService>()
        coEvery { api.login(LoginRequest("encargado@cappucare.cl", "cappu123")) } returns encargado

        val resultado = UsuarioRepository(api).autenticar("encargado@cappucare.cl", "cappu123")

        resultado.isSuccess shouldBe true
        resultado.getOrNull() shouldBe encargado
    }

    "autenticar quita los espacios del correo pero no toca la clave" {
        val api = mockk<UsuariosApiService>()
        coEvery { api.login(LoginRequest("encargado@cappucare.cl", " cappu123 ")) } returns encargado

        val resultado = UsuarioRepository(api).autenticar("  encargado@cappucare.cl ", " cappu123 ")

        resultado.getOrNull() shouldBe encargado
    }

    "autenticar con credenciales incorrectas informa el error 401" {
        val api = mockk<UsuariosApiService>()
        coEvery { api.login(any()) } throws HttpFalso.error(401, "Correo o contraseña incorrectos")

        val resultado = UsuarioRepository(api).autenticar("encargado@cappucare.cl", "mala-clave")

        resultado.isFailure shouldBe true
        errorDe(resultado).codigo shouldBe 401
        errorDe(resultado).message shouldBe "Correo o contraseña incorrectos"
    }

    "autenticar sin conexión devuelve error con código 0" {
        val api = mockk<UsuariosApiService>()
        coEvery { api.login(any()) } throws IOException("timeout")

        val resultado = UsuarioRepository(api).autenticar("encargado@cappucare.cl", "cappu123")

        errorDe(resultado).codigo shouldBe 0
        errorDe(resultado).message shouldBe "No se pudo conectar con el servidor"
    }

    "registrar envía los datos sin espacios y devuelve el usuario creado" {
        val api = mockk<UsuariosApiService>()
        val creado = Usuario(5, "Juan Pérez", "juan@cappucare.cl", Perfil.CONSULTOR)
        coEvery { api.registro(RegistroRequest("Juan Pérez", "juan@cappucare.cl", "secreta1")) } returns creado

        val resultado = UsuarioRepository(api).registrar(" Juan Pérez ", " juan@cappucare.cl ", "secreta1")

        resultado.getOrNull() shouldBe creado
    }

    "registrar con un correo repetido informa el error 409" {
        val api = mockk<UsuariosApiService>()
        coEvery { api.registro(any()) } throws HttpFalso.error(409, "El correo ya está en uso")

        val resultado = UsuarioRepository(api).registrar("Juan", "juan@cappucare.cl", "secreta1")

        errorDe(resultado).codigo shouldBe 409
        errorDe(resultado).message shouldBe "El correo ya está en uso"
    }

    "actualizarPerfil usa el id en la ruta y devuelve el usuario editado" {
        val api = mockk<UsuariosApiService>()
        val editado = encargado.copy(nombre = "María G.")
        coEvery { api.actualizarPerfil(1, PerfilRequest("María G.", "encargado@cappucare.cl")) } returns editado

        val resultado = UsuarioRepository(api).actualizarPerfil(1, " María G. ", "encargado@cappucare.cl")

        resultado.getOrNull() shouldBe editado
    }

    "cambiarClave con la clave actual incorrecta informa el error 400" {
        val api = mockk<UsuariosApiService>()
        coEvery { api.cambiarClave(1, any()) } throws HttpFalso.error(400, "La contraseña actual es incorrecta")

        val resultado = UsuarioRepository(api).cambiarClave(1, "mala", "nueva456")

        errorDe(resultado).codigo shouldBe 400
        errorDe(resultado).message shouldBe "La contraseña actual es incorrecta"
    }

    "cambiarClave correcto devuelve éxito" {
        val api = mockk<UsuariosApiService>()
        coEvery { api.cambiarClave(1, CambioClaveRequest("cappu123", "nueva456")) } returns Unit

        UsuarioRepository(api).cambiarClave(1, "cappu123", "nueva456").isSuccess shouldBe true
    }
    "solicitarCodigo devuelve el código generado" {
        val api = mockk<UsuariosApiService>()
        val respuesta = RecuperacionResponse("Código generado", "483920")
        coEvery { api.recuperar(RecuperarRequest("encargado@cappucare.cl")) } returns respuesta

        val resultado = UsuarioRepository(api).solicitarCodigo(" encargado@cappucare.cl ")

        resultado.getOrNull() shouldBe respuesta
    }

    "solicitarCodigo con un correo inexistente informa el error 404" {
        val api = mockk<UsuariosApiService>()
        coEvery { api.recuperar(any()) } throws HttpFalso.error(404, "No existe una cuenta con ese correo")

        val resultado = UsuarioRepository(api).solicitarCodigo("nadie@cappucare.cl")

        errorDe(resultado).codigo shouldBe 404
    }

    "restablecerClave envía correo, código y clave nueva" {
        val api = mockk<UsuariosApiService>()
        coEvery { api.restablecer(
            RestablecerRequest(
                "encargado@cappucare.cl",
                "483920",
                "nueva456"
            )
        ) } returns Unit

        val resultado = UsuarioRepository(api).restablecerClave("encargado@cappucare.cl", " 483920 ", "nueva456")

        resultado.isSuccess shouldBe true
    }

    "restablecerClave con un código inválido informa el error 400" {
        val api = mockk<UsuariosApiService>()
        coEvery { api.restablecer(any()) } throws HttpFalso.error(400, "Código inválido o expirado")

        val resultado = UsuarioRepository(api).restablecerClave("encargado@cappucare.cl", "000000", "nueva456")

        errorDe(resultado).message shouldBe "Código inválido o expirado"
    }
    "obtenerTodos devuelve la lista de usuarios" {
        val api = mockk<UsuariosApiService>()
        coEvery { api.obtenerUsuarios() } returns listOf(encargado)

        UsuarioRepository(api).obtenerTodos().getOrNull() shouldBe listOf(encargado)
    }

    "cambiarRol envía solo el nuevo perfil" {
        val api = mockk<UsuariosApiService>()
        val editado = encargado.copy(perfil = Perfil.VENDEDOR)
        coEvery { api.cambiarRol(1, RolRequest(Perfil.VENDEDOR)) } returns editado

        UsuarioRepository(api).cambiarRol(encargado, Perfil.VENDEDOR).getOrNull() shouldBe editado
    }

    "eliminar con un error 409 informa el mensaje del servidor" {
        val api = mockk<UsuariosApiService>()
        coEvery { api.eliminarUsuario(1) } throws HttpFalso.error(409, "El usuario tiene movimientos")

        errorDe(UsuarioRepository(api).eliminar(1)).codigo shouldBe 409
    }
})
