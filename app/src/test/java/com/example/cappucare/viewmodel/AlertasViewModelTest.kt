package com.example.cappucare.viewmodel

import com.example.cappucare.HttpFalso
import com.example.cappucare.data.local.ProductoDao
import com.example.cappucare.data.local.aEntidad
import com.example.cappucare.data.remote.InventarioApiService
import com.example.cappucare.model.Producto
import com.example.cappucare.repository.ProductoRepository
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
class AlertasViewModelTest : StringSpec({

    val dispatcher = StandardTestDispatcher()

    fun producto(id: Int, nombre: String, cantidad: Int) = Producto(
        id = id, codigo = "MED-00$id", nombre = nombre, descripcion = "", categoria = "Protección",
        cantidad = cantidad, unidadMedida = "caja", nivelMinimo = 5, ubicacion = "Bodega A"
    )

    val stockBajo = producto(1, "Guantes de nitrilo", cantidad = 3)
    val agotado = producto(2, "Termómetro digital", cantidad = 0)

    beforeTest { Dispatchers.setMain(dispatcher) }
    afterTest { Dispatchers.resetMain() }

    fun crear(api: InventarioApiService, dao: ProductoDao = mockk(relaxed = true)) =
        AlertasViewModel(ProductoRepository(api, dao))
    fun avanzar() = dispatcher.scheduler.advanceUntilIdle()

    "al crearse no consulta hasta que la pantalla llama a cargar" {
        val api = mockk<InventarioApiService>()
        val vm = crear(api)
        avanzar()

        vm.estado.value.productos shouldBe emptyList()
        coVerify(exactly = 0) { api.obtenerStockBajo() }
    }

    "cargar muestra los productos en alerta del servidor" {
        val api = mockk<InventarioApiService>()
        coEvery { api.obtenerStockBajo() } returns listOf(stockBajo, agotado)
        val vm = crear(api)

        vm.cargar()
        avanzar()

        vm.estado.value.productos shouldBe listOf(stockBajo, agotado)
        vm.estado.value.desdeCache shouldBe false
        vm.estado.value.cargando shouldBe false
        vm.estado.value.error shouldBe null
    }

    "cargar muestra el estado de carga mientras espera al servidor" {
        val api = mockk<InventarioApiService>()
        coEvery { api.obtenerStockBajo() } coAnswers {
            delay(1_000)
            listOf(stockBajo)
        }
        val vm = crear(api)

        vm.cargar()
        dispatcher.scheduler.runCurrent()
        vm.estado.value.cargando shouldBe true

        avanzar()
        vm.estado.value.cargando shouldBe false
    }

    "sin conexión y sin datos guardados informa el error" {
        val api = mockk<InventarioApiService>()
        coEvery { api.obtenerStockBajo() } throws IOException("sin red")
        val vm = crear(api)

        vm.cargar()
        avanzar()

        vm.estado.value.error shouldBe "No se pudo conectar con el servidor"
        vm.estado.value.productos shouldBe emptyList()
    }

    "sin conexión con datos guardados los muestra y lo indica" {
        val api = mockk<InventarioApiService>()
        val dao = mockk<ProductoDao>(relaxed = true)
        coEvery { api.obtenerStockBajo() } throws IOException("sin red")
        coEvery { dao.obtenerStockBajo() } returns listOf(agotado.aEntidad())
        val vm = crear(api, dao)

        vm.cargar()
        avanzar()

        vm.estado.value.productos shouldBe listOf(agotado)
        vm.estado.value.desdeCache shouldBe true
        vm.estado.value.error shouldBe null
    }

    "un error del servidor muestra su mensaje" {
        val api = mockk<InventarioApiService>()
        coEvery { api.obtenerStockBajo() } throws HttpFalso.error(500, "Error interno")
        val vm = crear(api)

        vm.cargar()
        avanzar()

        vm.estado.value.error shouldBe "Error interno"
    }

    "si falla una actualización se conservan los productos ya mostrados" {
        val api = mockk<InventarioApiService>()
        coEvery { api.obtenerStockBajo() } returns listOf(stockBajo)
        val vm = crear(api)
        vm.cargar()
        avanzar()

        coEvery { api.obtenerStockBajo() } throws HttpFalso.error(500, "Error interno")
        vm.cargar()
        avanzar()

        vm.estado.value.productos shouldBe listOf(stockBajo)
        vm.estado.value.error shouldBe "Error interno"
    }

    "reintentar después de un error carga los productos y limpia el error" {
        val api = mockk<InventarioApiService>()
        coEvery { api.obtenerStockBajo() } throws HttpFalso.error(500, "Error interno")
        val vm = crear(api)
        vm.cargar()
        avanzar()

        coEvery { api.obtenerStockBajo() } returns listOf(agotado)
        vm.cargar()
        avanzar()

        vm.estado.value.error shouldBe null
        vm.estado.value.productos shouldBe listOf(agotado)
    }
})