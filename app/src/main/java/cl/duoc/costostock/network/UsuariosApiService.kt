package cl.duoc.costostock.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

// ============================================================================
// Microservicio propio ms-usuarios (Spring Boot, puerto 8082)
// LoginScreen, RegistroScreen y RegistroProveedorScreen
// ============================================================================

data class LoginRequest(val email: String, val password: String)

data class RegistroRequest(val nombre: String, val email: String, val password: String)

data class RegistroProveedorRequest(
    val rutComercial: String,
    val razonSocial: String,
    val nombreFantasia: String,
    val direccionSucursal: String,
    val telefono: String,
    val patenteComercial: String,
    val email: String,
    val password: String
)

// Respuesta de /api/auth/login y /api/auth/registro
data class UsuarioDto(
    val id: Long,
    val nombre: String?,
    val email: String,
    val rol: String,                    // COMPRADOR o PROVEEDOR
    val activo: Boolean,
    val idProveedor: Long?,
    val nombreComercio: String?,
    val estadoVerificacion: String?     // PENDIENTE, VALIDADO o RECHAZADO
)

// Respuesta de /api/proveedores/registro
data class ProveedorDto(
    val id: Long,
    val idUsuario: Long,
    val rutComercial: String,
    val razonSocial: String,
    val nombreFantasia: String?,
    val correo: String,
    val estadoVerificacion: String,
    val validadoPorAdminWeb: Boolean
)

interface UsuariosApiService {
    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): Response<UsuarioDto>

    @POST("api/auth/registro")
    suspend fun registrar(@Body body: RegistroRequest): Response<UsuarioDto>

    @POST("api/proveedores/registro")
    suspend fun registrarComercio(@Body body: RegistroProveedorRequest): Response<ProveedorDto>
}
