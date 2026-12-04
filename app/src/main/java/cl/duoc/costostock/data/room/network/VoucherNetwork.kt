package cl.duoc.costostock.data.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

data class VoucherNetwork(
    val id: Long? = null,
    val codigoQr: String = "",
    val idTransaccionPago: String = "",
    val idLote: Long = 0L,
    val idProveedor: Long = 0L,
    val compradorNombre: String = "",
    val compradorEmail: String = "",
    val cantidadUnidades: Int = 0,
    val montoTotalPagado: Double = 0.0,
    val kgCo2Evitado: Double = 0.0,
    val requiereVerificacionMayorEdad: Boolean = false,
    val estado: String = "PENDIENTE",
    val fechaEmision: String? = null,
    val fechaEntrega: String? = null
)

interface VoucherApiService {
    @POST("api/vouchers/generar")
    suspend fun generarVoucher(@Body voucher: VoucherNetwork): Response<VoucherNetwork>

    @POST("api/vouchers/validar")
    suspend fun validarVoucher(
        @Query("codigoQr") codigoQr: String,
        @Query("idProveedor") idProveedor: Long
    ): Response<VoucherNetwork>

    @GET("api/vouchers")
    suspend fun obtenerHistorialVouchers(): Response<List<VoucherNetwork>>

    @GET("api/vouchers/comprador/{email}")
    suspend fun obtenerVouchersPorComprador(
        @Path("email") email: String
    ): Response<List<VoucherNetwork>>
}