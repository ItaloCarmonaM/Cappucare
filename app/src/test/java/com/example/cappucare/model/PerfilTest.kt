package com.example.cappucare.model

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class PerfilTest : StringSpec({

    "Administrador y Encargado manejan productos, movimientos e historial" {
        listOf(Perfil.ADMINISTRADOR, Perfil.ENCARGADO).forEach { p ->
            p.puedeEditarProductos shouldBe true
            p.puedeRegistrarIngresos shouldBe true
            p.puedeRegistrarVentas shouldBe true
            p.puedeRegistrarMovimientos shouldBe true
            p.puedeVerHistorial shouldBe true
            p.soloVenta shouldBe false
        }
    }

    "solo el Administrador gestiona usuarios" {
        Perfil.entries.filter { it.puedeGestionarUsuarios } shouldBe listOf(Perfil.ADMINISTRADOR)
    }

    "el Vendedor solo registra salidas por venta" {
        val p = Perfil.VENDEDOR
        p.puedeRegistrarVentas shouldBe true
        p.soloVenta shouldBe true
        p.puedeRegistrarMovimientos shouldBe true
        p.puedeRegistrarIngresos shouldBe false
        p.puedeEditarProductos shouldBe false
        p.puedeVerHistorial shouldBe false
        p.puedeGestionarUsuarios shouldBe false
    }

    "el Consultor no puede modificar nada" {
        val p = Perfil.CONSULTOR
        p.puedeEditarProductos shouldBe false
        p.puedeRegistrarIngresos shouldBe false
        p.puedeRegistrarVentas shouldBe false
        p.puedeRegistrarMovimientos shouldBe false
        p.soloVenta shouldBe false
        p.puedeVerHistorial shouldBe false
        p.puedeGestionarUsuarios shouldBe false
    }
})