package com.example.cappucare.repository

import com.example.cappucare.data.local.ProductoDao
import com.example.cappucare.data.local.ProductoEntity
import com.example.cappucare.data.local.aEntidad
import com.example.cappucare.data.local.aModelo
import com.example.cappucare.data.remote.ApiException
import com.example.cappucare.data.remote.InventarioApiService
import com.example.cappucare.data.remote.llamarApi
import com.example.cappucare.model.ListadoProductos
import com.example.cappucare.model.Producto
import kotlinx.coroutines.CancellationException

// Acceso a los productos: el servidor es la fuente de verdad y Room es una copia para ver sin conexión
class ProductoRepository(
    private val api: InventarioApiService,
    private val dao: ProductoDao
) {

    // Lista completa: reemplaza todo el caché con lo que entrega el servidor
    suspend fun obtenerTodos(): Result<ListadoProductos> = conCache(
        remoto = { api.obtenerProductos() },
        guardar = { dao.reemplazarTodos(it.map(Producto::aEntidad)) },
        local = { dao.obtenerTodos() }
    )

    suspend fun buscar(texto: String): Result<ListadoProductos> {
        val limpio = texto.trim()
        return conCache(
            remoto = { api.obtenerProductos(limpio) },
            guardar = { dao.insertarTodos(it.map(Producto::aEntidad)) },
            local = { dao.buscar(limpio) }
        )
    }

    suspend fun obtenerStockBajo(): Result<ListadoProductos> = conCache(
        remoto = { api.obtenerStockBajo() },
        guardar = { dao.insertarTodos(it.map(Producto::aEntidad)) },
        local = { dao.obtenerStockBajo() }
    )

    // El detalle y las escrituras no usan el caché para responder: necesitan al servidor.
    // Solo mantienen la copia local al día cuando salen bien
    suspend fun obtenerPorId(id: Int): Result<Producto> =
        llamarApi { api.obtenerProducto(id) }.also { r ->
            r.getOrNull()?.let { guardarEnCache { dao.insertarTodos(listOf(it.aEntidad())) } }
        }

    // Error 409 si el código ya está en uso (RN1)
    suspend fun crear(producto: Producto): Result<Producto> =
        llamarApi { api.crearProducto(producto) }.also { r ->
            r.getOrNull()?.let { guardarEnCache { dao.insertarTodos(listOf(it.aEntidad())) } }
        }

    suspend fun actualizar(producto: Producto): Result<Producto> =
        llamarApi { api.actualizarProducto(producto.id, producto) }.also { r ->
            r.getOrNull()?.let { guardarEnCache { dao.insertarTodos(listOf(it.aEntidad())) } }
        }

    // Error 409 si el producto tiene movimientos registrados
    suspend fun eliminar(id: Int): Result<Unit> =
        llamarApi { api.eliminarProducto(id) }.also { r ->
            if (r.isSuccess) guardarEnCache { dao.eliminar(id) }
        }

    // Intenta el servidor; si no hay conexión y existe caché, entrega el caché
    private suspend fun conCache(
        remoto: suspend () -> List<Producto>,
        guardar: suspend (List<Producto>) -> Unit,
        local: suspend () -> List<ProductoEntity>
    ): Result<ListadoProductos> {
        val resultado = llamarApi(remoto)

        resultado.getOrNull()?.let { lista ->
            guardarEnCache { guardar(lista) }
            return Result.success(ListadoProductos(lista))
        }

        val error = resultado.exceptionOrNull() ?: IllegalStateException("Respuesta vacía")
        // Solo la falta de conexión (código 0) usa el caché; un error del servidor se informa tal cual
        if (error is ApiException && error.codigo == 0) {
            val cache = local().map(ProductoEntity::aModelo)
            if (cache.isNotEmpty()) return Result.success(ListadoProductos(cache, desdeCache = true))
        }
        return Result.failure(error)
    }

    // Un fallo del caché no debe romper la pantalla: la respuesta del servidor ya es válida
    private suspend fun guardarEnCache(bloque: suspend () -> Unit) {
        try {
            bloque()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Se ignora: la próxima consulta volverá a guardar los datos
        }
    }
}