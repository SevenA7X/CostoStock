package cl.duoc.costostock.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cl.duoc.costostock.data.network.RetrofitClient
import cl.duoc.costostock.data.room.ImpactoDao
import cl.duoc.costostock.data.room.VoucherDao
import cl.duoc.costostock.data.room.VoucherEntity
import cl.duoc.costostock.model.CompradorLigero
import cl.duoc.costostock.model.EstadoVoucher
import cl.duoc.costostock.model.ResumenImpactoMetricas
import cl.duoc.costostock.model.VoucherRetiro
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class VouchersViewModel(private val voucherDao: VoucherDao) : ViewModel() {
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
                val response = RetrofitClient.voucherApi.obtenerHistorialVouchers()
                if (response.isSuccessful && response.body() != null) {
                    val entidades = response.body()!!.map { dto ->
                        VoucherEntity(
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
                    }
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

    fun validarYEntregarVoucher(codigoQR: String, onExito: () -> Unit) {
        viewModelScope.launch {
            val voucherEncontrado = vouchers.value.find { it.codigoOrdenQR == codigoQR }
            if (voucherEncontrado != null) {
                onExito()
            }
        }
    }
}

class ImpactoViewModel(private val voucherDao: VoucherDao) : ViewModel() {
    companion object {
        const val KG_CO2_POR_ARBOL = 21.0
    }

    val metricas: StateFlow<ResumenImpactoMetricas?> = voucherDao.obtenerTodosLosVouchers()
        .map { listaEntities ->
            val totalCo2 = listaEntities.sumOf { it.kgCo2Evitado }
            val totalLotes = listaEntities.size

            ResumenImpactoMetricas(
                totalKgCo2Evitado = totalCo2,
                equivalenciaArbolesPlantados = (totalCo2 / KG_CO2_POR_ARBOL).roundToInt(),
                totalLotesVendidosOComprados = totalLotes,
                montoLiquidoTotalAcumulado = listaEntities.sumOf { it.montoTotalPagado }.toInt()
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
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