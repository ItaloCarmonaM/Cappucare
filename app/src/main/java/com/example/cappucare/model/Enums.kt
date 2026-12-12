package com.example.cappucare.model

enum class Perfil(
    val puedeEditarProductos: Boolean,      // crear, editar y eliminar productos
    val puedeRegistrarIngresos: Boolean,    // ingresos y salidas de cualquier motivo
    val puedeRegistrarVentas: Boolean,      // salidas por venta
    val puedeVerHistorial: Boolean,
    val puedeGestionarUsuarios: Boolean
) {
    ADMINISTRADOR(true, true, true, true, true),
    ENCARGADO(true, true, true, true, false),
    VENDEDOR(false, false, true, false, false),
    CONSULTOR(false, false, false, false, false);

    // Puede abrir el formulario de movimientos
    val puedeRegistrarMovimientos: Boolean
        get() = puedeRegistrarIngresos || puedeRegistrarVentas

    // Solo puede registrar salidas por venta
    val soloVenta: Boolean
        get() = puedeRegistrarVentas && !puedeRegistrarIngresos
}
// Tipo de movimiento que modifica las existencias
enum class TipoMovimiento { INGRESO, SALIDA }

enum class MotivoSalida {
    VENTA,                // Producto vendido a un cliente
    PRODUCTO_VENCIDO,     // Retirado por fecha de vencimiento
    PRODUCTO_DANADO,      // Retirado por daño o mal estado
    CORRECCION_STOCK      // Corrección por diferencia entre lo registrado y lo real
}

// Estado del producto según sus existencias
enum class EstadoProducto { DISPONIBLE, STOCK_BAJO, AGOTADO }