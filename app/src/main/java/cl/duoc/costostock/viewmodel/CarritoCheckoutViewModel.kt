package cl.duoc.costostock.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.costostock.data.network.RetrofitClient
import cl.duoc.costostock.data.network.VoucherApiService
import cl.duoc.costostock.data.network.VoucherNetwork
import cl.duoc.costostock.data.room.CostoStockDatabase
import cl.duoc.costostock.data.room.VoucherDao
import cl.duoc.costostock.data.room.VoucherEntity
import cl.duoc.costostock.model.CategoriaProducto
import cl.duoc.costostock.model.LoteOferta
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CarritoCheckoutUiState(
    val idReserva: String = "RES-2026-9912",
    val idLote: Long = 1L,
    val idProveedor: Long = 1L,
    val nombreProducto: String = "Pack Oferta CostoStock",
    val requiereMayorEdad: Boolean = false,
    val compradorNombre: String = "",
    val compradorCorreo: String = "",
    val compradorTelefono: String = "",
    val subtotalProductos: Int = 42980,
    val tiempoRestanteSegundos: Int = 600,
    val reservaExpirada: Boolean = false,
    val errorNombre: String? = null,
    val errorCorreo: String? = null,
    val errorTelefono: String? = null,
    val esFormularioValido: Boolean = false,
    val compraExitosa: Boolean = false,
    val estaCargando: Boolean = false,
    val mensajeError: String? = null
)

