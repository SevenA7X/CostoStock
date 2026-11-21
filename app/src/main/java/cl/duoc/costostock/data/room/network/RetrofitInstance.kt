package cl.duoc.costostock.data.network

import cl.duoc.costostock.data.room.VoucherEntity
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path

interface ApiService {
    // Ajusta la ruta exacta según el endpoint GET que hayas creado en tu Spring Boot
    @GET("/api/vouchers/comprador/{email}")
    suspend fun obtenerHistorialVouchers(@Path("email") email: String): List<VoucherEntity>
}

object RetrofitInstance {
    // 10.0.2.2 es el localhost del emulador. Más adelante lo cambiarás por la IP de tu EC2 en AWS.
    private const val BASE_URL = "http://192.168.1.116:8081/"

    val api: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}