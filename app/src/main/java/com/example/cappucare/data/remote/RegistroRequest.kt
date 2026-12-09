package com.example.cappucare.data.remote

// Registro público: no lleva perfil, lo asigna el servidor
data class RegistroRequest(val nombre: String, val correo: String, val clave: String)