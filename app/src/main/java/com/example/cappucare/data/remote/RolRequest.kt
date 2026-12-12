package com.example.cappucare.data.remote

import com.example.cappucare.model.Perfil

// Cuerpo para cambiar solo el rol de un usuario (solo Administrador)
data class RolRequest(val perfil: Perfil)