package cl.duoc.costostock.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

// ============================================================================
// Microservicio propio ms-transacciones (Spring Boot, puerto 8081)
// CRUD de lotes del comercio + métricas del panel (PublicarLoteScreen / PanelProveedorScreen)
// ============================================================================

data class LoteRequest(
    val idProveedor: Long,
    val nombre: String,
    val descripcion: String,
    val categoria: String,          // ABARROTES_ENVASADOS, CONGELADOS, FERRETERIA, FARMACIA, BEBIDAS_ALCOHOLICAS
    val stock: Int,
    val montoLiquido: Int,
    val precioNormal: Int,
    val fechaCaducidad: String,     // dd/MM/yyyy (formulario) o yyyy-MM-dd
    val vigenciaHoras: Int,
    val codigoBarras: String? = null,
    val fotoBase64: String? = null  // foto de la cámara en JPEG -> Base64
)

// Respuesta de /api/lotes (solo los campos que usa la app)
data class LotePublicadoDto(
    val id: Long,
    val idProveedor: Long,
    val nombre: String,
    val descripcion: String?,
    val categoria: String,
    val precioNormal: Int,
    val precioOferta: Int,
    val montoLiquido: Int,
    val comisionCostoStock: Int,
    val stock: Int,
    val finOferta: String?,
    val fechaCaducidad: String?,
    val kgCo2Evitado: Double,
    val fuenteCo2: String?,         // OPEN_FOOD_FACTS o ESTIMACION_CATEGORIA
    val codigoBarras: String?,
    val marca: String?,
    val activo: Boolean,
    val estado: String?
)

data class MetricasProveedorDto(
    val idProveedor: Long,
    val lotesPublicados: Int,
    val lotesActivos: Int,
    val vouchersPendientes: Int,
    val vouchersEntregados: Int,
    val totalLotesVendidosOComprados: Int,
    val unidadesVendidas: Int,
    val ventasBrutasTotales: Int,
    val ventasMesActual: Int,
    val montoLiquidoTotalAcumulado: Int,
    val comisionCostoStockTotal: Int,
    val totalKgCo2Evitado: Double,
    val equivalenciaArbolesPlantados: Int
)

interface LotesApiService {
    @GET("api/lotes")
    suspend fun misLotes(@Query("idProveedor") idProveedor: Long): Response<List<LotePublicadoDto>>

    @POST("api/lotes")
    suspend fun publicar(@Body lote: LoteRequest): Response<LotePublicadoDto>

    @PUT("api/lotes/{id}")
    suspend fun editar(@Path("id") id: Long, @Body lote: LoteRequest): Response<LotePublicadoDto>

    @DELETE("api/lotes/{id}")
    suspend fun retirar(@Path("id") id: Long): Response<Unit>

    @GET("api/proveedores/{id}/metricas")
    suspend fun metricas(@Path("id") idProveedor: Long): Response<MetricasProveedorDto>
}
