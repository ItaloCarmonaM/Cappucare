package com.example.cappucare.viewmodel

import com.example.cappucare.model.Perfil
import com.example.cappucare.model.Usuario
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SesionTest : StringSpec({

    val admin = Usuario(1, "Admin", "admin@cappucare.cl", Perfil.ADMINISTRADOR)
    val vendedor = Usuario(3, "Ana Rojas", "ana@cappucare.cl", Perfil.VENDEDOR)

    beforeTest { Sesion.cerrar() }
    afterTest { Sesion.cerrar() }

    "sin sesión no hay usuario y se usa el perfil de menos permisos" {
        Sesion.usuario shouldBe null
        Sesion.perfil shouldBe Perfil.CONSULTOR
        Sesion.perfil.puedeGestionarUsuarios shouldBe false
    }

    "iniciar guarda el usuario y su perfil" {
        Sesion.iniciar(admin)

        Sesion.usuario shouldBe admin
        Sesion.perfil shouldBe Perfil.ADMINISTRADOR
        Sesion.perfil.puedeGestionarUsuarios shouldBe true
    }

    "iniciar con otro usuario reemplaza al anterior" {
        Sesion.iniciar(admin)
        Sesion.iniciar(vendedor)

        Sesion.perfil shouldBe Perfil.VENDEDOR
        Sesion.perfil.soloVenta shouldBe true
    }

    "cerrar deja la sesión vacía" {
        Sesion.iniciar(admin)
        Sesion.cerrar()

        Sesion.usuario shouldBe null
        Sesion.perfil shouldBe Perfil.CONSULTOR
    }

    "usuarioFlow refleja el inicio y el cierre de sesión" {
        Sesion.usuarioFlow.value shouldBe null
        Sesion.iniciar(admin)
        Sesion.usuarioFlow.value shouldBe admin
        Sesion.cerrar()
        Sesion.usuarioFlow.value shouldBe null
    }
})