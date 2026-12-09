package com.example.cappucare.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

// Acceso a la tabla productos del dispositivo
@Dao
abstract class ProductoDao {

    @Query("SELECT * FROM productos ORDER BY nombre")
    abstract suspend fun obtenerTodos(): List<ProductoEntity>

    // Misma búsqueda que hace el microservicio: por nombre o código
    @Query(
        "SELECT * FROM productos " +
                "WHERE LOWER(nombre) LIKE '%' || LOWER(:texto) || '%' " +
                "OR LOWER(codigo) LIKE '%' || LOWER(:texto) || '%' " +
                "ORDER BY nombre"
    )
    abstract suspend fun buscar(texto: String): List<ProductoEntity>

    @Query("SELECT * FROM productos WHERE cantidad <= nivelMinimo ORDER BY cantidad")
    abstract suspend fun obtenerStockBajo(): List<ProductoEntity>

    // Inserta o reemplaza por id
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertarTodos(productos: List<ProductoEntity>)

    @Query("DELETE FROM productos WHERE id = :id")
    abstract suspend fun eliminar(id: Int)

    @Query("DELETE FROM productos")
    abstract suspend fun eliminarTodos()

    // Reemplaza todo el caché en una sola transacción (si algo falla, no queda a medias)
    @Transaction
    open suspend fun reemplazarTodos(productos: List<ProductoEntity>) {
        eliminarTodos()
        insertarTodos(productos)
    }
}