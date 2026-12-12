package com.example.cappucare.viewmodel

import com.example.cappucare.HttpFalso
import com.example.cappucare.data.remote.InventarioApiService
import com.example.cappucare.model.MotivoSalida
import com.example.cappucare.model.Movimiento
import com.example.cappucare.model.MovimientoDetalle
import com.example.cappucare.model.TipoMovimiento
import com.example.cappucare.repository.MovimientoRepository
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class HistorialViewModelTest : StringSpec({

    val dispatcher = StandardTestDispatcher()

    val ingreso = MovimientoDetalle(
        Movimiento(id = 2, productoId = 5, usuarioId = 1, tipo = TipoMovimiento.INGRESO, cantidad = 10, fecha = 1_700_000_100_000L),
        productoNombre = "Guantes de nitrilo",
        usuarioNombre = "María González"
    )
    val venta = MovimientoDetalle(
        Movimiento(
            id = 1, productoId = 5, usuarioId = 3, tipo = TipoMovimiento.SALIDA,
            cantidad = 2, motivo = MotivoSalida.VENTA, fecha = 1_700_000_000_000L
        ),
        productoNombre = "Guantes de nitrilo",
        usuarioNombre = "Ana Rojas"
    )

    beforeTest { Dispatchers.setMain(dispatcher) }
    afterTest { Dispatchers.resetMain() }

    fun crear(api: InventarioApiService) = HistorialViewModel(MovimientoRepository(api))
    fun avanzar() = dispatcher.scheduler.advanceUntilIdle()

    "al crearse no consulta hasta que la pantalla llama a cargar" {
        val api = mockk<InventarioApiService>()
        val vm = crear(api)
        avanzar()

        vm.estado.value.movimientos shouldBe emptyList()
        coVerify(exactly = 0) { api.obtenerMovimientos() }
    }

    "cargar muestra los movimientos en el orden que entrega el servidor" {
        val api = mockk<InventarioApiService>()
        coEvery { api.obtenerMovimientos() } returns listOf(ingreso, venta)
        val vm = crear(api)

        vm.cargar()
        avanzar()

        vm.estado.value.movimientos shouldBe listOf(ingreso, venta)
        vm.estado.value.cargando shouldBe false
        vm.estado.value.error shouldBe null
    }

    "cargar muestra el estado de carga mientras espera al servidor" {
        val api = mockk<InventarioApiService>()
        coEvery { api.obtenerMovimientos() } coAnswers {
            delay(1_000)
            listOf(ingreso)
        }
        val vm = crear(api)

        vm.cargar()
        dispatcher.scheduler.runCurrent()
        vm.estado.value.cargando shouldBe true

        avanzar()
        vm.estado.value.cargando shouldBe false
    }

    "sin conexión informa el error" {
        val api = mockk<InventarioApiService>()
        coEvery { api.obtenerMovimientos() } throws IOException("sin red")
        val vm = crear(api)

        vm.cargar()
        avanzar()

        vm.estado.value.error shouldBe "No se pudo conectar con el servidor"
        vm.estado.value.movimientos shouldBe emptyList()
    }

    "un error del servidor muestra su mensaje" {
        val api = mockk<InventarioApiService>()
        coEvery { api.obtenerMovimientos() } throws HttpFalso.error(500, "Error interno")
        val vm = crear(api)

        vm.cargar()
        avanzar()

        vm.estado.value.error shouldBe "Error interno"
    }

    "si falla una actualización se conservan los movimientos ya mostrados" {
        val api = mockk<InventarioApiService>()
        coEvery { api.obtenerMovimientos() } returns listOf(venta)
        val vm = crear(api)
        vm.cargar()
        avanzar()

        coEvery { api.obtenerMovimientos() } throws IOException("sin red")
        vm.cargar()
        avanzar()

        vm.estado.value.movimientos shouldBe listOf(venta)
        vm.estado.value.error shouldBe "No se pudo conectar con el servidor"
    }

    "reintentar después de un error carga los movimientos y limpia el error" {
        val api = mockk<InventarioApiService>()
        coEvery { api.obtenerMovimientos() } throws IOException("sin red")
        val vm = crear(api)
        vm.cargar()
        avanzar()

        coEvery { api.obtenerMovimientos() } returns listOf(ingreso)
        vm.cargar()
        avanzar()

        vm.estado.value.error shouldBe null
        vm.estado.value.movimientos shouldBe listOf(ingreso)
    }
})