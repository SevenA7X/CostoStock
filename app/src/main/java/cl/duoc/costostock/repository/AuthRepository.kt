package cl.duoc.costostock.repository

import cl.duoc.costostock.network.LoginRequest
import cl.duoc.costostock.network.ProveedorDto
import cl.duoc.costostock.network.RegistroProveedorRequest
import cl.duoc.costostock.network.RegistroRequest
import cl.duoc.costostock.network.RetrofitClient
import cl.duoc.costostock.network.UsuarioDto
import cl.duoc.costostock.network.UsuariosApiService

// Sesión del usuario autenticado en ms-usuarios
data class Sesion(
    val idUsuario: Long,
    val nombre: String,
    val email: String,
    val esProveedor: Boolean,
    val idProveedor: Long? = null,
    val nombreComercio: String? = null,
    val estadoVerificacion: String? = null
) {
    val comercioValidado: Boolean get() = estadoVerificacion == "VALIDADO"

    companion object {
        fun de(dto: UsuarioDto) = Sesion(
            idUsuario = dto.id,
            nombre = dto.nombre?.takeIf { it.isNotBlank() } ?: dto.email.substringBefore("@"),
            email = dto.email,
            esProveedor = dto.rol.equals("PROVEEDOR", ignoreCase = true),
            idProveedor = dto.idProveedor,
            nombreComercio = dto.nombreComercio,
            estadoVerificacion = dto.estadoVerificacion
        )
    }
}

data class DatosComercio(
    val rut: String,
    val razonSocial: String,
    val nombreFantasia: String,
    val direccion: String,
    val telefono: String,
    val patente: String,
    val correo: String,
    val contrasena: String
)

interface AuthRepository {
    suspend fun login(email: String, contrasena: String): Resultado<Sesion>
    suspend fun registrar(nombre: String, email: String, contrasena: String): Resultado<Sesion>
    suspend fun registrarComercio(datos: DatosComercio): Resultado<ProveedorDto>
}

class AuthRepositoryRemoto(
    private val api: UsuariosApiService = RetrofitClient.usuariosApi
) : AuthRepository {

    override suspend fun login(email: String, contrasena: String): Resultado<Sesion> =
        llamarApi(SERVICIO) { api.login(LoginRequest(email.trim().lowercase(), contrasena)) }.mapear { Sesion.de(it) }

    override suspend fun registrar(nombre: String, email: String, contrasena: String): Resultado<Sesion> =
        llamarApi(SERVICIO) {
            api.registrar(RegistroRequest(nombre.trim(), email.trim().lowercase(), contrasena))
        }.mapear { Sesion.de(it) }

    override suspend fun registrarComercio(datos: DatosComercio): Resultado<ProveedorDto> =
        llamarApi(SERVICIO) {
            api.registrarComercio(
                RegistroProveedorRequest(
                    rutComercial = datos.rut.trim(),
                    razonSocial = datos.razonSocial.trim(),
                    nombreFantasia = datos.nombreFantasia.trim().ifBlank { datos.razonSocial.trim() },
                    direccionSucursal = datos.direccion.trim(),
                    telefono = datos.telefono.trim(),
                    patenteComercial = datos.patente.trim(),
                    email = datos.correo.trim().lowercase(),
                    password = datos.contrasena
                )
            )
        }

    companion object {
        const val SERVICIO = "ms-usuarios (puerto 8082)"
    }
}
