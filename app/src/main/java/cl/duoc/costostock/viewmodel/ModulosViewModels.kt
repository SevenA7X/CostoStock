package cl.duoc.costostock.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cl.duoc.costostock.data.network.RetrofitClient
import cl.duoc.costostock.data.network.VoucherApiService
import cl.duoc.costostock.data.network.VoucherNetwork
import cl.duoc.costostock.data.room.ImpactoDao
import cl.duoc.costostock.data.room.VoucherDao
import cl.duoc.costostock.data.room.VoucherEntity
import cl.duoc.costostock.model.CompradorLigero
import cl.duoc.costostock.model.EstadoVoucher
import cl.duoc.costostock.model.VoucherRetiro
import cl.duoc.costostock.repository.Resultado
import cl.duoc.costostock.repository.llamarApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Resultado de escanear un QR en el local del comercio
sealed class EstadoValidacion {
    data object Esperando : EstadoValidacion()
    data object Validando : EstadoValidacion()
    data class Entregado(val codigo: String, val unidades: Int, val requiereMayorEdad: Boolean) : EstadoValidacion()
    data class Rechazado(val motivo: String) : EstadoValidacion()
}

class VouchersViewModel(
    private val voucherDao: VoucherDao,
    private val api: VoucherApiService = RetrofitClient.voucherApi
) : ViewModel() {

    private val _validacion = MutableStateFlow<EstadoValidacion>(EstadoValidacion.Esperando)
    val validacion: StateFlow<EstadoValidacion> = _validacion.asStateFlow()
    private var ultimoCodigoProcesado: String? = null

    val vouchers: StateFlow<List<VoucherRetiro>> = voucherDao.obtenerTodosLosVouchers()
        .map { listaEntities ->
            listaEntities.map { entity ->
                VoucherRetiro(
                    idVoucher = entity.id,
                    codigoOrdenQR = entity.codigoQr,
                    idTransaccionPago = entity.idTransaccionPago,
                    comprador = CompradorLigero(
                        nombreCompleto = entity.compradorNombre,
                        correoElectronico = entity.compradorEmail,
                        telefonoContacto = "+56900000000"
                    ),
                    idLote = entity.idLote,
                    nombreProducto = "Lote #${entity.idLote}",
                    cantidadUnidades = entity.cantidadUnidades,
                    subtotalPagado = entity.montoTotalPagado.toInt(),
                    comisionPagada = 0,
                    montoTotalPagado = entity.montoTotalPagado.toInt(),
                    idProveedor = entity.idProveedor,
                    nombreComercio = "Proveedor #${entity.idProveedor}",
                    direccionExactaRetiro = "Pendiente de definir",
                    coordenadasGpsRetiro = "0.0,0.0",
                    horarioValidoRetiro = "09:00 - 18:00",
                    kgCo2Evitado = entity.kgCo2Evitado,
                    requiereVerificacionMayorEdad = entity.requiereVerificacionMayorEdad,
                    estadoVoucher = if (entity.estado == "PENDIENTE") EstadoVoucher.PAGADO_LISTO_RETIRO else EstadoVoucher.ENTREGADO,
                    fechaEmisionMillis = System.currentTimeMillis()
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // RF-17: Descarga el historial desde MS-Transacciones (Puerto 8081) y sincroniza con Room
    fun sincronizarHistorialVouchers() {
        viewModelScope.launch {
            try {
                val response = api.obtenerHistorialVouchers()
                if (response.isSuccessful && response.body() != null) {
                    val entidades = response.body()!!.map { aEntidad(it) }
                    if (entidades.isNotEmpty()) {
                        voucherDao.limpiarHistorial()
                        voucherDao.insertarVouchers(entidades)
                    }
                    Log.d("VOUCHER_SYNC", "Historial sincronizado: ${entidades.size} vouchers")
                }
            } catch (e: Exception) {
                Log.e("VOUCHER_SYNC", "Modo offline activo: ${e.message}")
            }
        }
    }

    fun guardarVoucherExitoso(voucher: VoucherEntity) {
        viewModelScope.launch {
            voucherDao.insertarVoucher(voucher)
        }
    }

    // POST /api/vouchers/validar?codigoQr=...&idProveedor=... en ms-transacciones:
    // valida que el voucher exista, sea de este comercio y no esté entregado/cancelado, y lo marca ENTREGADO.
    fun validarYEntregarVoucher(codigoQR: String, idProveedor: Long?, onExito: () -> Unit = {}) {
        val codigo = codigoQR.trim()
        if (codigo.isEmpty() || codigo == ultimoCodigoProcesado || _validacion.value is EstadoValidacion.Validando) return
        if (idProveedor == null) {
            _validacion.value = EstadoValidacion.Rechazado("Inicia sesión con una cuenta de comercio")
            return
        }
        ultimoCodigoProcesado = codigo
        _validacion.value = EstadoValidacion.Validando
        viewModelScope.launch {
            when (val r = llamarApi(SERVICIO) { api.validarVoucher(codigo, idProveedor) }) {
                is Resultado.Exito -> {
                    voucherDao.insertarVoucher(aEntidad(r.datos))
                    _validacion.value = EstadoValidacion.Entregado(
                        r.datos.codigoQr, r.datos.cantidadUnidades, r.datos.requiereVerificacionMayorEdad
                    )
                    onExito()
                }
                is Resultado.Error -> _validacion.value = EstadoValidacion.Rechazado(r.mensaje)
            }
        }
    }

    fun reiniciarValidacion() {
        ultimoCodigoProcesado = null
        _validacion.value = EstadoValidacion.Esperando
    }

    private fun aEntidad(dto: VoucherNetwork) = VoucherEntity(
        id = dto.id ?: System.currentTimeMillis(),
        codigoQr = dto.codigoQr,
        idTransaccionPago = dto.idTransaccionPago,
        idLote = dto.idLote,
        idProveedor = dto.idProveedor,
        compradorNombre = dto.compradorNombre,
        compradorEmail = dto.compradorEmail,
        cantidadUnidades = dto.cantidadUnidades,
        montoTotalPagado = dto.montoTotalPagado,
        kgCo2Evitado = dto.kgCo2Evitado,
        requiereVerificacionMayorEdad = dto.requiereVerificacionMayorEdad,
        estado = dto.estado,
        fechaEmision = dto.fechaEmision ?: ""
    )

    companion object {
        const val SERVICIO = "ms-transacciones (puerto 8081)"
    }
}

class ImpactoViewModel(voucherDao: VoucherDao) : ViewModel() {
    val estado: StateFlow<ImpactoUiState> = voucherDao.obtenerTodosLosVouchers()
        .map { vouchers -> calcularImpacto(vouchers) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ImpactoUiState())
}

class ModulosViewModelFactory(
    private val voucherDao: VoucherDao,
    private val impactoDao: ImpactoDao
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(VouchersViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return VouchersViewModel(voucherDao) as T
        }
        if (modelClass.isAssignableFrom(ImpactoViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ImpactoViewModel(voucherDao) as T
        }
        throw IllegalArgumentException("Clase ViewModel desconocida")
    }
}