class CarritoCheckoutViewModel(
    private val api: VoucherApiService = RetrofitClient.voucherApi,
    private val iniciarTemporizador: Boolean = true
) : ViewModel() {

    private val _uiState = MutableStateFlow(CarritoCheckoutUiState())
    val uiState: StateFlow<CarritoCheckoutUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null

    init {
        if (iniciarTemporizador) iniciarTemporizadorReserva()
    }

    // Completa los datos del comprador con la sesión iniciada en ms-usuarios
    fun precargarComprador(nombre: String?, correo: String?) {
        if (!nombre.isNullOrBlank() && _uiState.value.compradorNombre.isBlank()) onNombreChanged(nombre)
        if (!correo.isNullOrBlank() && _uiState.value.compradorCorreo.isBlank()) onCorreoChanged(correo)
    }

    fun cargarDatosLote(lote: LoteOferta?) {
        if (lote != null) {
            val esAlcohol = lote.categoria == CategoriaProducto.BEBIDAS_ALCOHOLICAS
            _uiState.value = _uiState.value.copy(
                idLote = lote.idLote,
                idProveedor = lote.idProveedor,
                nombreProducto = lote.nombreProducto,
                subtotalProductos = lote.precioOfertaFinal,
                requiereMayorEdad = esAlcohol
            )
        }
    }

    fun iniciarTemporizadorReserva() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_uiState.value.tiempoRestanteSegundos > 0) {
                delay(1000L)
                val nuevoTiempo = _uiState.value.tiempoRestanteSegundos - 1
                _uiState.value = _uiState.value.copy(
                    tiempoRestanteSegundos = nuevoTiempo,
                    reservaExpirada = nuevoTiempo <= 0
                )
                if (nuevoTiempo <= 0) {
                    validarFormulario()
                    break
                }
            }
        }
    }

    fun onNombreChanged(nuevoNombre: String) {
        val error = validarNombre(nuevoNombre)
        _uiState.value = _uiState.value.copy(
            compradorNombre = nuevoNombre,
            errorNombre = error
        )
        validarFormulario()
    }

    fun onCorreoChanged(nuevoCorreo: String) {
        val error = validarCorreo(nuevoCorreo)
        _uiState.value = _uiState.value.copy(
            compradorCorreo = nuevoCorreo,
            errorCorreo = error
        )
        validarFormulario()
    }

    fun onTelefonoChanged(nuevoTelefono: String) {
        val error = validarTelefono(nuevoTelefono)
        _uiState.value = _uiState.value.copy(
            compradorTelefono = nuevoTelefono,
            errorTelefono = error
        )
        validarFormulario()
    }

    private fun validarNombre(nombre: String): String? {
        return if (nombre.trim().isEmpty()) "El nombre es obligatorio." else null
    }

    private fun validarCorreo(correo: String): String? {
        val regexCorreo = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,6}$".toRegex()
        return when {
            correo.trim().isEmpty() -> "El correo es obligatorio."
            !correo.matches(regexCorreo) -> "Formato de correo inválido."
            else -> null
        }
    }

    private fun validarTelefono(telefono: String): String? {
        val soloNumeros = "^[0-9]+$".toRegex()
        return when {
            telefono.trim().isEmpty() -> "El teléfono es obligatorio."
            !telefono.matches(soloNumeros) -> "El teléfono debe contener solo dígitos numéricos."
            telefono.length < 8 -> "Debe tener al menos 8 dígitos."
            else -> null
        }
    }

    private fun validarFormulario() {
        val state = _uiState.value
        val esValido = state.errorNombre == null && state.compradorNombre.trim().isNotEmpty() &&
                state.errorCorreo == null && validarCorreo(state.compradorCorreo) == null &&
                state.errorTelefono == null && validarTelefono(state.compradorTelefono) == null &&
                !state.reservaExpirada

        _uiState.value = _uiState.value.copy(esFormularioValido = esValido)
    }

    fun confirmarCompra(context: Context) =
        confirmarCompra(CostoStockDatabase.getDatabase(context).voucherDao())

    // POST /api/vouchers/generar en ms-transacciones y copia local en Room
    fun confirmarCompra(voucherDao: VoucherDao) {
        val state = _uiState.value
        if (!state.esFormularioValido || state.estaCargando) return

        _uiState.value = _uiState.value.copy(estaCargando = true, mensajeError = null)

        viewModelScope.launch {
            try {
                val peticionVoucher = VoucherNetwork(
                    idTransaccionPago = state.idReserva,
                    idLote = state.idLote,
                    idProveedor = state.idProveedor,
                    compradorNombre = state.compradorNombre,
                    compradorEmail = state.compradorCorreo,
                    cantidadUnidades = 1,
                    montoTotalPagado = state.subtotalProductos.toDouble(),
                    requiereVerificacionMayorEdad = state.requiereMayorEdad
                )

                val response = api.generarVoucher(peticionVoucher)

                if (response.isSuccessful && response.body() != null) {
                    val voucherRespuesta = response.body()!!

                    val entidadLocal = VoucherEntity(
                        id = voucherRespuesta.id ?: System.currentTimeMillis(),
                        codigoQr = voucherRespuesta.codigoQr,
                        idTransaccionPago = voucherRespuesta.idTransaccionPago,
                        idLote = voucherRespuesta.idLote,
                        idProveedor = voucherRespuesta.idProveedor,
                        compradorNombre = voucherRespuesta.compradorNombre,
                        compradorEmail = voucherRespuesta.compradorEmail,
                        cantidadUnidades = voucherRespuesta.cantidadUnidades,
                        montoTotalPagado = voucherRespuesta.montoTotalPagado,
                        kgCo2Evitado = voucherRespuesta.kgCo2Evitado,
                        requiereVerificacionMayorEdad = voucherRespuesta.requiereVerificacionMayorEdad,
                        estado = voucherRespuesta.estado,
                        fechaEmision = voucherRespuesta.fechaEmision ?: ""
                    )

                    voucherDao.insertarVoucher(entidadLocal)

                    _uiState.value = _uiState.value.copy(estaCargando = false, compraExitosa = true)
                } else {
                    val errorHttp = "Error Servidor (${response.code()}): ${response.errorBody()?.string()}"
                    Log.e("VOUCHER_API", errorHttp)
                    _uiState.value = _uiState.value.copy(estaCargando = false, mensajeError = errorHttp)
                }
            } catch (e: Exception) {
                val errorRed = "Falla Red: ${e.javaClass.simpleName} - ${e.message}"
                Log.e("VOUCHER_API", errorRed)
                _uiState.value = _uiState.value.copy(estaCargando = false, mensajeError = errorRed)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}