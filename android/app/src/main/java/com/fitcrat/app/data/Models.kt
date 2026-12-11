package com.fitcrat.app.data

import kotlinx.serialization.Serializable

// Modelos da API FitCrat (api/src/routes/*). Todas as respostas vêm no envelope { data, error }.

@Serializable
data class Envelope<T>(val data: T? = null)

@Serializable
data class User(
    val id: String,
    val email: String,
    val name: String? = null,
    val avatar_url: String? = null,
    val bio: String? = null,
    val onboarding_completed: Boolean? = null,
)

@Serializable
data class Session(val access_token: String, val refresh_token: String)

@Serializable
data class AuthData(val user: User, val session: Session)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class RegisterRequest(val email: String, val password: String, val name: String? = null)

@Serializable
data class GoogleRequest(val id_token: String)

@Serializable
data class UpdateMeRequest(val onboarding_completed: Boolean)
