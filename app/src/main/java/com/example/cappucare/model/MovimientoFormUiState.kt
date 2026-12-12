package com.example.cappucare.model

// Estado del formulario de movimiento
data class MovimientoFormUiState(
    val productos: List<Producto> = emptyList(),
    val producto: Producto? = null,
    val tipo: TipoMovimiento = TipoMovimiento.INGRESO,
    val cantidad: String = "",
    val motivo: MotivoSalida? = null,
    val soloVenta: Boolean = false,
    val sinPermiso: Boolean = false,
    val cargando: Boolean = false,       // Cargando la lista de productos
    val errorCarga: String? = null,      // No se pudo cargar la lista de productos
    val guardando: Boolean = false,
    val errorGeneral: String? = null,    // Error al registrar el movimiento
    val errores: MovimientoFormErrores = MovimientoFormErrores()
)

data class MovimientoFormErrores(
    val producto: String? = null,
    val cantidad: String? = null,
    val motivo: String? = null
) {
    fun hayErrores(): Boolean = listOf(producto, cantidad, motivo).any { it != null }
}
