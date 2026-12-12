package com.example.cappucare.viewmodel

import com.example.cappucare.HttpFalso
import com.example.cappucare.data.remote.InventarioApiService
import com.example.cappucare.data.remote.MovimientoRequest
import com.example.cappucare.model.MotivoSalida
import com.example.cappucare.model.Perfil
import com.example.cappucare.model.Producto
import com.example.cappucare.model.ResultadoMovimiento
import com.example.cappucare.model.TipoMovimiento
import com.example.cappucare.model.Usuario
import com.example.cappucare.repository.MovimientoRepository
import com.example.cappucare.repository.ProductoRepository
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

@OptIn(ExperimentalCoroutinesApi::class)
class MovimientoFormViewModelTest : StringSpec({

    val dispatcher = StandardTestDispatcher()

    // Stock de 10 para probar RN3
    val guantes = Producto(
        id = 1, codigo = "MED-001", nombre = "Guantes de nitrilo", descripcion = "", categoria = "Protección",
        cantidad = 10, unidadMedida = "caja", nivelMinimo = 5, ubicacion = "Bodega A"
    )
    val vendedor = Usuario(3, "Ana Rojas", "ana@cappucare.cl", Perfil.VENDEDOR)
    val consultor = Usuario(4, "Luis Soto", "luis@cappucare.cl", Perfil.CONSULTOR)

    beforeTest { Dispatchers.setMain(dispatcher) }
    afterTest { Dispatchers.resetMain() }

    fun avanzar() = dispatcher.scheduler.advanceUntilIdle()

    // ViewModel con los productos ya cargados y el producto indicado preseleccionado
    fun crear(api: InventarioApiService, productoId: Int = 1): MovimientoFormViewModel {
        coEvery { api.obtenerProductos(null) } returns listOf(guantes)
        val vm = MovimientoFormViewModel(
            ProductoRepository(api, mockk(relaxed = true)),
            MovimientoRepository(api),
            productoId
        )
        avanzar()
        return vm
    }

    "al crearse carga los productos y deja seleccionado el de la ruta" {
        val vm = crear(mockk<InventarioApiService>())

        vm.estado.value.productos shouldBe listOf(guantes)
        vm.estado.value.producto shouldBe guantes
        vm.estado.value.cargando shouldBe false
    }

    "sin producto seleccionado pide elegir uno" {
        val vm = crear(mockk<InventarioApiService>(), productoId = 0)
        vm.onCantidadChange("1")

        vm.validarFormulario() shouldBe false
        vm.estado.value.errores.producto shouldBe "Selecciona un producto"
    }

    // ---------- RN4: la cantidad debe ser un entero mayor a 0 ----------

    "RN4: la cantidad vacía, cero, negativa o decimal se rechaza" {
        val vm = crear(mockk<InventarioApiService>())

        listOf(
            "" to "Ingresa la cantidad",
            "0" to "Debe ser mayor a 0",
            "-3" to "Debe ser mayor a 0",
            "2.5" to "Ingresa un número entero"
        ).forEach { (texto, mensaje) ->
            vm.onCantidadChange(texto)
            vm.validarFormulario() shouldBe false
            vm.estado.value.errores.cantidad shouldBe mensaje
        }
    }

    "RN4: un ingreso con cantidad positiva es válido" {
        val vm = crear(mockk<InventarioApiService>())
        vm.onCantidadChange("5")

        vm.validarFormulario() shouldBe true
        vm.estado.value.errores.hayErrores() shouldBe false
    }

    // ---------- RN3: una salida no puede superar el stock ----------

    "RN3: una salida mayor al stock se rechaza" {
        val vm = crear(mockk<InventarioApiService>())
        vm.onTipoChange(TipoMovimiento.SALIDA)
        vm.onMotivoChange(MotivoSalida.VENTA)
        vm.onCantidadChange("11")

        vm.validarFormulario() shouldBe false
        vm.estado.value.errores.cantidad shouldBe "Stock insuficiente: disponible 10"
    }

    "RN3: una salida igual al stock disponible es válida" {
        val vm = crear(mockk<InventarioApiService>())
        vm.onTipoChange(TipoMovimiento.SALIDA)
        vm.onMotivoChange(MotivoSalida.VENTA)
        vm.onCantidadChange("10")

        vm.validarFormulario() shouldBe true
    }

    "RN3: el stock no limita a un ingreso" {
        val vm = crear(mockk<InventarioApiService>())
        vm.onCantidadChange("500")

        vm.validarFormulario() shouldBe true
    }

    // ---------- RN5: toda salida lleva motivo ----------

    "RN5: una salida sin motivo se rechaza" {
        val vm = crear(mockk<InventarioApiService>())
        vm.onTipoChange(TipoMovimiento.SALIDA)
        vm.onCantidadChange("2")

        vm.validarFormulario() shouldBe false
        vm.estado.value.errores.motivo shouldBe "Selecciona el motivo de la salida"
    }

    "RN5: una salida con motivo es válida" {
        val vm = crear(mockk<InventarioApiService>())
        vm.onTipoChange(TipoMovimiento.SALIDA)
        vm.onMotivoChange(MotivoSalida.PRODUCTO_VENCIDO)
        vm.onCantidadChange("2")

        vm.validarFormulario() shouldBe true
    }

    "RN5: un ingreso no pide motivo y cambiar a ingreso borra el motivo elegido" {
        val vm = crear(mockk<InventarioApiService>())
        vm.onTipoChange(TipoMovimiento.SALIDA)
        vm.onMotivoChange(MotivoSalida.PRODUCTO_DANADO)

        vm.onTipoChange(TipoMovimiento.INGRESO)

        vm.estado.value.motivo shouldBe null
        vm.onCantidadChange("1")
        vm.validarFormulario() shouldBe true
    }

    // ---------- soloVenta (Vendedor) ----------

    "soloVenta: el Vendedor queda con salida por venta y no puede cambiarlo" {
        val vm = crear(mockk<InventarioApiService>())

        vm.configurarPerfil(Perfil.VENDEDOR)

        vm.estado.value.soloVenta shouldBe true
        vm.estado.value.sinPermiso shouldBe false
        vm.estado.value.tipo shouldBe TipoMovimiento.SALIDA
        vm.estado.value.motivo shouldBe MotivoSalida.VENTA

        vm.onTipoChange(TipoMovimiento.INGRESO)
        vm.estado.value.tipo shouldBe TipoMovimiento.SALIDA

        vm.onMotivoChange(MotivoSalida.PRODUCTO_DANADO)
        vm.estado.value.motivo shouldBe MotivoSalida.VENTA
    }

    "soloVenta: Administrador y Encargado pueden elegir tipo y motivo" {
        listOf(Perfil.ADMINISTRADOR, Perfil.ENCARGADO).forEach { perfil ->
            val vm = crear(mockk<InventarioApiService>())

            vm.configurarPerfil(perfil)
            vm.estado.value.soloVenta shouldBe false
            vm.estado.value.sinPermiso shouldBe false

            vm.onTipoChange(TipoMovimiento.SALIDA)
            vm.onMotivoChange(MotivoSalida.CORRECCION_STOCK)
            vm.estado.value.tipo shouldBe TipoMovimiento.SALIDA
            vm.estado.value.motivo shouldBe MotivoSalida.CORRECCION_STOCK
        }
    }

    "el Consultor no puede registrar movimientos" {
        val api = mockk<InventarioApiService>()
        val vm = crear(api)
        vm.configurarPerfil(Perfil.CONSULTOR)
        vm.onCantidadChange("1")

        var llamado = false
        vm.registrar(consultor) { llamado = true }
        avanzar()

        vm.estado.value.sinPermiso shouldBe true
        llamado shouldBe false
        coVerify(exactly = 0) { api.registrarMovimiento(any()) }
    }

    // ---------- registrar ----------

    "registrar una venta envía salida por venta con el usuario de la sesión" {
        val api = mockk<InventarioApiService>()
        val vm = crear(api)
        val esperado = ResultadoMovimiento(guantes.copy(cantidad = 8), alcanzoNivelMinimo = false)
        coEvery {
            api.registrarMovimiento(
                MovimientoRequest(1, 3, "Ana Rojas", TipoMovimiento.SALIDA, 2, MotivoSalida.VENTA)
            )
        } returns esperado
        vm.configurarPerfil(Perfil.VENDEDOR)
        vm.onCantidadChange("2")

        var resultado: ResultadoMovimiento? = null
        vm.registrar(vendedor) { resultado = it }
        avanzar()

        resultado shouldBe esperado
        vm.estado.value.guardando shouldBe false
        vm.estado.value.errorGeneral shouldBe null
    }

    "registrar con datos inválidos no llama al servidor" {
        val api = mockk<InventarioApiService>()
        val vm = crear(api)
        vm.onCantidadChange("")

        var llamado = false
        vm.registrar(vendedor) { llamado = true }
        avanzar()

        llamado shouldBe false
        coVerify(exactly = 0) { api.registrarMovimiento(any()) }
    }

    "si el servidor rechaza el movimiento se muestra su mensaje" {
        val api = mockk<InventarioApiService>()
        val vm = crear(api)
        coEvery { api.registrarMovimiento(any()) } throws HttpFalso.error(400, "Stock insuficiente")
        vm.configurarPerfil(Perfil.VENDEDOR)
        vm.onCantidadChange("2")

        var llamado = false
        vm.registrar(vendedor) { llamado = true }
        avanzar()

        llamado shouldBe false
        vm.estado.value.errorGeneral shouldBe "Stock insuficiente"
        vm.estado.value.guardando shouldBe false
    }
})