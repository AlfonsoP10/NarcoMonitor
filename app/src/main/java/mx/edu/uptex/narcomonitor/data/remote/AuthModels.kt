package mx.edu.uptex.narcomonitor.data.remote

import com.google.gson.annotations.SerializedName

// Credenciales enviadas al servidor
data class LoginRequest(
    @SerializedName("correo")
    val correo: String,

    @SerializedName("password")
    val password: String
)

// Respuesta del inicio de sesión
data class LoginResponse(
    @SerializedName("token")
    val token: String?
)

// Datos para registrar una cuenta
data class RegisterRequest(
    @SerializedName("nombre")
    val nombre: String,

    @SerializedName("correo")
    val correo: String,

    @SerializedName("password")
    val password: String
)

// Errores devueltos por la API
data class AuthErrorResponse(
    @SerializedName("error")
    val error: String?
)
