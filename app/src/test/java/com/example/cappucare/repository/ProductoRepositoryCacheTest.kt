package com.example.cappucare.repository

import com.example.cappucare.HttpFalso
import com.example.cappucare.data.local.ProductoDao
import com.example.cappucare.data.local.aEntidad
import com.example.cappucare.data.remote.ApiException
import com.example.cappucare.data.remote.InventarioApiService
import com.example.cappucare.model.Producto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException

// El servidor es la fuente de verdad; Room solo se usa cuando no hay conexión
class ProductoRepositoryCacheTest : StringSpec({

    val guantes = Producto(
        id = 1, codigo = "MED-001", nombre = "Guantes", descripcion = "", categoria = "Protección",
        cantidad = 20, unidadMedida = "caja", nivelMinimo = 5, ubicacion = "Bodega A"
    )
    val termometro = guantes.copy(id = 2, codigo = "MED-006", nombre = "Termómetro")

    "con conexión entrega los datos del servidor y reemplaza el caché" {
        val api = mockk<InventarioApiService>()
        val dao = mockk<ProductoDao>(relaxed = true)
        coEvery { api.obtenerProductos(null) } returns listOf(guantes, termometro)

        val resultado = ProductoRepository(api, dao).obtenerTodos()

        resultado.getOrNull()?.productos shouldBe listOf(guantes, termometro)
        resultado.getOrNull()?.desdeCache shouldBe false
        coVerify(exactly = 1) { dao.reemplazarTodos(listOf(guantes.aEntidad(), termometro.aEntidad())) }
    }

    "sin conexión entrega el caché y lo marca como tal" {
        val api = mockk<InventarioApiService>()
        val dao = mockk<ProductoDao>()
        coEvery { api.obtenerProductos(null) } throws IOException("sin red")
        coEvery { dao.obtenerTodos() } returns listOf(guantes.aEntidad())

        val resultado = ProductoRepository(api, dao).obtenerTodos()

        resultado.getOrNull()?.productos shouldBe listOf(guantes)
        resultado.getOrNull()?.desdeCache shouldBe true
    }

    "sin conexión y con el caché vacío devuelve el error de conexión" {
        val api = mockk<InventarioApiService>()
        val dao = mockk<ProductoDao>()
        coEvery { api.obtenerProductos(null) } throws IOException("sin red")
        coEvery { dao.obtenerTodos() } returns emptyList()

        val resultado = ProductoRepository(api, dao).obtenerTodos()

        resultado.isFailure shouldBe true
        (resultado.exceptionOrNull() as ApiException).codigo shouldBe 0
    }

    "un error del servidor se informa y no usa el caché" {
        val api = mockk<InventarioApiService>()
        val dao = mockk<ProductoDao>(relaxed = true)
        coEvery { api.obtenerProductos(null) } throws HttpFalso.error(500, "Error interno")

        val resultado = ProductoRepository(api, dao).obtenerTodos()

        (resultado.exceptionOrNull() as ApiException).codigo shouldBe 500
        coVerify(exactly = 0) { dao.obtenerTodos() }
    }

    "buscar sin conexión consulta el caché con el texto limpio" {
        val api = mockk<InventarioApiService>()
        val dao = mockk<ProductoDao>()
        coEvery { api.obtenerProductos("termo") } throws IOException("sin red")
        coEvery { dao.buscar("termo") } returns listOf(termometro.aEntidad())

        val resultado = ProductoRepository(api, dao).buscar("  termo ")

        resultado.getOrNull()?.productos shouldBe listOf(termometro)
        resultado.getOrNull()?.desdeCache shouldBe true
    }

    "stock bajo sin conexión usa la consulta de stock bajo del caché" {
        val api = mockk<InventarioApiService>()
        val dao = mockk<ProductoDao>()
        coEvery { api.obtenerStockBajo() } throws IOException("sin red")
        coEvery { dao.obtenerStockBajo() } returns listOf(termometro.aEntidad())

        val resultado = ProductoRepository(api, dao).obtenerStockBajo()

        resultado.getOrNull()?.productos shouldBe listOf(termometro)
    }

    "si falla el guardado en Room la respuesta del servidor igual se entrega" {
        val api = mockk<InventarioApiService>()
        val dao = mockk<ProductoDao>()
        coEvery { api.obtenerProductos(null) } returns listOf(guantes)
        coEvery { dao.reemplazarTodos(any()) } throws RuntimeException("disco lleno")

        val resultado = ProductoRepository(api, dao).obtenerTodos()

        resultado.getOrNull()?.productos shouldBe listOf(guantes)
    }

    "eliminar con éxito borra también la copia local" {
        val api = mockk<InventarioApiService>()
        val dao = mockk<ProductoDao>(relaxed = true)
        coEvery { api.eliminarProducto(1) } returns Unit

        ProductoRepository(api, dao).eliminar(1).isSuccess shouldBe true

        coVerify(exactly = 1) { dao.eliminar(1) }
    }

    "si el servidor rechaza eliminar (409) la copia local se conserva" {
        val api = mockk<InventarioApiService>()
        val dao = mockk<ProductoDao>(relaxed = true)
        coEvery { api.eliminarProducto(1) } throws HttpFalso.error(409, "No se puede eliminar un producto con movimientos")

        ProductoRepository(api, dao).eliminar(1).isFailure shouldBe true

        coVerify(exactly = 0) { dao.eliminar(any()) }
    }

    "crear guarda el producto devuelto por el servidor en el caché" {
        val api = mockk<InventarioApiService>()
        val dao = mockk<ProductoDao>(relaxed = true)
        coEvery { api.crearProducto(any()) } returns guantes

        ProductoRepository(api, dao).crear(guantes.copy(id = 0))

        coVerify(exactly = 1) { dao.insertarTodos(listOf(guantes.aEntidad())) }
    }
})