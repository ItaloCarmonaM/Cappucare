package com.example.cappucare.viewmodel

import com.example.cappucare.model.Perfil
import com.example.cappucare.model.Usuario
import com.example.cappucare.navigation.NavigationEvent
import com.example.cappucare.navigation.Screen
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest : StringSpec({

    val dispatcher = StandardTestDispatcher()

    beforeTest {
        Dispatchers.setMain(dispatcher)
        Sesion.cerrar()
    }
    afterTest {
        Dispatchers.resetMain()
        Sesion.cerrar()
    }

    // Ejecuta la acción y devuelve los eventos de navegación emitidos
    fun eventosDe(vm: MainViewModel, accion: () -> Unit): List<NavigationEvent> {
        val eventos = mutableListOf<NavigationEvent>()
        val job = CoroutineScope(dispatcher).launch { vm.navigationEvents.toList(eventos) }
        dispatcher.scheduler.runCurrent() // la colección empieza antes de emitir
        accion()
        dispatcher.scheduler.advanceUntilIdle()
        job.cancel()
        return eventos
    }

    "navigateTo emite el evento con la ruta y sus opciones" {
        val vm = MainViewModel()

        val eventos = eventosDe(vm) {
            vm.navigateTo(Screen.Usuarios, popUpToRoute = Screen.Productos, singleTop = true)
        }

        eventos shouldBe listOf(
            NavigationEvent.NavigateTo(Screen.Usuarios, Screen.Productos, inclusive = false, singleTop = true)
        )
    }

    "navigateBack emite PopBackStack" {
        val vm = MainViewModel()

        eventosDe(vm) { vm.navigateBack() } shouldBe listOf(NavigationEvent.PopBackStack)
    }

    "navigateUp emite NavigateUp" {
        val vm = MainViewModel()

        eventosDe(vm) { vm.navigateUp() } shouldBe listOf(NavigationEvent.NavigateUp)
    }

    "cerrarSesion limpia la sesión y vuelve al login limpiando la pila" {
        Sesion.iniciar(Usuario(1, "Admin", "admin@cappucare.cl", Perfil.ADMINISTRADOR))
        val vm = MainViewModel()

        val eventos = eventosDe(vm) { vm.cerrarSesion() }

        Sesion.usuario shouldBe null
        eventos shouldBe listOf(
            NavigationEvent.NavigateTo(Screen.Login, Screen.Productos, inclusive = true, singleTop = false)
        )
    }
})