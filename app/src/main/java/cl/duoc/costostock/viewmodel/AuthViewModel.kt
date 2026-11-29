package cl.duoc.costostock.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.costostock.repository.AuthRepository
import cl.duoc.costostock.repository.AuthRepositoryRemoto
import cl.duoc.costostock.repository.DatosComercio
import cl.duoc.costostock.repository.Resultado
import cl.duoc.costostock.repository.Sesion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Destino después de un login exitoso
enum class DestinoLogin(val ruta: String) { CATALOGO("ofertas"), PANEL_PROVEEDOR("panel_proveedor") }

data class AuthUiState(
    val cargando: Boolean = false,
    val error: String? = null,
    val sesion: Sesion? = null,
    val destino: DestinoLogin? = null,          // se navega cuando no es null
    val registroExitoso: Boolean = false,
    val comercioRegistrado: Boolean = false,
    val estadoComercioRegistrado: String? = null
)

// Login y registro contra el microservicio propio ms-usuarios (8082)
class AuthViewModel(
    private val repositorio: AuthRepository = AuthRepositoryRemoto()
) : ViewModel() {

    companion object {
        private val REGEX_CORREO = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$".toRegex()
        const val LARGO_MINIMO_CONTRASENA = 3

        fun esCorreoValido(correo: String) = REGEX_CORREO.matches(correo.trim())

        // RUT chileno con dígito verificador (módulo 11). Acepta 76.123.456-0 o 761234560
        fun esRutValido(rut: String): Boolean {
            val limpio = rut.replace(".", "").replace("-", "").replace(" ", "").uppercase()
            if (limpio.length < 2) return false
            val cuerpo = limpio.dropLast(1)
            val dv = limpio.last()
            if (!cuerpo.all { it.isDigit() }) return false
            var suma = 0
            var factor = 2
            for (c in cuerpo.reversed()) {
                suma += (c - '0') * factor
                factor = if (factor == 7) 2 else factor + 1
            }
            val esperado = when (val r = 11 - (suma % 11)) {
                11 -> '0'
                10 -> 'K'
                else -> ('0' + r)
            }
            return dv == esperado
        }
    }

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    // ---------------- validaciones del formulario (antes estaban en las pantallas) ----------------

    fun validarLogin(email: String, contrasena: String): String? = when {
        email.isBlank() || contrasena.isBlank() -> "Debe ingresar Correo y Contraseña"
        contrasena.length < LARGO_MINIMO_CONTRASENA -> "La contraseña debe tener al menos 3 caracteres"
        else -> null
    }

    fun validarRegistro(email: String, contrasena: String, confirmacion: String): String? = when {
        email.isBlank() || contrasena.isBlank() || confirmacion.isBlank() -> "Todos los campos son Obligatorios"
        contrasena.length < LARGO_MINIMO_CONTRASENA -> "La contraseña debe tener al menos 3 caracteres"
        !esCorreoValido(email) -> "El formato de Email NO es válido"
        contrasena != confirmacion -> "Las contraseñas NO coinciden"
        else -> null
    }

    fun validarComercio(datos: DatosComercio): String? = when {
        datos.rut.isBlank() || datos.razonSocial.isBlank() || datos.correo.isBlank() || datos.contrasena.isBlank() ->
            "Por favor completa los campos obligatorios (RUT, Razón Social, Correo y Contraseña)."
        !esRutValido(datos.rut) -> "El RUT ingresado no es válido (revisa el dígito verificador)."
        !esCorreoValido(datos.correo) -> "El formato del correo no es válido."
        datos.contrasena.length < LARGO_MINIMO_CONTRASENA -> "La contraseña debe tener al menos 3 caracteres."
        else -> null
    }

    // ---------------- acciones ----------------

    fun login(email: String, contrasena: String) {
        val error = validarLogin(email, contrasena)
        if (error != null) {
            _uiState.update { it.copy(error = error) }
            return
        }
        lanzar(
            llamada = { repositorio.login(email, contrasena) },
            onExito = { sesion ->
                val destino = if (sesion.esProveedor) DestinoLogin.PANEL_PROVEEDOR else DestinoLogin.CATALOGO
                _uiState.update { it.copy(cargando = false, sesion = sesion, destino = destino) }
            }
        )
    }

    fun registrar(email: String, contrasena: String, confirmacion: String, nombre: String = "") {
        val error = validarRegistro(email, contrasena, confirmacion)
        if (error != null) {
            _uiState.update { it.copy(error = error) }
            return
        }
        lanzar(
            llamada = { repositorio.registrar(nombre, email, contrasena) },
            onExito = { _uiState.update { it.copy(cargando = false, registroExitoso = true) } }
        )
    }

    fun registrarComercio(datos: DatosComercio) {
        val error = validarComercio(datos)
        if (error != null) {
            _uiState.update { it.copy(error = error) }
            return
        }
        lanzar(
            llamada = { repositorio.registrarComercio(datos) },
            onExito = { proveedor ->
                _uiState.update {
                    it.copy(
                        cargando = false,
                        comercioRegistrado = true,
                        estadoComercioRegistrado = proveedor.estadoVerificacion
                    )
                }
            }
        )
    }

    // La pantalla avisa que ya navegó, para no volver a navegar al recomponer
    fun navegacionRealizada() = _uiState.update { it.copy(destino = null) }

    fun limpiarError() = _uiState.update { it.copy(error = null) }

    fun reiniciarFormularios() = _uiState.update {
        it.copy(error = null, registroExitoso = false, comercioRegistrado = false, estadoComercioRegistrado = null)
    }

    fun cerrarSesion() {
        _uiState.value = AuthUiState()
    }

    private fun <T> lanzar(llamada: suspend () -> Resultado<T>, onExito: (T) -> Unit) {
        if (_uiState.value.cargando) return
        _uiState.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            when (val r = llamada()) {
                is Resultado.Exito -> onExito(r.datos)
                is Resultado.Error -> _uiState.update { it.copy(cargando = false, error = r.mensaje) }
            }
        }
    }
}
