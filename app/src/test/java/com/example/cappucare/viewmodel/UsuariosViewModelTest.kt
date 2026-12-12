package com.example.cappucare.viewmodel

import com.example.cappucare.HttpFalso
import com.example.cappucare.data.remote.RolRequest
import com.example.cappucare.data.remote.UsuarioRequest
import com.example.cappucare.data.remote.UsuariosApiService
import com.example.cappucare.model.Perfil
import com.example.cappucare.model.Usuario
import com.example.cappucare.repository.UsuarioRepository
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class UsuariosViewModelTest : StringSpec({

    val dispatcher = StandardTestDispatcher()

    val admin = Usuario(1, "Admin", "admin@cappucare.cl", Perfil.ADMINISTRADOR)
    val luis = Usuario(2, "Luis Soto", "luis@cappucare.cl", Perfil.CONSULTOR)
    val ana = Usuario(3, "Ana Rojas", "ana@cappucare.cl", Perfil.VENDEDOR)

    beforeTest {
        Dispatchers.setMain(dispatcher)
        Sesion.iniciar(admin)
    }
    afterTest {
        Dispatchers.resetMain()
        Sesion.cerrar()
    }

    fun crear(api: UsuariosApiService) = UsuariosViewModel(UsuarioRepository(api))
    fun avanzar() = dispatcher.scheduler.advanceUntilIdle()

    // ViewModel con la lista [admin, luis] ya cargada
    fun cargado(api: UsuariosApiService): UsuariosViewModel {
        coEvery { api.obtenerUsuarios() } returns listOf(admin, luis)
        val vm = crear(api)
        vm.cargar()
        avanzar()
        return vm
    }

    // ---------- Listar ----------

    "al crearse no consulta hasta que la pantalla llama a cargar" {
        val api = mockk<UsuariosApiService>()
        val vm = crear(api)
        avanzar()

        vm.estado.value.usuarios shouldBe emptyList()
        coVerify(exactly = 0) { api.obtenerUsuarios() }
    }

    "cargar muestra los usuarios del servidor" {
        val vm = cargado(mockk<UsuariosApiService>())

        vm.estado.value.usuarios shouldBe listOf(admin, luis)
        vm.estado.value.cargando shouldBe false
        vm.estado.value.error shouldBe null
    }

    "sin conexión informa el error" {
        val api = mockk<UsuariosApiService>()
        coEvery { api.obtenerUsuarios() } throws IOException("sin red")
        val vm = crear(api)

        vm.cargar()
        avanzar()

        vm.estado.value.error shouldBe "No se pudo conectar con el servidor"
        vm.estado.value.usuarios shouldBe emptyList()
    }

    // ---------- Crear ----------

    "abrir el formulario lo deja listo y cerrarlo lo descarta" {
        val vm = cargado(mockk<UsuariosApiService>())

        vm.abrirFormulario()
        vm.estado.value.formulario?.perfil shouldBe Perfil.CONSULTOR

        vm.cerrarFormulario()
        vm.estado.value.formulario shouldBe null
    }

    "crear con campos vacíos muestra errores y no llama al servidor" {
        val api = mockk<UsuariosApiService>()
        val vm = cargado(api)
        vm.abrirFormulario()

        vm.crear()
        avanzar()

        val f = vm.estado.value.formulario!!
        f.errorNombre shouldBe "Ingresa el nombre"
        f.errorCorreo shouldBe "El correo es obligatorio"
        f.errorClave shouldBe "La contraseña es obligatoria"
        coVerify(exactly = 0) { api.crearUsuario(any()) }
    }

    "crear correctamente agrega el usuario a la lista y cierra el formulario" {
        val api = mockk<UsuariosApiService>()
        val vm = cargado(api)
        coEvery {
            api.crearUsuario(UsuarioRequest("Ana Rojas", "ana@cappucare.cl", "secreta1", Perfil.VENDEDOR))
        } returns ana
        vm.abrirFormulario()
        vm.onNombreChange(" Ana Rojas ")
        vm.onCorreoChange(" ana@cappucare.cl ")
        vm.onClaveChange("secreta1")
        vm.onPerfilChange(Perfil.VENDEDOR)

        vm.crear()
        avanzar()

        vm.estado.value.usuarios shouldBe listOf(admin, luis, ana)
        vm.estado.value.formulario shouldBe null
    }

    "crear con un correo repetido muestra el error y deja el formulario abierto" {
        val api = mockk<UsuariosApiService>()
        val vm = cargado(api)
        coEvery { api.crearUsuario(any()) } throws HttpFalso.error(409, "El correo ya está en uso")
        vm.abrirFormulario()
        vm.onNombreChange("Ana Rojas")
        vm.onCorreoChange("luis@cappucare.cl")
        vm.onClaveChange("secreta1")

        vm.crear()
        avanzar()

        vm.estado.value.formulario?.errorGeneral shouldBe "El correo ya está en uso"
        vm.estado.value.formulario?.guardando shouldBe false
        vm.estado.value.usuarios shouldBe listOf(admin, luis)
    }

    // ---------- Cambiar rol ----------

    "cambiarRol actualiza el usuario en la lista" {
        val api = mockk<UsuariosApiService>()
        val vm = cargado(api)
        val actualizado = luis.copy(perfil = Perfil.VENDEDOR)
        coEvery { api.cambiarRol(2, RolRequest(Perfil.VENDEDOR)) } returns actualizado

        vm.cambiarRol(luis, Perfil.VENDEDOR)
        avanzar()

        vm.estado.value.usuarios shouldBe listOf(admin, actualizado)
        vm.estado.value.procesando shouldBe false
        vm.estado.value.errorAccion shouldBe null
    }

    "cambiarRol con error del servidor deja la lista igual e informa" {
        val api = mockk<UsuariosApiService>()
        val vm = cargado(api)
        coEvery { api.cambiarRol(any(), any()) } throws HttpFalso.error(500, "Error interno")

        vm.cambiarRol(luis, Perfil.ENCARGADO)
        avanzar()

        vm.estado.value.usuarios shouldBe listOf(admin, luis)
        vm.estado.value.errorAccion shouldBe "Error interno"
        vm.estado.value.procesando shouldBe false

        vm.descartarErrorAccion()
        vm.estado.value.errorAccion shouldBe null
    }

    "el Administrador no puede cambiar su propio rol" {
        val api = mockk<UsuariosApiService>()
        val vm = cargado(api)

        vm.cambiarRol(admin, Perfil.CONSULTOR)
        avanzar()

        coVerify(exactly = 0) { api.cambiarRol(any(), any()) }
    }

    "cambiar a un rol que ya tiene no llama al servidor" {
        val api = mockk<UsuariosApiService>()
        val vm = cargado(api)

        vm.cambiarRol(luis, Perfil.CONSULTOR)
        avanzar()

        coVerify(exactly = 0) { api.cambiarRol(any(), any()) }
    }

    // ---------- Eliminar ----------

    "eliminar quita al usuario de la lista" {
        val api = mockk<UsuariosApiService>()
        val vm = cargado(api)
        coEvery { api.eliminarUsuario(2) } returns Unit

        vm.eliminar(luis)
        avanzar()

        vm.estado.value.usuarios shouldBe listOf(admin)
        vm.estado.value.procesando shouldBe false
    }

    "eliminar con error del servidor mantiene al usuario e informa" {
        val api = mockk<UsuariosApiService>()
        val vm = cargado(api)
        coEvery { api.eliminarUsuario(2) } throws HttpFalso.error(409, "El usuario tiene movimientos")

        vm.eliminar(luis)
        avanzar()

        vm.estado.value.usuarios shouldBe listOf(admin, luis)
        vm.estado.value.errorAccion shouldBe "El usuario tiene movimientos"
    }

    "el Administrador no puede eliminarse a sí mismo" {
        val api = mockk<UsuariosApiService>()
        val vm = cargado(api)

        vm.eliminar(admin)
        avanzar()

        coVerify(exactly = 0) { api.eliminarUsuario(any()) }
        vm.estado.value.usuarios shouldBe listOf(admin, luis)
    }

    // ---------- Permisos ----------

    "sin permiso de gestionar usuarios no se puede crear, cambiar rol ni eliminar" {
        val api = mockk<UsuariosApiService>()
        val vm = cargado(api)
        Sesion.iniciar(ana) // Vendedor

        vm.abrirFormulario()
        vm.cambiarRol(luis, Perfil.ENCARGADO)
        vm.eliminar(luis)
        avanzar()

        vm.estado.value.formulario shouldBe null
        coVerify(exactly = 0) { api.cambiarRol(any(), any()) }
        coVerify(exactly = 0) { api.eliminarUsuario(any()) }
    }

})