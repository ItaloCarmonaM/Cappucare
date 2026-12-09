package com.example.cappucare.model

// Lista de productos y de dónde salió: del servidor o del caché local (sin conexión)
data class ListadoProductos(
    val productos: List<Producto>,
    val desdeCache: Boolean = false
)