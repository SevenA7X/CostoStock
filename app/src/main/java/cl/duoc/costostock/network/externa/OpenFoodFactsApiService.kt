package cl.duoc.costostock.network.externa

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query

// ============================================================================
// API EXTERNA: Open Food Facts (https://world.openfoodfacts.org) — sin API key.
// Se consume DIRECTAMENTE desde la app con una instancia de Retrofit SEPARADA
// de la de los microservicios propios (IE 3.1.4), así no interfiere con ellos.
// Relación con el negocio: datos del producto envasado y su huella de carbono.
// ============================================================================

data class OffRespuesta(
    val status: Int?,
    val product: OffProducto?
)

data class OffProducto(
    @SerializedName("product_name") val nombre: String?,
    @SerializedName("brands") val marca: String?,
    @SerializedName("quantity") val cantidad: String?,
    @SerializedName("categories") val categorias: String?,
    @SerializedName("image_front_url") val imagenUrl: String?,
    @SerializedName("nutriscore_grade") val nutriScore: String?,
    @SerializedName("environmental_score_grade") val ecoScore: String?,
    @SerializedName("environmental_score_data") val datosAmbientales: OffDatosAmbientales?
)

data class OffDatosAmbientales(
    @SerializedName("agribalyse") val agribalyse: OffAgribalyse?
)

data class OffAgribalyse(
    @SerializedName("co2_total") val co2Total: Double?   // kg CO2e por kg de producto
)

interface OpenFoodFactsApiService {
    // Ej.: GET https://world.openfoodfacts.org/api/v2/product/3017620422003?fields=product_name,brands
    @Headers("User-Agent: CostoStock-Android/1.0 (DuocUC DSY1105)")
    @GET("api/v2/product/{codigo}")
    suspend fun buscarProducto(
        @Path("codigo") codigoBarras: String,
        @Query("fields") campos: String = CAMPOS
    ): Response<OffRespuesta>

    companion object {
        const val CAMPOS = "product_name,brands,quantity,categories,image_front_url," +
            "nutriscore_grade,environmental_score_grade,environmental_score_data"
    }
}

// Instancia de Retrofit exclusiva para la API externa
object OpenFoodFactsClient {
    const val BASE_URL = "https://world.openfoodfacts.org/"

    val api: OpenFoodFactsApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenFoodFactsApiService::class.java)
    }
}
