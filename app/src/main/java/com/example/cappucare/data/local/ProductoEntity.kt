package com.example.cappucare.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.cappucare.model.Producto

// Copia local de un producto (tabla productos). El id es el que asigna el servidor
@Entity(tableName = "productos")
data class ProductoEntity(
    @PrimaryKey val id: Int,
    val codigo: String,
    val nombre: String,
    val descripcion: String,
    val categoria: String,
    val cantidad: Int,
    val unidadMedida: String,
    val nivelMinimo: Int,
    val ubicacion: String
)

fun Producto.aEntidad() = ProductoEntity(
    id, codigo, nombre, descripcion, categoria, cantidad, unidadMedida, nivelMinimo, ubicacion
)

fun ProductoEntity.aModelo() = Producto(
    id, codigo, nombre, descripcion, categoria, cantidad, unidadMedida, nivelMinimo, ubicacion
)